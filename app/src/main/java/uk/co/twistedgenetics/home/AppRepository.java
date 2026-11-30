package uk.co.twistedgenetics.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Finds every app that can be opened from a TV home screen. Read-only: it never changes anything. */
final class AppRepository {

    private AppRepository() {
    }

    static List<AppEntry> loadAll(Context context) {
        PackageManager pm = context.getPackageManager();
        String self = context.getPackageName();
        Map<String, AppEntry> byPackage = new LinkedHashMap<>();

        // TV entry points win; phone-style entry points fill in apps that have no TV one.
        collect(pm, Intent.CATEGORY_LEANBACK_LAUNCHER, self, byPackage);
        collect(pm, Intent.CATEGORY_LAUNCHER, self, byPackage);

        List<AppEntry> list = new ArrayList<>(byPackage.values());
        final Collator collator = Collator.getInstance();
        collator.setStrength(Collator.PRIMARY);
        Collections.sort(list, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return collator.compare(a.label, b.label);
            }
        });
        return list;
    }

    private static void collect(PackageManager pm, String category, String self, Map<String, AppEntry> out) {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
        List<ResolveInfo> results;
        try {
            results = pm.queryIntentActivities(query, 0);
        } catch (RuntimeException e) {
            return;
        }
        for (ResolveInfo ri : results) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null || self.equals(ai.packageName) || out.containsKey(ai.packageName)) {
                continue;
            }
            if (ai.applicationInfo != null && !ai.applicationInfo.enabled) {
                continue;
            }
            Intent launch = new Intent(Intent.ACTION_MAIN)
                    .addCategory(category)
                    .setComponent(new ComponentName(ai.packageName, ai.name))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            out.put(ai.packageName, new AppEntry(
                    ai.packageName,
                    loadLabel(ri, pm, ai.packageName),
                    launch,
                    loadBanner(ai, pm),
                    loadIcon(ri, pm)));
        }
    }

    private static String loadLabel(ResolveInfo ri, PackageManager pm, String fallback) {
        try {
            CharSequence label = ri.loadLabel(pm);
            if (label != null && label.length() > 0) {
                return label.toString().trim();
            }
        } catch (RuntimeException ignored) {
            // Some apps ship broken resources; fall back to the package name.
        }
        return fallback;
    }

    private static Drawable loadBanner(ActivityInfo ai, PackageManager pm) {
        try {
            // Activity banner, else the app's banner, else null.
            return ai.loadBanner(pm);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Drawable loadIcon(ResolveInfo ri, PackageManager pm) {
        try {
            return ri.loadIcon(pm);
        } catch (RuntimeException e) {
            return pm.getDefaultActivityIcon();
        }
    }
}
