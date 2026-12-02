package com.gen5w.drawer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * The car started (once the app has been opened at least once: Android does not tell an app that was
 * never opened), or HMG-API turned a mod on or off (the list may have changed).
 */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Store.init(c);
        String a = i.getAction();
        if (HmgApi.CHANGED.equals(a)) {
            final Context app = c.getApplicationContext();
            Bg.run(new Runnable() {
                public void run() {
                    Catalog.load(app);
                    Bg.main(new Runnable() {
                        public void run() {
                            DrawerService.start(app, DrawerService.RELOAD);
                        }
                    });
                }
            });
        } else {
            DrawerService.start(c, null);
        }
    }
}
