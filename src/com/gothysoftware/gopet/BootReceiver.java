package com.gothysoftware.gopet;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Al prender el celular o actualizar la app, los avisos siguen funcionando. */
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) { LiveService.sync(context); }
}
