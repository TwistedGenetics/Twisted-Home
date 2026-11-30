package uk.co.twistedgenetics.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Settings, stored privately on the stick. Only package names and on/off switches
 * live here: never passwords or anything typed into other apps.
 */
final class Prefs {

    private static final String FILE = "twisted_home";
    private static final String KEY_FAVOURITES = "favourites";
    private static final String KEY_HIDDEN = "hidden";
    private static final String KEY_STARTUP = "open_at_startup";

    private final SharedPreferences sp;

    Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** Favourite package names, in display order. */
    List<String> favourites() {
        List<String> out = new ArrayList<>();
        String raw = sp.getString(KEY_FAVOURITES, "");
        if (raw == null) {
            return out;
        }
        for (String part : raw.split("\n")) {
            String pkg = part.trim();
            if (!pkg.isEmpty() && !out.contains(pkg)) {
                out.add(pkg);
            }
        }
        return out;
    }

    void setFavourites(List<String> packages) {
        sp.edit().putString(KEY_FAVOURITES, TextUtils.join("\n", packages)).apply();
    }

    Set<String> hidden() {
        Set<String> stored = sp.getStringSet(KEY_HIDDEN, null);
        return stored == null ? new HashSet<String>() : new HashSet<>(stored);
    }

    void setHidden(Set<String> packages) {
        sp.edit().putStringSet(KEY_HIDDEN, new HashSet<>(packages)).apply();
    }

    boolean openAtStartup() {
        return sp.getBoolean(KEY_STARTUP, false);
    }

    void setOpenAtStartup(boolean enabled) {
        sp.edit().putBoolean(KEY_STARTUP, enabled).apply();
    }
}
