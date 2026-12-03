package com.gen5w.drawer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Opens the drawer, or closes it when it is open: HMG-API's star key action (STAR, sent from the car's
 * launcher) and the held star button (HELD, mod.json "input", sent by HMG-API with the button in the extras
 * "hmgapi.key" and "hmgapi.press"). A broadcast rather than an activity: nothing is started over the screen
 * in front (the rear camera is an app too), and the drawer's own camera check decides whether it opens.
 */
public final class ToggleReceiver extends BroadcastReceiver {
    static final String STAR = "com.gen5w.drawer.STAR", HELD = "com.gen5w.drawer.HELD";

    @Override
    public void onReceive(Context c, Intent i) {
        Store.init(c);
        if (HELD.equals(i.getAction())) DLog.i("button: " + i.getStringExtra("hmgapi.key") + " " + i.getStringExtra("hmgapi.press") + " (HMG-API)");
        else DLog.i("star key (HMG-API)");
        DrawerService.start(c, DrawerService.TOGGLE);
    }
}
