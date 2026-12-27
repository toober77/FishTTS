package com.toober77.fishtts;

import org.json.JSONArray;
import org.json.JSONObject;

/** GitHub Releases latest 回應中我們需要的欄位。 */
public final class ReleaseInfo {
    public final String tagName;
    public final String apkUrl;
    public final String apkName;

    public ReleaseInfo(String tagName, String apkUrl, String apkName) {
        this.tagName = tagName;
        this.apkUrl = apkUrl;
        this.apkName = apkName;
    }

    /**
     * 解析 releases/latest 的 JSON。取第一個 .apk 附件；沒有 APK 時 apkUrl 為 null。
     * 格式錯誤或沒有 tag_name 時回傳 null。
     */
    public static ReleaseInfo parse(String json) {
        try {
            JSONObject o = new JSONObject(json);
            String tag = o.optString("tag_name", "").trim();
            if (tag.isEmpty() || o.optBoolean("draft", false)) return null;
            String url = null;
            String name = null;
            JSONArray assets = o.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String n = a.optString("name", "");
                    String u = a.optString("browser_download_url", "");
                    if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".apk") && u.startsWith("https://")) {
                        url = u;
                        name = n;
                        break;
                    }
                }
            }
            return new ReleaseInfo(tag, url, name);
        } catch (Exception e) {
            return null;
        }
    }
}
