package dev.hayate.android;

import android.view.Choreographer;
import android.view.InputDevice;
import android.view.MotionEvent;

/**
 * Debug builds: plays a written list of pointer moves, clicks and keys at the display's own rate, so that a
 * demonstration can be recorded again exactly (tools/film). From adb, in the KEY intent:
 *   --es play "to 640 700 600; click; wait 400; to 200 90 500; down; to 500 300 900; up; wheel -12 900; type hello 90; keys 125+16"
 * scroll dx dy ms lift: two fingers on the trackpad move by so many points, and (lift 1) let it glide on.
 * touch n x y dx dy ms: n fingers come down on the view there (the Mac's pixels), move ever faster and leave.
 * to x y ms: a hand's movement there; wheel n ms: n notches, slowing down; type text ms: ms a character.
 */
final class Replay implements Choreographer.FrameCallback {
    private static Replay now;

    private final MacView view;
    private final String[] steps;
    private int at = -1;
    private long began, length;
    private String[] a;
    private int fromX, fromY, sent;

    private Replay(MacView view, String script) {
        this.view = view;
        steps = script.split(";");
    }

    static void play(MacView view, String script) {
        if (now != null) Choreographer.getInstance().removeFrameCallback(now);
        now = new Replay(view, script);
        Choreographer.getInstance().postFrameCallback(now);
    }

    private static int num(String s) {
        return Integer.parseInt(s.trim());
    }

    /** The next step, or false at the end. What takes no time is done here. */
    private boolean next(long t) {
        if (++at >= steps.length) return false;
        a = steps[at].trim().split("\\s+");
        began = t;
        length = 0;
        sent = 0;
        switch (a[0]) {
            case "to":
                fromX = view.pointerX();
                fromY = view.pointerY();
                length = num(a[3]);
                break;
            case "wait": length = num(a[1]); break;
            case "wheel": length = num(a[2]); break;
            case "scroll":
                length = num(a[3]);
                new Thread(new Fingers(num(a[1]), num(a[2]), num(a[3]), num(a[4]) != 0)).start();
                break;
            case "touch":
                length = num(a[6]) + 40;
                new Touch(view, num(a[1]), num(a[2]), num(a[3]), num(a[4]), num(a[5]), num(a[6])).run();
                break;
            case "type": length = (long) a[1].length() * num(a[2]); break;
            case "click": Native.mouseButton(0, true); length = 80; break;
            case "down": Native.mouseButton(0, true); break;
            case "up": Native.mouseButton(0, false); break;
            case "keys": {
                String[] p = a[1].split("[+]");
                int[] codes = new int[p.length];
                for (int i = 0; i < p.length; i++) codes[i] = num(p[i]);
                Keys.chord(codes);
                break;
            }
            default: android.util.Log.w("Hiramasa", "replay: what is " + a[0] + "?");
        }
        return true;
    }

    /** Two fingers' touches as the screen would report them, about 240 a second. */
    private static final class Fingers implements Runnable {
        private final float dx, dy, ms;
        private final boolean glide;

        Fingers(float dx, float dy, float ms, boolean glide) {
            this.dx = dx;
            this.dy = dy;
            this.ms = ms;
            this.glide = glide;
        }

        @Override
        public void run() {
            if (!Native.fingersDown(0)) android.util.Log.w("Hiramasa", "replay: no trackpad in this macOS");
            long from = System.nanoTime(), t;
            float was = 0, u;
            do {
                android.os.SystemClock.sleep(4);
                t = System.nanoTime();
                u = Math.min(1f, (t - from) / 1e6f / ms);
                // As fingers do that flick: ever faster to the end, or (no glide) to a stop.
                float s = glide ? u * u : u * u * (3 - 2 * u);
                Native.fingersMove(dx * (s - was), dy * (s - was), t);
                was = s;
            } while (u < 1);
            Native.fingersUp(t, glide);
        }
    }

    /** Fingers on the view itself, through all it makes of touches. */
    private static final class Touch implements Runnable {
        private final MacView view;
        private final int n;
        private final float x, y, dx, dy, ms;
        private final long from = android.os.SystemClock.uptimeMillis();
        private int down;

        Touch(MacView view, int n, float x, float y, float dx, float dy, float ms) {
            this.view = view;
            this.n = n;
            float r = view.getWidth() / (float) view.macW;
            this.x = x * r;
            this.y = y * r;
            this.dx = dx * r;
            this.dy = dy * r;
            this.ms = ms;
        }

        private void send(int action, int fingers, float u) {
            MotionEvent.PointerProperties[] p = new MotionEvent.PointerProperties[fingers];
            MotionEvent.PointerCoords[] c = new MotionEvent.PointerCoords[fingers];
            for (int i = 0; i < fingers; i++) {
                p[i] = new MotionEvent.PointerProperties();
                p[i].id = i;
                p[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
                c[i] = new MotionEvent.PointerCoords();
                c[i].x = x + dx * u + 150 * i;
                c[i].y = y + dy * u;
                c[i].pressure = c[i].size = 1;
            }
            MotionEvent e = MotionEvent.obtain(from, android.os.SystemClock.uptimeMillis(), action, fingers, p, c, 0, 0, 1, 1, 0, 0,
                    InputDevice.SOURCE_TOUCHSCREEN, 0);
            view.dispatchTouchEvent(e);
            e.recycle();
        }

        @Override
        public void run() {
            float u = Math.min(1, (android.os.SystemClock.uptimeMillis() - from) / ms);
            if (down < n) {
                send(down == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN | down << MotionEvent.ACTION_POINTER_INDEX_SHIFT, ++down, 0);
            } else {
                if (dx != 0 || dy != 0) send(MotionEvent.ACTION_MOVE, n, u * u);
                if (u >= 1) {
                    for (; down > 1; down--) send(MotionEvent.ACTION_POINTER_UP | (down - 1) << MotionEvent.ACTION_POINTER_INDEX_SHIFT, down, 1);
                    send(MotionEvent.ACTION_UP, 1, 1);
                    return;
                }
            }
            view.postDelayed(this, 8);
        }
    }

    @Override
    public void doFrame(long nanos) {
        if (now != this) return;
        long t = nanos / 1000000;
        if (at < 0 && !next(t)) return;
        while (true) {
            float u = length <= 0 ? 1 : Math.min(1f, (t - began) / (float) length);
            switch (a[0]) {
                case "to": {
                    // A hand speeds up and slows down smoothly (least jerk), along a slight curve.
                    float s = u * u * u * (10 + u * (6 * u - 15)), dx = num(a[1]) - fromX, dy = num(a[2]) - fromY;
                    float bow = 0.05f * (float) Math.sin(Math.PI * s);
                    view.pointerAt(Math.round(fromX + dx * s + dy * bow), Math.round(fromY + dy * s - dx * bow));
                    break;
                }
                case "wheel": {
                    int want = Math.round(num(a[1]) * (1 - (1 - u) * (1 - u) * (1 - u)));
                    if (want != sent) Native.wheel(want - sent, 0);
                    sent = want;
                    break;
                }
                case "type":
                    for (int want = (int) (u * a[1].length()); sent < want; sent++) Keys.type(a[1].charAt(sent) == '_' ? ' ' : a[1].charAt(sent));
                    break;
                case "click":
                    if (u >= 1) Native.mouseButton(0, false);
                    break;
                default:
            }
            if (u < 1) break;
            if (!next(t)) {
                android.util.Log.i("Hiramasa", "replay: done");
                now = null;
                return;
            }
        }
        Choreographer.getInstance().postFrameCallback(this);
    }
}
