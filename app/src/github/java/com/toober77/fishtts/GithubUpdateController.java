package com.toober77.fishtts;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * github 版的更新功能：查詢 GitHub Releases latest、下載 APK、透過 FileProvider 喚起系統安裝。
 * 狀態保存在這個程序層級物件裡，旋轉畫面不會遺失。絕不自動跳出對話框。
 */
final class GithubUpdateController implements UpdateController {
    private static final String TAG = "Updater";
    static final String LATEST_URL = "https://api.github.com/repos/toober77/FishTTS/releases/latest";
    private static final String KEY_LAST_CHECK = "update_last_check";
    private static final String KEY_LATEST_TAG = "update_latest_tag";
    private static final String KEY_LATEST_APK = "update_latest_apk";

    private static final int BG_SURFACE = Color.rgb(34, 34, 38);
    private static final int TEXT = Color.rgb(240, 240, 242);
    private static final int MUTED = Color.rgb(160, 160, 168);
    private static final int ACCENT = Color.rgb(42, 111, 214);
    private static final int RED = Color.rgb(229, 72, 77);

    private final Context app;
    private final KeyValueStore store;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private Listener listener;
    private boolean checking;
    private boolean downloading;
    private int progress;
    private String statusText = "";
    private ReleaseInfo latest;
    private File downloadedApk;
    private boolean waitingForInstallPermission;

    GithubUpdateController(Context context) {
        app = context.getApplicationContext();
        SharedPreferences prefs = app.getSharedPreferences("fish_tts", Context.MODE_PRIVATE);
        store = KeyValueStore.of(prefs);
        // 還原上次查到的最新版本，讓小紅點在重新開啟 app 時仍能顯示
        String tag = store.getString(KEY_LATEST_TAG, "");
        String apk = store.getString(KEY_LATEST_APK, "");
        if (!tag.isEmpty()) latest = new ReleaseInfo(tag, apk.isEmpty() ? null : apk, null);
    }

    @Override public boolean isEnabled() { return true; }

    @Override
    public void setListener(Listener l) {
        listener = l;
    }

    @Override
    public void clearListener(Listener l) {
        if (listener == l) listener = null;
    }

    private String currentVersion() {
        try {
            return app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName;
        } catch (Exception e) {
            Log.w(TAG, "讀取版本失敗", e);
            return "0";
        }
    }

    @Override
    public boolean hasUpdate() {
        return latest != null && VersionUtils.isNewer(latest.tagName, currentVersion());
    }

    private void notifyChanged() {
        if (listener != null) listener.onUpdateStateChanged();
    }

    // ------------------------------------------------------------ 檢查

    @Override
    public void checkSilently() {
        long last = parseLong(store.getString(KEY_LAST_CHECK, "0"));
        if (!UpdateThrottle.shouldCheck(last, System.currentTimeMillis())) return;
        check(false);
    }

    @Override
    public void checkManually() {
        check(true);
    }

    private synchronized void check(boolean manual) {
        if (checking || downloading) {
            if (manual) statusText = downloading ? "下載中，請稍候" : "檢查中…";
            notifyChanged();
            return;
        }
        checking = true;
        if (manual) statusText = "檢查中…";
        notifyChanged();
        executor.execute(() -> {
            ReleaseInfo info = null;
            String error = null;
            try {
                info = ReleaseInfo.parse(fetch(LATEST_URL));
                if (info == null) error = "無法解析版本資訊";
            } catch (NotFoundException e) {
                error = "目前還沒有發布版本";
            } catch (Exception e) {
                Log.w(TAG, "檢查更新失敗", e);
                error = "檢查更新失敗，請稍後再試";
            }
            final ReleaseInfo result = info;
            final String err = error;
            main.post(() -> {
                checking = false;
                // 不論成功失敗都記錄時間，避免失敗時每次開啟都重試
                store.putString(KEY_LAST_CHECK, String.valueOf(System.currentTimeMillis()));
                if (result != null) {
                    latest = result;
                    store.putString(KEY_LATEST_TAG, result.tagName);
                    store.putString(KEY_LATEST_APK, result.apkUrl == null ? "" : result.apkUrl);
                    if (manual) {
                        statusText = hasUpdate()
                                ? "發現新版本 v" + VersionUtils.display(result.tagName)
                                : "已是最新版本";
                    }
                } else if (manual) {
                    statusText = err;
                }
                notifyChanged();
            });
        });
    }

    private static final class NotFoundException extends IOException {}

    private static String fetch(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "FishTTS-Updater");
            int code = conn.getResponseCode();
            if (code == 404) throw new NotFoundException();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            return new String(readAll(conn.getInputStream()), StandardCharsets.UTF_8);
        } finally {
            conn.disconnect();
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------ 下載與安裝

    private File updatesDir() {
        return new File(app.getCacheDir(), "updates");
    }

    @Override
    public synchronized void downloadOrInstall(Activity activity) {
        if (!hasUpdate()) return;
        if (downloadedApk != null && downloadedApk.exists()) {
            install(activity);
            return;
        }
        if (downloading) return;
        if (latest.apkUrl == null) {
            statusText = "這個版本沒有可下載的 APK";
            notifyChanged();
            return;
        }
        downloading = true;
        progress = 0;
        statusText = "下載中 0%";
        notifyChanged();
        final String url = latest.apkUrl;
        final String version = VersionUtils.display(latest.tagName);
        executor.execute(() -> {
            File out = null;
            String error = null;
            try {
                File dir = updatesDir();
                if (dir.exists()) {
                    File[] old = dir.listFiles();
                    if (old != null) for (File f : old) if (!f.delete()) Log.w(TAG, "刪除舊 APK 失敗：" + f.getName());
                } else if (!dir.mkdirs()) {
                    throw new IOException("無法建立下載資料夾");
                }
                out = new File(dir, "FishTTS-v" + version.replaceAll("[^A-Za-z0-9._-]", "_") + ".apk");
                download(url, out);
            } catch (Exception e) {
                Log.w(TAG, "下載更新失敗", e);
                error = "下載失敗，請稍後再試";
                if (out != null && out.exists() && !out.delete()) Log.w(TAG, "刪除未完成的 APK 失敗");
            }
            final File file = out;
            final String err = error;
            main.post(() -> {
                downloading = false;
                if (err == null) {
                    downloadedApk = file;
                    progress = 100;
                    statusText = "下載完成，準備安裝";
                } else {
                    statusText = err;
                }
                notifyChanged();
                if (err == null && listener != null && foregroundActivity != null) {
                    install(foregroundActivity);
                }
            });
        });
    }

    private Activity foregroundActivity;

    private void download(String url, File out) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "FishTTS-Updater");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            long total = conn.getContentLengthLong();
            long done = 0;
            int lastPct = -1;
            try (InputStream in = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) != -1) {
                    fos.write(buf, 0, n);
                    done += n;
                    if (total > 0) {
                        int pct = (int) Math.min(100, done * 100 / total);
                        if (pct != lastPct) {
                            lastPct = pct;
                            main.post(() -> {
                                progress = pct;
                                statusText = "下載中 " + pct + "%";
                                notifyChanged();
                            });
                        }
                    }
                }
            }
            if (done == 0) throw new IOException("下載內容是空的");
        } finally {
            conn.disconnect();
        }
    }

    private void install(Activity activity) {
        if (downloadedApk == null || !downloadedApk.exists()) return;
        if (!activity.getPackageManager().canRequestPackageInstalls()) {
            waitingForInstallPermission = true;
            statusText = "請允許「安裝未知應用程式」後，再按一次安裝";
            notifyChanged();
            try {
                activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName())));
            } catch (Exception e) {
                Log.w(TAG, "無法開啟安裝權限設定", e);
                Toast.makeText(activity, "請到系統設定允許安裝未知應用程式", Toast.LENGTH_LONG).show();
            }
            return;
        }
        waitingForInstallPermission = false;
        try {
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".fileprovider", downloadedApk);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
            statusText = "已開啟安裝畫面";
            notifyChanged();
        } catch (Exception e) {
            Log.w(TAG, "無法開啟安裝畫面", e);
            statusText = "無法開啟安裝畫面";
            notifyChanged();
        }
    }

    @Override
    public void onResume(Activity activity) {
        foregroundActivity = activity;
        if (waitingForInstallPermission && downloadedApk != null && downloadedApk.exists()
                && activity.getPackageManager().canRequestPackageInstalls()) {
            waitingForInstallPermission = false;
            statusText = "已允許安裝，請按「安裝」繼續";
            notifyChanged();
        }
    }

    void onActivityPaused(Activity activity) {
        if (foregroundActivity == activity) foregroundActivity = null;
    }

    // ------------------------------------------------------------ 設定頁 UI

    @Override
    public View createSettingsSection(final Activity activity) {
        final LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(0, dp(activity, 24), 0, 0);
        box.setLayoutParams(blp);

        View divider = new View(activity);
        divider.setBackgroundColor(Color.rgb(70, 70, 76));
        divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 1)));
        box.addView(divider);

        TextView header = text(activity, "應用程式更新", 15, TEXT, true);
        header.setPadding(0, dp(activity, 14), 0, dp(activity, 4));
        box.addView(header);

        final LinearLayout versionRow = new LinearLayout(activity);
        versionRow.setOrientation(LinearLayout.HORIZONTAL);
        versionRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        versionRow.addView(text(activity, "目前版本 v" + VersionUtils.display(currentVersion()), 13, MUTED, false));
        final TextView badge = text(activity, "", 12, Color.WHITE, true);
        badge.setBackground(round(activity, RED, 10));
        badge.setPadding(dp(activity, 8), dp(activity, 2), dp(activity, 8), dp(activity, 2));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.setMargins(dp(activity, 8), 0, 0, 0);
        badge.setLayoutParams(badgeLp);
        versionRow.addView(badge);
        box.addView(versionRow);

        final Button check = button(activity, "檢查更新", BG_SURFACE, TEXT);
        check.setOnClickListener(v -> checkManually());
        box.addView(check);

        final ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 6));
        plp.setMargins(0, dp(activity, 10), 0, 0);
        bar.setLayoutParams(plp);
        box.addView(bar);

        final Button action = button(activity, "", ACCENT, Color.WHITE);
        action.setOnClickListener(v -> {
            foregroundActivity = activity;
            downloadOrInstall(activity);
        });
        box.addView(action);

        final TextView status = text(activity, "", 12, MUTED, false);
        status.setPadding(0, dp(activity, 8), 0, 0);
        box.addView(status);

        final Runnable render = () -> {
            boolean update = hasUpdate();
            badge.setVisibility(update ? View.VISIBLE : View.GONE);
            if (update) badge.setText("新版本 v" + VersionUtils.display(latest.tagName));
            check.setEnabled(!checking && !downloading);
            boolean ready = downloadedApk != null && downloadedApk.exists();
            action.setVisibility(update ? View.VISIBLE : View.GONE);
            action.setEnabled(!downloading);
            action.setAlpha(downloading ? 0.6f : 1f);
            if (update) {
                String v = "v" + VersionUtils.display(latest.tagName);
                action.setText(downloading ? "下載中 " + progress + "%"
                        : ready ? "安裝 " + v : "下載並安裝 " + v);
            }
            bar.setVisibility(downloading ? View.VISIBLE : View.GONE);
            bar.setProgress(progress);
            status.setText(statusText);
            status.setVisibility(statusText.isEmpty() ? View.GONE : View.VISIBLE);
        };
        render.run();
        // 以 tag 保存 render，狀態改變時由 MainActivity 觸發重新整理
        box.setTag(render);
        return box;
    }

    static void refreshSection(View section) {
        if (section != null && section.getTag() instanceof Runnable) ((Runnable) section.getTag()).run();
    }

    private static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density);
    }

    private static GradientDrawable round(Context c, int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    private static TextView text(Context c, String s, int size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static Button button(Context c, String s, int bg, int fg) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setBackground(round(c, bg, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 44));
        lp.setMargins(0, dp(c, 10), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }
}
