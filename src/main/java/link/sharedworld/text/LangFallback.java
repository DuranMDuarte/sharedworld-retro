package link.sharedworld.text;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Reads SharedWorld's own .lang files straight from the mod jar. Used when Minecraft's resource
 * manager did not load the mod's language domain, so screens never show raw keys.
 *
 * Minecraft 1.7.10 names language files xx_YY.lang (uppercase region) and looks them up
 * case-sensitively; the build renames the shared lower-case sources accordingly (see addon.gradle).
 */
public final class LangFallback {
    private static final String DEFAULT_LANGUAGE = "en_US";
    private static final Map<String, Map<String, String>> CACHE = new HashMap<String, Map<String, String>>();

    private LangFallback() {
    }

    public static synchronized String translate(String languageCode, String key, Object[] args) {
        String pattern = load(normalize(languageCode)).get(key);
        if (pattern == null) {
            pattern = load(DEFAULT_LANGUAGE).get(key);
        }
        if (pattern == null) {
            return null;
        }
        try {
            return args == null || args.length == 0 ? pattern : String.format(pattern, args);
        } catch (RuntimeException exception) {
            return pattern;
        }
    }

    /** "pt_br" / "PT_BR" / "pt_BR" -> "pt_BR". */
    private static String normalize(String code) {
        if (code == null || code.isEmpty()) {
            return DEFAULT_LANGUAGE;
        }
        int separator = code.indexOf('_');
        if (separator < 0) {
            return code.toLowerCase(Locale.ROOT);
        }
        return code.substring(0, separator).toLowerCase(Locale.ROOT) + "_"
                + code.substring(separator + 1).toUpperCase(Locale.ROOT);
    }

    private static Map<String, String> load(String code) {
        Map<String, String> loaded = CACHE.get(code);
        if (loaded != null) {
            return loaded;
        }
        loaded = new HashMap<String, String>();
        InputStream in = LangFallback.class.getResourceAsStream("/assets/sharedworld/lang/" + code + ".lang");
        if (in != null) {
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty() || line.charAt(0) == '#') {
                        continue;
                    }
                    int eq = line.indexOf('=');
                    if (eq > 0) {
                        loaded.put(line.substring(0, eq), line.substring(eq + 1));
                    }
                }
                reader.close();
            } catch (java.io.IOException ignored) {
            }
        }
        CACHE.put(code, loaded);
        return loaded;
    }
}
