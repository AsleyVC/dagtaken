package be.vancauter.dagtaken;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

public class TaskWidgetProvider extends AppWidgetProvider {
    static final String ACTION_TOGGLE = "be.vancauter.dagtaken.TOGGLE";
    static final String ACTION_REFRESH = "be.vancauter.dagtaken.REFRESH";
    static final String ACTION_POLL = "be.vancauter.dagtaken.POLL";
    static final String EXTRA_PATH = "path";
    static final String EXTRA_LINE = "line";
    static final String EXTRA_TEXT = "text";

    @Override
    public void onReceive(Context context, Intent intent) {
        final String action = intent.getAction();
        if (ACTION_POLL.equals(action)) {
            final PendingResult pr = goAsync();
            final Context app = context.getApplicationContext();
            Background.run(() -> {
                try {
                    WidgetUpdater.updateAll(app, "controle om de 15 seconden");
                } finally {
                    pr.finish();
                }
            });
            return;
        }
        if (ACTION_TOGGLE.equals(action) || ACTION_REFRESH.equals(action)) {
            final PendingResult pr = goAsync();
            final Context app = context.getApplicationContext();
            final String path = intent.getStringExtra(EXTRA_PATH);
            final int line = intent.getIntExtra(EXTRA_LINE, -1);
            final String text = intent.getStringExtra(EXTRA_TEXT);
            Background.run(() -> {
                try {
                    if (ACTION_TOGGLE.equals(action)) {
                        NoteRepository.toggle(app, path, line, text);
                    }
                } catch (Exception e) {
                    Log.w("Dagtaken", "Afvinken mislukt", e);
                } finally {
                    WidgetUpdater.updateAll(app);
                    pr.finish();
                }
            });
            return;
        }
        super.onReceive(context, intent);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        refreshAsync(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager mgr, int id, Bundle options) {
        refreshAsync(context);
    }

    @Override
    public void onEnabled(Context context) {
        Scheduler.ensure(context);
    }

    @Override
    public void onDisabled(Context context) {
        Scheduler.cancel(context);
    }

    private void refreshAsync(Context context) {
        final PendingResult pr = goAsync();
        final Context app = context.getApplicationContext();
        Background.run(() -> {
            try {
                WidgetUpdater.updateAll(app);
            } finally {
                pr.finish();
            }
        });
    }
}
