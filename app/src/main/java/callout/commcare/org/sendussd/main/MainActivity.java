/*
 * Copyright (c) 2020. BoostTag E.I.R.L. Romell D.Z.
 * All rights reserved
 * portfolio.romellfudi.com
 */

package callout.commcare.org.sendussd.main;

import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.navigation.NavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.play.core.appupdate.AppUpdateInfo;
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.install.InstallState;
import com.google.android.play.core.install.InstallStateUpdatedListener;
import com.google.android.play.core.install.model.AppUpdateType;
import com.google.android.play.core.install.model.InstallStatus;
import com.google.android.play.core.install.model.UpdateAvailability;
import com.google.android.play.core.tasks.OnSuccessListener;
import com.google.android.play.core.tasks.Task;
import com.rbddevs.splashy.Splashy;
import callout.commcare.org.sendussd.R;
import callout.commcare.org.sendussd.di.component.ActivityComponent;
import callout.commcare.org.sendussd.di.component.DaggerActivityComponent;
import callout.commcare.org.sendussd.di.module.ActivityModule;
import callout.commcare.org.ussdlibrary.BuildConfig;
import timber.log.Timber;
import callout.commcare.org.ussdlibrary.USSDController;
import javax.inject.Inject;

/**
 * Main Activity
 *
 * @author Romell Domínguez
 * @version 1.0.b 23/02/2017
 * @since 1.0
 */
public class MainActivity extends AppCompatActivity
        implements NavigationView.OnNavigationItemSelectedListener,
        InstallStateUpdatedListener {

    @Inject
    AppUpdateManager appUpdateManager;

    private ActivityComponent activityComponent;

    private Task<AppUpdateInfo> appUpdateInfoTask;
    private static final int REQUEST_CODE_FLEXIBLE_UPDATE = 1234;

    private static final int REQUEST_OVERLAY_PERMISSION = 1;

    private int toolbarMenuId;

    String myVersionName = "not available"; // initialize String

    public ActivityComponent getActivityComponent() {
        if (activityComponent==null){
            activityComponent = DaggerActivityComponent.builder()
                    .activityModule(new ActivityModule(this))
                    .build();
        }
        return activityComponent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        getActivityComponent().inject(this);
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null)

            setContentView(R.layout.activity_main_menu);
            splashy();


        appUpdateManager.registerListener(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        getSupportActionBar().setTitle(getString(R.string.title_activity_cp1));

        initPage();

        checkOverlayPermission();



    }

    public void checkOverlayPermission(){

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                // send user to the device settings
                Intent myIntent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                startActivity(myIntent);
            }
        }
    }

    private void checkUpdate() {
        appUpdateInfoTask = appUpdateManager.getAppUpdateInfo();
        appUpdateInfoTask.addOnSuccessListener(new OnSuccessListener<AppUpdateInfo>() {
            @Override
            public void onSuccess(AppUpdateInfo appUpdateInfo) {
                showMessage("updateAvailability: " + appUpdateInfo.updateAvailability() +
                        " isUpdateTypeAllowed: " + appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE));
                if (appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                        && appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                    requestUpdate(appUpdateInfo);
                }
            }
        });
    }

    private void requestUpdate(AppUpdateInfo appUpdateInfo) {
        try {
            appUpdateManager.startUpdateFlowForResult(
                    appUpdateInfo,
                    AppUpdateType.IMMEDIATE,
                    MainActivity.this,
                    REQUEST_CODE_FLEXIBLE_UPDATE);
        } catch (IntentSender.SendIntentException e) {
            showMessage("Request update error");
        }
    }

    private void splashy() {
        Context context = getApplicationContext(); // or activity.getApplicationContext()
        PackageManager packageManager = context.getPackageManager();
        String packageName = context.getPackageName();

        myVersionName = "not available"; // initialize String

        try {
            myVersionName = packageManager.getPackageInfo(packageName, 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }

        new Splashy(MainActivity.this)
                .setLogo(R.drawable.commcare)
                .setLogoScaleType(ImageView.ScaleType.FIT_CENTER)
                .setAnimation(Splashy.Animation.GROW_LOGO_FROM_CENTER, 500)
                .setTitle(R.string.app_name)
                .setTitleColor(R.color.black)
                .setSubTitle("Version " + myVersionName)
                .setProgressColor(R.color.black)
                .setBackgroundResource(R.color.splash)
                .setFullScreen(true)
                .setTime(2000)
                .show();
        Splashy.Companion.onComplete(new Splashy.OnComplete() {
            @Override
            public void onComplete() {
                /*checkUpdate();*/
            }
        });


    }

    private void initPage(){
        Bundle mBundle = getDataFromCommcare();
        if (mBundle != null && mBundle.containsKey("language")) {
            if(mBundle.getString("language").toString().equals("en")){
                toolbarMenuId = R.menu.main_menu_en;
            }else{
                toolbarMenuId = R.menu.main_menu_fr;
            }
        } else {
            toolbarMenuId = R.menu.main_menu_en;
        }

        if(!isAccessibilityEnabled()){
            openSettingsAccessibility();
        }
        if(!Settings.canDrawOverlays(MainActivity.this)){
            // ask for setting
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION);
        }

        openFragmentWithData(mBundle);
    }

    private Bundle getDataFromCommcare(){
        Bundle mBundle = getIntent().getExtras();
        //this is how we read in values sent by CommCare
        Dao dao = new Dao();
        if(mBundle != null && mBundle.containsKey("language") && mBundle.containsKey("ussd_code")){
            String language = mBundle.getString("language");
            String ussd_code = mBundle.getString("ussd_code");

            Timber.i("USSD_CALLOUT=> " + "ussd_code getDataFromCommcare: " + ussd_code);
            Timber.i("USSD_CALLOUT=> " + "language getDataFromCommcare => " + language);

            dao.setPhoneNumber(ussd_code);
            dao.setLanguage(language);

            Timber.i("USSD_CALLOUT=> " + "ussd_code getDataFromCommcare: " + dao.getPhoneNumber());
            Timber.i("USSD_CALLOUT=> " + "language getDataFromCommcare: " + dao.getLanguage());
        }
        return mBundle;
    }

    private void openFragmentWithData(Bundle mBundle){
        Timber.i("USSD_CALLOUT=> " + "checkPolicie: " + Constant.checkPolicie(this));
        if(Constant.checkPolicie(this)){
            MainFragment mainFragment = new MainFragment();
            mainFragment.setArguments(mBundle);
            FragmentTransaction fragment = getSupportFragmentManager().beginTransaction();
            fragment.replace(R.id.fragment_layout, mainFragment)
                    .setBreadCrumbTitle(getResources().getString(R.string.title_activity_cp1) + " " + myVersionName)
                    .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN)
                    .addToBackStack(null)
                    .commit();
        } else{
            showPolicie();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Timber.i("USSD_CALLOUT=> " + "onActivityResult: " + requestCode);
        if (requestCode == 1) {
            Dao dao = new Dao();
            Bundle mBundle = new Bundle();
            mBundle.putString("ussd_code", dao.getPhoneNumber());
            mBundle.putString("language", dao.getLanguage());
            mBundle.putString("myVersionName", myVersionName);
            openFragmentWithData(mBundle);
        }
    }

    private boolean isAccessibilityEnabled(){
        return USSDController.isAccessiblityServicesEnable(this);
    }

    public void openSettingsAccessibility(){
        Constant.savePolicie(MainActivity.this, "1");
        USSDController.openSettingsAccessibility(this);
    }

    private void showPolicie() {
        if(!Settings.canDrawOverlays(MainActivity.this)){
            // ask for setting
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION);
        }
        if(!isAccessibilityEnabled()){
            openSettingsAccessibility();
        }
    }


    @Override
    public void onBackPressed() {
        DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
        if (drawer.isDrawerOpen(GravityCompat.START)) {
            drawer.closeDrawer(GravityCompat.START);
        } else {
            finish();
        }
    }

    @SuppressWarnings("StatementWithEmptyBody")
    @Override
    public boolean onNavigationItemSelected(MenuItem item) {
        int id = item.getItemId();
        Fragment newFragment = null;
        String title = null;
        if (id == R.id.op1) {
            newFragment = new MainFragment();
            title = getResources().getString(R.string.title_activity_cp1) + " " + myVersionName;
        }
        FragmentTransaction ft = getSupportFragmentManager().beginTransaction();
        getSupportActionBar().setTitle(title);
        ft.replace(R.id.fragment_layout, newFragment); // f1_container is your FrameLayout container
        ft.setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN);
        ft.addToBackStack(null);
        ft.commit();
        DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
        drawer.closeDrawer(GravityCompat.START);
        return true;
    }

    @Override
    public void onStateUpdate(InstallState installState) {
        if (installState.installStatus() == InstallStatus.DOWNLOADED) {
            showMessage("Has been Downloaded!!!");
            notifyUser();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        appUpdateManager.unregisterListener(MainActivity.this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        appUpdateManager.getAppUpdateInfo().addOnSuccessListener(new OnSuccessListener<AppUpdateInfo>() {
            @Override
            public void onSuccess(AppUpdateInfo result) {
                if (result.installStatus() == InstallStatus.DOWNLOADED) {
                    notifyUser();
                }
            }
        });
    }

    private void showMessage(String message) {
        Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_SHORT).show();
    }

    private void notifyUser() {
        Snackbar.make(findViewById(android.R.id.content), "Restart to update", Snackbar.LENGTH_INDEFINITE)
                .setAction("Restart to update", new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        appUpdateManager.completeUpdate();
                        appUpdateManager.unregisterListener(MainActivity.this);
                    }
                }).show();
    }
}
