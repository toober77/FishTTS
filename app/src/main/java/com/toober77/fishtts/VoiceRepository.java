package com.toober77.fishtts;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** 自訂聲音清單與目前選用聲音，存在 SharedPreferences。 */
public class VoiceRepository {
    private static final String TAG = "VoiceRepository";
    private static final String KEY_VOICES = "custom_voices";
    private static final String KEY_VOICE_ID = "voice_id";
    private static final String KEY_VOICE_NAME = "voice_name";
    private static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9]{32}");

    private final KeyValueStore prefs;

    public VoiceRepository(KeyValueStore prefs) {
        this.prefs = prefs;
    }

    /** 驗證名稱與 ID，合法回傳 null，否則回傳錯誤訊息。 */
    public static String validate(String name, String id) {
        if (name == null || name.trim().isEmpty()) return "請輸入聲音名稱";
        if (id == null || id.trim().isEmpty()) return "請輸入 Voice ID";
        if (!ID_PATTERN.matcher(id.trim()).matches()) return "Voice ID 應為 32 位英數字";
        return null;
    }

    public List<VoiceItem> list() {
        List<VoiceItem> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_VOICES, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new VoiceItem(o.getString("name"), o.getString("id")));
            }
        } catch (Exception e) {
            Log.w(TAG, "讀取聲音清單失敗", e);
        }
        return list;
    }

    /** 新增聲音。成功回傳 null，失敗回傳錯誤訊息（格式錯誤或名稱／ID 重複）。 */
    public String add(String name, String id) {
        String error = validate(name, id);
        if (error != null) return error;
        name = name.trim();
        id = id.trim();
        List<VoiceItem> voices = list();
        for (VoiceItem v : voices) {
            if (v.id.equalsIgnoreCase(id)) return "這個 Voice ID 已經存在（「" + v.name + "」）";
            if (v.name.equals(name)) return "已經有叫「" + name + "」的聲音";
        }
        voices.add(new VoiceItem(name, id));
        save(voices);
        return null;
    }

    /**
     * 刪除指定 ID 的聲音。若刪掉的是目前選用的聲音，會一併清除選用狀態。
     * @return 是否有刪除
     */
    public boolean delete(String id) {
        List<VoiceItem> voices = list();
        boolean removed = false;
        for (int i = voices.size() - 1; i >= 0; i--) {
            if (voices.get(i).id.equals(id)) {
                voices.remove(i);
                removed = true;
            }
        }
        if (!removed) return false;
        save(voices);
        if (id.equals(currentId())) clearCurrent();
        return true;
    }

    public String currentId() {
        return prefs.getString(KEY_VOICE_ID, "");
    }

    public String currentName() {
        if (currentId().isEmpty()) return "";
        return prefs.getString(KEY_VOICE_NAME, "");
    }

    public void select(VoiceItem v) {
        prefs.putString(KEY_VOICE_ID, v.id);
        prefs.putString(KEY_VOICE_NAME, v.name);
    }

    public void clearCurrent() {
        prefs.remove(KEY_VOICE_ID, KEY_VOICE_NAME);
    }

    private void save(List<VoiceItem> voices) {
        JSONArray arr = new JSONArray();
        try {
            for (VoiceItem v : voices) {
                JSONObject o = new JSONObject();
                o.put("name", v.name);
                o.put("id", v.id);
                arr.put(o);
            }
        } catch (Exception e) {
            Log.w(TAG, "儲存聲音清單失敗", e);
            return;
        }
        prefs.putString(KEY_VOICES, arr.toString());
    }
}
