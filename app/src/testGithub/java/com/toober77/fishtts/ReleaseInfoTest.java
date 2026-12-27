package com.toober77.fishtts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ReleaseInfoTest {
    @Test
    public void parsesTagAndApkAsset() {
        String json = "{\"tag_name\":\"v1.1.0\",\"draft\":false,\"assets\":["
                + "{\"name\":\"notes.txt\",\"browser_download_url\":\"https://github.com/toober77/FishTTS/releases/download/v1.1.0/notes.txt\"},"
                + "{\"name\":\"FishTTS-v1.1.0.apk\",\"browser_download_url\":\"https://github.com/toober77/FishTTS/releases/download/v1.1.0/FishTTS-v1.1.0.apk\"}"
                + "]}";
        ReleaseInfo info = ReleaseInfo.parse(json);
        assertNotNull(info);
        assertEquals("v1.1.0", info.tagName);
        assertEquals("FishTTS-v1.1.0.apk", info.apkName);
        assertEquals("https://github.com/toober77/FishTTS/releases/download/v1.1.0/FishTTS-v1.1.0.apk", info.apkUrl);
    }

    @Test
    public void missingApkGivesNullUrl() {
        ReleaseInfo info = ReleaseInfo.parse("{\"tag_name\":\"v1.1.0\",\"assets\":[]}");
        assertNotNull(info);
        assertEquals("v1.1.0", info.tagName);
        assertNull(info.apkUrl);

        ReleaseInfo noAssets = ReleaseInfo.parse("{\"tag_name\":\"v1.2.0\"}");
        assertNotNull(noAssets);
        assertNull(noAssets.apkUrl);
    }

    @Test
    public void invalidJsonOrMissingTagReturnsNull() {
        assertNull(ReleaseInfo.parse("not json"));
        assertNull(ReleaseInfo.parse("{\"message\":\"Not Found\"}"));
        assertNull(ReleaseInfo.parse("{\"tag_name\":\"v1.0.0\",\"draft\":true}"));
    }
}
