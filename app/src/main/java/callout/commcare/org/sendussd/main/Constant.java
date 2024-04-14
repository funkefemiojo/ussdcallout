package callout.commcare.org.sendussd.main;

import static android.content.Context.MODE_APPEND;
import static android.content.Context.MODE_PRIVATE;

import android.content.Context;
import android.content.SharedPreferences;


/**
 * @author Mathias
 * @version 1.0.0 21/06/2020
 * @since 1.0.0
 */

public class Constant {

    public static final String TAG =  "USSD_CALLOUT=> ";

    public static void savePolicie(Context context, String policie){
        SharedPreferences sharedPreferences = context.getSharedPreferences("policies", MODE_PRIVATE);
        SharedPreferences.Editor myEdit = sharedPreferences.edit();
        myEdit.putString("policie", policie);
        myEdit.commit();
    }

    public static boolean checkPolicie(Context context){
        // Retrieving the value using its keys the file name
        // must be same in both saving and retrieving the data
        SharedPreferences sh = context.getSharedPreferences("policies", MODE_APPEND);

        // The value will be default as empty string because for
        // the very first time when the app is opened, there is nothing to show
        String policie = sh.getString("policie", "");

        if (policie != null && !policie.isEmpty()) {
            return true;
        }
        return false;
    }

}