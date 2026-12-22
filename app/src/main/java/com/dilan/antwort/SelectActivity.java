package com.dilan.antwort;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** ඕනම app එකක type කරපු text එක select කරලා German කරනවා. වෙනස් කරන්න බැරි text එකක් නම් (ආපු එකක්) තේරුම පෙන්නනවා. */
public class SelectActivity extends Base {
    private LinearLayout card;
    private String text;
    private boolean readOnly;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        CharSequence t = getIntent().getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        readOnly = getIntent().getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false);
        text = t == null ? "" : t.toString().trim();
        if (text.isEmpty()) {
            finish();
            return;
        }
        card = box(true);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        ScrollView s = new ScrollView(this);
        s.setBackground(shape(CARD, 20));
        s.addView(card);
        setContentView(s);
        start();
    }

    private void start() {
        card.removeAllViews();
        card.addView(text(text, 16, INK));
        card.addView(text(getString(R.string.translating), 15, MUTED), row(8));
        if (readOnly) {
            App.translator.toReader(text, (r, fail) -> {
                if (isDestroyed()) return;
                if (r == null) {
                    failed(fail);
                    return;
                }
                card.removeAllViews();
                card.addView(text(r, 18, INK));
                card.addView(text(text, 14, GOLD), row(8));
                card.addView(button(R.string.copy, false, v -> copy(r)), row(16));
            });
            return;
        }
        // කාටද කියලා දන්නේ නැති නිසා ආරක්ෂිත එක: Sie
        App.translator.toTheirs(text, true, null, (de, fail) -> {
            if (isDestroyed()) return;
            if (de == null) {
                failed(fail);
                return;
            }
            show(de, null);
            App.translator.toReader(de, (back, f) -> {
                if (!isDestroyed()) show(de, back == null ? "" : back);
            });
        });
    }

    private void show(String de, String meaning) {
        card.removeAllViews();
        card.addView(draft(de, meaning));
        Button b = button(R.string.replace, true, v -> {
            setResult(RESULT_OK, new Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, de));
            finish();
        });
        enable(b, meaning != null);
        card.addView(b, row(16));
        card.addView(button(R.string.copy, false, v -> copy(de)), row(8));
    }

    private void failed(Prompts.Fail f) {
        card.removeAllViews();
        card.addView(text(getString(Translator.message(f)), 16, RED));
        card.addView(button(R.string.retry, true, v -> start()), row(16));
    }
}
