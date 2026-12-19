package com.mozoft.imgwalker;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shows the images, one after the other. Tap to show or hide the action bar. */
public class imagesactivity extends AppCompatActivity {
    public static final String INTENT_URL = "seed_url";

    private static final String STATE_PAGES = "pageQueue";
    private static final int MAX_SAVED_PAGES = 5;
    // Cleaning up deeply nested pages takes a lot of stack.
    private static final int WALKER_STACK_BYTES = 8 * 1024 * 1024;

    private final PageWalker walker = new PageWalker();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            runnable -> new Thread(null, runnable, "walker", WALKER_STACK_BYTES));
    private final Runnable loadNext = this::loadNext;

    private ImageView imgView;
    private boolean loading = false;
    private boolean resumed = false;
    private boolean gotImage = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.images);
        imgView = findViewById(R.id.imageView1);
        Ui.padForSystemBars(imgView, 0, true);
        // The background is always black, also when the rest of the app is light.
        WindowInsetsControllerCompat bars =
                WindowCompat.getInsetsController(getWindow(), imgView);
        bars.setAppearanceLightStatusBars(false);
        bars.setAppearanceLightNavigationBars(false);
        imgView.setOnClickListener(view -> toggleActionBar());

        walker.addPage(PageWalker.resolve(null, getIntent().getStringExtra(INTENT_URL)));
        if (savedInstanceState != null) {
            ArrayList<String> pages = savedInstanceState.getStringArrayList(STATE_PAGES);
            if (pages != null) {
                for (String page : pages) {
                    walker.addPage(page);
                }
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        walker.setPaused(false);
        loadNext();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        walker.setPaused(true);
        handler.removeCallbacks(loadNext);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void loadNext() {
        if (loading) {
            return;
        }
        loading = true;
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int maxSize = Math.max(metrics.widthPixels, metrics.heightPixels);
        executor.execute(() -> {
            Bitmap bitmap = ImageLoader.loadNext(walker, maxSize);
            handler.post(() -> onLoaded(bitmap));
        });
    }

    private void onLoaded(Bitmap bitmap) {
        loading = false;
        if (isDestroyed()) {
            return;
        }
        if (bitmap != null) {
            imgView.setImageBitmap(bitmap);
            if (!gotImage) {
                gotImage = true;
                toggleActionBar();
            }
        } else if (walker.isFinished()) {
            Toast.makeText(getApplicationContext(), R.string.end_of_internet,
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (resumed) {
            // Without a bitmap the walk was interrupted by a pause, so go on at once.
            handler.postDelayed(loadNext,
                    bitmap == null ? 0 : Prefs.get_minimum_show_time(this) * 1000L);
        }
    }

    private void toggleActionBar() {
        ActionBar bar = getSupportActionBar();
        if (bar == null) {
            return;
        }
        if (bar.isShowing()) {
            bar.hide();
        } else {
            bar.show();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        return Ui.onMenuItem(this, item) || super.onOptionsItemSelected(item);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArrayList(STATE_PAGES, walker.getQueuedPages(MAX_SAVED_PAGES));
    }
}
