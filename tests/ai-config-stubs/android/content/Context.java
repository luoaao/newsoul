package android.content;
/** Only what the configuration tests touch: each named file maps to its own in-memory store. */
public class Context {
    public static final int MODE_PRIVATE = 0;
    public SharedPreferences getSharedPreferences(String name, int mode) {
        return dev.local.newsoul.AiCustomConfigTest.store(name);
    }
}
