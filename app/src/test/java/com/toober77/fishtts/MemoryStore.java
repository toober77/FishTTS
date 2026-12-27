package com.toober77.fishtts;

import java.util.HashMap;
import java.util.Map;

class MemoryStore implements KeyValueStore {
    private final Map<String, String> map = new HashMap<>();

    @Override
    public String getString(String key, String def) {
        String v = map.get(key);
        return v == null ? def : v;
    }

    @Override
    public void putString(String key, String value) {
        map.put(key, value);
    }

    @Override
    public void remove(String... keys) {
        for (String k : keys) map.remove(k);
    }
}
