package com.mozoft.imgwalker;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.util.LinkedList;
import java.util.NoSuchElementException;
import java.util.Timer;
import java.util.TimerTask;

import org.htmlcleaner.HtmlCleaner;
import org.htmlcleaner.TagNode;

import com.mozoft.imgwalker.BillingService.RequestPurchase;
import com.mozoft.imgwalker.BillingService.RestoreTransactions;
import com.mozoft.imgwalker.Consts.PurchaseState;
import com.mozoft.imgwalker.Consts.ResponseCode;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.Window;
import android.widget.ImageView;
import android.widget.Toast;

public class imagesactivity extends Activity {
    private static final boolean DEBUG_TITLE = false;

    public static final String INTENT_URL = "seed_url";
    public static final int NET_CONN_TIMEOUT = 30000; //ms
    public static final int NET_READ_TIMEOUT = 2*30000; //ms
    
    private static final int MAX_VISITED_PAGES = 10000;
    private static final int MAX_VISITED_IMAGES = 10000;
    
    private static final String TAG = "imgwalker imagesactivity";
    ImageView imgView;
    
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
            super(imagesactivity.this, handler);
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
            if ((purchaseState == PurchaseState.REFUNDED)
                    || (purchaseState == PurchaseState.CANCELED)) {
                Log.d(TAG, "REFUNDED or CANCELED");
                mSettingPurchased = false;
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME,
                        Context.MODE_PRIVATE);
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
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if(!DEBUG_TITLE)
            requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.images);
        
        String seedURL = getIntent().getStringExtra(INTENT_URL);
        Log.d(TAG, "onCreate seedURL:"+seedURL);
        try {
            addPageToQueue(new URL(seedURL));
        } catch (MalformedURLException e) {
            Log.d(TAG, "onCreate");
            e.printStackTrace();
        }
        
        imgView = (ImageView) findViewById(R.id.imageView1);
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

    public void onStart() {
        super.onStart();
        if (DEBUG_TITLE) {
            setTitle(getString(R.string.images_label) + " ["
                    + "resuming onStart"
                    + "]");
        }
    }
    
    public void onRestart() {
        super.onRestart();
        if (DEBUG_TITLE) {
            setTitle(getString(R.string.images_label) + " ["
                    + "resuming onRestart"
                    + "]");
        }        
    }

    /**
     * While activity is active, keep a timer running to periodically refresh
     * the image.
     */
    @Override
    public void onResume() {
        super.onResume();

        Log.d(TAG, "onResume");
        if (DEBUG_TITLE) {
            setTitle(getString(R.string.images_label) + " ["
                    + "resuming"
                    + "]");
        }
        mTimer = new Timer();
        mTimer.scheduleAtFixedRate(new TimerTask() {

            @Override
            public void run() {

                // Must populate list in UI thread.
                runOnUiThread(new Runnable() {
                    public void run() {
                        new LoadTask().execute();
                    }

                });
            }

        }, 0, Prefs.get_minimum_show_time(getBaseContext())*1000);

    }

    /**
     * If activity is no longer active, cancel periodic updates.
     */
    @Override
    public void onPause() {
        super.onPause();
        Log.d(TAG, "onPause");
        mTimer.cancel();
        if (DEBUG_TITLE) {
            setTitle(getString(R.string.images_label) + " ["
                    + "pause"
                    +  "]");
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

            new AlertDialog.Builder(imagesactivity.this).setTitle(getString(R.string.app_name))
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

        case R.id.menu_settings_id:
            startActivityForResult(new Intent(this, Prefs.class), PREFS_ACTIVITY_ID);
            return true;
            
        default:
            return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Load image in background 
     */
    private class LoadTask extends AsyncTask<Void, Integer, String> {
        boolean gotImage = false;

        protected void onPreExecute() {
            gotImage = false;
            if (working) {
                cancel(true);
            } else {
                if (DEBUG_TITLE) {
                    setTitle(getString(R.string.images_label) + " ["
                            + "Initializing" + "]");
                }
            }            
        }

        protected String doInBackground(final Void... args) {
            if (working) {
                return "";
            }
            if (skipOnce) {
                skipOnce = false;
                return "";
            }
            working = true;
            // Log.d(TAG, "LoadTask imageQueue.length:" + imageQueue.size());
            // Log.d(TAG, "LoadTask pageQueue.length:" + pageQueue.size());
            while (!gotImage) {
                if (DEBUG_TITLE) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            setTitle(getString(R.string.images_label)
                                    + " ["
                                    + "Downloading page(s)"
                                    + "]");
                        }
                    });
                }
                while (imageQueue.size() < 1) {
                    if (pageQueue.size() < 1) {
                        // Toast.makeText(getApplicationContext(),
                        // "Found the end of the internet.",
                        // Toast.LENGTH_SHORT).show();
                        Log.d(TAG, "Found the end of the internet.");
                        mTimer.cancel();
                        finish();
                        return "";
                    } else {
                        try {
                            getWebPage(pageQueue.removeFirst());
                        } catch (IOException e) {
                            // e.printStackTrace();
                        }
                    }
                    if (DEBUG_TITLE) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                setTitle(getString(R.string.images_label)
                                        + " ["
                                        + pageQueue.size()
                                        + "/"
                                        + imageQueue.size()
                                        + "/"
                                        + visitedPages.size()
                                        + "/"
                                        + visitedImages.size()
                                        + "/"
                                        + "]");
                            }
                        });
                    }
                }
                if (pageQueue.size() > 0) {
                    while ((!gotImage) && (imageQueue.size() > 0)) {
                        if (DEBUG_TITLE) {
                            runOnUiThread(new Runnable() {
                                public void run() {
                                    setTitle(getString(R.string.images_label)
                                            + " ["
                                            + "Downloading image(s)"
                                            + "]");
                                }
                            });
                        }
                        try {
                            downloadFile(imageQueue.removeFirst());
                            boolean picpixels = false, picratio = false;
                            if (bmImg == null) {
                                continue;
                            }
                            if ((bmImg.getHeight() * bmImg.getWidth()) > 60 * 70) {
                                picpixels = true;
                            }
                            double height = bmImg.getHeight();
                            double width = bmImg.getWidth();
                            double ratio = 3.0 / 1.0;
                            if (height > width) {
                                if ((height / width) < ratio) {
                                    picratio = true;
                                }
                            } else {
                                if ((width / height) < ratio) {
                                    picratio = true;
                                }
                            }
                            gotImage = picratio && picpixels;
                            Log.d(TAG, "" + gotImage + " Height="
                                    + bmImg.getHeight() + " Width="
                                    + bmImg.getWidth());
                            if (DEBUG_TITLE) {
                                runOnUiThread(new Runnable() {
                                    public void run() {
                                        setTitle(getString(R.string.images_label)
                                                + " ["
                                                + pageQueue.size()
                                                + "/"
                                                + imageQueue.size()
                                                + "/"
                                                + visitedPages.size()
                                                + "/"
                                                + visitedImages.size()
                                                + "/"
                                                + "]");
                                    }
                                });
                            }
                        } catch (IOException e) {
                            // TODO Auto-generated catch block
                            // e.printStackTrace();
                        }
                    }
                }
            }
            return "hej";
        }

        protected void onPostExecute(final String result) {
            if(result.equals("")) {
                return;
            }
            if (gotImage) {
                imgView.setImageBitmap(bmImg);
            }
            if (DEBUG_TITLE) {
                setTitle(getString(R.string.images_label) + " ["
                        + pageQueue.size() + "/" + imageQueue.size() + "/"
                        + visitedPages.size() + "/" + visitedImages.size()
                        + "/" + "done]");
            }
            skipOnce = true;
            working = false;

            if ((imageQueue.size() < 1) && (pageQueue.size() < 1)) {
                Toast.makeText(getApplicationContext(),
                        "Found the end of the internet.", Toast.LENGTH_SHORT)
                        .show();
                Log.d(TAG, "Found the end of the internet.");
                mTimer.cancel();
                finish();
            }
        }
    }
    
    void downloadFile(String fileUrl) throws IOException {
        Log.d(TAG, "downloadFile:"+fileUrl);
        visitedImages.add(fileUrl);
        URL myFileUrl = null;
        try {
            myFileUrl = new URL(fileUrl);
        } catch (MalformedURLException e) {
            Log.d(TAG, " MalformedURLException in downloadFile");
            e.printStackTrace();
        }
        HttpURLConnection conn = (HttpURLConnection) myFileUrl.openConnection();
        conn.setConnectTimeout(NET_CONN_TIMEOUT);
        conn.setReadTimeout(NET_READ_TIMEOUT);
        conn.setDoInput(true);
        conn.connect();
        InputStream is = conn.getInputStream();
        try {
            bmImg = BitmapFactory.decodeStream(is);
        } catch (RuntimeException e) {
            Log.d(TAG, " RuntimeException in downloadFile (probably too big image)");
            e.printStackTrace();
            bmImg = null;
        } catch (OutOfMemoryError e) {
            System.out.println("OOME .. Ignoring too big image");
            bmImg = null;
        }
    }

    void getWebPage(String fileUrl) throws IOException {
        Log.d(TAG, "getWebPage:"+fileUrl);
        visitedPages.add(fileUrl);
        HtmlCleaner cleaner = new HtmlCleaner();
        // CleanerProperties props = cleaner.getProperties();
        // props.setXXX(...);
        TagNode node = null;
        URL baseURL = null;
        try {
            baseURL = new URL(fileUrl);
            URLConnection conn = baseURL.openConnection();
            conn.setConnectTimeout(NET_CONN_TIMEOUT);
            conn.setReadTimeout(NET_READ_TIMEOUT);
            node = cleaner.clean(baseURL.openStream());
        } catch (MalformedURLException e1) {
            Log.d(TAG, "getWebPage1");
            e1.printStackTrace();
            Log.d(TAG, "Bad URL. Bailing out");
            return;
        } catch (RuntimeException e2) {
            Log.d(TAG, "getWebPage2");
            e2.printStackTrace();
            Log.d(TAG, "Bad Runtime. Bailing out");
            return;
        } catch (java.lang.StackOverflowError e2) {
            Log.d(TAG, "getWebPage3");
            e2.printStackTrace();
            Log.d(TAG, "Bad StackOverflow. Bailing out");
            return;
        }
        
        // GET LINKS
        try {
            TagNode[] myNodes = node.getElementsByName("A", true);
            Log.d(TAG, "number of A nodes:" + myNodes.length);
            for (int i = 0; i < myNodes.length; i++) {
                // Log.d(TAG, "node " + i + ":" + myNodes[i]);
                String href = myNodes[i].getAttributeByName("href");
                // Log.d(TAG, "href=" + href);
                URL fullURL = null;
                try {
                    fullURL = new URL(baseURL, href);
                    // Log.d(TAG, "fullURL=" + fullURL);
                    addPageToQueue(fullURL);
                } catch (MalformedURLException e) {
                    // t.ex. javascript så det är ingen ide att följa
                    // e.printStackTrace();
                    Log.d(TAG, "Caught Bad URL1:"+href);
                }
            }
            // GET IMAGES
            TagNode[] myImagesNodes = node.getElementsByName("IMG", true);
            Log.d(TAG, "number of IMG nodes:" + myImagesNodes.length);
            for (int i = 0; i < myImagesNodes.length; i++) {
                // Log.d(TAG, "node " + i + ":" + myImagesNodes[i]);
                String href = myImagesNodes[i].getAttributeByName("src");
                // Log.d(TAG, "src=" + href);
                URL fullURL = null;
                try {
                    fullURL = new URL(baseURL, href);
                    // Log.d(TAG, "fullURL=" + fullURL);
                    addImageToQueue(fullURL);
                } catch (MalformedURLException e) {
                    // t.ex. javascript så det är ingen ide att följa
                    // e.printStackTrace();
                    Log.d(TAG, "Caught Bad URL2:"+href);
                }
            }
        } catch (RuntimeException e2) {
            Log.d(TAG, "getNode2");
            e2.printStackTrace();
            Log.d(TAG, "Bad Runtime. Bailing out");
            return;
        } catch (java.lang.StackOverflowError e2) {
            Log.d(TAG, "getNode3");
            e2.printStackTrace();
            Log.d(TAG, "Bad StackOverflow. Bailing out");
            return;
        }
        Log.d(TAG, "getWebPage done:"+fileUrl);
    }
    
    private void addImageToQueue(URL fullURL) {
        String page = fullURL.toExternalForm();
        if ((!visitedImages.contains(page)) && (!imageQueue.contains(page))) {
            imageQueue.addLast(fullURL.toExternalForm());
        }
        while (visitedImages.size() > MAX_VISITED_IMAGES) {
            visitedImages.removeFirst();
        }
    }

    private void addPageToQueue(URL fullURL) {
        String page = fullURL.toExternalForm();
        //Log.d(TAG, "addPageToQueue:" + page);
        if ((!visitedPages.contains(page)) && (!pageQueue.contains(page))) {
            Log.d(TAG, "addPageToQueue:" + page);
            pageQueue.addLast(page);
        } else {
            Log.d(TAG, "addPageToQueue DUPLICATE:" + page);
        }
        while(visitedPages.size()>MAX_VISITED_PAGES) {
            visitedPages.removeFirst();
        }
    }

    protected void onSaveInstanceState(Bundle outState) {
        Log.d(TAG, "onSaveInstanceState");
        try {
            outState.putString("pageQueue1", pageQueue.removeFirst());
            outState.putString("pageQueue2", pageQueue.removeFirst());
            outState.putString("pageQueue3", pageQueue.removeFirst());
            outState.putString("pageQueue4", pageQueue.removeFirst());
            outState.putString("pageQueue5", pageQueue.removeFirst());
        } catch (NoSuchElementException e) {
            Log.d(TAG, "Nothing to save");
        }
        super.onSaveInstanceState(outState);
    }

    public void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        Log.d(TAG, "onRestoreInstanceState");

        if (savedInstanceState != null) {
            Log.d(TAG, "got a bundle");
            String strValue = savedInstanceState.getString("pageQueue1");
            if(strValue != null)
                pageQueue.add(strValue);
            strValue = savedInstanceState.getString("pageQueue2");
            if(strValue != null)
                pageQueue.add(strValue);
            strValue = savedInstanceState.getString("pageQueue3");
            if(strValue != null)
                pageQueue.add(strValue);
            strValue = savedInstanceState.getString("pageQueue4");
            if(strValue != null)
                pageQueue.add(strValue);
            strValue = savedInstanceState.getString("pageQueue5");
            if(strValue != null)
                pageQueue.add(strValue);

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
    Bitmap bmImg;
    private Timer mTimer;
    LinkedList<String> pageQueue=new LinkedList<String>();
    LinkedList<String> imageQueue=new LinkedList<String>();
    LinkedList<String> visitedPages=new LinkedList<String>();
    LinkedList<String> visitedImages=new LinkedList<String>();
    boolean working = false;
    boolean skipOnce = false;

    private static final int PREFS_ACTIVITY_ID = 1;
}
