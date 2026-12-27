package com.toober77.fishtts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class FishAudioClientTest {
    @Test
    public void requestJsonContainsExpectedFields() throws Exception {
        JSONObject o = new JSONObject(FishAudioClient.buildRequestJson("哈囉", "voice-id"));
        assertEquals("哈囉", o.getString("text"));
        assertEquals("voice-id", o.getString("reference_id"));
        assertEquals("mp3", o.getString("format"));
        assertEquals(128, o.getInt("mp3_bitrate"));
        assertEquals("zh-TW", o.getString("language"));
    }

    @Test
    public void requestJsonEscapesSpecialCharacters() throws Exception {
        String text = "他說：\"你好\"\n第二行\t[happy] 😀 \\ 結尾";
        String json = FishAudioClient.buildRequestJson(text, "abc");
        assertFalse("換行應被跳脫", json.contains("\n第二行"));
        assertEquals(text, new JSONObject(json).getString("text"));
    }

    @Test
    public void httpErrorFormattingUsesJsonMessage() {
        assertEquals("HTTP 401 API key 無效：Invalid Token",
                FishAudioClient.formatHttpError(401, "{\"status\":401,\"message\":\"Invalid Token\"}"));
        assertEquals("HTTP 400 請求錯誤：Reference not found",
                FishAudioClient.formatHttpError(400, "{\"message\":\"Reference not found\",\"status\":400}"));
        assertEquals("HTTP 429 請求太頻繁，請稍後再試", FishAudioClient.formatHttpError(429, ""));
        assertEquals("HTTP 429 請求太頻繁，請稍後再試", FishAudioClient.formatHttpError(429, null));
    }

    @Test
    public void httpErrorFormattingDropsHtmlAndTruncates() {
        assertEquals("HTTP 503 伺服器錯誤",
                FishAudioClient.formatHttpError(503, "<html><body>Bad gateway</body></html>"));
        String msg = FishAudioClient.formatHttpError(500, "x".repeat(1000));
        assertTrue(msg.length() < 200);
        assertTrue(msg.endsWith("…"));
        assertFalse(FishAudioClient.formatHttpError(404, "").endsWith("："));
    }

    @Test
    public void summarizeCollapsesWhitespace() {
        assertEquals("a b c", FishAudioClient.summarize("  a\n b\t\tc "));
    }

    @Test
    public void modelIsFreeTier() {
        assertEquals("s3-pro-free", FishAudioClient.MODEL);
        assertEquals("https://api.fish.audio/v1/tts", FishAudioClient.ENDPOINT);
    }
}
