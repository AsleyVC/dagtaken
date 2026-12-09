package be.vancauter.dagtaken;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Zorgt dat de widget vanzelf bijwerkt:
 * 1) zodra er een bestand op de telefoon wijzigt (bv. Obsidian of Obsidian Sync schrijft je note),
 * 2) net na middernacht, voor de note van de nieuwe dag.
 */
final class Scheduler {
    private static final int JOB_ID = 4711;

    private Scheduler() {}

    static void ensure(Context ctx) {
        scheduleContentJob(ctx, false);
        scheduleMidnight(ctx);
        schedulePoll(ctx);
    }

    /**
     * Lichte controle om de 30 seconden. Dit alarm maakt de telefoon niet wakker:
     * met het scherm uit gebeurt er niets, tot je het scherm weer aanzet.
     */
    static void schedulePoll(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am == null) return;
        am.setWindow(AlarmManager.RTC, System.currentTimeMillis() + 30_000L, 10_000L, pollIntent(ctx));
    }

    private static PendingIntent pollIntent(Context ctx) {
        Intent i = new Intent(ctx, TaskWidgetProvider.class).setAction(TaskWidgetProvider.ACTION_POLL);
        return PendingIntent.getBroadcast(ctx, 21, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void scheduleContentJob(Context ctx, boolean force) {
        JobScheduler js = ctx.getSystemService(JobScheduler.class);
        if (js == null) return;
        if (!force && js.getPendingJob(JOB_ID) != null) return;
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(ctx, ChangeJobService.class))
                .addTriggerContentUri(new JobInfo.TriggerContentUri(
                        Uri.parse("content://media/"),
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS))
                .addTriggerContentUri(new JobInfo.TriggerContentUri(
                        MediaStore.Files.getContentUri("external"),
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS))
                .setTriggerContentUpdateDelay(300)
                .setTriggerContentMaxDelay(1500)
                .build();
        js.schedule(job);
    }

    static void scheduleMidnight(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am == null) return;
        long at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault())
                .plusSeconds(20).toInstant().toEpochMilli();
        am.setWindow(AlarmManager.RTC, at, 5 * 60 * 1000L, refreshIntent(ctx));
    }

    static void cancel(Context ctx) {
        JobScheduler js = ctx.getSystemService(JobScheduler.class);
        if (js != null) js.cancel(JOB_ID);
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am != null) {
            am.cancel(refreshIntent(ctx));
            am.cancel(pollIntent(ctx));
        }
    }

    private static PendingIntent refreshIntent(Context ctx) {
        Intent i = new Intent(ctx, TaskWidgetProvider.class).setAction(TaskWidgetProvider.ACTION_REFRESH);
        return PendingIntent.getBroadcast(ctx, 20, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
