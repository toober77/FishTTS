package com.toober77.fishtts;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Fish Audio TTS（POST /v1/tts）實作，固定使用免費模型 s3-pro-free。 */
public class FishAudioClient implements TtsClient {
    static final String ENDPOINT = "https://api.fish.audio/v1/tts";
    static final String MODEL = "s3-pro-free";
    private static final int MAX_ERROR_DETAIL = 160;

    private final String endpoint;

    public FishAudioClient() {
        this(ENDPOINT);
    }

    FishAudioClient(String endpoint) {
        this.endpoint = endpoint;
    }

    /** 組出請求 JSON。JSONObject 會正確跳脫引號、換行等特殊字元。 */
    static String buildRequestJson(String text, String voiceId) throws JSONException {
        JSONObject body = new JSONObject();
        body.put("text", text);
        body.put("reference_id", voiceId);
        body.put("format", "mp3");
        body.put("mp3_bitrate", 128);
        body.put("language", "zh-TW");
        return body.toString();
    }

    @Override
    public byte[] synthesize(String apiKey, String text, String voiceId) throws TtsException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(120000);
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("model", MODEL);
            conn.setDoOutput(true);
            byte[] payload = buildRequestJson(text, voiceId).getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }
            int code = conn.getResponseCode();
            boolean ok = code >= 200 && code < 300;
            InputStream is = ok ? conn.getInputStream() : conn.getErrorStream();
            byte[] data = readAll(is);
            if (!ok) {
                throw new TtsException(formatHttpError(code, new String(data, StandardCharsets.UTF_8)));
            }
            String contentType = conn.getContentType();
            if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("json")) {
                throw new TtsException("回傳異常：" + summarize(new String(data, StandardCharsets.UTF_8)));
            }
            if (data.length == 0) {
                throw new TtsException("伺服器沒有回傳音訊");
            }
            return data;
        } catch (TtsException e) {
            throw e;
        } catch (UnknownHostException e) {
            throw new TtsException("無法連線，請檢查網路", e);
        } catch (SocketTimeoutException e) {
            throw new TtsException("連線逾時，請稍後再試", e);
        } catch (IOException e) {
            throw new TtsException("網路錯誤：" + e.getMessage(), e);
        } catch (JSONException e) {
            throw new TtsException("請求內容錯誤：" + e.getMessage(), e);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static byte[] readAll(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        if (is == null) return baos.toByteArray();
        try (InputStream in = is) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) baos.write(buf, 0, n);
        }
        return baos.toByteArray();
    }

    /** 把 HTTP 錯誤轉成簡短可讀的訊息，不直接倒出整段 HTML/JSON。 */
    static String formatHttpError(int code, String body) {
        String hint;
        switch (code) {
            case 400: hint = "請求錯誤"; break;
            case 401: hint = "API key 無效"; break;
            case 402: hint = "額度不足"; break;
            case 403: hint = "沒有權限"; break;
            case 404: hint = "找不到聲音或服務"; break;
            case 429: hint = "請求太頻繁，請稍後再試"; break;
            default: hint = code >= 500 ? "伺服器錯誤" : "合成失敗";
        }
        String detail = summarize(body);
        return "HTTP " + code + " " + hint + (detail.isEmpty() ? "" : "：" + detail);
    }

    /** 取出錯誤內容摘要：JSON 取 message 欄位，HTML 視為無內容，並截短。 */
    static String summarize(String body) {
        if (body == null) return "";
        String s = body.trim();
        if (s.isEmpty()) return "";
        if (s.startsWith("<")) return "";
        if (s.startsWith("{")) {
            try {
                JSONObject o = new JSONObject(s);
                String msg = o.optString("message", o.optString("detail", ""));
                s = msg;
            } catch (JSONException e) {
                // 不是合法 JSON，照原文截短
            }
        }
        s = s.replaceAll("\\s+", " ").trim();
        if (s.length() > MAX_ERROR_DETAIL) s = s.substring(0, MAX_ERROR_DETAIL) + "…";
        return s;
    }
}
