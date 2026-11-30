package uk.co.twistedgenetics.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Twisted Home: a plain, private home screen for Fire TV.
 *
 * It lists the apps on the stick and opens them. That's all it can do:
 * no internet permission, no accessibility service, no keyboard. When you open
 * YouTube (or anything else) and type a password, the keystrokes go to that app,
 * never to this one.
 */
public class MainActivity extends Activity {

    private static final int GRID_COLUMNS = 5;
    private static final String HOME_ALIAS = ".HomeAlias";
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, AppEntry> apps = new HashMap<>();

    private Prefs prefs;
    private ScrollView scroll;
    private View favScroll;
    private LinearLayout favRow;
    private TextView favHint;
    private LinearLayout grid;
    private View btnOptions;
    private View btnSettings;

    private List<AppEntry> sorted = new ArrayList<>();
    private int loadGeneration = 0;

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadApps();
        }
    };

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = new Prefs(this);
        scroll = findViewById(R.id.scroll);
        favScroll = findViewById(R.id.fav_scroll);
        favRow = findViewById(R.id.fav_row);
        favHint = findViewById(R.id.fav_hint);
        grid = findViewById(R.id.grid);
        btnOptions = findViewById(R.id.btn_options);
        btnSettings = findViewById(R.id.btn_settings);

        Fonts.apply(scroll);
        lightBrandWord(findViewById(R.id.brand_word));

        btnOptions.setOnClickListener(v -> showOptions());
        btnSettings.setOnClickListener(v -> openFireSettings());

        // Refresh the list when apps are installed, updated or removed.
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(packageReceiver, filter);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        reloadApps();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        focusFirstTile();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(packageReceiver);
        loader.shutdownNow();
        super.onDestroy();
    }

    /** A home screen has nowhere to go back to, so Back jumps to the top instead of leaving. */
    @Override
    public void onBackPressed() {
        focusFirstTile();
    }

    /** The ☰ button on the Fire TV remote opens the menu for whatever is selected. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            View current = getCurrentFocus();
            if (current != null && current.getTag(R.id.tag_pkg) instanceof String) {
                AppEntry entry = apps.get((String) current.getTag(R.id.tag_pkg));
                if (entry != null) {
                    showAppMenu(entry, Boolean.TRUE.equals(current.getTag(R.id.tag_fav)));
                    return true;
                }
            }
            showOptions();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---------------------------------------------------------------- loading

    private void reloadApps() {
        final int generation = ++loadGeneration;
        final Context appContext = getApplicationContext();
        loader.execute(() -> {
            final List<AppEntry> list = AppRepository.loadAll(appContext);
            main.post(() -> {
                if (generation != loadGeneration || isFinishing() || isDestroyed()) {
                    return;
                }
                sorted = list;
                apps.clear();
                for (AppEntry e : list) {
                    apps.put(e.packageName, e);
                }
                render();
            });
        });
    }

    // ---------------------------------------------------------------- drawing

    private void render() {
        // Remember what was selected so a refresh doesn't throw you back to the top.
        View current = getCurrentFocus();
        String focusPkg = null;
        boolean focusWasFavourite = false;
        if (current != null && current.getTag(R.id.tag_pkg) instanceof String) {
            focusPkg = (String) current.getTag(R.id.tag_pkg);
            focusWasFavourite = Boolean.TRUE.equals(current.getTag(R.id.tag_fav));
        }
        boolean buttonHadFocus = current == btnOptions || current == btnSettings;
        View restore = null;

        // Favourites row
        favRow.removeAllViews();
        int gap = getResources().getDimensionPixelSize(R.dimen.fav_gap);
        for (String pkg : visibleFavourites()) {
            View tile = makeTile(apps.get(pkg), true, favRow);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
            lp.setMarginEnd(gap);
            favRow.addView(tile, lp);
            if (focusWasFavourite && pkg.equals(focusPkg)) {
                restore = tile;
            }
        }
        boolean noFavourites = favRow.getChildCount() == 0;
        favScroll.setVisibility(noFavourites ? View.GONE : View.VISIBLE);
        favHint.setVisibility(noFavourites ? View.VISIBLE : View.GONE);

        // All apps grid
        grid.removeAllViews();
        Set<String> hidden = prefs.hidden();
        int rowGap = getResources().getDimensionPixelSize(R.dimen.row_gap);
        LinearLayout row = null;
        int column = 0;
        for (AppEntry e : sorted) {
            if (hidden.contains(e.packageName)) {
                continue;
            }
            if (row == null || column == GRID_COLUMNS) {
                row = newRow();
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH, WRAP);
                rlp.bottomMargin = rowGap;
                grid.addView(row, rlp);
                column = 0;
            }
            View tile = makeTile(e, false, row);
            row.addView(tile, new LinearLayout.LayoutParams(0, WRAP, 1f));
            column++;
            if (!focusWasFavourite && e.packageName.equals(focusPkg)) {
                restore = tile;
            }
        }
        if (row != null) {
            // Pad the last row so its tiles line up with the rows above.
            for (; column < GRID_COLUMNS; column++) {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            }
        }

        if (restore != null) {
            restore.requestFocus();
        } else if (buttonHadFocus) {
            current.requestFocus();
        } else {
            focusFirstTile();
        }
    }

    private LinearLayout newRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        return row;
    }

    /** Lights the brand word with the green-to-blue gradient, like the backlit MUTATOR lettering. */
    private void lightBrandWord(final TextView word) {
        word.post(() -> {
            int width = word.getWidth();
            if (width <= 0) {
                return;
            }
            word.getPaint().setShader(new LinearGradient(0, 0, width, 0,
                    new int[]{getColor(R.color.accent_a), getColor(R.color.accent_mid), getColor(R.color.accent_b)},
                    null, Shader.TileMode.CLAMP));
            word.invalidate();
        });
    }

    private View makeTile(final AppEntry e, final boolean favourite, ViewGroup parent) {
        View tile = LayoutInflater.from(this).inflate(R.layout.tile, parent, false);
        View frame = tile.findViewById(R.id.frame);
        ImageView image = tile.findViewById(R.id.image);
        final TextView label = tile.findViewById(R.id.label);

        int w = getResources().getDimensionPixelSize(favourite ? R.dimen.fav_tile_w : R.dimen.grid_tile_w);
        int h = getResources().getDimensionPixelSize(favourite ? R.dimen.fav_tile_h : R.dimen.grid_tile_h);
        ViewGroup.LayoutParams flp = frame.getLayoutParams();
        flp.width = w;
        flp.height = h;
        frame.setLayoutParams(flp);
        ViewGroup.LayoutParams llp = label.getLayoutParams();
        llp.width = w;
        label.setLayoutParams(llp);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(
                favourite ? R.dimen.text_fav_label : R.dimen.text_grid_label));

        if (e.banner != null) {
            image.setImageDrawable(copyOf(e.banner));
            image.setPadding(0, 0, 0, 0);
        } else {
            image.setImageDrawable(copyOf(e.icon));
            int pad = h / 5;
            image.setPadding(pad, pad, pad, pad);
        }
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);

        label.setText(e.label);
        label.setTypeface(Fonts.semi(this));
        tile.setContentDescription(e.label);
        tile.setTag(R.id.tag_pkg, e.packageName);
        tile.setTag(R.id.tag_fav, favourite);

        tile.setOnClickListener(v -> launch(e));
        tile.setOnLongClickListener(v -> {
            showAppMenu(e, favourite);
            return true;
        });
        tile.setOnFocusChangeListener((v, hasFocus) -> {
            float scale = hasFocus ? 1.06f : 1f;
            v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
            label.setTypeface(hasFocus ? Fonts.heavy(this) : Fonts.semi(this));
            label.setTextColor(getColor(hasFocus ? R.color.focus : R.color.ink));
        });
        return tile;
    }

    /** The same app can appear twice (favourites and grid); each view needs its own drawable. */
    private static Drawable copyOf(Drawable d) {
        if (d == null) {
            return null;
        }
        Drawable.ConstantState state = d.getConstantState();
        return state != null ? state.newDrawable().mutate() : d;
    }

    private View firstTile() {
        if (favRow.getChildCount() > 0) {
            return favRow.getChildAt(0);
        }
        if (grid.getChildCount() > 0) {
            ViewGroup firstRow = (ViewGroup) grid.getChildAt(0);
            if (firstRow.getChildCount() > 0) {
                return firstRow.getChildAt(0);
            }
        }
        return null;
    }

    private void focusFirstTile() {
        View first = firstTile();
        if (first != null) {
            first.requestFocus();
        } else {
            btnOptions.requestFocus();
        }
        scroll.post(() -> scroll.smoothScrollTo(0, 0));
    }

    private List<String> visibleFavourites() {
        List<String> out = new ArrayList<>();
        for (String pkg : prefs.favourites()) {
            // Favourites for uninstalled apps stay saved (in case they come back) but aren't shown.
            if (apps.containsKey(pkg) && !out.contains(pkg)) {
                out.add(pkg);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- actions

    private void launch(AppEntry e) {
        try {
            startActivity(e.launchIntent);
        } catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this, getString(R.string.cant_open, e.label), Toast.LENGTH_LONG).show();
            reloadApps();
        }
    }

    private void setFavourite(String pkg, boolean favourite) {
        List<String> favs = prefs.favourites();
        favs.remove(pkg);
        if (favourite) {
            favs.add(pkg);
        }
        prefs.setFavourites(favs);
        render();
    }

    private void moveFavourite(String pkg, int direction) {
        List<String> favs = prefs.favourites();
        // Only swap with favourites that are actually on screen.
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < favs.size(); i++) {
            if (apps.containsKey(favs.get(i))) {
                shown.add(i);
            }
        }
        int pos = -1;
        for (int k = 0; k < shown.size(); k++) {
            if (favs.get(shown.get(k)).equals(pkg)) {
                pos = k;
            }
        }
        int target = pos + direction;
        if (pos < 0 || target < 0 || target >= shown.size()) {
            return;
        }
        Collections.swap(favs, shown.get(pos), shown.get(target));
        prefs.setFavourites(favs);
        render();
    }

    private void setHidden(String pkg, boolean hide) {
        Set<String> hidden = prefs.hidden();
        if (hide) {
            hidden.add(pkg);
        } else {
            hidden.remove(pkg);
        }
        prefs.setHidden(hidden);
        render();
    }

    private void openFireSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        } catch (ActivityNotFoundException | SecurityException ignored) {
            // Fall through to Amazon's settings app.
        }
        Intent amazon = getPackageManager().getLaunchIntentForPackage("com.amazon.tv.settings.v2");
        if (amazon != null) {
            try {
                startActivity(amazon);
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // Nothing else to try.
            }
        }
        Toast.makeText(this, R.string.no_settings, Toast.LENGTH_LONG).show();
    }

    private void openAppInfo(String pkg) {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this, R.string.no_app_info, Toast.LENGTH_LONG).show();
        }
    }

    private void toggleStartup() {
        boolean enable = !prefs.openAtStartup();
        prefs.setOpenAtStartup(enable);
        if (enable && Build.VERSION.SDK_INT >= 29 && !Settings.canDrawOverlays(this)) {
            showMessage(getString(R.string.startup_title), getString(R.string.startup_body));
        } else {
            Toast.makeText(this, enable ? R.string.startup_enabled : R.string.startup_disabled,
                    Toast.LENGTH_SHORT).show();
        }
    }

    private ComponentName homeAlias() {
        return new ComponentName(getPackageName(), getPackageName() + HOME_ALIAS);
    }

    private boolean isHomeAliasEnabled() {
        return getPackageManager().getComponentEnabledSetting(homeAlias())
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    private void toggleHomeAlias() {
        boolean enable = !isHomeAliasEnabled();
        getPackageManager().setComponentEnabledSetting(homeAlias(),
                enable ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
        if (enable) {
            showMessage(getString(R.string.home_title), getString(R.string.home_body));
        }
    }

    // ---------------------------------------------------------------- menus

    private void showAppMenu(final AppEntry e, final boolean inFavouritesRow) {
        final List<String> favs = visibleFavourites();
        final boolean isFavourite = favs.contains(e.packageName);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        labels.add(getString(R.string.menu_open));
        actions.add(() -> launch(e));

        if (isFavourite) {
            if (inFavouritesRow) {
                int index = favs.indexOf(e.packageName);
                if (index > 0) {
                    labels.add(getString(R.string.menu_move_left));
                    actions.add(() -> moveFavourite(e.packageName, -1));
                }
                if (index < favs.size() - 1) {
                    labels.add(getString(R.string.menu_move_right));
                    actions.add(() -> moveFavourite(e.packageName, 1));
                }
            }
            labels.add(getString(R.string.menu_unpin));
            actions.add(() -> setFavourite(e.packageName, false));
        } else {
            labels.add(getString(R.string.menu_pin));
            actions.add(() -> setFavourite(e.packageName, true));
        }
        if (!inFavouritesRow) {
            labels.add(getString(R.string.menu_hide));
            actions.add(() -> setHidden(e.packageName, true));
        }
        labels.add(getString(R.string.menu_app_info));
        actions.add(() -> openAppInfo(e.packageName));

        showList(e.label, labels, actions);
    }

    private void showOptions() {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        labels.add(getString(prefs.openAtStartup() ? R.string.opt_startup_on : R.string.opt_startup_off));
        actions.add(this::toggleStartup);

        labels.add(getString(R.string.opt_hidden, hiddenInstalled().size()));
        actions.add(this::showHiddenApps);

        labels.add(getString(isHomeAliasEnabled() ? R.string.opt_home_on : R.string.opt_home_off));
        actions.add(this::toggleHomeAlias);

        labels.add(getString(R.string.opt_privacy));
        actions.add(() -> showMessage(getString(R.string.privacy_title), getString(R.string.privacy_body)));

        showList(getString(R.string.options), labels, actions);
    }

    private List<AppEntry> hiddenInstalled() {
        List<AppEntry> out = new ArrayList<>();
        Set<String> hidden = prefs.hidden();
        for (AppEntry e : sorted) {
            if (hidden.contains(e.packageName)) {
                out.add(e);
            }
        }
        return out;
    }

    private void showHiddenApps() {
        List<AppEntry> hiddenApps = hiddenInstalled();
        if (hiddenApps.isEmpty()) {
            Toast.makeText(this, R.string.hidden_none, Toast.LENGTH_LONG).show();
            return;
        }
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (final AppEntry e : hiddenApps) {
            labels.add(getString(R.string.unhide_item, e.label));
            actions.add(() -> setHidden(e.packageName, false));
        }
        showList(getString(R.string.hidden_title), labels, actions);
    }

    /** A big-text list dialog. Each label runs the matching action. */
    private void showList(CharSequence title, List<String> labels, final List<Runnable> actions) {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, R.layout.dialog_item, labels) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = super.getView(position, convertView, parent);
                Fonts.apply(row);
                return row;
            }
        };
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.Dialog_TwistedHome)
                .setCustomTitle(dialogTitle(title))
                .setAdapter(adapter, (DialogInterface d, int which) -> actions.get(which).run())
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        styleButtons(dialog);
        ListView list = dialog.getListView();
        if (list != null) {
            // High-contrast outline on the selected row instead of the faint default highlight.
            list.setSelector(R.drawable.list_selector);
        }
    }

    private void showMessage(CharSequence title, CharSequence body) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_message, null);
        TextView message = view.findViewById(R.id.message);
        message.setText(body);
        Fonts.apply(view);
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.Dialog_TwistedHome)
                .setCustomTitle(dialogTitle(title))
                .setView(view)
                .setPositiveButton(R.string.ok, null)
                .show();
        styleButtons(dialog);
    }

    private void styleButtons(AlertDialog dialog) {
        int[] which = {DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_NEUTRAL};
        for (int w : which) {
            Button button = dialog.getButton(w);
            if (button != null) {
                button.setTypeface(Fonts.heavy(this));
            }
        }
    }

    private View dialogTitle(CharSequence title) {
        TextView tv = (TextView) LayoutInflater.from(this).inflate(R.layout.dialog_title, null);
        tv.setText(title);
        tv.setTypeface(Fonts.heavy(this));
        return tv;
    }
}
