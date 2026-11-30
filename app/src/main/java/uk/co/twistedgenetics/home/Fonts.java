package uk.co.twistedgenetics.home;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * Montserrat, the lettering on the MUTATOR panel. Bundled in assets/fonts under the
 * SIL Open Font License (assets/fonts/OFL.txt). Falls back to the system sans-serif
 * if the files can't be read.
 */
final class Fonts {

    private static final String HEAVY_TAG = "heavy";

    private static Typeface heavy;
    private static Typeface semi;

    private Fonts() {
    }

    /** ExtraBold: brand, clock, section names, buttons, the selected tile's name. */
    static Typeface heavy(Context context) {
        if (heavy == null) {
            heavy = load(context, "fonts/Montserrat-ExtraBold.ttf", Typeface.BOLD);
        }
        return heavy;
    }

    /** SemiBold: everything else. */
    static Typeface semi(Context context) {
        if (semi == null) {
            semi = load(context, "fonts/Montserrat-SemiBold.ttf", Typeface.NORMAL);
        }
        return semi;
    }

    private static Typeface load(Context context, String path, int fallbackStyle) {
        try {
            return Typeface.createFromAsset(context.getApplicationContext().getAssets(), path);
        } catch (RuntimeException e) {
            return Typeface.create(Typeface.SANS_SERIF, fallbackStyle);
        }
    }

    /** Sets Montserrat on every TextView under root: ExtraBold where the tag is "heavy", SemiBold elsewhere. */
    static void apply(View root) {
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            Context context = tv.getContext();
            tv.setTypeface(HEAVY_TAG.equals(tv.getTag()) ? heavy(context) : semi(context));
        } else if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                apply(group.getChildAt(i));
            }
        }
    }
}
