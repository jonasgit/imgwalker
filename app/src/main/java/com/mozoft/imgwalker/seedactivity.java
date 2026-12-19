package com.mozoft.imgwalker;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** Asks for the web page to start from. */
public class seedactivity extends AppCompatActivity {
    private static final int MARGIN_DP = 16;

    private EditText urlField;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        Ui.padForSystemBars(findViewById(R.id.root),
                Math.round(MARGIN_DP * getResources().getDisplayMetrics().density), false);

        urlField = findViewById(R.id.editText1);
        findViewById(R.id.startbutton).setOnClickListener(
                view -> startWalking(urlField.getText().toString()));
        urlField.setOnEditorActionListener((view, actionId, event) -> {
            startWalking(urlField.getText().toString());
            return true;
        });

        if (savedInstanceState == null) {
            urlField.setText(Prefs.get_default_url(this));
            if (Prefs.get_autostart(this)) {
                startWalking(Prefs.get_default_url(this));
            }
        }
    }

    private void startWalking(String text) {
        String url = Prefs.parseUrl(text);
        if (url == null) {
            Toast.makeText(this, R.string.bad_url, Toast.LENGTH_SHORT).show();
            return;
        }
        if (isFinishing()) {
            return;
        }
        startActivity(new Intent(this, imagesactivity.class)
                .putExtra(imagesactivity.INTENT_URL, url));
        finish();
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
}
