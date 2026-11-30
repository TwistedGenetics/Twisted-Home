package uk.co.twistedgenetics.home;

import android.content.Intent;
import android.graphics.drawable.Drawable;

/** One launchable app on the stick. Keyed by package name. */
final class AppEntry {
    final String packageName;
    final String label;
    final Intent launchIntent;
    /** TV banner (16:9), or null if the app doesn't have one. */
    final Drawable banner;
    final Drawable icon;

    AppEntry(String packageName, String label, Intent launchIntent, Drawable banner, Drawable icon) {
        this.packageName = packageName;
        this.label = label;
        this.launchIntent = launchIntent;
        this.banner = banner;
        this.icon = icon;
    }
}
