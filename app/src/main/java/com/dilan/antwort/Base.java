package com.dilan.antwort;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

/** පාට සහ පොදු views. රන් පාට = එයාලගේ භාෂාව, සුදු = ඔයාගේ භාෂාව: හැම screen එකකම එහෙමයි. */
abstract class Base extends Activity {
    static final int BG = 0xFF12110F, CARD = 0xFF1E1C19, CARD2 = 0xFF2B2824, INK = 0xFFF5F1EA, MUTED = 0xFFA8A296,
            GOLD = 0xFFF2B632, ON_GOLD = 0xFF12110F, RED = 0xFFFF8A7A;

    private String ui;   // මේ screen එක හදපු භාෂාව

    @Override
    protected void attachBaseContext(Context c) {
        ui = Langs.prefs(c).getString("ui", "");
        super.attachBaseContext(Langs.wrap(c));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!ui.equals(Langs.prefs(this).getString("ui", ""))) recreate();
    }

    Locale locale() { return getResources().getConfiguration().getLocales().get(0); }

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    LinearLayout.LayoutParams row(int top) {
        LinearLayout.LayoutParams p = lp(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    LinearLayout.LayoutParams fill() {
        LinearLayout.LayoutParams p = lp(0, -2);
        p.weight = 1;
        return p;
    }

    LinearLayout box(boolean vertical) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!vertical) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    TextView text(CharSequence s, float size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);   // Arabic screen එකේ Latin නම් වම් පැත්තට යන්නෑ
        t.setLineSpacing(0, 1.12f);   // සිංහල අකුරු වලට ඉඩ
        return t;
    }

    TextView bold(CharSequence s, float size, int color) {
        TextView t = text(s, size, color);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    Drawable shape(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    Drawable press(int color, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape(color, radius), shape(0xFFFFFFFF, radius));
    }

    Button button(int label, boolean main, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(main ? ON_GOLD : INK);
        b.setBackground(press(main ? GOLD : CARD2, 14));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(50));
        b.setMinimumHeight(dp(50));
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setOnClickListener(l);
        return b;
    }

    static void enable(View b, boolean on) {
        b.setEnabled(on);
        b.setAlpha(on ? 1f : 0.45f);
    }

    ImageButton icon(int res, int label, View.OnClickListener l) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setImageTintList(ColorStateList.valueOf(INK));
        b.setBackground(press(0x00000000, 24));
        b.setContentDescription(getString(label));
        b.setOnClickListener(l);
        return b;
    }

    /** යන message එකයි ඒකේ තේරුමයි. meaning: null = තාම එනවා, "" = බැරි වුණා. */
    LinearLayout draft(String theirs, String meaning) {
        LinearLayout c = box(true);
        c.addView(text(getString(R.string.will_send), 13, MUTED));
        TextView g = text(theirs, 18, GOLD);
        g.setTextIsSelectable(true);
        c.addView(g, row(2));
        c.addView(text(getString(R.string.means), 13, MUTED), row(12));
        boolean failed = meaning != null && meaning.isEmpty();
        c.addView(text(meaning == null ? getString(R.string.translating) : failed ? getString(R.string.means_fail) : meaning,
                16, meaning == null ? MUTED : failed ? RED : INK), row(2));
        return c;
    }

    void copy(String s) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Antwort", s));
        if (Build.VERSION.SDK_INT < 33) toast(getString(R.string.copied));   // 33+ එකේ system එකම කියනවා
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    /** Status bar, navigation bar සහ keyboard එකට යට නොවී. */
    @SuppressWarnings("deprecation")
    void insets(View v) {
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        else v.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        v.setOnApplyWindowInsetsListener((w, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                w.setPadding(i.left, i.top, i.right, i.bottom);
            } else {
                w.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                        in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            }
            return in;
        });
    }
}
