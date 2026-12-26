package dev.hayate.android;

import android.view.Choreographer;

/**
 * Debug builds: plays a written list of pointer moves, clicks and keys at the display's own rate, so that a
 * demonstration can be recorded again exactly (tools/film). From adb, in the KEY intent:
 *   --es play "to 640 700 600; click; wait 400; to 200 90 500; down; to 500 300 900; up; wheel -12 900; type hello 90; keys 125+16"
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
