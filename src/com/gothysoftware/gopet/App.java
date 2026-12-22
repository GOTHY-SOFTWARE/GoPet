package com.gothysoftware.gopet;

import android.app.Application;

public final class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Prefs.init(this);
        Photos.installCache(this);
        Api.userAgent = "GoPet/1.0 (Android " + android.os.Build.VERSION.RELEASE + ")";
    }
}
