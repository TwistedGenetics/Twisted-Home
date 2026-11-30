package uk.co.twistedgenetics.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

/**
 * Opens Twisted Home when the stick starts, if "Open at start-up" is on.
 * Waits a few seconds so Amazon's screen finishes loading first and doesn't
 * land on top again.
 */
public class BootReceiver extends BroadcastReceiver {

    private static final long DELAY_MS = 4000;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        final Context app = context.getApplicationContext();
        if (!new Prefs(app).openAtStartup()) {
            return;
        }
        final PendingResult pending = goAsync();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    Intent open = new Intent(app, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    app.startActivity(open);
                } catch (RuntimeException ignored) {
                    // Blocked by the system (permission not granted yet). Nothing else to do.
                } finally {
                    pending.finish();
                }
            }
        }, DELAY_MS);
    }
}
