package com.mozoft.imgwalker;

import com.mozoft.imgwalker.BillingService.RequestPurchase;
import com.mozoft.imgwalker.BillingService.RestoreTransactions;
import com.mozoft.imgwalker.Consts.PurchaseState;
import com.mozoft.imgwalker.Consts.ResponseCode;

import java.net.MalformedURLException;
import java.net.URL;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

public class seedactivity extends Activity {
    private static final String TAG = "seedactivity";
    Button startButton = null;
    
    public static final String PREFS_NAME = "MyPrefsFile";

    private static final int DIALOG_CANNOT_CONNECT_ID = 1;
    private static final int DIALOG_BILLING_NOT_SUPPORTED_ID = 2;
    /**
     * The SharedPreferences key for recording whether we initialized the
     * database.  If false, then we perform a RestoreTransactions request
     * to get all the purchases for this user.
     */
    private static final String DB_INITIALIZED = "db_initialized";
    /**
     * The SharedPreferences key for recording whether settings has been
     * bought or not.
     */
    private static final String PURCH_STATE = "purch_state";
    
    /**
     * A {@link PurchaseObserver} is used to get callbacks when Android Market sends
     * messages to this application so that we can update the UI.
     */
    private class imgwalkerPurchaseObserver extends PurchaseObserver {
        public imgwalkerPurchaseObserver(Handler handler) {
            super(seedactivity.this, handler);
        }

        @Override
        public void onBillingSupported(boolean supported) {
            if (Consts.DEBUG) {
                Log.i(TAG, "supported: " + supported);
            }
            if (supported) {
                Log.d(TAG, "billing supported");
                restoreDatabase();
                //mBuyButton.setEnabled(true);
                //mEditPayloadButton.setEnabled(true);
            } else {
                Log.d(TAG, "billing NOT supported");
                showDialog(DIALOG_BILLING_NOT_SUPPORTED_ID);
            }
        }

        @Override
        public void onPurchaseStateChange(PurchaseState purchaseState, String itemId,
                int quantity, long purchaseTime, String developerPayload) {
            if (Consts.DEBUG) {
                Log.i(TAG, "onPurchaseStateChange() itemId: " + itemId + " " + purchaseState);
            }

            if (developerPayload == null) {
                logProductActivity(itemId, purchaseState.toString());
            } else {
                logProductActivity(itemId, purchaseState + "\n\t" + developerPayload);
            }

            if (purchaseState == PurchaseState.PURCHASED) {
                Log.d(TAG, "PURCHASED");
                mSettingPurchased = true;
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                SharedPreferences.Editor edit = prefs.edit();
                edit.putBoolean(PURCH_STATE, true);
                edit.commit();
            }
            if (purchaseState == PurchaseState.REFUNDED) {
                Log.d(TAG, "REFUNDED");
                mSettingPurchased = false;
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                SharedPreferences.Editor edit = prefs.edit();
                edit.putBoolean(PURCH_STATE, false);
                edit.commit();
            }
        }

        @Override
        public void onRequestPurchaseResponse(RequestPurchase request,
                ResponseCode responseCode) {
            if (Consts.DEBUG) {
                Log.d(TAG, request.mProductId + ": " + responseCode);
            }
            if (responseCode == ResponseCode.RESULT_OK) {
                if (Consts.DEBUG) {
                    Log.i(TAG, "purchase was successfully sent to server");
                }
                logProductActivity(request.mProductId, "sending purchase request");
            } else if (responseCode == ResponseCode.RESULT_USER_CANCELED) {
                if (Consts.DEBUG) {
                    Log.i(TAG, "user canceled purchase");
                }
                logProductActivity(request.mProductId, "dismissed purchase dialog");
            } else {
                if (Consts.DEBUG) {
                    Log.i(TAG, "purchase failed");
                }
                logProductActivity(request.mProductId, "request purchase returned " + responseCode);
            }
        }

        @Override
        public void onRestoreTransactionsResponse(RestoreTransactions request,
                ResponseCode responseCode) {
            if (responseCode == ResponseCode.RESULT_OK) {
                if (Consts.DEBUG) {
                    Log.d(TAG, "completed RestoreTransactions request");
                }
                // Update the shared preferences so that we don't perform
                // a RestoreTransactions again.
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                SharedPreferences.Editor edit = prefs.edit();
                edit.putBoolean(DB_INITIALIZED, true);
                edit.commit();
            } else {
                if (Consts.DEBUG) {
                    Log.d(TAG, "RestoreTransactions error: " + responseCode);
                }
            }
        }
    }

    /** Called when the activity is first created. */
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);

        startButton = (Button) findViewById(R.id.startbutton);

        startButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                startup();
            }
        });

        EditText textfield = (EditText) findViewById(R.id.editText1);
        textfield.setText(Prefs.get_default_url(this));
        
        if(Prefs.get_autostart(this)) {
            URL myFileUrl = null;
            try {
                myFileUrl = new URL(Prefs.get_default_url(this));
                Intent intent = new Intent(this, imagesactivity.class);
                intent.putExtra(imagesactivity.INTENT_URL, myFileUrl.toExternalForm());
                startActivity(intent);
                finish();
            } catch (MalformedURLException e) {
                //e.printStackTrace();
                Toast.makeText(getApplicationContext(), "Bad URL, proper URL looks like <http://www.example.com>. Try again.", Toast.LENGTH_SHORT).show();
            }
        } else {
        /* check if we know about purch state */
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean purch_state = prefs.getBoolean(PURCH_STATE, false);
        mSettingPurchased = purch_state;
        
        // Start service for billing        
        mHandler = new Handler();
        mPurchaseObserver = new imgwalkerPurchaseObserver(mHandler);
        mBillingService = new BillingService();
        mBillingService.setContext(this);
        
        // Check if billing is supported.
        ResponseHandler.register(mPurchaseObserver);
        if (!mBillingService.checkBillingSupported()) {
            showDialog(DIALOG_CANNOT_CONNECT_ID);
        }
        }
    }

    void startup() {
        EditText urlwidget = (EditText) findViewById(R.id.editText1);
        String urlstring = urlwidget.getText().toString();
        Log.d(TAG, "using URL:"+urlstring);
        URL myFileUrl = null;
        try {
            myFileUrl = new URL(urlstring);
            Intent intent = new Intent(this, imagesactivity.class);
            intent.putExtra(imagesactivity.INTENT_URL, myFileUrl.toExternalForm());
            startActivity(intent);
            finish();
        } catch (MalformedURLException e) {
            //e.printStackTrace();
            Toast.makeText(getApplicationContext(), "Bad URL, proper URL looks like <http://www.example.com>. Try again.", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * The menu key has been pressed, instantiate the requested
     * menu.
     */
    @Override 
    public boolean onCreateOptionsMenu(Menu menu)
    {
        MenuInflater inflater = getMenuInflater();

        inflater.inflate(R.menu.menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu (Menu menu) {
        //isFinalized?
        menu.findItem(R.id.menu_settings_id).setVisible(mSettingPurchased);
        menu.findItem(R.id.menu_buysettings_id).setVisible(!mSettingPurchased);
        return true;
    }

    /**
     * Called when user has selected a menu item from the 
     * menu button popup. 
     */
    @Override
    public boolean onOptionsItemSelected(MenuItem item) 
    {
        // Handle item selection
        switch (item.getItemId()) {
        case R.id.menu_about_id:
            String about_txt = getString(R.string.about_text_body1);
            about_txt += getVersionName();
            about_txt += getString(R.string.about_text_body2);
            
            new AlertDialog.Builder(seedactivity.this).setTitle(getString(R.string.app_name))
            .setMessage(about_txt).setNeutralButton("Ok",
                    new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dialog,
                                int which) {
                        }
                    }).show();

            return true;

        case R.id.menu_buysettings_id:
            String mSku = "com.mozoft.imgwalker_settings";
            if (Consts.DEBUG) {
                Log.d(TAG, "buying: " + "example" + " sku: " + mSku);
            }
            if (!mBillingService.requestPurchase(mSku, null)) {
                showDialog(DIALOG_BILLING_NOT_SUPPORTED_ID);
            }
            return true;

        case R.id.menu_settings_id:
            startActivityForResult(new Intent(this, Prefs.class), PREFS_ACTIVITY_ID);
            return true;
         default:
            return super.onOptionsItemSelected(item);
        }
    }
    
    public String getVersionName() {
        try {
            PackageInfo pinfo = getBaseContext().getPackageManager().getPackageInfo("com.mozoft.imgwalker", 0);
            return pinfo.versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
        return "unknown";
      }
    }

    @Override
    protected Dialog onCreateDialog(int id) {
        switch (id) {
        case DIALOG_CANNOT_CONNECT_ID:
            return createDialog(R.string.cannot_connect_title,
                    R.string.cannot_connect_message);
        case DIALOG_BILLING_NOT_SUPPORTED_ID:
            return createDialog(R.string.billing_not_supported_title,
                    R.string.billing_not_supported_message);
        default:
            return null;
        }
    }

    private Dialog createDialog(int titleId, int messageId) {
        //String helpUrl = replaceLanguageAndRegion(getString(R.string.help_url));
        //if (Consts.DEBUG) {
        //    Log.i(TAG, helpUrl);
        //}
        //final Uri helpUri = Uri.parse(helpUrl);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(titleId)
            //.setIcon(android.R.drawable.stat_sys_warning)
            .setMessage(messageId)
            .setCancelable(true)
            .setPositiveButton(android.R.string.ok, null)
            //.setNegativeButton(R.string.learn_more, new DialogInterface.OnClickListener() {
            //    public void onClick(DialogInterface dialog, int which) {
            //        Intent intent = new Intent(Intent.ACTION_VIEW, helpUri);
            //        startActivity(intent);
            //    }
            //})
            ;
        return builder.create();
    }

    private void logProductActivity(String product, String activity) {
        Log.d(TAG, product+" "+activity);
    }
    
    /**
     * If the database has not been initialized, we send a
     * RESTORE_TRANSACTIONS request to Android Market to get the list of purchased items
     * for this user. This happens if the application has just been installed
     * or the user wiped data. We do not want to do this on every startup, rather, we want to do
     * only when the database needs to be initialized.
     */
    private void restoreDatabase() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean initialized = prefs.getBoolean(DB_INITIALIZED, false);
        if (!initialized) {
            mBillingService.restoreTransactions();
            if (Consts.DEBUG) {
                Toast.makeText(this, R.string.restoring_transactions,
                        Toast.LENGTH_LONG).show();
            }
        }
    }
    
    private PurchaseObserver mPurchaseObserver;
    private Handler mHandler;
    private BillingService mBillingService;
    private boolean mSettingPurchased = false;

    private static final int PREFS_ACTIVITY_ID = 1;
}