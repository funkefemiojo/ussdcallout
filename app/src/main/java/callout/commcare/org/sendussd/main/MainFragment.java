/*
 * Copyright (c) 2020. BoostTag E.I.R.L. Romell D.Z.
 * All rights reserved
 * porfile.romellfudi.com
 */

package callout.commcare.org.sendussd.main;

import static android.app.Activity.RESULT_OK;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.databinding.DataBindingUtil;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProviders;

import com.romellfudi.permission.PermissionService;
import callout.commcare.org.sendussd.App;
import callout.commcare.org.sendussd.R;
import callout.commcare.org.sendussd.databinding.ContentOp1Binding;
import callout.commcare.org.ussdlibrary.USSDApi;
import callout.commcare.org.ussdlibrary.USSDController;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Objects;

import javax.inject.Inject;

import timber.log.Timber;

/**
 * Use Case for Test Windows
 *
 * @author Romell Domínguez
 * @version 1.1.b 27/09/2018
 * @since 1.0.a
 */
public class MainFragment extends Fragment {

    @Inject
    USSDApi ussdApi;

    @Inject
    HashMap<String, HashSet<String>> map;

    DaoViewModel mViewModel;
    ContentOp1Binding binding;

    private static final int REQUEST_CODE = 1;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        ((App) getActivity().getApplicationContext()).getAppComponent().inject(this);
        super.onCreate(savedInstanceState);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, final Bundle savedInstanceState) {
        binding = DataBindingUtil.inflate(inflater, R.layout.content_op1, container, false);
        Objects.requireNonNull(getActivity());
        binding.setViewModel(mViewModel);
        binding.setLifecycleOwner(getActivity());
        Button crashButton = new Button(getActivity());
        crashButton.setText("Test Crash");
        crashButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                throw new RuntimeException("Test Crash"); // Force a crash
            }
        });

        (getActivity()).addContentView(crashButton, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        PackageManager packageManager = getActivity().getPackageManager();
        String packageName = getActivity().getPackageName();
        String myVersionName = ""; // initialize String
        try {
            myVersionName = packageManager.getPackageInfo(packageName, 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }
        String title = getResources().getString(R.string.title_activity_cp1) + " " + myVersionName;
        ((AppCompatActivity) getActivity()).getSupportActionBar().setTitle(title);
        setHasOptionsMenu(false);
        new PermissionService(getActivity()).request(callback);
        mViewModel = ViewModelProviders.of(getActivity()).get(DaoViewModel.class);

        Log.d("==> USSD_CALLOUT","🐞🐞🐞 Bonjour 🐞🐞🐞");
        Bundle mBundle = getArguments()!= null ? getArguments() : Bundle.EMPTY ;
        if(mBundle.containsKey("language") && mBundle.containsKey("ussd_code") && !mBundle.getString("ussd_code").equals("")) {
            Log.d("==> USSD_CALLOUT","🐞🐞🐞  ussd_code:" + mBundle.get("ussd_code") + " 🐞🐞🐞");
            ((AppCompatActivity) getActivity()).getSupportActionBar().setTitle(mBundle.get("ussd_code").toString());
            binding.result.setText(mBundle.get("ussd_code").toString());
            ussdApi.callUSSDInvoke(mBundle.get("ussd_code").toString(), map, new USSDController.CallbackInvoke() {
                @Override
                public void responseInvoke(String message) {
                    Timber.d(message);
                    binding.result.append("\n-\n" + message);
                    // first option list - select option 1
                    ussdApi.send("1", message12 -> {
                        Timber.i(message12);
                        binding.result.append("\n-\n" + message12);
                        // second option list - select option 2
                        ussdApi.send("2", message121 -> {
                            Timber.i(message121);
                            binding.result.append("\n-\n" + message121);
                            // second option list - select option 1
                            ussdApi.send("1", message1211 -> {
                                Timber.i(message1211);
                                binding.result.append("\n-\n" + message1211);
                                Timber.i("successful");
                            });
                        });
                    });
                }

                @Override
                public void over(String message) {
                    
                    Timber.i(message);
                    binding.result.append("\n-\n" + message);
                    message = message;
                    String finalMessage = message;
                    if(finalMessage.contains("OK") || finalMessage.contains("Ok") ||  finalMessage.contains("ok") || finalMessage.contains("CANCEL") || finalMessage.contains("Cancel") || finalMessage.contains("cancel") || finalMessage.contains("ANNULER") || finalMessage.contains("Annuler") || finalMessage.contains("annuler") || finalMessage.contains("ENVOYER") || finalMessage.contains("Envoyer") || finalMessage.contains("envoyer") || finalMessage.contains("SEND") || finalMessage.contains("Send") || finalMessage.contains("send")){
                        openCommcare(getActivity(), finalMessage);
                    }

                }
            });
        } else {
            openCommcare(getActivity(), "");
        }

        return binding.getRoot();
    }

    public void openCommcare(Activity activity, String data) {
        if(!data.equals("")) {
            try {
                Log.d("==> USSD_CALLOUT","🐞🐞🐞  openCommcare:" + data + " 🐞🐞🐞");

                Intent intent = new Intent();

                //this is how you would add responses to the default bundle.
                Bundle responses = new Bundle();
                responses.putString("ussd_response", data);
                intent.putExtra("odk_intent_bundle", responses);

                // this is the value that CommCare will use as the result of the intent question
                intent.putExtra("ussd_response", data);
                intent.putExtra("odk_intent_data", data);
                activity.setResult(RESULT_OK, intent);
                activity.finish();
            } catch (Exception e) {
                Toast.makeText(activity, e.getMessage().toString(), Toast.LENGTH_LONG).show();
                Log.d("==> USSD_CALLOUT","❌❌❌  Exception:" + e.getMessage().toString() + " ❌❌❌");

            }
        }
    }


    private PermissionService.Callback callback = new PermissionService.Callback() {
        @Override
        public void onResponse(ArrayList<String> refusePermissions) {
            if (refusePermissions != null) {
                Toast.makeText(getContext(),
                        getString(R.string.refuse_permissions), Toast.LENGTH_SHORT).show();
                getActivity().finish();
            }
        }
    };

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        Timber.i(MessageFormat.format(getString(R.string.primissionsLogFormat), permissions, grantResults));
        callback.handler(permissions, grantResults);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        try {
            super.onActivityResult(requestCode, resultCode, data);

            if (requestCode == REQUEST_CODE  && resultCode  == RESULT_OK) {

                //alertDialog.cancel();
            }
        } catch (Exception ex) {
            Toast.makeText(getActivity(), ex.toString(),
                    Toast.LENGTH_SHORT).show();
        }

    }
}
