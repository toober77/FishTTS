package com.toober77.fishtts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.github.toober77.appupdater.ReleaseNotes;
import com.github.toober77.appupdater.Updater;

import kotlin.Unit;


import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 主畫面：只負責 UI 組裝與分頁切換，合成、儲存、播放都交給各自的類別。 */
public class MainActivity extends Activity implements SynthesisManager.Listener, AudioPlayerManager.Listener {
    private static final String TAG = "MainActivity";

    private static final int BG = Color.rgb(18, 18, 20);
    private static final int SURFACE = Color.rgb(34, 34, 38);
    private static final int TEXT = Color.rgb(240, 240, 242);
    private static final int MUTED = Color.rgb(160, 160, 168);
    private static final int ACCENT = Color.rgb(42, 111, 214);

    private static final String[][] TAG_GROUPS = {
            {"基本情緒", "[happy] 開心", "[sad] 難過", "[angry] 生氣", "[excited] 興奮", "[calm] 平靜", "[nervous] 緊張", "[confident] 自信", "[surprised] 驚訝", "[satisfied] 滿足", "[delighted] 喜悅", "[scared] 害怕", "[worried] 擔心", "[upset] 沮喪", "[frustrated] 挫折", "[depressed] 憂鬱", "[empathetic] 同理", "[embarrassed] 尷尬", "[disgusted] 厭惡", "[moved] 感動", "[proud] 驕傲", "[relaxed] 放鬆", "[grateful] 感謝", "[curious] 好奇", "[sarcastic] 諷刺"},
            {"進階情緒", "[disdainful] 不屑", "[unhappy] 不開心", "[anxious] 焦慮", "[hysterical] 歇斯底里", "[indifferent] 冷漠", "[uncertain] 不確定", "[doubtful] 懷疑", "[confused] 困惑", "[disappointed] 失望", "[regretful] 後悔", "[guilty] 愧疚", "[ashamed] 羞愧", "[jealous] 嫉妒", "[envious] 羨慕", "[hopeful] 希望", "[optimistic] 樂觀", "[pessimistic] 悲觀", "[nostalgic] 懷舊", "[lonely] 孤單", "[bored] 無聊", "[contemptuous] 輕蔑", "[sympathetic] 同情", "[compassionate] 慈悲", "[determined] 堅定", "[resigned] 認命"},
            {"語調控制", "[whispering] 耳語", "[soft tone] 柔聲", "[in a hurry tone] 趕時間", "[shouting] 大喊", "[screaming] 尖叫", "[emphasis] 強調"},
            {"人聲效果", "[laughing] 大笑", "[chuckling] 輕笑", "[sighing] 嘆氣", "[sobbing] 啜泣", "[crying loudly] 大哭", "[groaning] 呻吟", "[panting] 喘氣", "[gasping] 倒抽氣", "[yawning] 哈欠", "[snoring] 打鼾", "[clear throat] 清喉嚨"},
            {"停頓氛圍", "[break] 停頓", "[long-break] 長停頓", "[audience laughing] 觀眾笑", "[background laughter] 背景笑", "[crowd laughing] 群眾笑"},
    };

    private SharedPreferences prefs;
    private VoiceRepository voices;
    private HistoryRepository history;
    private SynthesisManager synth;
    private AudioPlayerManager audioPlayer;

    private LinearLayout historyBox, voiceListBox;
    private EditText input;
    private TextView titleView;
    private View[] panels;
    private Button[] tabButtons;
    private int currentTab = 0;
    private Button sendButton;

    // 重播狀態：記錄產生最後一個音檔時的文字與聲音，只有目前輸入和聲音都相同時按鈕才是「重播」
    private String lastAudioFile;
    private String lastText;
    private String lastVoiceId;
    private String selectedHistoryFile;
    private Updater updater;
    private View settingsDot;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final String[] spinFrames = {"◐ 合成中", "◓ 合成中", "◑ 合成中", "◒ 合成中"};
    private int spinIndex;
    private final Runnable spin = new Runnable() {
        @Override
        public void run() {
            if (synth.isRunning()) {
                sendButton.setText(spinFrames[spinIndex++ % spinFrames.length]);
                handler.postDelayed(this, 150);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("fish_tts", MODE_PRIVATE);
        voices = new VoiceRepository(KeyValueStore.of(prefs));
        synth = SynthesisManager.get(this);
        history = synth.history();
        audioPlayer = new AudioPlayerManager(this);
        audioPlayer.setListener(this);
        updater = Updater.get(this);

        buildUi();

        if (savedInstanceState != null) {
            input.setText(savedInstanceState.getString("input", ""));
            lastAudioFile = savedInstanceState.getString("lastAudioFile");
            lastText = savedInstanceState.getString("lastText");
            lastVoiceId = savedInstanceState.getString("lastVoiceId");
            selectedHistoryFile = savedInstanceState.getString("selectedHistoryFile");
            showTab(savedInstanceState.getInt("tab", 0));
        } else {
            // 旋轉以外的重建（例如程序被回收後重開）也還原最近一次成功的結果
            SynthesisManager.Result last = synth.lastResult();
            if (last != null && last.success()) rememberResult(last);
        }
        refreshAll();

        // 更新說明：只在從桌面圖示開啟、且更新後第一次開啟時顯示一次
        ReleaseNotes.showIfLaunchedFromLauncher(this, savedInstanceState, R.string.release_notes);
    }

    @Override
    protected void onStart() {
        super.onStart();
        synth.setListener(this);
        // 安靜檢查更新（每天最多連網一次），有新版只亮小紅點，不跳視窗
        refreshUpdateDot();
        updater.checkQuietly(hasUpdate -> {
            if (!isFinishing() && !isDestroyed()) setUpdateDot(hasUpdate);
            return Unit.INSTANCE;
        });
        updateSendButton();
    }

    @Override
    protected void onStop() {
        synth.clearListener(this);
        handler.removeCallbacks(spin);
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", currentTab);
        out.putString("input", input.getText().toString());
        out.putString("lastAudioFile", lastAudioFile);
        out.putString("lastText", lastText);
        out.putString("lastVoiceId", lastVoiceId);
        out.putString("selectedHistoryFile", selectedHistoryFile);
    }

    @Override
    protected void onDestroy() {
        audioPlayer.release();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- UI 組裝

    static class FlowLayout extends ViewGroup {
        FlowLayout(android.content.Context c) { super(c); }
        @Override protected void onMeasure(int wSpec, int hSpec) {
            int width = MeasureSpec.getSize(wSpec);
            int x = getPaddingLeft(), y = getPaddingTop(), rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                measureChild(child, wSpec, hSpec);
                MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
                int cw = child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
                int ch = child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
                if (x + cw > width - getPaddingRight() && x > getPaddingLeft()) {
                    x = getPaddingLeft(); y += rowH; rowH = 0;
                }
                x += cw; rowH = Math.max(rowH, ch);
            }
            setMeasuredDimension(width, y + rowH + getPaddingBottom());
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int width = r - l;
            int x = getPaddingLeft(), y = getPaddingTop(), rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
                int cw = child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
                int ch = child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
                if (x + cw > width - getPaddingRight() && x > getPaddingLeft()) {
                    x = getPaddingLeft(); y += rowH; rowH = 0;
                }
                child.layout(x + lp.leftMargin, y + lp.topMargin,
                        x + lp.leftMargin + child.getMeasuredWidth(),
                        y + lp.topMargin + child.getMeasuredHeight());
                x += cw; rowH = Math.max(rowH, ch);
            }
        }
        @Override public LayoutParams generateLayoutParams(android.util.AttributeSet attrs) {
            return new MarginLayoutParams(getContext(), attrs);
        }
        @Override protected LayoutParams generateDefaultLayoutParams() {
            return new MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        }
        @Override protected LayoutParams generateLayoutParams(LayoutParams p) {
            return new MarginLayoutParams(p);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Button settingsButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setBackground(round(SURFACE, 12));
        return b;
    }

    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button chip(String s, boolean selected) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setTextColor(selected ? Color.WHITE : TEXT);
        b.setBackground(round(selected ? ACCENT : SURFACE, 4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        b.setLayoutParams(lp);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        // targetSdk 35 在 Android 15 以上強制 edge-to-edge，這裡補上系統列與鍵盤的內距
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(dp(16), dp(14), dp(16), dp(6));
        titleView = label("", 20, TEXT, true);
        top.addView(titleView);
        top.addView(label("Fish Audio · s3-pro-free 免費模型 · 不扣網頁點數", 12, MUTED, false));
        root.addView(top);

        LinearLayout panelHost = new LinearLayout(this);
        panelHost.setOrientation(LinearLayout.VERTICAL);
        panelHost.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        panels = new View[]{buildSynthPanel(), buildHistoryPanel(), buildVoicesPanel(), buildSettingsPanel()};
        for (View p : panels) panelHost.addView(p);
        root.addView(panelHost);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackgroundColor(SURFACE);
        String[] names = {"合成", "歷史紀錄", "聲音庫", "設定"};
        tabButtons = new Button[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(names[i]);
            b.setAllCaps(false);
            b.setTextColor(TEXT);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1f));
            b.setOnClickListener(v -> showTab(idx));
            tabButtons[i] = b;
            if (idx == 3) {
                FrameLayout wrap = new FrameLayout(this);
                wrap.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1f));
                b.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                wrap.addView(b);
                settingsDot = new View(this);
                GradientDrawable dot = new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(Color.rgb(229, 72, 77));
                settingsDot.setBackground(new InsetDrawable(dot, dp(9), dp(9), dp(10), dp(10)));
                // 外框放大到 28dp 方便點擊，紅點本身仍是 9dp
                FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(28), dp(28));
                dlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                dlp.setMargins(dp(22), 0, 0, 0);
                settingsDot.setLayoutParams(dlp);
                settingsDot.setVisibility(View.GONE);
                // 點小紅點才顯示更新視窗（點分頁本身仍只是切到設定）
                settingsDot.setContentDescription("有新版本，點擊查看更新");
                settingsDot.setOnClickListener(v -> updater.showDialog(this));
                wrap.addView(settingsDot);
                tabs.addView(wrap);
            } else {
                tabs.addView(b);
            }
        }
        root.addView(tabs);
        setContentView(root);
        showTab(0);
    }

    private void showTab(int idx) {
        currentTab = idx;
        for (int i = 0; i < panels.length; i++) {
            panels[i].setVisibility(i == idx ? View.VISIBLE : View.GONE);
            tabButtons[i].setTextColor(i == idx ? Color.WHITE : MUTED);
            tabButtons[i].setTypeface(i == idx ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (idx == 1) refreshHistory();
        if (idx == 2) refreshVoiceList();
        if (idx == 3) refreshUpdateDot();
    }

    /** 依上次檢查結果（快取，不連網）更新設定分頁的小紅點。 */
    private void refreshUpdateDot() {
        setUpdateDot(updater.hasUpdate());
    }

    private void setUpdateDot(boolean hasUpdate) {
        if (settingsDot != null) {
            settingsDot.setVisibility(hasUpdate ? View.VISIBLE : View.GONE);
        }
    }

    private View buildSynthPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout chipBox = new LinearLayout(this);
        chipBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(chipBox);
        box.addView(scroll);

        chipBox.addView(chipRow(new String[][]{
                {"，", "，"}, {"。", "。"}, {"？", "？"}, {"！", "！"}, {"……", "……"},
                {"——", "——"}, {"～", "～"}, {"、", "、"}, {"；", "；"}, {"：", "："},
                {"↵", "\n"}, {"嗯……", "嗯……"}, {"啊……", "啊……"}}));
        chipBox.addView(separator());
        chipBox.addView(chipRow(new String[][]{
                {"哈啊", "哈啊"}, {"嗯哼", "嗯哼"}, {"啊嗯", "啊嗯"}, {"嗚……", "嗚……"},
                {"親吻聲", "[kissing sound] "}, {"濕吻聲", "[wet kissing sound] "},
                {"吸吮聲", "[sucking sound] "}, {"啪啪", "啪、啪、啪……"},
                {"不行了", "不行了"}, {"要去了", "要去了"}}));

        for (String[] group : TAG_GROUPS) {
            chipBox.addView(separator());
            FlowLayout row = new FlowLayout(this);
            row.setPadding(dp(8), 0, dp(8), 0);
            for (int i = 1; i < group.length; i++) {
                String item = group[i];
                String tag = item.substring(0, item.indexOf(']') + 1);
                Button c = chip(item.substring(item.indexOf(']') + 2), false);
                c.setOnClickListener(v -> insertAtCursor(tag + " "));
                row.addView(c);
            }
            chipBox.addView(row);
        }

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setPadding(dp(12), dp(6), dp(12), dp(10));
        input = new EditText(this);
        input.setHint("輸入要合成的文字…");
        input.setHintTextColor(MUTED);
        input.setTextColor(TEXT);
        input.setBackground(round(SURFACE, 20));
        input.setPadding(dp(16), dp(14), dp(16), dp(14));
        input.setMinLines(3);
        input.setGravity(Gravity.TOP);
        input.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout btnCol = new LinearLayout(this);
        btnCol.setOrientation(LinearLayout.VERTICAL);
        Button send = new Button(this);
        sendButton = send;
        send.setText("合成");
        send.setAllCaps(false);
        send.setTextColor(Color.WHITE);
        send.setBackground(round(ACCENT, 4));
        send.setLayoutParams(new LinearLayout.LayoutParams(dp(88), dp(48)));
        send.setOnClickListener(v -> onSendClicked());
        btnCol.addView(send);

        Button clear = new Button(this);
        clear.setText("清除");
        clear.setAllCaps(false);
        clear.setTextColor(TEXT);
        clear.setBackground(round(SURFACE, 4));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(88), dp(40));
        clp.setMargins(0, dp(6), 0, 0);
        clear.setLayoutParams(clp);
        clear.setOnClickListener(v -> input.setText(""));
        btnCol.addView(clear);

        LinearLayout.LayoutParams bclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bclp.setMargins(0, 0, dp(8), 0);
        btnCol.setLayoutParams(bclp);
        inputRow.addView(btnCol);
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {
                updateSendButton();
            }
            public void afterTextChanged(android.text.Editable e) {}
        });
        inputRow.addView(input);
        box.addView(inputRow);
        return box;
    }

    private void insertAtCursor(String s) {
        int pos = Math.max(input.getSelectionStart(), 0);
        input.getText().insert(pos, s);
        input.requestFocus();
    }

    private View separator() {
        View v = new View(this);
        v.setBackgroundColor(Color.rgb(70, 70, 76));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.setMargins(dp(12), dp(2), dp(12), dp(2));
        v.setLayoutParams(lp);
        return v;
    }

    private View chipRow(String[][] items) {
        FlowLayout row = new FlowLayout(this);
        row.setPadding(dp(8), 0, dp(8), 0);
        for (String[] item : items) {
            Button c = chip(item[0], false);
            c.setOnClickListener(v -> insertAtCursor(item[1]));
            row.addView(c);
        }
        return row;
    }

    private View buildHistoryPanel() {
        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        historyBox = new LinearLayout(this);
        historyBox.setOrientation(LinearLayout.VERTICAL);
        historyBox.setPadding(dp(12), dp(8), dp(12), dp(8));
        sv.addView(historyBox);
        return sv;
    }

    private View buildVoicesPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));
        box.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Button add = new Button(this);
        add.setText("＋ 新增自訂聲音（貼上 Voice ID）");
        add.setAllCaps(false);
        add.setTextColor(Color.WHITE);
        add.setBackground(round(ACCENT, 12));
        add.setOnClickListener(v -> showAddVoiceDialog());
        box.addView(add);
        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        voiceListBox = new LinearLayout(this);
        voiceListBox.setOrientation(LinearLayout.VERTICAL);
        voiceListBox.setPadding(0, dp(8), 0, 0);
        sv.addView(voiceListBox);
        box.addView(sv);
        return box;
    }

    private View buildSettingsPanel() {
        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        sv.addView(box);
        box.addView(label("Fish Audio API Key", 15, TEXT, true));
        box.addView(label("key 只存在這支手機的 App 私人空間，不會上傳到其他地方。在 fish.audio 後台建立 key 後貼到這裡。", 12, MUTED, false));
        EditText keyInput = new EditText(this);
        keyInput.setHint("貼上 API key");
        keyInput.setHintTextColor(MUTED);
        keyInput.setTextColor(TEXT);
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setText(prefs.getString("api_key", ""));
        keyInput.setBackground(round(SURFACE, 12));
        keyInput.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.setMargins(0, dp(10), 0, dp(10));
        keyInput.setLayoutParams(klp);
        box.addView(keyInput);
        Button save = new Button(this);
        save.setText("儲存 API Key");
        save.setAllCaps(false);
        save.setTextColor(Color.WHITE);
        save.setBackground(round(ACCENT, 12));
        save.setOnClickListener(v -> {
            prefs.edit().putString("api_key", keyInput.getText().toString().trim()).apply();
            toast("已儲存");
        });
        box.addView(save);

        Switch autoPlay = new Switch(this);
        autoPlay.setText("合成完自動播放");
        autoPlay.setTextColor(TEXT);
        autoPlay.setChecked(prefs.getBoolean("auto_play", true));
        autoPlay.setPadding(0, dp(18), 0, dp(6));
        autoPlay.setOnCheckedChangeListener((b, checked) ->
                prefs.edit().putBoolean("auto_play", checked).apply());
        box.addView(autoPlay);
        box.addView(label("模型固定使用 s3-pro-free（免費、公平使用限制）。如果哪天免費模型下線，合成會回報錯誤，不會自動改用付費模型扣款。", 12, MUTED, false));

        box.addView(label("應用程式更新", 15, TEXT, true));
        TextView version = label("目前版本 " + updater.getCurrentVersion(), 12, MUTED, false);
        version.setPadding(0, dp(4), 0, dp(8));
        box.addView(version);
        Button checkUpdate = settingsButton("檢查更新");
        checkUpdate.setOnClickListener(v -> updater.showDialog(this));
        box.addView(checkUpdate);
        Button notes = settingsButton("查看更新說明");
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(0, dp(8), 0, 0);
        notes.setLayoutParams(nlp);
        notes.setOnClickListener(v -> ReleaseNotes.show(this, R.string.release_notes));
        box.addView(notes);
        return sv;
    }

    // ---------------------------------------------------------------- 合成與重播

    private boolean canReplay() {
        if (lastAudioFile == null || lastText == null || lastVoiceId == null) return false;
        if (!history.fileFor(lastAudioFile).exists()) return false;
        return lastText.equals(input.getText().toString().trim()) && lastVoiceId.equals(voices.currentId());
    }

    private void updateSendButton() {
        if (synth.isRunning()) {
            sendButton.setEnabled(false);
            sendButton.setAlpha(0.5f);
            handler.removeCallbacks(spin);
            handler.post(spin);
            return;
        }
        handler.removeCallbacks(spin);
        sendButton.setEnabled(true);
        sendButton.setAlpha(1f);
        sendButton.setText(canReplay() ? "▶ 重播" : "合成");
    }

    private void onSendClicked() {
        if (synth.isRunning()) return;
        if (canReplay()) {
            audioPlayer.toggle(history.fileFor(lastAudioFile));
            return;
        }
        String text = input.getText().toString().trim();
        String key = prefs.getString("api_key", "");
        if (text.isEmpty()) {
            toast("先輸入文字");
            return;
        }
        if (voices.currentId().isEmpty()) {
            toast("先到「聲音庫」新增並選擇一個聲音");
            return;
        }
        if (key.isEmpty()) {
            toast("先到「設定」貼上 API key");
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        synth.synthesize(key, text, voices.currentId(), voices.currentName());
        updateSendButton();
    }

    private void rememberResult(SynthesisManager.Result r) {
        lastAudioFile = r.item.fileName;
        lastText = r.text;
        lastVoiceId = r.voiceId;
    }

    @Override
    public void onSynthesisStarted() {
        updateSendButton();
    }

    @Override
    public void onSynthesisSuccess(SynthesisManager.Result r) {
        rememberResult(r);
        updateSendButton();
        refreshHistory();
        toast("合成完成");
        if (prefs.getBoolean("auto_play", true)) {
            audioPlayer.play(history.fileFor(r.item.fileName));
        }
    }

    @Override
    public void onSynthesisError(SynthesisManager.Result r) {
        updateSendButton();
        toast("合成失敗：" + r.error);
    }

    // ---------------------------------------------------------------- 播放

    @Override
    public void onPlaybackStateChanged() {
        refreshHistory();
        if (!synth.isRunning() && canReplay()) {
            File last = history.fileFor(lastAudioFile);
            sendButton.setText(audioPlayer.isPlaying(last) ? "❚❚ 暫停" : "▶ 重播");
        }
    }

    @Override
    public void onPlaybackError(String message) {
        toast(message);
    }

    // ---------------------------------------------------------------- 聲音庫

    private void refreshAll() {
        refreshTitle();
        refreshVoiceList();
        refreshHistory();
        updateSendButton();
    }

    private void refreshTitle() {
        String name = voices.currentName();
        titleView.setText(name.isEmpty() ? "尚未選擇聲音" : name);
    }

    private void selectVoice(VoiceItem v) {
        voices.select(v);
        refreshTitle();
        refreshVoiceList();
        updateSendButton();
    }

    private void showAddVoiceDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        EditText nameInput = new EditText(this);
        nameInput.setHint("聲音名稱（自己取）");
        EditText idInput = new EditText(this);
        idInput.setHint("Voice ID（32 位英數字）");
        box.addView(nameInput);
        box.addView(idInput);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("新增自訂聲音")
                .setView(box)
                .setPositiveButton("新增", null)
                .setNegativeButton("取消", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            String id = idInput.getText().toString().trim();
            String error = voices.add(name, id);
            if (error != null) {
                toast(error);
                return; // 保留對話框讓使用者修正
            }
            selectVoice(new VoiceItem(name, id));
            toast("已新增並切換到「" + name + "」");
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void refreshVoiceList() {
        if (voiceListBox == null) return;
        voiceListBox.removeAllViews();
        List<VoiceItem> list = voices.list();
        if (list.isEmpty()) {
            voiceListBox.addView(label("還沒有聲音，按上方按鈕新增。", 13, MUTED, false));
            return;
        }
        String currentId = voices.currentId();
        for (VoiceItem v : list) {
            boolean active = v.id.equals(currentId);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(round(SURFACE, 14));
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(4), 0, dp(4));
            row.setLayoutParams(lp);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            texts.addView(label(v.name + (active ? "（使用中）" : ""), 15, TEXT, true));
            texts.addView(label(v.id, 11, MUTED, false));
            row.addView(texts);
            Button use = chip("使用", active);
            use.setOnClickListener(view -> selectVoice(v));
            row.addView(use);
            Button del = chip("刪除", false);
            del.setOnClickListener(view -> {
                voices.delete(v.id);
                refreshTitle();
                refreshVoiceList();
                updateSendButton();
            });
            row.addView(del);
            voiceListBox.addView(row);
        }
    }

    // ---------------------------------------------------------------- 歷史紀錄

    private void copyText(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("text", text));
        toast("已複製");
    }

    private void refreshHistory() {
        if (historyBox == null) return;
        historyBox.removeAllViews();
        List<HistoryItem> items = history.list();
        if (items.isEmpty()) {
            historyBox.addView(label("還沒有歷史紀錄，合成過的音檔會出現在這裡。", 13, MUTED, false));
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN);
        for (HistoryItem item : items) {
            File f = history.fileFor(item.fileName);
            boolean selected = item.fileName.equals(selectedHistoryFile);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackground(round(selected ? ACCENT : SURFACE, 14));
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setOnClickListener(v -> {
                selectedHistoryFile = item.fileName;
                refreshHistory();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(4), 0, dp(4));
            row.setLayoutParams(lp);

            TextView histLabel = label(item.text.replace("\n", " "), 14, selected ? Color.WHITE : TEXT, false);
            histLabel.setSingleLine(true);
            histLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
            histLabel.setOnLongClickListener(v -> {
                copyText(item.text);
                return true;
            });
            row.addView(histLabel);
            row.addView(label(item.voiceName + " · " + fmt.format(new Date(item.time)),
                    11, selected ? Color.rgb(220, 228, 245) : MUTED, false));

            LinearLayout btnRow = new LinearLayout(this);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            btnRow.setPadding(0, dp(6), 0, 0);
            boolean playingThis = audioPlayer.isPlaying(f);
            boolean pausedThis = audioPlayer.isActive(f) && audioPlayer.state() == AudioPlayerManager.State.PAUSED;
            Button play = chip(playingThis ? "❚❚ 暫停" : pausedThis ? "▶ 繼續" : "▶ 播放", true);
            play.setOnClickListener(v -> audioPlayer.toggle(f));
            btnRow.addView(play);
            Button copy = chip("複製", false);
            copy.setOnClickListener(v -> copyText(item.text));
            btnRow.addView(copy);
            Button share = chip("分享", false);
            share.setOnClickListener(v -> {
                try {
                    AudioSharer.share(this, f);
                } catch (Exception e) {
                    Log.w(TAG, "分享失敗", e);
                    toast("分享失敗：" + e.getMessage());
                }
            });
            btnRow.addView(share);
            Button del = chip("刪除", false);
            del.setOnClickListener(v -> {
                if (audioPlayer.isActive(f)) audioPlayer.stop();
                history.delete(item.fileName);
                if (item.fileName.equals(selectedHistoryFile)) selectedHistoryFile = null;
                if (item.fileName.equals(lastAudioFile)) {
                    lastAudioFile = null;
                    updateSendButton();
                }
                refreshHistory();
            });
            btnRow.addView(del);
            row.addView(btnRow);
            historyBox.addView(row);
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
