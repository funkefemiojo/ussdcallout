/*
 * Copyright (c) 2020. BoostTag E.I.R.L. Romell D.Z.
 * All rights reserved
 * porfile.romellfudi.com
 */

package callout.commcare.org.sendussd.di.component;

import callout.commcare.org.sendussd.di.ActivityScope;
import callout.commcare.org.sendussd.di.module.ActivityModule;
import callout.commcare.org.sendussd.main.MainActivity;

import dagger.Component;

/**
 * @version 1.0
 * @autor Romell Domínguez
 * @date 2020-04-20
 */

@ActivityScope
@Component( modules = ActivityModule.class)
public interface ActivityComponent {

    void inject(MainActivity mainActivity);
//    void inject(MainFragment mainFragment);

}
