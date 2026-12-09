package be.vancauter.dagtaken;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;

/** Draait wanneer er bestanden op de telefoon veranderd zijn, en werkt dan de widget bij. */
public class ChangeJobService extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        final Context app = getApplicationContext();
        Background.run(() -> {
            try {
                WidgetUpdater.updateAll(app, "bestandswijziging (meteen)");
            } finally {
                jobFinished(params, false);
                // Een job op wijzigingen loopt maar één keer: meteen opnieuw inplannen.
                Scheduler.scheduleContentJob(app, true);
            }
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
