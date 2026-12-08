package be.vancauter.dagtaken;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Na een herstart, update van de app of wijziging van de klok alles opnieuw inplannen. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        final PendingResult pr = goAsync();
        final Context app = context.getApplicationContext();
        Background.run(() -> {
            try {
                Scheduler.cancel(app);
                WidgetUpdater.updateAll(app); // plant ook opnieuw in
            } finally {
                pr.finish();
            }
        });
    }
}
