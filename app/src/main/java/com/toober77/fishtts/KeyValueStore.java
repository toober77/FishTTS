package com.toober77.fishtts;

import android.content.SharedPreferences;

/** 簡單的字串鍵值儲存抽象，讓 Repository 可以在 JVM 單元測試中用記憶體實作。 */
public interface KeyValueStore {
    String getString(String key, String def);

    void putString(String key, String value);

    void remove(String... keys);

    /** 以 SharedPreferences 實作。 */
    static KeyValueStore of(SharedPreferences prefs) {
        return new KeyValueStore() {
            @Override
            public String getString(String key, String def) {
                return prefs.getString(key, def);
            }

            @Override
            public void putString(String key, String value) {
                prefs.edit().putString(key, value).apply();
            }

            @Override
            public void remove(String... keys) {
                SharedPreferences.Editor e = prefs.edit();
                for (String k : keys) e.remove(k);
                e.apply();
            }
        };
    }
}
