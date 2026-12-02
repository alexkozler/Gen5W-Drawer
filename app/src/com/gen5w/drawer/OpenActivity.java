package com.gen5w.drawer;

import android.app.Activity;
import android.os.Bundle;

/**
 * Opens the drawer and goes at once (no window of its own): for HMG-API's star key action and button
 * bindings, which open an activity.
 */
public final class OpenActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        DrawerService.start(this, DrawerService.OPEN);
        finish();
        overridePendingTransition(0, 0);
    }
}
