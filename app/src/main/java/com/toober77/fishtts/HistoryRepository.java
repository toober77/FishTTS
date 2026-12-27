package com.toober77.fishtts;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 歷史紀錄：音檔存在 {@code filesDir/history}，metadata（最新在前）存在 SharedPreferences。
 * 最多保留 {@link #MAX_ITEMS} 筆，超出的項目連同音檔一起刪除。
 */
public class HistoryRepository {
    private static final String TAG = "HistoryRepository";
    public static final int MAX_ITEMS = 200;
    private static final String KEY_HISTORY = "history";
    private static final char[] SUFFIX_CHARS = "0123456789abcdefghijklmnopqrstuvwxyz".toCharArray();

    private final KeyValueStore prefs;
    private final File dir;
    private final SecureRandom random = new SecureRandom();

    public HistoryRepository(KeyValueStore prefs, File filesDir) {
        this.prefs = prefs;
        this.dir = new File(filesDir, "history");
    }

    public File dir() {
        return dir;
    }

    public File fileFor(String fileName) {
        return new File(dir, fileName);
    }

    /** 產生不會碰撞的檔名：yyyyMMdd-HHmmss-SSS + 4 碼隨機字尾，若已存在就重試。 */
    public synchronized String newFileName(long now) {
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(new Date(now));
        for (int attempt = 0; attempt < 1000; attempt++) {
            String name = stamp + "-" + randomSuffix() + ".mp3";
            if (!fileFor(name).exists()) return name;
        }
        return stamp + "-" + randomSuffix() + randomSuffix() + ".mp3";
    }

    private String randomSuffix() {
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) sb.append(SUFFIX_CHARS[random.nextInt(SUFFIX_CHARS.length)]);
        return sb.toString();
    }

    /** 寫入音檔並新增一筆紀錄（放在最前面），同時套用筆數上限。 */
    public synchronized HistoryItem save(byte[] audio, String text, String voiceName) throws IOException {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("無法建立歷史資料夾");
        }
        long now = System.currentTimeMillis();
        String name = newFileName(now);
        File out = fileFor(name);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(audio);
        }
        HistoryItem item = new HistoryItem(name, text, voiceName, now);
        List<HistoryItem> items = list();
        items.add(0, item);
        enforceCap(items);
        writeAll(items);
        return item;
    }

    public synchronized List<HistoryItem> list() {
        List<HistoryItem> items = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_HISTORY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                items.add(new HistoryItem(o.getString("file"), o.getString("text"),
                        o.optString("voice", ""), o.optLong("time", 0)));
            }
        } catch (Exception e) {
            Log.w(TAG, "讀取歷史紀錄失敗", e);
        }
        return items;
    }

    /** 刪除指定檔名的紀錄與音檔。 */
    public synchronized boolean delete(String fileName) {
        List<HistoryItem> items = list();
        boolean removed = false;
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).fileName.equals(fileName)) {
                items.remove(i);
                removed = true;
            }
        }
        if (removed) writeAll(items);
        deleteFile(fileName);
        return removed;
    }

    private void enforceCap(List<HistoryItem> items) {
        while (items.size() > MAX_ITEMS) {
            HistoryItem evicted = items.remove(items.size() - 1);
            deleteFile(evicted.fileName);
        }
    }

    private void deleteFile(String fileName) {
        File f = fileFor(fileName);
        if (f.exists() && !f.delete()) {
            Log.w(TAG, "刪除音檔失敗：" + fileName);
        }
    }

    private void writeAll(List<HistoryItem> items) {
        JSONArray arr = new JSONArray();
        try {
            for (HistoryItem it : items) {
                JSONObject o = new JSONObject();
                o.put("file", it.fileName);
                o.put("text", it.text);
                o.put("voice", it.voiceName);
                o.put("time", it.time);
                arr.put(o);
            }
        } catch (Exception e) {
            Log.w(TAG, "儲存歷史紀錄失敗", e);
            return;
        }
        prefs.putString(KEY_HISTORY, arr.toString());
    }

    /** 毫秒轉成 m:ss，例如 5000 → 0:05、75000 → 1:15、602000 → 10:02。 */
    public static String formatDuration(long ms) {
        long totalSec = Math.max(0, Math.round(ms / 1000.0));
        return (totalSec / 60) + ":" + String.format(Locale.US, "%02d", totalSec % 60);
    }
}
