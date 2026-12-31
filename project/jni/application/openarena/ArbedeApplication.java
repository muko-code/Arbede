package com.mukocode.arbede;

import android.app.Application;
import android.content.Context;

/** Android creates an Application in each process, before providers and activities. */
public final class ArbedeApplication extends Application {
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        CrashReport.install(getFilesDir());
    }
}
