package com.gen5w.drawer;

/**
 * When the drawer must stay away because the rear camera may be showing (Camera.java reads the car;
 * this decides). No Android in it, so the PC tests (tests/java) run it. Times are monotonic ms.
 *
 * Camera on, at once, by any one of: a reverse, surround view, parking view or camera-app broadcast,
 * the camera app's window shown, the camera app in front, the car's reverse status saying reversing.
 *
 * Camera off only when all of these hold at once:
 *  - no "on" broadcast is still holding: reverse, surround view and parking view each hold until their
 *    own "off" comes;
 *  - the camera app's window is not marked visible, and the camera app is not in front;
 *  - the car's reverse status (when it can be read) does not say reversing;
 *  - at least MIN_HIDE_MS since the camera was last seen.
 *
 * Staying away is always the safe side. The one way a lost "off" stops keeping the drawer away: when the
 * reverse status can be read and has said "not reversing" for STALE_MS, with no camera app in front all
 * that time, a camera window still marked visible and a reverse hold still on are taken as stale. A
 * surround or parking view hold is never dropped that way (it is not tied to reversing): only its "off",
 * or the next car start, ends it.
 */
final class CameraRule {
    static final long MIN_HIDE_MS = 8000;
    static final long STALE_MS = 60000;
    static final int REVERSE = 1, SVM = 2, PARKING = 4;

    private boolean on;
    private long lastOn;
    private boolean windowVisible;
    private int holds;
    /** Since when the reverse status has said "not reversing" with no camera app in front (-1: it has not). */
    private long quietSince = -1;
    /** What the last decide() did that is worth a line in the log, or null. */
    String note;

    boolean on() {
        return on;
    }

    /** Something says the camera may be showing. True when that turns the camera on. */
    boolean seen(long now) {
        lastOn = now;
        quietSince = -1;
        if (on) return false;
        on = true;
        return true;
    }

    /** An "on" broadcast that has an "off" (REVERSE, SVM, PARKING): it holds until that "off". */
    boolean hold(int what, long now) {
        holds |= what;
        return seen(now);
    }

    /** That "off" came. */
    void release(int what) {
        holds &= ~what;
    }

    /** The camera app's window was shown or hidden. True when that turns the camera on. */
    boolean window(boolean visible, long now) {
        windowVisible = visible;
        return visible && seen(now);
    }

    /**
     * A look at what can be read now: front, the camera app is in front; rev, the car's reverse status
     * (null when it cannot be read). True when the camera is now taken as gone.
     */
    boolean decide(long now, boolean front, Boolean rev) {
        note = null;
        if (!on) return false;
        if (front || Boolean.TRUE.equals(rev)) {
            lastOn = now;
            quietSince = -1;
        } else if (rev != null) {
            if (quietSince < 0) quietSince = now;
            long quiet = now - quietSince;
            if (quiet >= STALE_MS && (windowVisible || (holds & REVERSE) != 0)) {
                note = "not reversing and no camera app in front for " + quiet / 1000 + " s: "
                        + (windowVisible ? "camera window taken as hidden" : "") + (windowVisible && (holds & REVERSE) != 0 ? ", " : "")
                        + ((holds & REVERSE) != 0 ? "reverse taken as off" : "");
                windowVisible = false;
                holds &= ~REVERSE;
            }
        } else {
            quietSince = -1;
        }
        boolean gone = !front && !Boolean.TRUE.equals(rev) && !windowVisible && holds == 0 && now - lastOn >= MIN_HIDE_MS;
        if (gone) on = false;
        return gone;
    }

    /** For the log: what still keeps the drawer away. */
    String why() {
        StringBuilder b = new StringBuilder();
        if ((holds & REVERSE) != 0) b.append(" reverse");
        if ((holds & SVM) != 0) b.append(" surround-view");
        if ((holds & PARKING) != 0) b.append(" parking-view");
        if (windowVisible) b.append(" camera-window");
        return b.length() == 0 ? "nothing held" : b.substring(1);
    }
}
