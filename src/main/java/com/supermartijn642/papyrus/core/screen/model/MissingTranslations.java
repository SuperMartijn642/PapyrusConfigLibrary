package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.PapyrusPlatform;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In a development environment, logs each translation key a screen looked up and didn't find, once per key, so mod
 * authors see which names and tooltips their lang file lacks. Silent in production.
 */
public final class MissingTranslations {

    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();
    // Null until set, then the core platform's development flag counts
    private static volatile Boolean enabled;

    private MissingTranslations(){
    }

    /**
     * Whether the key has a translation; logs it once when it hasn't and logging is on.
     */
    public static boolean check(ScreenPlatform platform, String key){
        return check(platform, key, "");
    }

    /**
     * Like {@link #check(ScreenPlatform, String)}, logging the text as the suggested translation.
     */
    public static boolean check(ScreenPlatform platform, String key, String text){
        if(platform.hasTranslation(key))
            return true;
        if(isEnabled() && LOGGED.add(key))
            PapyrusCore.LOGGER.info("Missing translation " + toJsonLine(key, text) + " add this line to the lang file!");
        return false;
    }

    private static String toJsonLine(String key, String text){
        return "\"" + escape(key) + "\": \"" + escape(text == null ? "" : text) + "\",";
    }

    private static String escape(String text){
        StringBuilder builder = new StringBuilder();
        for(int i = 0; i < text.length(); i++){
            char c = text.charAt(i);
            switch(c){
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> {
                    if(c < 0x20 || c > 0x7E)
                        builder.append(String.format("\\u%04x", (int)c));
                    else
                        builder.append(c);
                }
            }
        }
        return builder.toString();
    }

    /**
     * Turns logging on, from the platform's dev environment flag.
     */
    public static void setEnabled(boolean enabled){
        MissingTranslations.enabled = enabled;
    }

    /**
     * Whether missing keys are logged: as set, else in a development environment.
     */
    public static boolean isEnabled(){
        Boolean enabled = MissingTranslations.enabled;
        if(enabled != null)
            return enabled;
        PapyrusPlatform platform = PapyrusCore.getPlatform();
        return platform != null && platform.isDevelopmentEnvironment();
    }

    /**
     * Forgets the logged keys, after a resource reload and in tests.
     */
    public static void reset(){
        LOGGED.clear();
    }

    /**
     * The keys logged so far, for tests.
     */
    static Set<String> getLogged(){
        return Set.copyOf(LOGGED);
    }
}
