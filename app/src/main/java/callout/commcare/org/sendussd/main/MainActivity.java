/*
 * Copyright (c) 2020. BoostTag E.I.R.L. Romell D.Z.
 * All rights reserved
 * portfolio.romellfudi.com
 */

package callout.commcare.org.sendussd.main;

import static android.content.Context.WINDOW_SERVICE;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Html;
import android.util.Log;
import android.util.LruCache;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.navigation.NavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.play.core.install.InstallStateUpdatedListener;

import callout.commcare.org.sendussd.R;
import callout.commcare.org.sendussd.di.component.ActivityComponent;
import callout.commcare.org.sendussd.di.component.DaggerActivityComponent;
import callout.commcare.org.sendussd.di.module.ActivityModule;

import timber.log.Timber;
import callout.commcare.org.ussdlibrary.USSDController;

import com.google.android.play.core.appupdate.AppUpdateInfo;
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.install.InstallState;

import com.google.android.play.core.install.model.AppUpdateType;
import com.google.android.play.core.install.model.InstallStatus;
import com.google.android.play.core.install.model.UpdateAvailability;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;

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

    private static final int REQUEST_CODE_OVERLAY = 5469;
    private ActivityComponent activityComponent;

    private static final int REQUEST_OVERLAY_PERMISSION = 1;
    private static final int REQUEST_CODE_FACE_CAPTURE  = 300;

    private int toolbarMenuId;

    String myVersionName = "not available"; // initialize String
    private Bitmap bitmap;
    private LruCache<String, Bitmap> memoryCache;


    @Inject
    AppUpdateManager appUpdateManager;

    private Task<AppUpdateInfo> appUpdateInfoTask;
    private static final int REQUEST_CODE_FLEXIBLE_UPDATE = 1234;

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

        setContentView(R.layout.activity_main_menu);

        splashy();

        Toolbar toolbar = findViewById(R.id.toolbar);

        try {
            toolbar.setTitle(getString(R.string.title_activity_cp1));
        } catch (Exception e){
            Timber.tag("==> USSD_CALLOUT").d("❌❌❌  Exception:" + e.getMessage().toString() + " ❌❌❌");
        }

        setSupportActionBar(toolbar);

        initPage();



        appUpdateManager.registerListener(this);
        // Initialisation de LruCache
        initLruCache();

        logMemoryUsage();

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
        try {
            myVersionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }
        new android.os.Handler().postDelayed(this::checkUpdate, 1000);
    }

    private void initPage(){
        Bundle mBundle = getDataFromCommcare();
        // Face capture routing — added for CommCare photo callout
        if (mBundle != null && mBundle.containsKey("capture_face")) {
            Object val = mBundle.get("capture_face");
            boolean isFaceCapture = (val instanceof Boolean && (Boolean) val)
                    || (val instanceof String && "true".equalsIgnoreCase((String) val));
            if (isFaceCapture) {
                Intent fi = new Intent(this, FaceCaptureActivity.class);
                fi.putExtras(mBundle);
                startActivityForResult(fi, REQUEST_CODE_FACE_CAPTURE);
                return;
            }
        }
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
        /*
        if(!Settings.canDrawOverlays(MainActivity.this)){
            // ask for setting
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION);
        }*/

        /*if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Settings.canDrawOverlays(this)) {
                // Créer une superposition
                WindowManager windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

                WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                                : WindowManager.LayoutParams.TYPE_PHONE,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                        PixelFormat.TRANSLUCENT
                );

                View overlayView = LayoutInflater.from(MainActivity.this).inflate(R.layout.activity_main_menu, null);
                windowManager.addView(overlayView, params);
            } else {
                // Rediriger l'utilisateur pour accorder la permission
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, REQUEST_CODE_OVERLAY);
            }
        }*/

        if(Settings.canDrawOverlays(MainActivity.this)){
            openFragmentWithData(mBundle);
        }

        //openFragmentWithData(mBundle);
    }

    private Bundle getDataFromCommcare(){
        Bundle mBundle = getIntent().getExtras();
        //this is how we read in values sent by CommCare
        Dao dao = new Dao();
        if(mBundle != null && mBundle.containsKey("language") && mBundle.containsKey("ussd_code")){
            String language = mBundle.getString("language");
            String ussd_code = mBundle.getString("ussd_code");

            dao.setPhoneNumber(ussd_code);
            dao.setLanguage(language);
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
                    .commitAllowingStateLoss();

        } else{
            showPolicie();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        Timber.i("USSD_CALLOUT=> " + "onActivityResult: " + requestCode);
        if (requestCode == REQUEST_CODE_FACE_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                // Propagate the URI read grant to our caller (CommCare). The flag
                // set by FaceCaptureActivity grants to MainActivity; we need to
                // re-grant so CommCare can read the content:// URI when it copies
                // the file into its own storage.
                data.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                Uri photoUri = data.getData();
                String callerPkg = getCallingPackage();
                if (photoUri != null && callerPkg != null) {
                    grantUriPermission(callerPkg, photoUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
                setResult(RESULT_OK, data);
            } else {
                setResult(RESULT_CANCELED);
            }
            finish();
            return;
        }
        if (requestCode == 1) {
            checkOverlayPermission();
            Dao dao = new Dao();
            Bundle mBundle = new Bundle();
            mBundle.putString("ussd_code", dao.getPhoneNumber());
            mBundle.putString("language", dao.getLanguage());
            mBundle.putString("myVersionName", myVersionName);
            openFragmentWithData(mBundle);
        }

        super.onActivityResult(requestCode, resultCode, data);
    }

    private boolean isAccessibilityEnabled(){
        return USSDController.isAccessiblityServicesEnable(this);
    }

    public void openSettingsAccessibility(){
        Constant.savePolicie(MainActivity.this, "1");
        USSDController.openSettingsAccessibility(this);
    }

    private void showPolicie() {
        /*if(!Settings.canDrawOverlays(MainActivity.this)){
            // ask for setting
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION);
        }
        if(!isAccessibilityEnabled()){
            //openSettingsAccessibility();
        }*/
    }


    @Override
    public void onBackPressed() {
        finish();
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

        return true;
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
                Constant.savePolicie(MainActivity.this, "1");
                startActivityForResult(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), 1);
            }
        });

        builder.setNegativeButton("CANCEL", new DialogInterface.OnClickListener(){
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
                finish();
            }
        });

        builder.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
                if(keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP)
                    finish();
                return false;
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

    @Override
    public void onStateUpdate(InstallState installState) {
        if (installState.installStatus() == InstallStatus.DOWNLOADED) {
            showMessage("Has been Downloaded!!!");
            notifyUser();
        }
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

    private void checkUpdate() {
        appUpdateInfoTask = appUpdateManager.getAppUpdateInfo();
        appUpdateInfoTask.addOnSuccessListener(new OnSuccessListener<AppUpdateInfo>() {
            @Override
            public void onSuccess(AppUpdateInfo appUpdateInfo) {
                showMessage("updateAvailability: " + appUpdateInfo.updateAvailability() +
                        " isUpdateTypeAllowed: " + appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE));
                if (appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                        && appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                    requestUpdate(appUpdateInfo);
                }
            }
        });
    }

    private void requestUpdate(AppUpdateInfo appUpdateInfo) {
        try {
            appUpdateManager.startUpdateFlowForResult(
                    appUpdateInfo,
                    AppUpdateType.FLEXIBLE,
                    MainActivity.this,
                    REQUEST_CODE_FLEXIBLE_UPDATE);
        } catch (IntentSender.SendIntentException e) {
            showMessage("Request update error");
        }
    }

    private void initLruCache() {
        final int maxMemory = (int) (Runtime.getRuntime().maxMemory() / 1024);
        final int cacheSize = maxMemory / 8;

        memoryCache = new LruCache<String, Bitmap>(cacheSize) {
            @Override
            protected int sizeOf(String key, Bitmap bitmap) {
                return bitmap.getByteCount() / 1024;
            }
        };
    }

    private void logMemoryUsage() {
        Runtime runtime = Runtime.getRuntime();
        long usedMemInMB = (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024;
        long maxHeapSizeInMB = runtime.maxMemory() / 1024 / 1024;
        Log.d("MemoryUsage", "Used Memory: " + usedMemInMB + "MB / " + maxHeapSizeInMB + "MB");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        appUpdateManager.unregisterListener(MainActivity.this);
        // Libérer les ressources inutilisées
        if (bitmap != null) {
            bitmap.recycle();
            bitmap = null;
        }
        memoryCache.evictAll();
        System.gc();
    }
}
