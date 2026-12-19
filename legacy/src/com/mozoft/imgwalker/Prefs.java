package com.mozoft.imgwalker;

import java.net.MalformedURLException;
import java.net.URL;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.os.Bundle;
import android.preference.PreferenceActivity;
import android.preference.PreferenceManager;
import android.util.Log;
import android.widget.Toast;

public class Prefs extends PreferenceActivity implements
		OnSharedPreferenceChangeListener {
	private static final String OPT_MINIMUM_SHOW_TIME = "minimum_show_time_key";
	private static final String OPT_MINIMUM_SHOW_TIME_DEF = "2";
    private static final String OPT_DEFAULT_URL = "default_url_key";
    //private static final String OPT_DEFAULT_URL_DEF = context.getString(R.String.default_url);
    private static final String OPT_AUTOSTART = "autostart_key";
    private static final Boolean OPT_AUTOSTART_DEF = false;

	private static final String TAG = "Prefs";
	
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		addPreferencesFromResource(R.xml.settings);
		
		// Set up listener
		getPreferenceScreen().getSharedPreferences()
				.registerOnSharedPreferenceChangeListener(this);
	}

    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences,
            String key) {
        Log.d(TAG, "onSharePreferencesChanged start");
        if (key.equals(OPT_MINIMUM_SHOW_TIME)) {
            String butval = sharedPreferences.getString(OPT_MINIMUM_SHOW_TIME,
                    OPT_MINIMUM_SHOW_TIME_DEF);
            int intval = Integer.parseInt(butval);
            Log.d(TAG, "new prefs for:" + intval);
        }
        if (key.equals(OPT_DEFAULT_URL)) {
            String urlstring = sharedPreferences.getString(OPT_DEFAULT_URL, "");
            URL myFileUrl = null;
            try {
                myFileUrl = new URL(urlstring);
            } catch (MalformedURLException e) {
                //e.printStackTrace();
                Toast.makeText(getApplicationContext(), "Bad URL, proper URL looks like <http://www.example.com>. Try again.", Toast.LENGTH_SHORT).show();
            }
            Log.d(TAG, "new prefs for:" + urlstring);
        }
        Log.d(TAG, "onSharePreferencesChanged end");
    }

    public static Integer get_minimum_show_time(Context context) {
        Log.d(TAG, "get_minimum_show_time start");
        String butval = PreferenceManager.getDefaultSharedPreferences(context)
                .getString(OPT_MINIMUM_SHOW_TIME, OPT_MINIMUM_SHOW_TIME_DEF);
        int intval = Integer.parseInt(butval);
        Log.d(TAG, "get_minimum_show_time end");
        return intval;
    }

    public static String get_default_url(Context context) {
        Log.d(TAG, "get_default_url start");
        String retval = PreferenceManager.getDefaultSharedPreferences(context)
                .getString(OPT_DEFAULT_URL, context.getString(R.string.default_url));
        Log.d(TAG, "get_default_url end");
        return retval;
    }

    public static Boolean get_autostart(Context context) {
        Log.d(TAG, "get_autostart start");
        Boolean retval = PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(OPT_AUTOSTART, OPT_AUTOSTART_DEF);
        Log.d(TAG, "get_autostart end");
        return retval;
    }

	protected void onPause() {
		super.onPause();
		finish();
	}
}
