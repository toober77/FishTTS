package com.toober77.fishtts;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 版本號解析與比較：接受 v1.0.0、1.0、V1.2.3 等格式。 */
public final class VersionUtils {
    private static final Pattern VERSION = Pattern.compile("^[vV]?(\\d+(?:\\.\\d+)*)(?:[-+].*)?$");

    private VersionUtils() {}

    /** 解析成數字陣列；格式不合法回傳 null。 */
    public static int[] parse(String s) {
        if (s == null) return null;
        Matcher m = VERSION.matcher(s.trim());
        if (!m.matches()) return null;
        String[] parts = m.group(1).split("\\.");
        int[] out = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i]);
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
    }

    /** 比較兩個版本，回傳負數／0／正數。任一方格式不合法時回傳 0（視為無法判斷，不提示更新）。 */
    public static int compare(String a, String b) {
        int[] x = parse(a);
        int[] y = parse(b);
        if (x == null || y == null) return 0;
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? x[i] : 0;
            int yi = i < y.length ? y[i] : 0;
            if (xi != yi) return Integer.compare(xi, yi);
        }
        return 0;
    }

    /** latest 是否比 current 新。 */
    public static boolean isNewer(String latest, String current) {
        return compare(latest, current) > 0;
    }

    /** 顯示用：去掉開頭的 v，例如 v1.2.0 → 1.2.0。 */
    public static String display(String s) {
        if (s == null) return "";
        String t = s.trim();
        return (t.startsWith("v") || t.startsWith("V")) ? t.substring(1) : t;
    }
}
