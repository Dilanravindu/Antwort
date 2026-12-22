package com.dilan.antwort;

import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class ChatActivity extends Base {
    private Chat c;
    private LinearLayout list, bottom, tone;
    private ScrollView scroll;
    private EditText input;
    // දැන් හදන reply එක
    private String original, theirs, meaning;
    private int turn;   // පරණ උත්තර අයින් කරන්න
    private String typed = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) typed = b.getString("typed", "");
        load(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String k = i.getStringExtra("key");
        if (c != null && c.key.equals(k)) return;   // එකම chat එක: ලියපු එක නැති කරන්න එපා
        typed = "";
        load(i);
        if (c != null) App.chats.open = c.key;
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("typed", input != null && input.isAttachedToWindow() ? input.getText().toString()
                : original != null ? original : typed);
    }

    private void load(Intent i) {
        turn++;
        original = theirs = meaning = null;
        c = App.chats.get(i.getStringExtra("key"));
        if (c == null) {
            finish();
            return;
        }
        LinearLayout page = box(true);
        page.setBackgroundColor(BG);

        LinearLayout head = box(false);
        head.setPadding(dp(8), dp(8), dp(16), dp(8));
        head.addView(icon(R.drawable.ic_back, R.string.back, v -> finish()), lp(dp(48), dp(48)));
        TextView name = bold(c.name, 19, INK);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams p = fill();
        p.setMarginStart(dp(4));
        p.setMarginEnd(dp(12));
        head.addView(name, p);
        tone = box(false);
        head.addView(tone);
        page.addView(head);

        list = box(true);
        list.setPadding(dp(16), dp(8), dp(16), dp(16));
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        list.setGravity(Gravity.BOTTOM);
        scroll.addView(list);
        LinearLayout.LayoutParams s = lp(-1, 0);
        s.weight = 1;
        page.addView(scroll, s);

        bottom = box(true);
        bottom.setPadding(dp(16), dp(14), dp(16), dp(14));
        bottom.setBackgroundColor(CARD);
        page.addView(bottom);
        insets(page);
        setContentView(page);
        tones();
        messages();
        compose();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (c == null) return;
        App.chats.open = c.key;
        App.chats.changed = this::messages;
        getSystemService(NotificationManager.class).cancel(c.key, 1);
        messages();
    }

    @Override
    protected void onPause() {
        super.onPause();
        App.chats.open = null;
        App.chats.changed = null;
    }

    // ---------- Sie / du ----------

    private void tones() {
        tone.removeAllViews();
        tone.setBackground(shape(CARD2, 12));
        boolean de = App.translator.theirs().equals("de");
        tone.addView(toneButton(de ? "Sie" : getString(R.string.formal), true));
        tone.addView(toneButton(de ? "du" : getString(R.string.informal), false));
    }

    private View toneButton(String s, boolean formal) {
        boolean on = c.formal == formal;
        TextView t = bold(s, 15, on ? ON_GOLD : MUTED);
        t.setGravity(Gravity.CENTER);
        t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        t.setMinWidth(dp(52));
        t.setMinHeight(dp(44));
        t.setPadding(dp(12), 0, dp(12), 0);
        t.setSelected(on);
        t.setBackground(press(on ? GOLD : 0x00000000, 12));
        t.setOnClickListener(v -> {
            if (c.formal == formal) return;
            c.formal = formal;
            App.chats.changed();
            tones();
            if (theirs != null) translate(original);   // පෙන්නන එකත් අලුත් වෙන්න ඕන
        });
        return t;
    }

    // ---------- messages ----------

    private void messages() {
        list.removeAllViews();
        for (Chat.Msg m : c.msgs) {
            LinearLayout b = box(true);
            b.setPadding(dp(14), dp(10), dp(14), dp(10));
            b.setBackground(shape(m.mine ? CARD2 : CARD, 16));
            String main = m.reader != null ? m.reader : m.busy ? getString(R.string.translating) : null;
            if (main != null) b.addView(text(main, 17, m.reader == null ? MUTED : INK));
            TextView de = text(m.theirs, 14, GOLD);
            de.setTextIsSelectable(true);
            b.addView(de, row(main == null ? 0 : 6));
            if (m.reader == null && !m.busy) {
                if (m.fail != null) b.addView(text(getString(Translator.message(m.fail)), 14, RED), row(8));
                b.addView(button(R.string.retry, false, v -> {
                    App.chats.translateMissing(c, false);
                    messages();
                }), row(8));
            }
            LinearLayout.LayoutParams p = lp(-2, -2);
            p.topMargin = dp(8);
            p.gravity = m.mine ? Gravity.END : Gravity.START;
            if (m.mine) p.setMarginStart(dp(44));
            else p.setMarginEnd(dp(44));
            list.addView(b, p);
        }
        down();
    }

    private void down() { scroll.post(() -> scroll.scrollTo(0, list.getHeight())); }

    // ---------- reply ----------

    private void compose() {
        bottom.removeAllViews();
        input = new EditText(this);
        input.setText(typed);
        input.setSelection(typed.length());
        input.setHint(R.string.hint);
        input.setHintTextColor(MUTED);
        input.setTextColor(INK);
        input.setTextSize(17);
        input.setMaxLines(5);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setBackground(shape(CARD2, 14));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        bottom.addView(input, lp(-1, -2));
        Button go = button(R.string.translate_to, true, v -> {
            String t = input.getText().toString().trim();
            if (!t.isEmpty()) translate(t);
        });
        go.setText(getString(R.string.translate_to, Langs.name(App.translator.theirs(), locale())));
        bottom.addView(go, row(10));
    }

    private void translate(String text) {
        int my = ++turn;
        original = text;
        theirs = meaning = null;
        bottom.removeAllViews();
        bottom.addView(text(text, 16, INK));
        bottom.addView(text(getString(R.string.translating), 15, MUTED), row(8));
        bottom.addView(button(R.string.edit, false, v -> edit()), row(12));
        App.translator.toTheirs(text, c.formal, c.context(), (de, fail) -> {
            if (my != turn || isDestroyed()) return;
            if (de == null) {
                edit();
                toast(getString(Translator.message(fail)));
                return;
            }
            theirs = de;
            preview();
            App.translator.toReader(de, (back, f) -> {
                if (my != turn || isDestroyed()) return;
                meaning = back == null ? "" : back;
                preview();
            });
        });
    }

    private void preview() {
        bottom.removeAllViews();
        // දිග message එකක් වුණත් buttons පේන්න ඕන
        ScrollView s = new ScrollView(this) {
            @Override
            protected void onMeasure(int w, int h) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(
                        getResources().getDisplayMetrics().heightPixels * 2 / 5, View.MeasureSpec.AT_MOST));
            }
        };
        s.addView(draft(theirs, meaning));
        bottom.addView(s);
        LinearLayout r = box(false);
        r.addView(button(R.string.edit, false, v -> edit()), fill());
        LinearLayout.LayoutParams p = fill();
        p.setMarginStart(dp(10));
        Button go = meaning != null && meaning.isEmpty()
                ? button(R.string.retry, true, v -> translate(original))
                : button(R.string.send, true, v -> send());
        enable(go, meaning != null);   // තේරුම පෙන්නන්න කලින් යවන්න බෑ
        r.addView(go, p);
        bottom.addView(r, row(14));
        down();
    }

    private void edit() {
        turn++;
        typed = original == null ? "" : original;
        original = theirs = meaning = null;
        compose();
        input.requestFocus();
    }

    private void send() {
        if (theirs == null) return;
        String de = theirs, or = original;
        if (App.chats.send(c, de)) {
            c.outgoing(or, de, System.currentTimeMillis());
            App.chats.changed();
            toast(getString(R.string.sent));
            typed = "";
            original = theirs = meaning = null;
            turn++;
            compose();
            return;
        }
        // Reply link එක ඉකුත් වෙලා: WhatsApp එකේ chat එක තෝරලා යවන්න. ඇත්තටම ගියාද දන්නේ නැති නිසා history එකට දාන්නෑ.
        toast(getString(R.string.send_fallback, c.name));
        try {
            startActivity(new Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(c.pkg)
                    .putExtra(Intent.EXTRA_TEXT, de));
        } catch (ActivityNotFoundException e) {
            copy(de);
            toast(getString(R.string.no_whatsapp));
        }
    }
}
