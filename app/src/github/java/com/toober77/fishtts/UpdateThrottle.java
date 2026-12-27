package com.toober77.fishtts;

/** 自動檢查更新的頻率限制：每天最多一次。 */
public final class UpdateThrottle {
    public static final long INTERVAL_MS = 24L * 60 * 60 * 1000;

    private UpdateThrottle() {}

    public static boolean shouldCheck(long lastCheckMs, long nowMs) {
        if (lastCheckMs <= 0) return true;
        if (lastCheckMs > nowMs) return true; // 時鐘被往回調，重新檢查
        return nowMs - lastCheckMs >= INTERVAL_MS;
    }
}
