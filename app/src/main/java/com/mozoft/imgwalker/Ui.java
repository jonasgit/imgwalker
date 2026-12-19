package com.mozoft.imgwalker;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.MenuItem;
import android.view.View;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Things shared by the activities. */
class Ui {
    private Ui() {
    }

    /** Handles the items in res/menu/menu.xml. */
    static boolean onMenuItem(AppCompatActivity activity, MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_about_id) {
            showAbout(activity);
            return true;
        } else if (id == R.id.menu_settings_id) {
            activity.startActivity(new Intent(activity, Prefs.class));
            return true;
        }
        return false;
    }

    private static void showAbout(AppCompatActivity activity) {
        new AlertDialog.Builder(activity)
                .setTitle(R.string.app_name)
                .setMessage(activity.getString(R.string.about_text_body1)
                        + getVersionName(activity)
                        + activity.getString(R.string.about_text_body2))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private static String getVersionName(AppCompatActivity activity) {
        try {
            return activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "unknown";
        }
    }

    /**
     * Apps draw behind the system bars since Android 15, so keep the content clear of them.
     *
     * @param overlaidActionBar true to let the action bar cover the view when it is shown
     */
    static void padForSystemBars(View view, int margin, boolean overlaidActionBar) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            // The insets passed in include the action bar, those of the window do not.
            WindowInsetsCompat rootInsets = ViewCompat.getRootWindowInsets(v);
            WindowInsetsCompat source =
                    overlaidActionBar && rootInsets != null ? rootInsets : windowInsets;
            Insets insets = source.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(insets.left + margin, insets.top + margin,
                    insets.right + margin, insets.bottom + margin);
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
