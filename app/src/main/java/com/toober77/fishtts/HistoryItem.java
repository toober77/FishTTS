package com.toober77.fishtts;

/** 一筆歷史紀錄：音檔檔名、原文、聲音名稱、時間。 */
public final class HistoryItem {
    public final String fileName;
    public final String text;
    public final String voiceName;
    public final long time;

    public HistoryItem(String fileName, String text, String voiceName, long time) {
        this.fileName = fileName;
        this.text = text;
        this.voiceName = voiceName;
        this.time = time;
    }
}
