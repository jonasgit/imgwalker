package com.mozoft.imgwalker;

import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.EditTextPreference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

import java.net.MalformedURLException;
import java.net.URL;

public class Prefs extends AppCompatActivity {
    private static final String OPT_MINIMUM_SHOW_TIME = "minimum_show_time_key";
    private static final int OPT_MINIMUM_SHOW_TIME_DEF = 2;
    private static final int MAX_SHOW_TIME = 24 * 60 * 60;
    private static final String OPT_DEFAULT_URL = "default_url_key";
    private static final String OPT_AUTOSTART = "autostart_key";
    private static final boolean OPT_AUTOSTART_DEF = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.padForSystemBars(findViewById(android.R.id.content), 0, false);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new SettingsFragment())
                    .commit();
        }
    }

    public static class SettingsFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.settings, rootKey);

            EditTextPreference url = findPreference(OPT_DEFAULT_URL);
            url.setOnBindEditTextListener(editText -> {
                editText.setInputType(
                        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
                editText.setSelection(editText.length());
            });
            url.setOnPreferenceChangeListener((preference, value) ->
                    accept(parseUrl((String) value) != null, R.string.bad_url));

            EditTextPreference showTime = findPreference(OPT_MINIMUM_SHOW_TIME);
            showTime.setOnBindEditTextListener(editText -> {
                editText.setInputType(InputType.TYPE_CLASS_NUMBER);
                editText.setSelection(editText.length());
            });
            showTime.setOnPreferenceChangeListener((preference, value) ->
                    accept(parseShowTime((String) value) > 0, R.string.bad_show_time));
        }

        private boolean accept(boolean ok, int errorMessage) {
            if (!ok) {
                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show();
            }
            return ok;
        }
    }

    /** Returns the address in its normal form, or null if it is not a web address. */
    static String parseUrl(String text) {
        try {
            URL url = new URL(text.trim());
            return Download.isWebUrl(url) ? url.toExternalForm() : null;
        } catch (MalformedURLException e) {
            return null;
        }
    }

    /** Returns the number of seconds, or 0 if it is not valid. */
    static int parseShowTime(String text) {
        try {
            int seconds = Integer.parseInt(text.trim());
            return seconds >= 1 && seconds <= MAX_SHOW_TIME ? seconds : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** In seconds. */
    public static int get_minimum_show_time(Context context) {
        int seconds = parseShowTime(PreferenceManager.getDefaultSharedPreferences(context)
                .getString(OPT_MINIMUM_SHOW_TIME, ""));
        return seconds > 0 ? seconds : OPT_MINIMUM_SHOW_TIME_DEF;
    }

    public static String get_default_url(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getString(OPT_DEFAULT_URL, context.getString(R.string.default_url));
    }

    public static boolean get_autostart(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(OPT_AUTOSTART, OPT_AUTOSTART_DEF);
    }
}
