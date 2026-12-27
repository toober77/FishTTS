package com.toober77.fishtts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(18, 18, 20);
    private static final int SURFACE = Color.rgb(34, 34, 38);
    private static final int TEXT = Color.rgb(240, 240, 242);
    private static final int MUTED = Color.rgb(160, 160, 168);
    private static final int ACCENT = Color.rgb(42, 111, 214);

    private SharedPreferences prefs;
    private LinearLayout root, voiceBar, chatBox, historyBox, voiceListBox;
    private ScrollView chatScroll;
    private EditText input;
    private TextView titleView, statusView;
    private View panelChat, panelHistory, panelVoices, panelSettings;
    private MediaPlayer player;
    private String currentVoiceName = "尚未選擇聲音";
    private String currentVoiceId = "";
    private Button sendButton;
    private int selectedHistory = -1;
    private File lastAudio;
    private boolean replayMode = false;

    private static final String[][] PRESET_VOICES = {};

    private static final String[][] TAG_GROUPS = {
            {"基本情緒", "[happy] 開心", "[sad] 難過", "[angry] 生氣", "[excited] 興奮", "[calm] 平靜", "[nervous] 緊張", "[confident] 自信", "[surprised] 驚訝", "[satisfied] 滿足", "[delighted] 喜悅", "[scared] 害怕", "[worried] 擔心", "[upset] 沮喪", "[frustrated] 挫折", "[depressed] 憂鬱", "[empathetic] 同理", "[embarrassed] 尷尬", "[disgusted] 厭惡", "[moved] 感動", "[proud] 驕傲", "[relaxed] 放鬆", "[grateful] 感謝", "[curious] 好奇", "[sarcastic] 諷刺"},
            {"進階情緒", "[disdainful] 不屑", "[unhappy] 不開心", "[anxious] 焦慮", "[hysterical] 歇斯底里", "[indifferent] 冷漠", "[uncertain] 不確定", "[doubtful] 懷疑", "[confused] 困惑", "[disappointed] 失望", "[regretful] 後悔", "[guilty] 愧疚", "[ashamed] 羞愧", "[jealous] 嫉妒", "[envious] 羨慕", "[hopeful] 希望", "[optimistic] 樂觀", "[pessimistic] 悲觀", "[nostalgic] 懷舊", "[lonely] 孤單", "[bored] 無聊", "[contemptuous] 輕蔑", "[sympathetic] 同情", "[compassionate] 慈悲", "[determined] 堅定", "[resigned] 認命"},
            {"語調控制", "[whispering] 耳語", "[soft tone] 柔聲", "[in a hurry tone] 趕時間", "[shouting] 大喊", "[screaming] 尖叫", "[emphasis] 強調"},
            {"人聲效果", "[laughing] 大笑", "[chuckling] 輕笑", "[sighing] 嘆氣", "[sobbing] 啜泣", "[crying loudly] 大哭", "[groaning] 呻吟", "[panting] 喘氣", "[gasping] 倒抽氣", "[yawning] 哈欠", "[snoring] 打鼾", "[clear throat] 清喉嚨"},
            {"停頓氛圍", "[break] 停頓", "[long-break] 長停頓", "[audience laughing] 觀眾笑", "[background laughter] 背景笑", "[crowd laughing] 群眾笑"},
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("fish_tts", MODE_PRIVATE);
        currentVoiceName = prefs.getString("voice_name", currentVoiceName);
        currentVoiceId = prefs.getString("voice_id", currentVoiceId);
        String[] removedPresets = {"ebfc2bf5a84747bab0bfcba1a6c63f79",
                "3a0c8c291cbd407da04b320581e635b9", "ffb7512bde07420e992d1c3544112545",
                "4eb32b7a046148daa6779cbac2db87db"};
        for (String removed : removedPresets) {
            if (removed.equals(currentVoiceId)) {
                currentVoiceName = "尚未選擇聲音";
                currentVoiceId = "";
                prefs.edit().remove("voice_name").remove("voice_id").apply();
            }
        }
        buildUi();
        refreshVoiceBar();
        refreshHistory();
        refreshVoiceList();
    }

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
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(dp(16), dp(14), dp(16), dp(6));
        titleView = label(currentVoiceName, 20, TEXT, true);
        top.addView(titleView);
        top.addView(label("Fish Audio · s3-pro-free 免費模型 · 不扣網頁點數", 12, MUTED, false));
        root.addView(top);

        voiceBar = new LinearLayout(this);

        LinearLayout panels = new LinearLayout(this);
        panels.setOrientation(LinearLayout.VERTICAL);
        panels.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        panelChat = buildChatPanel();
        panelHistory = buildHistoryPanel();
        panelVoices = buildVoicesPanel();
        panelSettings = buildSettingsPanel();
        panels.addView(panelChat);
        panels.addView(panelHistory);
        panels.addView(panelVoices);
        panels.addView(panelSettings);
        root.addView(panels);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackgroundColor(SURFACE);
        String[] names = {"合成", "歷史紀錄", "聲音庫", "設定"};
        View[] panelArr = {panelChat, panelHistory, panelVoices, panelSettings};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(names[i]);
            b.setAllCaps(false);
            b.setTextColor(TEXT);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1f));
            b.setOnClickListener(v -> {
                for (View p : panelArr) p.setVisibility(View.GONE);
                panelArr[idx].setVisibility(View.VISIBLE);
                if (idx == 1) refreshHistory();
                if (idx == 2) refreshVoiceList();
            });
            tabs.addView(b);
        }
        root.addView(tabs);
        panelHistory.setVisibility(View.GONE);
        panelVoices.setVisibility(View.GONE);
        panelSettings.setVisibility(View.GONE);
        setContentView(root);
    }

    private View buildChatPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        chatScroll = new ScrollView(this);
        chatScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.VERTICAL);
        chatBox = new LinearLayout(this);
        chatBox.setOrientation(LinearLayout.VERTICAL);
        chatScroll.addView(middle);
        box.addView(chatScroll);
        LinearLayout chipBox = middle;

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
            java.util.List<String> items = new ArrayList<>();
            for (int i = 1; i < group.length; i++) items.add(group[i]);
            for (String item : items) {
                String tag = item.substring(0, item.indexOf(']') + 1);
                Button c = chip(item.substring(item.indexOf(']') + 2), false);
                c.setOnClickListener(v -> {
                    bumpTagCount(item);
                    int pos = Math.max(input.getSelectionStart(), 0);
                    input.getText().insert(pos, tag + " ");
                    input.requestFocus();
                });
                row.addView(c);
            }
            chipBox.addView(row);
        }

        statusView = label("", 12, MUTED, false);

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
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(88), dp(48));
        send.setLayoutParams(slp);
        send.setOnClickListener(v -> generate());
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
                if (replayMode) {
                    replayMode = false;
                    sendButton.setText("合成");
                }
            }
            public void afterTextChanged(android.text.Editable e) {}
        });
        inputRow.addView(input);
        box.addView(inputRow);
        return box;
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
            c.setOnClickListener(v -> {
                int pos = Math.max(input.getSelectionStart(), 0);
                input.getText().insert(pos, item[1]);
                input.requestFocus();
            });
            row.addView(c);
        }
        return row;
    }

    private int tagCount(String item) {
        return prefs.getInt("tag_" + item, 0);
    }

    private void bumpTagCount(String item) {
        prefs.edit().putInt("tag_" + item, tagCount(item) + 1).apply();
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
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        box.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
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
        return box;
    }

    private List<String[]> allVoices() {
        List<String[]> list = new ArrayList<>();
        for (String[] v : PRESET_VOICES) list.add(v);
        try {
            JSONArray arr = new JSONArray(prefs.getString("custom_voices", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new String[]{o.getString("name"), o.getString("id")});
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    private void refreshVoiceBar() {
        voiceBar.removeAllViews();
        for (String[] v : allVoices()) {
            Button c = chip(v[0], v[1].equals(currentVoiceId));
            c.setOnClickListener(view -> selectVoice(v[0], v[1]));
            voiceBar.addView(c);
        }
        Button add = chip("＋ 自訂 ID", false);
        add.setOnClickListener(v -> showAddVoiceDialog());
        voiceBar.addView(add);
        titleView.setText(currentVoiceName);
    }

    private void selectVoice(String name, String id) {
        currentVoiceName = name;
        currentVoiceId = id;
        prefs.edit().putString("voice_name", name).putString("voice_id", id).apply();
        refreshVoiceBar();
        refreshVoiceList();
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
        new AlertDialog.Builder(this)
                .setTitle("新增自訂聲音")
                .setView(box)
                .setPositiveButton("新增", (d, w) -> {
                    String name = nameInput.getText().toString().trim();
                    String id = idInput.getText().toString().trim();
                    if (name.isEmpty() || id.isEmpty()) {
                        toast("名稱和 ID 都要填");
                        return;
                    }
                    try {
                        JSONArray arr = new JSONArray(prefs.getString("custom_voices", "[]"));
                        JSONObject o = new JSONObject();
                        o.put("name", name);
                        o.put("id", id);
                        arr.put(o);
                        prefs.edit().putString("custom_voices", arr.toString()).apply();
                    } catch (Exception ignored) {
                    }
                    selectVoice(name, id);
                    toast("已新增並切換到「" + name + "」");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void refreshVoiceList() {
        if (voiceListBox == null) return;
        voiceListBox.removeAllViews();
        List<String[]> voices = allVoices();
        for (int i = 0; i < voices.size(); i++) {
            String[] v = voices.get(i);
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
            texts.addView(label(v[0] + (v[1].equals(currentVoiceId) ? "（使用中）" : ""), 15, TEXT, true));
            texts.addView(label(v[1], 11, MUTED, false));
            row.addView(texts);
            Button use = chip("使用", v[1].equals(currentVoiceId));
            use.setOnClickListener(view -> selectVoice(v[0], v[1]));
            row.addView(use);
            if (i >= PRESET_VOICES.length) {
                final int customIdx = i - PRESET_VOICES.length;
                Button del = chip("刪除", false);
                del.setOnClickListener(view -> {
                    try {
                        JSONArray arr = new JSONArray(prefs.getString("custom_voices", "[]"));
                        JSONArray next = new JSONArray();
                        for (int j = 0; j < arr.length(); j++) {
                            if (j != customIdx) next.put(arr.get(j));
                        }
                        prefs.edit().putString("custom_voices", next.toString()).apply();
                    } catch (Exception ignored) {
                    }
                    refreshVoiceBar();
                    refreshVoiceList();
                });
                row.addView(del);
            }
            voiceListBox.addView(row);
        }
    }

    private void addSystemBubble(String text) {
        TextView t = label(text, 13, MUTED, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        chatBox.addView(t);
    }

    private void addUserBubble(String text) {
        TextView t = label(text, 15, Color.WHITE, false);
        t.setBackground(round(ACCENT, 16));
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.END;
        lp.setMargins(dp(48), dp(4), 0, dp(4));
        t.setLayoutParams(lp);
        t.setTextIsSelectable(true);
        t.setOnLongClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("text", text));
            toast("已複製");
            return true;
        });
        chatBox.addView(t);
        scrollChatToBottom();
    }

    private void addVoiceBubble(String text, String voiceName, File audio) {
        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setBackground(round(SURFACE, 16));
        bubble.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.START;
        lp.setMargins(0, dp(4), dp(48), dp(4));
        bubble.setLayoutParams(lp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button play = new Button(this);
        play.setText("▶ 播放");
        play.setAllCaps(false);
        play.setTextColor(Color.WHITE);
        play.setBackground(round(ACCENT, 999));
        play.setOnClickListener(v -> playFile(audio));
        row.addView(play);
        TextView dur = label("  " + durationText(audio), 12, MUTED, false);
        row.addView(dur);
        bubble.addView(row);
        TextView body = label(text, 14, TEXT, false);
        body.setTextIsSelectable(true);
        body.setOnLongClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("text", text));
            toast("已複製");
            return true;
        });
        body.setPadding(0, dp(6), 0, 0);
        bubble.addView(body);
        bubble.addView(label(voiceName, 11, MUTED, false));
        chatBox.addView(bubble);
        scrollChatToBottom();
    }

    private void scrollChatToBottom() {
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private String durationText(File f) {
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(f.getAbsolutePath());
            mp.prepare();
            int sec = Math.max(1, Math.round(mp.getDuration() / 1000f));
            mp.release();
            return "0:" + String.format(Locale.US, "%02d", sec);
        } catch (Exception e) {
            return "";
        }
    }

    private void playFile(File f) {
        try {
            if (player != null) {
                player.release();
            }
            player = new MediaPlayer();
            player.setDataSource(f.getAbsolutePath());
            player.prepare();
            player.start();
        } catch (Exception e) {
            toast("播放失敗：" + e.getMessage());
        }
    }

    private void generate() {
        if (replayMode && lastAudio != null && lastAudio.exists()) {
            playFile(lastAudio);
            return;
        }
        String text = input.getText().toString().trim();
        String key = prefs.getString("api_key", "");
        if (text.isEmpty()) {
            toast("先輸入文字");
            return;
        }
        if (currentVoiceId.isEmpty()) {
            toast("先到「聲音庫」新增並選擇一個聲音");
            return;
        }
        if (key.isEmpty()) {
            toast("先到「設定」貼上 API key");
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        startForegroundService(new Intent(this, SynthService.class));
        addUserBubble(text);
        sendButton.setEnabled(false);
        sendButton.setAlpha(0.5f);
        final String[] frames = {"◐ 合成中", "◓ 合成中", "◑ 合成中", "◒ 合成中"};
        final int[] fi = {0};
        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] spin = new Runnable[1];
        spin[0] = () -> {
            if (!sendButton.isEnabled()) {
                sendButton.setText(frames[fi[0]++ % frames.length]);
                handler.postDelayed(spin[0], 150);
            }
        };
        handler.post(spin[0]);
        statusView.setText("合成中…（" + currentVoiceName + "）");
        final String voiceName = currentVoiceName;
        final String voiceId = currentVoiceId;
        new Thread(() -> {
            try {
                byte[] audio = callFish(key, text, voiceId);
                File dir = new File(getFilesDir(), "history");
                if (!dir.exists()) dir.mkdirs();
                String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
                File out = new File(dir, stamp + ".mp3");
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(audio);
                }
                saveHistoryMeta(out.getName(), text, voiceName);
                stopService(new Intent(this, SynthService.class));
                runOnUiThread(() -> {
                    sendButton.setEnabled(true);
                    sendButton.setAlpha(1f);
                    lastAudio = out;
                    replayMode = true;
                    sendButton.setText("▶ 重播");
                    statusView.setText("");
                    if (prefs.getBoolean("auto_play", true)) playFile(out);
                });
            } catch (Exception e) {
                stopService(new Intent(this, SynthService.class));
                runOnUiThread(() -> {
                    sendButton.setEnabled(true);
                    sendButton.setAlpha(1f);
                    sendButton.setText("合成");
                    statusView.setText("失敗：" + e.getMessage());
                    toast("合成失敗");
                });
            }
        }).start();
    }

    private byte[] callFish(String key, String text, String voiceId) throws Exception {
        JSONObject body = new JSONObject();
        body.put("text", text);
        body.put("reference_id", voiceId);
        body.put("format", "mp3");
        body.put("mp3_bitrate", 128);
        body.put("language", "zh-TW");
        HttpURLConnection conn = (HttpURLConnection) new URL("https://api.fish.audio/v1/tts").openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(30000);
        conn.setReadTimeout(120000);
        conn.setRequestProperty("Authorization", "Bearer " + key);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("model", "s3-pro-free");
        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
        byte[] data = baos.toByteArray();
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code + " " + new String(data, StandardCharsets.UTF_8));
        }
        if (data.length < 1000) {
            throw new Exception("回傳異常：" + new String(data, StandardCharsets.UTF_8));
        }
        return data;
    }

    private void saveHistoryMeta(String fileName, String text, String voiceName) {
        try {
            JSONArray arr = new JSONArray(prefs.getString("history", "[]"));
            JSONObject o = new JSONObject();
            o.put("file", fileName);
            o.put("text", text);
            o.put("voice", voiceName);
            o.put("time", System.currentTimeMillis());
            JSONArray next = new JSONArray();
            next.put(o);
            for (int i = 0; i < arr.length() && i < 199; i++) next.put(arr.get(i));
            prefs.edit().putString("history", next.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private void refreshHistory() {
        if (historyBox == null) return;
        historyBox.removeAllViews();
        try {
            JSONArray arr = new JSONArray(prefs.getString("history", "[]"));
            if (arr.length() == 0) {
                historyBox.addView(label("還沒有歷史紀錄，合成過的音檔會出現在這裡。", 13, MUTED, false));
                return;
            }
            SimpleDateFormat fmt = new SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                File f = new File(new File(getFilesDir(), "history"), o.getString("file"));
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackground(round(i == selectedHistory ? ACCENT : SURFACE, 14));
                row.setPadding(dp(14), dp(12), dp(14), dp(12));
                final int rowIdx = i;
                row.setOnClickListener(v -> { selectedHistory = rowIdx; refreshHistory(); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, dp(4), 0, dp(4));
                row.setLayoutParams(lp);
                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                final String histText = o.getString("text");
                TextView histLabel = label(histText.replace("\n", " "), 14,
                        i == selectedHistory ? Color.WHITE : TEXT, false);
                histLabel.setSingleLine(true);
                histLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
                histLabel.setTextIsSelectable(true);
                histLabel.setOnLongClickListener(v -> {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("text", histText));
                    toast("已複製");
                    return true;
                });
                texts.addView(histLabel);
                texts.addView(label(o.getString("voice") + " · " + fmt.format(new Date(o.getLong("time"))),
                        11, MUTED, false));
                row.addView(texts);
                LinearLayout btnRow = new LinearLayout(this);
                btnRow.setOrientation(LinearLayout.HORIZONTAL);
                btnRow.setPadding(0, dp(6), 0, 0);
                Button play = chip("▶ 播放", true);
                play.setOnClickListener(v -> playFile(f));
                btnRow.addView(play);
                Button copy = chip("複製", false);
                copy.setOnClickListener(v -> {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("text", histText));
                    toast("已複製");
                });
                btnRow.addView(copy);
                Button share = chip("分享", false);
                share.setOnClickListener(v -> shareFile(f));
                btnRow.addView(share);
                final int idx = i;
                Button del = chip("刪除", false);
                del.setOnClickListener(v -> {
                    try {
                        JSONArray cur = new JSONArray(prefs.getString("history", "[]"));
                        JSONArray next = new JSONArray();
                        for (int j = 0; j < cur.length(); j++) {
                            if (j != idx) next.put(cur.get(j));
                        }
                        prefs.edit().putString("history", next.toString()).apply();
                        f.delete();
                    } catch (Exception ignored) {
                    }
                    selectedHistory = Math.min(idx, Math.max(0, arr.length() - 2));
                    refreshHistory();
                });
                btnRow.addView(del);
                row.addView(btnRow);
                historyBox.addView(row);
            }
        } catch (Exception ignored) {
        }
    }

    private void shareFile(File f) {
        try {
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, f.getName());
            values.put(android.provider.MediaStore.Downloads.MIME_TYPE, "audio/mpeg");
            Uri uri = getContentResolver().insert(
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            try (OutputStream os = getContentResolver().openOutputStream(uri);
                 InputStream is = new java.io.FileInputStream(f)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) != -1) os.write(buf, 0, n);
            }
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("audio/mpeg");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "分享音檔"));
        } catch (Exception e) {
            toast("分享失敗：" + e.getMessage());
        }
    }

    private void notifyDone(String voiceName, String text) {
        try {
            android.app.NotificationManager nm =
                    getSystemService(android.app.NotificationManager.class);
            nm.createNotificationChannel(new android.app.NotificationChannel(
                    "done", "合成完成", android.app.NotificationManager.IMPORTANCE_DEFAULT));
            Intent open = new Intent(this, MainActivity.class);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                    this, 1, open, android.app.PendingIntent.FLAG_IMMUTABLE);
            android.app.Notification n = new android.app.Notification.Builder(this, "done")
                    .setContentTitle("語音合成完成（" + voiceName + "）")
                    .setContentText(text)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(2, n);
        } catch (Exception ignored) {
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        if (player != null) player.release();
        super.onDestroy();
    }
}
