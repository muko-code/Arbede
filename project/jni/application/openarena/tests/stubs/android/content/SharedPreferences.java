package android.content;

import java.util.HashMap;
import java.util.Map;

// Only compiled into the JDK test directory. Android builds use the platform API.
public final class SharedPreferences {
    private final Map<String, Object> values = new HashMap<>();
    public int getInt(String key, int fallback) { return (Integer)values.getOrDefault(key, fallback); }
    public float getFloat(String key, float fallback) { return (Float)values.getOrDefault(key, fallback); }
    public boolean getBoolean(String key, boolean fallback) { return (Boolean)values.getOrDefault(key, fallback); }
    public String getString(String key, String fallback) { return (String)values.getOrDefault(key, fallback); }
    public Editor edit() { return new Editor(); }

    public final class Editor {
        private final Map<String, Object> changes = new HashMap<>();
        public Editor putBoolean(String key, boolean value) { changes.put(key, value); return this; }
        public Editor putInt(String key, int value) { changes.put(key, value); return this; }
        public Editor putFloat(String key, float value) { changes.put(key, value); return this; }
        public Editor putString(String key, String value) { changes.put(key, value); return this; }
        public void apply() { values.putAll(changes); }
    }
}
