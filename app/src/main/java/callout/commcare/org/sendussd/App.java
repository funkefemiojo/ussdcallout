/*
 * Copyright (c) 2020. BoostTag E.I.R.L. Romell D.Z.
 * All rights reserved
 * porfile.romellfudi.com
 */

package callout.commcare.org.sendussd;

import android.app.Application;

import callout.commcare.org.sendussd.di.component.AppComponent;
import callout.commcare.org.sendussd.di.component.DaggerAppComponent;
import callout.commcare.org.sendussd.di.module.USSDModule;

import timber.log.Timber;

/**
 * @version 1.0
 * @autor Romell Domínguez
 * @date 2020-04-21
 */
public class App extends Application {

    private AppComponent appComponent;

    @Override
    public void onCreate() {
        super.onCreate();
        Timber.plant(new Timber.DebugTree());
        appComponent = DaggerAppComponent.builder()
//                .applicationModule(new ApplicationModule(this))
                .uSSDModule(new USSDModule(this))
                .build();
    }

    public AppComponent getAppComponent() {
        return appComponent;
    }
}
