package com.toober77.fishtts;

/** 一個自訂聲音：名稱 + Fish Audio Voice ID。 */
public final class VoiceItem {
    public final String name;
    public final String id;

    public VoiceItem(String name, String id) {
        this.name = name;
        this.id = id;
    }
}
