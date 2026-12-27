package dev.hayate.android;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ImageSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Hiramasa's look, after Android's design guide (developer.android.com/design/ui/mobile): quiet surfaces, one
 * accent (the icon's navy, by its tones) for what can be pressed or is chosen, and a few soft tones on small things
 * only: a macOS version's number, a state, a row's icon, the button for a new Mac (the icon's fish). Lists of a
 * label with supporting text, 8 dp steps, Material's corners.
 */
final class Ui {
    // Colours by role (Material 3's roles in brackets), dark or light: chosen by applyTheme before a screen is built.
    /** The page [surface container], its cards [surface], and controls on a card [surface container high]. */
    static int PAGE, SURFACE, CARD_ALT;
    static int HAIRLINE;
    /** Text [on surface], supporting text [on surface variant], and what matters least. */
    static int TEXT, DIM, FAINT;
    /** The accent [primary], as a fill or as text; and what is written on it. */
    static int PRIMARY, ON_PRIMARY;
    /** A chosen option, a badge, a second button, the rest of a slider's track [secondary container]. */
    static int SELECTED, ON_SELECTED;
    /** With a meaning only: caution, danger [error]. */
    static int WARN, BAD;
    static int RIPPLE;
    /** A switch that is off: its track's edge and its thumb [outline]. */
    static int OUTLINE;
    static boolean dark = true;

    /** Soft tones, each a fill and what is written on it. A tone never says something alone: words stand with it. */
    enum Tone {
        BLUE(0xffd9e2f8, 0xff142449, 0xff35415f, 0xffdce4ff),
        TEAL(0xffc6e9ee, 0xff00363e, 0xff1f4c55, 0xffc4eff6),
        GREEN(0xffd0ebcf, 0xff12391b, 0xff2b4e33, 0xffcdeecd),
        AMBER(0xfffbe3b4, 0xff432d00, 0xff5a4517, 0xffffe4b0),
        SALMON(0xffffd9d0, 0xff5c1a0d, 0xff6e382b, 0xffffdbd2),
        PURPLE(0xffe9ddfa, 0xff34185b, 0xff4b3b67, 0xffecdfff),
        RED(0xffffdad6, 0xff8c1015, 0xff6b2a28, 0xffffdad6);

        private final int light, onLight, night, onNight;

        Tone(int light, int onLight, int night, int onNight) {
            this.light = light;
            this.onLight = onLight;
            this.night = night;
            this.onNight = onNight;
        }

        int fill() {
            return dark ? night : light;
        }

        int on() {
            return dark ? onNight : onLight;
        }

        /** A macOS version's own, the same wherever its number stands. */
        static Tone ofMac(int major) {
            switch (major) {
                case 26: return TEAL;
                case 15: return GREEN;
                case 14: return AMBER;
                case 13: return SALMON;
                case 12: return PURPLE;
                default: return BLUE;
            }
        }
    }

        static final int THEME_SYSTEM = 0, THEME_DARK = 1, THEME_LIGHT = 2;

    static {
        palette(true);
    }

    private static void palette(boolean d) {
        dark = d;
        if (d) {
            PAGE = 0xff101319; SURFACE = 0xff1b1f27; CARD_ALT = 0xff2a2f3a; HAIRLINE = 0xff2a2f3a;
            TEXT = 0xffe4e6ed; DIM = 0xffbfc4d1; FAINT = 0xff9298a7;
            PRIMARY = 0xffb5c5f5; ON_PRIMARY = 0xff182a54;
            SELECTED = 0xff35415f; ON_SELECTED = 0xffdce4ff;
            WARN = 0xfff0be6c; BAD = 0xffffb4ab;
            RIPPLE = 0x22ffffff; OUTLINE = 0xff8b91a0;
        } else {
            PAGE = 0xfff0f2f7; SURFACE = 0xffffffff; CARD_ALT = 0xffe7eaf1; HAIRLINE = 0xffe4e7ee;
            TEXT = 0xff191c23; DIM = 0xff464c59; FAINT = 0xff686e7c;
            PRIMARY = 0xff2b4275; ON_PRIMARY = 0xffffffff;
            SELECTED = 0xffd9e2f8; ON_SELECTED = 0xff142449;
            WARN = 0xff855300; BAD = 0xffba1a1a;
            RIPPLE = 0x1a000000; OUTLINE = 0xff757b8a;
        }
    }

    /** The theme the user chose (Settings, from Home): system, dark or light. */
    static int themeChoice(Context c) {
        return c.getSharedPreferences("app", Context.MODE_PRIVATE).getInt("theme", THEME_SYSTEM);
    }

    static void setThemeChoice(Context c, int t) {
        c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putInt("theme", t).apply();
    }

    /** The dark palette, for the session screen whatever the theme. */
    static void sessionTheme() {
        palette(true);
    }

    /** Sets the palette for a screen about to be built: the user's choice, or Android's dark mode. */
    static void applyTheme(Context c) {
        int t = themeChoice(c);
        boolean d = t == THEME_DARK || t == THEME_SYSTEM
            && (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                != android.content.res.Configuration.UI_MODE_NIGHT_NO;
        palette(d);
    }

    /** Corners (dp), after Material's shape scale. Fully round: buttons, switches, bars, a choice's items. */
    static final float FULL = 100;
    /** Dialogs and menus. */
    static final float SHEET = 28;
    /** Cards, and the button that floats. */
    static final float CARD = 16;
    /** Pictures and tiles inside a card. */
    static final float TILE = 12;
    /** Badges, keys, the performance overlay. */
    static final float SMALL = 8;

    private static final Object CARD_TAG = new Object();

    private static final Typeface MEDIUM = Typeface.create(Typeface.DEFAULT, 500, false);
    private static final Typeface HEAVY = Typeface.create(Typeface.DEFAULT, 700, false);

    private Ui() {}

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static Typeface medium() {
        return MEDIUM;
    }

    /** Names and headings. */
    static Typeface heavy() {
        return HEAVY;
    }

    /** System bars in the page's colour, with dark icons on a light page and light icons on a dark one. */
    static void styleWindow(Activity a, int barColor) {
        Window w = a.getWindow();
        w.setStatusBarColor(barColor);
        w.setNavigationBarColor(barColor);
        w.getDecorView();
        WindowInsetsController c = w.getInsetsController();
        if (c != null) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            boolean lightBar = Color.luminance(barColor) > 0.5f;
            c.setSystemBarsAppearance(lightBar ? light : 0, light);
        }
    }

    /** Pixels for dp without a Context (drawables made in static helpers). */
    static float px(float dp) {
        return dp * Resources.getSystem().getDisplayMetrics().density;
    }

    static GradientDrawable round(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(radiusDp));
        return d;
    }

    static GradientDrawable outline(int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable d = round(fill, radiusDp);
        d.setStroke(Math.max(1, Math.round(px(strokeDp))), stroke);
        return d;
    }

    /** A pressable filled shape; with no fill (0), only the press shows. */
    static Drawable rippleRound(int fill, int rippleColor, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), fill != 0 ? round(fill, radiusDp) : null, round(0xffffffff, radiusDp));
    }

    static Drawable topHairline(int bg, int lineColor) {
        LayerDrawable ld = new LayerDrawable(new Drawable[] {
            new ColorDrawable(lineColor),
            new ColorDrawable(bg)
        });
        ld.setLayerInset(1, 0, 1, 0, 0);
        return ld;
    }

    /** A row in a card. */
    static Drawable pressable(Context c) {
        return rippleRound(0, RIPPLE, SMALL);
    }

    static View divider(Context c) {
        View line = new View(c);
        line.setBackgroundColor(HAIRLINE);
        line.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return line;
    }

    static ImageView icon(Context c, int resId, int sizeDp, int tint) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        if (tint != 0) iv.setColorFilter(tint);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int px = dp(c, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return iv;
    }

    /** What something is, in a word or two on a soft tone: running, in use, verified. */
    static TextView badge(Context c, String label, Tone tone) {
        TextView t = text(c, label, 12, tone.on());
        t.setTypeface(MEDIUM);
        t.setLineSpacing(0, 1f);
        t.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 4));
        t.setBackground(round(tone.fill(), SMALL));
        return t;
    }

    /** A macOS version's number as a small picture in its tone. */
    static TextView version(Context c, int major, int sizeDp) {
        Tone tone = Tone.ofMac(major);
        TextView t = text(c, major > 0 ? String.valueOf(major) : "?", sizeDp * 0.44f, tone.on());
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, sizeDp * 0.44f);
        t.setTypeface(HEAVY);
        t.setLetterSpacing(-0.03f);
        t.setLineSpacing(0, 1f);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(tone.fill(), TILE));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return t;
    }

    static TextView tnum(TextView tv) {
        tv.setFontFeatureSettings("tnum");
        return tv;
    }

    /** Debug builds (HomeActivity.debugOpen): how far down the next screen is shown, in dp. */
    static int debugScroll;

    /** A screen: its bar (Back and the title; on Home the title alone), and a scrolling column of a readable width. */
    static final class Page {
        final ScrollView scroll;
        final LinearLayout column;
        final TextView titleView;
        /** Null without a subtitle. */
        final TextView subtitleView;
        /** Beside the title, at its end: an action of the whole screen. */
        final LinearLayout bar;
        private final Activity a;
        private final FrameLayout frame;
        private final LinearLayout root;
        private final boolean narrow;
        private int maxDp = 640;
        private View fab, footer;

        Page(Activity a, String title, String subtitle, boolean showBack) {
            this.a = a;
            applyTheme(a);
            root = new LinearLayout(a);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(PAGE);
            narrow = !showBack;

            bar = new LinearLayout(a);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setMinimumHeight(dp(a, 64));
            if (showBack) {
                View back = iconButton(a, R.drawable.ic_back, a.getString(R.string.nav_back), v -> a.onBackPressed());
                bar.addView(back);
            }
            LinearLayout names = new LinearLayout(a);
            names.setOrientation(LinearLayout.VERTICAL);
            if (showBack) names.setPadding(dp(a, 4), dp(a, 6), 0, dp(a, 6));
            titleView = text(a, title, showBack ? 22 : 28, TEXT);
            titleView.setTypeface(HEAVY);
            titleView.setLetterSpacing(-0.02f);
            titleView.setSingleLine(true);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            names.addView(titleView);
            subtitleView = subtitle != null ? text(a, subtitle, 14, DIM) : null;
            if (subtitle != null) {
                subtitleView.setSingleLine(true);
                subtitleView.setEllipsize(TextUtils.TruncateAt.END);
                names.addView(subtitleView);
            }
            bar.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            root.addView(bar);

            scroll = new ScrollView(a);
            scroll.setFillViewport(true);
            scroll.setClipToPadding(false);
            column = new LinearLayout(a);
            column.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(column);
            root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (r - l != or - ol) margins();
            });

            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets s = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                int bottom = Math.max(s.bottom, insets.getInsets(WindowInsets.Type.ime()).bottom);
                v.setPadding(s.left, s.top, s.right, footer != null ? bottom : 0);
                scroll.setPadding(0, 0, 0, footer != null ? 0 : bottom);
                if (fab != null) {
                    FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) fab.getLayoutParams();
                    p.setMargins(0, 0, s.right + side(), bottom + dp(a, 16));
                    fab.setLayoutParams(p);
                }
                return insets;
            });
            frame = new FrameLayout(a);
            frame.addView(root);
            a.setContentView(frame);
            styleWindow(a, PAGE);
            margins();
            if (debugScroll > 0 && showBack) {
                int to = dp(a, debugScroll);
                scroll.postDelayed(() -> scroll.scrollTo(0, to), 500);
                debugScroll = 0;
            }
        }

        /** The margin on each side: 16 dp, 24 on a wide window, and more once the column is wide enough to read. */
        private int side() {
            int w = root.getWidth() > 0 ? root.getWidth() : a.getResources().getDisplayMetrics().widthPixels;
            return Math.max(dp(a, w >= dp(a, 600) ? 24 : 16), (w - dp(a, maxDp)) / 2);
        }

        private void margins() {
            int s = side();
            bar.setPadding(narrow ? s : Math.max(dp(a, 4), s - dp(a, 12)), narrow ? dp(a, 8) : 0, s - (bar.getChildCount() > (narrow ? 1 : 2) ? dp(a, 12) : 0), 0);
            column.setPadding(s, 0, s, dp(a, fab != null ? 96 : 32));
            if (footer != null) footer.setPadding(s, dp(a, 12), s, dp(a, 12));
            root.requestApplyInsets();
        }

        /** The column's greatest width (dp), 640 unless told otherwise. */
        void width(int dp) {
            maxDp = dp;
            margins();
        }

        /** An action of the whole screen at the end of its bar. */
        void action(int iconRes, String what, View.OnClickListener click) {
            bar.addView(iconButton(a, iconRes, what, click));
            margins();
        }

        /** The screen's way to make something new, floating in its lower corner. */
        void floating(View v) {
            fab = v;
            v.setElevation(dp(a, 6));
            frame.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END));
            margins();
        }

        /** The step this screen leads to, always in sight under the column. */
        void footer(View v) {
            LinearLayout f = new LinearLayout(a);
            f.setBackground(topHairline(PAGE, HAIRLINE));
            f.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            root.addView(f);
            footer = f;
            margins();
        }
    }

    /** An icon to press, 48 dp wide. */
    static View iconButton(Context c, int iconRes, String what, View.OnClickListener click) {
        FrameLayout b = new FrameLayout(c);
        b.setBackground(rippleRound(0, RIPPLE, FULL));
        b.setContentDescription(what);
        b.addView(icon(c, iconRes, 24, TEXT), new FrameLayout.LayoutParams(dp(c, 24), dp(c, 24), Gravity.CENTER));
        b.setOnClickListener(click);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        return b;
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    /** A section's label, over its card. */
    static TextView heading(Context c, String s) {
        TextView t = text(c, s, 14, PRIMARY);
        t.setTypeface(MEDIUM);
        t.setPadding(dp(c, 16), dp(c, 24), dp(c, 16), dp(c, 8));
        return t;
    }

    /** A group of rows (addRow), with inset dividers between them. */
    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(SURFACE, CARD));
        l.setClipToOutline(true);
        l.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        l.setTag(CARD_TAG);
        return l;
    }

    /** A row into a section; in a card it reaches the card's edges (its press ripple too), its content inset. */
    static void addRow(LinearLayout section, View row) {
        Context c = section.getContext();
        if (section.getChildCount() > 0) {
            section.addView(divider(c));
        }
        if (section.getTag() != CARD_TAG) {
            section.addView(row);
            return;
        }
        int in = dp(c, 16);
        row.setPadding(row.getPaddingLeft() + in, row.getPaddingTop(), row.getPaddingRight() + in, row.getPaddingBottom());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = -in;
        lp.rightMargin = -in;
        section.addView(row, lp);
    }

    static LinearLayout row(Context c, String title, String value, int titleColor, View.OnClickListener click) {
        return iconRow(c, 0, title, value, titleColor, false, click);
    }

    /** The tone behind a row's icon. */
    private static Tone toneOf(int iconRes, int titleColor) {
        if (titleColor == BAD || iconRes == R.drawable.ic_trash) return Tone.RED;
        if (iconRes == R.drawable.ic_gpu) return Tone.PURPLE;
        if (iconRes == R.drawable.ic_share) return Tone.TEAL;
        if (iconRes == R.drawable.ic_suspend) return Tone.AMBER;
        return Tone.BLUE;
    }

    static LinearLayout iconRow(Context c, int iconRes, String title, String value, int titleColor, boolean chevron,
                                View.OnClickListener click) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(c, 12), 0, dp(c, 12));
        r.setMinimumHeight(dp(c, 56));
        if (iconRes != 0) {
            Tone tone = toneOf(iconRes, titleColor);
            ImageView iv = icon(c, iconRes, 40, tone.on());
            int in = dp(c, 9);
            iv.setPadding(in, in, in, in);
            iv.setBackground(round(tone.fill(), FULL));
            if (titleColor == FAINT) iv.setAlpha(0.4f);
            LinearLayout.LayoutParams ip = (LinearLayout.LayoutParams) iv.getLayoutParams();
            ip.rightMargin = dp(c, 16);
            r.addView(iv, ip);
        }
        TextView t = text(c, title, 16, titleColor);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (value != null) {
            TextView val = text(c, value, 14, DIM);
            val.setTag("row_value");
            val.setMaxLines(1);
            val.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vp.leftMargin = dp(c, 10);
            r.addView(val, vp);
        }
        if (chevron) {
            ImageView chev = icon(c, R.drawable.ic_chevron_right, 20, FAINT);
            LinearLayout.LayoutParams cp = (LinearLayout.LayoutParams) chev.getLayoutParams();
            cp.leftMargin = dp(c, 6);
            r.addView(chev, cp);
        }
        if (click != null) {
            r.setOnClickListener(click);
            r.setBackground(pressable(c));
        }
        return r;
    }

    static void styleSwitch(Switch s, Context c) {
        StateListDrawable track = new StateListDrawable();
        GradientDrawable on = round(PRIMARY, FULL), off = outline(CARD_ALT, OUTLINE, 2, FULL);
        on.setSize(dp(c, 52), dp(c, 32));
        off.setSize(dp(c, 52), dp(c, 32));
        track.addState(new int[] {android.R.attr.state_checked}, on);
        track.addState(new int[] {}, off);

        // The thumb is larger when on; the state shows without the colour too.
        GradientDrawable thumbOn = round(ON_PRIMARY, FULL), thumbOff = round(OUTLINE, FULL);
        thumbOn.setSize(dp(c, 24), dp(c, 24));
        thumbOff.setSize(dp(c, 16), dp(c, 16));
        StateListDrawable thumb = new StateListDrawable();
        thumb.addState(new int[] {android.R.attr.state_checked}, inset(thumbOn, dp(c, 4)));
        thumb.addState(new int[] {}, inset(thumbOff, dp(c, 8)));

        s.setTrackDrawable(track);
        s.setThumbDrawable(thumb);
        s.setSwitchMinWidth(dp(c, 52));
        s.setSwitchPadding(dp(c, 16));
    }

    /** With room around it. (A Switch shrinks its track to what an InsetDrawable holds, so the thumb would fill it.) */
    private static Drawable inset(Drawable d, int by) {
        LayerDrawable l = new LayerDrawable(new Drawable[] {d});
        l.setLayerInset(0, by, by, by, by);
        return l;
    }

    /** A flat toggle row (optional concise note). */
    static Switch toggleRow(LinearLayout section, String title, String note, boolean on) {
        Context c = section.getContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(c, 12), 0, dp(c, 12));
        Switch s = new Switch(c);
        s.setText(title);
        s.setTextSize(16);
        s.setTextColor(TEXT);
        s.setChecked(on);
        s.setMinHeight(dp(c, 32));
        styleSwitch(s, c);
        box.addView(s, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (note != null && !note.isEmpty()) {
            TextView n = text(c, note, 14, DIM);
            n.setPadding(0, dp(c, 2), dp(c, 68), 0);
            box.addView(n);
        }
        addRow(section, box);
        return s;
    }

    /** A slider: a filled track in {@code active}, an upright handle with a gap around it. */
    static void styleSeekBar(SeekBar bar, Context c, int active) {
        ClipDrawable clip = new ClipDrawable(round(active, FULL), Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable ld = new LayerDrawable(new Drawable[] {round(SELECTED, FULL), clip});
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        for (int i = 0; i < 2; i++) {
            ld.setLayerHeight(i, dp(c, 12));
            ld.setLayerGravity(i, Gravity.CENTER_VERTICAL);
        }
        int at = bar.getProgress(), max = bar.getMax();
        bar.setProgressDrawable(ld);
        clip.setLevel(max > 0 ? 10000 * at / max : 0);
        GradientDrawable handle = outline(active, SURFACE, 5, 4.5f);
        handle.setSize(dp(c, 14), dp(c, 42));
        bar.setThumb(handle);
        bar.setThumbOffset(dp(c, 7));
        bar.setSplitTrack(false);
        bar.setPadding(dp(c, 7), dp(c, 4), dp(c, 7), dp(c, 4));
    }

    /** The bar under its label, its track as wide as the text (the handle needs 7 dp more on each side). */
    private static void addSeekBar(LinearLayout box, SeekBar bar) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.leftMargin = p.rightMargin = -dp(box.getContext(), 7);
        box.setClipToPadding(false);
        box.addView(bar, p);
    }

    interface IntText {
        String of(int v);
    }

    interface IntSink {
        void take(int v);
    }

    /** A flat slider row with tabular readout. */
    static LinearLayout sliderRow(LinearLayout section, String title, int min, int max, int step, int value,
                                  IntText show, IntSink sink) {
        Context c = section.getContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(c, 12), 0, dp(c, 8));
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ttl = text(c, title, 16, TEXT);
        head.addView(ttl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView v = tnum(text(c, show.of(value), 14, DIM));
        head.addView(v);
        box.addView(head);

        SeekBar bar = new SeekBar(c);
        int steps = Math.max(0, (max - min) / step);
        bar.setMax(Math.max(1, steps));
        bar.setEnabled(steps > 0);
        bar.setProgress(steps > 0 ? Math.max(0, Math.min(steps, (value - min) / step)) : 0);
        styleSeekBar(bar, c, PRIMARY);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (steps <= 0) return;
                int x = min + p * step;
                v.setText(show.of(x));
                sink.take(x);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {}

            @Override
            public void onStopTrackingTouch(SeekBar s) {}
        });
        addSeekBar(box, bar);
        addRow(section, box);
        return box;
    }

    static String gb(int mb) {
        return mb % 1024 == 0 ? mb / 1024 + " GB" : String.format(java.util.Locale.US, "%.1f GB", mb / 1024.0);
    }

    /** The Mac's memory: a slider whose colour and note say when that is much, or too much, for this phone. */
    static void memoryRow(LinearLayout section, String title, int value, IntSink sink) {
        Context c = section.getContext();
        final int min = Machines.MIN_RAM_MB, max = Machines.maxRamMb(c), step = 512;
        int steps = Math.max(0, (max - min) / step);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(c, 12), 0, dp(c, 12));

        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text(c, title, 16, TEXT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView v = tnum(text(c, "", 14, DIM));
        head.addView(v);
        box.addView(head);
        TextView note = text(c, "", 14, DIM);
        SeekBar bar = new SeekBar(c);
        bar.setMax(Math.max(1, steps));
        bar.setProgress(Math.max(0, Math.min(steps, (value - min) / step)));
        final int[] zone = {-1};
        Runnable paint = () -> {
            int x = min + bar.getProgress() * step, z = Machines.ramZone(c, x);
            v.setText(gb(x) + " / " + Machines.nominalRamGb(c) + " GB");
            if (z == zone[0]) return;
            zone[0] = z;
            int color = z == Machines.ZONE_SAFE ? PRIMARY : z == Machines.ZONE_CAUTION ? WARN : BAD;
            styleSeekBar(bar, c, color);
            note.setText(z == Machines.ZONE_SAFE ? R.string.mem_safe : z == Machines.ZONE_CAUTION ? R.string.mem_caution : R.string.mem_risky);
            note.setTextColor(z == Machines.ZONE_SAFE ? DIM : color);
        };
        paint.run();
        if (steps > 0) {
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int p, boolean user) {
                    paint.run();
                    sink.take(min + p * step);
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {}

                @Override
                public void onStopTrackingTouch(SeekBar s) {}
            });
            addSeekBar(box, bar);
        }
        box.addView(note);
        addRow(section, box);
    }

    /** Segmented control row, optionally returning a header readout TextView. */
    static TextView choiceRow(LinearLayout section, String title, String rightText, String[] labels, int selected, IntSink sink) {
        Context c = section.getContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(c, 12), 0, dp(c, 16));

        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ttl = text(c, title, 16, TEXT);
        head.addView(ttl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView rightView = null;
        if (rightText != null) {
            rightView = tnum(text(c, rightText, 14, DIM));
            head.addView(rightView);
        }
        box.addView(head);

        LinearLayout seg = new LinearLayout(c);
        seg.setBackground(round(CARD_ALT, FULL));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = dp(c, 10);

        TextView[] items = new TextView[labels.length];
        Runnable[] paintSeg = new Runnable[1];
        final int[] cur = {Math.max(0, Math.min(labels.length - 1, selected))};
        paintSeg[0] = () -> {
            for (int j = 0; j < items.length; j++) {
                boolean on = j == cur[0];
                items[j].setBackground(on ? round(PRIMARY, FULL) : rippleRound(0, RIPPLE, FULL));
                items[j].setTextColor(on ? ON_PRIMARY : DIM);
                items[j].setTypeface(MEDIUM);
            }
        };
        for (int i = 0; i < labels.length; i++) {
            TextView t = text(c, labels[i], 14, DIM);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setMinHeight(dp(c, 48));
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(dp(c, 6), 0, dp(c, 6), 0);
            final int k = i;
            t.setOnClickListener(v -> {
                cur[0] = k;
                paintSeg[0].run();
                sink.take(k);
            });
            items[i] = t;
            seg.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        paintSeg[0].run();
        box.addView(seg, sp);
        addRow(section, box);
        return rightView;
    }

    static LinearLayout choiceRow(LinearLayout section, String title, String[] labels, int selected, IntSink sink) {
        choiceRow(section, title, null, labels, selected, sink);
        return section;
    }

    static EditText field(Context c, String value, String hint) {
        EditText e = new EditText(c);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setTextColor(TEXT);
        e.setHintTextColor(FAINT);
        e.setTextSize(16);
        e.setBackground(null);
        e.setPadding(0, 0, 0, 0);
        e.setMinHeight(dp(c, 56));
        return e;
    }

    /** A button, 48 dp high: filled with the accent for the screen's main action, SELECTED or CARD_ALT for others. */
    static TextView button(Context c, int iconRes, String s, int fill, View.OnClickListener click) {
        TextView b = text(c, s, 15, TEXT);
        b.setTypeface(MEDIUM);
        b.setLineSpacing(0, 1f);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 48));
        b.setPadding(dp(c, 24), dp(c, 8), dp(c, 24), dp(c, 8));
        styleButton(b, iconRes, s, fill);
        b.setOnClickListener(click);
        return b;
    }

    static void styleButton(TextView b, int iconRes, String s, int fill) {
        styleButton(b, iconRes, s, fill, FULL);
    }

    static void styleButton(TextView b, int iconRes, String s, int fill, float radiusDp) {
        int fg = onColor(fill);
        b.setText(s);
        b.setTextColor(fg);
        b.setBackground(rippleRound(fill, rippleOn(fg), radiusDp));
        if (iconRes != 0) setCenteredIconText(b.getContext(), b, iconRes, s, 20, fg);
    }

    /** What is written on a fill. */
    static int onColor(int fill) {
        return fill == PRIMARY ? ON_PRIMARY : fill == SELECTED ? ON_SELECTED : fill == Tone.SALMON.fill() ? Tone.SALMON.on() : TEXT;
    }

    /** The press on something with this text. */
    static int rippleOn(int fg) {
        return (fg & 0x00ffffff) | 0x26000000;
    }

    static void setCenteredIconText(Context c, TextView tv, int iconRes, String label, int sizeDp, int tint) {
        Drawable d = c.getDrawable(iconRes).mutate();
        d.setTint(tint);
        int sz = dp(c, sizeDp);
        d.setBounds(0, 0, sz, sz);
        SpannableStringBuilder sb = new SpannableStringBuilder("   ");
        sb.setSpan(new ImageSpan(d) {
            @Override
            public int getSize(Paint p, CharSequence s, int from, int to, Paint.FontMetricsInt fm) {
                return sz; // the line stays as high as the text alone makes it
            }

            @Override
            public void draw(Canvas cv, CharSequence s, int from, int to, float x, int top, int base, int bottom, Paint p) {
                cv.save();
                cv.translate(x, base - p.getTextSize() * 0.355f - sz / 2f); // the middle of a capital letter
                d.draw(cv);
                cv.restore();
            }
        }, 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(label);
        tv.setText(sb);
    }

    /** A small button: its text in the accent, or filled when it is the main action. */
    static TextView pill(Context c, String s, boolean primary, View.OnClickListener click) {
        return pill(c, 0, s, primary, click);
    }

    static TextView pill(Context c, int iconRes, String s, boolean primary, View.OnClickListener click) {
        int fg = primary ? ON_PRIMARY : PRIMARY;
        TextView b = text(c, s, 14, fg);
        b.setTypeface(MEDIUM);
        b.setLineSpacing(0, 1f);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 48));
        b.setPadding(dp(c, 12), 0, dp(c, primary ? 16 : 12), 0);
        b.setBackground(rippleRound(primary ? PRIMARY : 0, rippleOn(fg), FULL));
        if (iconRes != 0) setLeadingIcon(c, b, iconRes, 18, fg, 8);
        b.setOnClickListener(click);
        return b;
    }

    static void setLeadingIcon(Context c, TextView tv, int iconRes, int sizeDp, int tint, int padDp) {
        Drawable d = c.getDrawable(iconRes);
        if (d == null) return;
        d = d.mutate();
        d.setTint(tint);
        int sz = dp(c, sizeDp);
        d.setBounds(0, 0, sz, sz);
        tv.setCompoundDrawablesRelative(d, null, null, null);
        tv.setCompoundDrawablePadding(dp(c, padDp));
    }

    /** A progress bar, 4 dp high. */
    static ProgressBar bar(Context c) {
        ProgressBar p = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        p.setMax(1000);
        ClipDrawable clip = new ClipDrawable(round(PRIMARY, FULL), Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable ld = new LayerDrawable(new Drawable[] {round(SELECTED, FULL), clip});
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        p.setProgressDrawable(ld);
        p.setIndeterminateTintList(ColorStateList.valueOf(PRIMARY));
        int h = dp(c, 4);
        p.setMinimumHeight(h);
        p.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
        return p;
    }

    /**
     * The app's own dialog, so alerts and confirmations never flash white in Light Mode.
     */
    static Dialog dialog(Activity a, String title, String message,
                         String positiveLabel, int positiveColor, Runnable onPositive,
                         String negativeLabel) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(dark ? CARD_ALT : SURFACE, SHEET));
        box.setPadding(dp(a, 24), dp(a, 24), dp(a, 12), dp(a, 12));

        if (title != null && !title.isEmpty()) {
            TextView t = text(a, title, 22, TEXT);
            t.setTypeface(HEAVY);
            t.setPadding(0, 0, dp(a, 12), 0);
            box.addView(t);
        }
        if (message != null && !message.isEmpty()) {
            TextView m = text(a, message, 14, DIM);
            m.setPadding(0, title != null ? dp(a, 16) : 0, dp(a, 12), 0);
            box.addView(m);
        }

        LinearLayout actions = new LinearLayout(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        actions.setPadding(0, dp(a, 20), 0, 0);

        if (negativeLabel != null && !negativeLabel.isEmpty()) actions.addView(textButton(a, negativeLabel, PRIMARY, d, null));
        if (positiveLabel != null && !positiveLabel.isEmpty())
            actions.addView(textButton(a, positiveLabel, positiveColor == 0 ? PRIMARY : positiveColor, d, onPositive));
        box.addView(actions);

        FrameLayout wrap = new FrameLayout(a);
        int pad = dp(a, 24);
        wrap.setPadding(pad, pad, pad, pad);
        wrap.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            int width = Math.min(dp(a, 380), a.getResources().getDisplayMetrics().widthPixels);
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        return d;
    }

    private static TextView textButton(Activity a, String label, int color, Dialog d, Runnable then) {
        TextView t = text(a, label, 14, color);
        t.setTypeface(MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(a, 48));
        t.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        t.setBackground(rippleRound(0, rippleOn(color), FULL));
        t.setOnClickListener(v -> {
            d.dismiss();
            if (then != null) then.run();
        });
        return t;
    }

    /** "12.3 GB", "870 MB". */
    static String bytes(long b) {
        if (b >= 1L << 30) return String.format(java.util.Locale.US, "%.1f GB", b / (double) (1L << 30));
        if (b >= 1L << 20) return String.format(java.util.Locale.US, "%.0f MB", b / (double) (1L << 20));
        return (b >> 10) + " KB";
    }

    static void spacer(LinearLayout l, int dp) {
        View v = new View(l.getContext());
        l.addView(v, new LinearLayout.LayoutParams(1, dp(l.getContext(), dp)));
    }
}
