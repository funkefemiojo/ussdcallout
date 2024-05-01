/*
 * Copyright (c) 2020. BoostTag E.I.R.L. Romell D.Z.
 * All rights reserved
 * portfolio.romellfudi.com
 */

package callout.commcare.org.sendussd.main;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Html;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.navigation.NavigationView;
import com.rbddevs.splashy.Splashy;
import callout.commcare.org.sendussd.R;
import callout.commcare.org.sendussd.di.component.ActivityComponent;
import callout.commcare.org.sendussd.di.component.DaggerActivityComponent;
import callout.commcare.org.sendussd.di.module.ActivityModule;
import timber.log.Timber;
import callout.commcare.org.ussdlibrary.USSDController;


/**
 * Main Activity
 *
 * @author Romell Domínguez
 * @version 1.0.b 23/02/2017
 * @since 1.0
 */
public class MainActivity extends AppCompatActivity
        implements NavigationView.OnNavigationItemSelectedListener {

    private ActivityComponent activityComponent;

    private static final int REQUEST_OVERLAY_PERMISSION = 1;

    private int toolbarMenuId;
    private boolean enable = false;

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
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        //if (savedInstanceState == null) {
        setContentView(R.layout.activity_main_menu);
        //}

        splashy();


        Toolbar toolbar = findViewById(R.id.toolbar);
        /*setSupportActionBar(toolbar);
        getSupportActionBar().setTitle(getString(R.string.title_activity_cp1));*/
        try {
            toolbar.setTitle(getString(R.string.title_activity_cp1));
        } catch (Exception e){
            Timber.tag("==> USSD_CALLOUT").d("❌❌❌  Exception:" + e.getMessage().toString() + " ❌❌❌");
        }

        setSupportActionBar(toolbar);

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
            //openSettingsAccessibility();
            alert();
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

            //Timber.i("USSD_CALLOUT=> " + "ussd_code getDataFromCommcare: " + ussd_code);
            //Timber.i("USSD_CALLOUT=> " + "language getDataFromCommcare => " + language);

            dao.setPhoneNumber(ussd_code);
            dao.setLanguage(language);

            //Timber.i("USSD_CALLOUT=> " + "ussd_code getDataFromCommcare: " + dao.getPhoneNumber());
            //Timber.i("USSD_CALLOUT=> " + "language getDataFromCommcare: " + dao.getLanguage());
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
    protected void onDestroy() {
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
    }

    private void alert(){
        AlertDialog.Builder builder = new AlertDialog.Builder(this);

        builder.setTitle("Use Your Accessibility Service?");
        builder.setCancelable(false);

        View view = getLayoutInflater().inflate(R.layout.custom_accessibility_dialog, null);
        final CheckBox cb = view.findViewById(R.id.checkbox);

        final TextView tv = view.findViewById(R.id.textView);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            tv.setText(Html.fromHtml(getString(R.string.description), Html.FROM_HTML_MODE_COMPACT));
        } else {
            tv.setText(Html.fromHtml(getString(R.string.description)));
        }
        builder.setView(view);

        builder.setPositiveButton("OK", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
                startActivityForResult(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), 1);
            }
        });

        builder.setNegativeButton("CANCEL", new DialogInterface.OnClickListener(){
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
                finish();
            }
        });

        AlertDialog alertDialog = builder.create();
        alertDialog.show();
        Button button = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (button != null) {
            button.setEnabled(false);
        }

        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
          @Override
          public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
              //Log.d("==> checkedItems","🐞🐞🐞 "+cb.isChecked()+" 🐞🐞🐞");
              if(cb.isChecked()){
                  button.setEnabled(true);
              }
              else {
                  button.setEnabled(false);
              }
          }
        });

    }
}
