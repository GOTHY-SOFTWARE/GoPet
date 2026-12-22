package com.gothysoftware.gopet;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Respaldo de los avisos: trae los perdidos y vuelve a prender el servicio si puede. */
public final class CatchUpJob extends JobService {
    @Override public boolean onStartJob(JobParameters params) {
        Api.pool.execute(() -> {
            boolean retry = false;
            try {
                if (Prefs.logged()) Live.catchUp(getApplicationContext());
            } catch (Api.Problem e) {
                retry = e.status == 0;
            }
            LiveService.sync(getApplicationContext());
            jobFinished(params, retry);
        });
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }
}
