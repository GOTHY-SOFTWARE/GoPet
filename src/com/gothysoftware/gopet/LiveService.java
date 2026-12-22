package com.gothysoftware.gopet;

import android.app.Notification;
import android.app.Service;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** Mantiene abierta la conexión de los avisos con la app cerrada. Solo corre en el celular del dueño. */
public final class LiveService extends Service {
    private static final int JOB = 1;

    /** Prende o apaga los avisos según la cuenta. Se puede llamar siempre que haga falta. */
    static void sync(Context c) {
        Intent intent = new Intent(c, LiveService.class);
        JobScheduler jobs = c.getSystemService(JobScheduler.class);
        if (!Prefs.logged() || !Prefs.hasMissions()) {
            c.stopService(intent);
            jobs.cancel(JOB);
            return;
        }
        // Respaldo por si Android cierra el servicio: cada 15 minutos trae lo que falte.
        if (jobs.getPendingJob(JOB) == null) {
            jobs.schedule(new JobInfo.Builder(JOB, new ComponentName(c, CatchUpJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15 * 60 * 1000).setPersisted(true).build());
        }
        try {
            c.startForegroundService(intent);
        } catch (IllegalStateException e) {
            // Android no deja arrancarlo desde el fondo: queda el respaldo hasta que se abra la app.
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = Notices.connection(this);
        if (Build.VERSION.SDK_INT >= 34) startForeground(Notices.CONNECTION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(Notices.CONNECTION_ID, n);
        if (!Prefs.logged() || !Prefs.hasMissions()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Live.acquire(this, "service");
        return START_STICKY;
    }

    @Override public void onDestroy() {
        Live.release("service");
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
