package com.kage.reader;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Legacy explicit entry point. The launcher now uses MainActivity's in-window opening overlay. */
public final class SplashActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent next = new Intent(getIntent());
        next.setClass(this, MainActivity.class);
        startActivity(next);
        overridePendingTransition(0, 0);
        finish();
    }
}
