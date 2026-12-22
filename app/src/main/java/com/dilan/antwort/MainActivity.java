package com.dilan.antwort;

import android.Manifest;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.List;
import java.util.function.Consumer;

public class MainActivity extends Base {
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = box(true);
        root.setPadding(dp(20), dp(20), dp(20), dp(32));
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(BG);
        s.addView(root);
        insets(s);
        setContentView(s);
    }

    @Override
    protected void onResume() {
        super.onResume();
        App.chats.changed = this::draw;
        draw();   // Settings වලින් ආපහු එද්දී steps අලුත් වෙන්න
    }

    @Override
    protected void onPause() {
        super.onPause();
        App.chats.changed = null;
    }

    private boolean access() {
        return getSystemService(NotificationManager.class)
                .isNotificationListenerAccessGranted(new ComponentName(this, Listener.class));
    }

    private boolean notifications() {
        return Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void draw() {
        root.removeAllViews();
        root.addView(bold(getString(R.string.app_name), 30, INK));
        root.addView(text(getString(R.string.tagline), 15, MUTED), row(2));

        boolean key = App.translator.hasKey(), access = access(), notif = notifications();
        boolean lang = App.translator.picked();
        if (!lang || !key || !access || !notif) {
            root.addView(bold(getString(R.string.setup), 17, INK), row(28));
            step(lang, R.string.step_lang, R.string.step_lang_sub, v -> pickMine());
            step(key, R.string.step_key, R.string.step_key_sub, v -> askKey());
            step(access, R.string.step_access, R.string.step_access_sub, v -> openAccess());
            if (!access && Build.VERSION.SDK_INT >= 33) {
                root.addView(text(getString(R.string.restricted), 14, MUTED), row(12));
                root.addView(button(R.string.open_info, false, v -> open(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))), row(10));
            }
            step(notif, R.string.step_notify, R.string.step_notify_sub, v -> askNotifications());
        }

        root.addView(bold(getString(R.string.chats), 17, INK), row(32));
        List<Chat> l = App.chats.sorted();
        if (l.isEmpty()) root.addView(text(getString(R.string.chats_empty), 15, MUTED), row(8));
        for (Chat c : l) chat(c);

        root.addView(bold(getString(R.string.settings), 17, INK), row(32));
        setting(R.string.my_lang, Langs.own(App.translator.mine()), v -> pickMine());
        setting(R.string.their_lang, Langs.label(App.translator.theirs(), locale()), v -> pick(R.string.their_lang,
                Langs.sorted("de", locale()), App.translator.theirs(), c -> {
                    App.translator.setTheirs(c);
                    draw();
                }));
        String ui = Langs.prefs(this).getString("ui", "");
        setting(R.string.app_lang, ui.isEmpty() ? getString(R.string.lang_system) : Langs.own(ui), v -> pickUi(ui));
        if (key) root.addView(button(R.string.change_key, false, v -> askKey()), row(12));
        if (App.translator.last != null) {
            root.addView(text(getString(R.string.last_time, App.translator.last), 14, MUTED), row(12));
        }
    }

    private void setting(int title, String value, View.OnClickListener l) {
        LinearLayout r = box(true);
        r.setPadding(dp(16), dp(12), dp(16), dp(12));
        r.setBackground(press(CARD, 14));
        r.addView(text(getString(title), 14, MUTED));
        r.addView(text(value, 17, INK), row(2));
        r.setOnClickListener(l);
        root.addView(r, row(10));
    }

    private void pickMine() {
        pick(R.string.my_lang, Langs.sorted(Langs.phone(), locale()), App.translator.mine(), c -> {
            App.translator.setMine(c);
            draw();
        });
    }

    private void pick(int title, List<String> codes, String now, Consumer<String> done) {
        String[] names = new String[codes.size()];
        for (int i = 0; i < names.length; i++) names[i] = Langs.label(codes.get(i), locale());
        AlertDialog a = new AlertDialog.Builder(this).setTitle(title)
                .setSingleChoiceItems(names, codes.indexOf(now), (d, i) -> {
                    d.dismiss();
                    done.accept(codes.get(i));
                })
                .setNegativeButton(R.string.cancel, null).show();
        a.getListView().setFastScrollEnabled(true);   // භාෂා 60කට වඩා
    }

    private void pickUi(String now) {
        String[] names = new String[Langs.UI.length + 1];
        names[0] = getString(R.string.lang_system);
        int at = 0;
        for (int i = 0; i < Langs.UI.length; i++) {
            names[i + 1] = Langs.own(Langs.UI[i]);
            if (Langs.UI[i].equals(now)) at = i + 1;
        }
        new AlertDialog.Builder(this).setTitle(R.string.app_lang)
                .setSingleChoiceItems(names, at, (d, i) -> {
                    d.dismiss();
                    Langs.prefs(this).edit().putString("ui", i == 0 ? "" : Langs.UI[i - 1]).apply();
                    recreate();
                })
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void step(boolean done, int title, int sub, View.OnClickListener l) {
        LinearLayout r = box(false);
        r.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout t = box(true);
        t.addView(bold(getString(title), 16, done ? MUTED : INK));
        if (!done) t.addView(text(getString(sub), 14, MUTED), row(2));
        r.addView(t, fill());
        if (done) {
            ImageView i = new ImageView(this);
            i.setImageResource(R.drawable.ic_check);
            i.setColorFilter(GOLD);
            r.addView(i, lp(dp(24), dp(24)));
            r.setBackground(shape(CARD, 14));
        } else {
            r.setBackground(press(CARD2, 14));
            r.setOnClickListener(l);
        }
        root.addView(r, row(10));
    }

    private void chat(Chat c) {
        LinearLayout r = box(false);
        r.setPadding(dp(16), dp(12), dp(12), dp(12));
        r.setBackground(press(CARD, 14));
        LinearLayout t = box(true);
        t.addView(line(bold(c.name, 17, INK)));
        Chat.Msg m = c.msgs.isEmpty() ? null : c.msgs.get(c.msgs.size() - 1);
        String sub = !c.on ? getString(R.string.chat_off) : m == null ? getString(R.string.chat_wait)
                : m.reader != null ? m.reader : m.theirs;
        t.addView(line(text(sub, 14, MUTED)), row(2));
        r.addView(t, fill());
        Switch s = new Switch(this);
        s.setChecked(c.on);
        s.setContentDescription(c.name);
        s.setOnClickListener(v -> {
            s.setChecked(c.on);   // ඇත්තටම on වුණාම විතරයි පේන්නේ
            if (c.on) App.chats.turn(c, false);
            else confirmOn(c);
        });
        LinearLayout.LayoutParams p = lp(-2, dp(48));
        p.setMarginStart(dp(12));
        r.addView(s, p);
        r.setOnClickListener(v -> {
            if (c.on) startActivity(new Intent(this, ChatActivity.class).putExtra("key", c.key));
            else confirmOn(c);
        });
        r.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this).setTitle(getString(R.string.forget_title, c.name))
                    .setMessage(R.string.forget_body)
                    .setPositiveButton(R.string.forget, (d, w) -> App.chats.remove(c))
                    .setNegativeButton(R.string.cancel, null).show();
            return true;
        });
        root.addView(r, row(10));
    }

    private static TextView line(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private void confirmOn(Chat c) {
        new AlertDialog.Builder(this).setTitle(getString(R.string.turn_on_title, c.name))
                .setMessage(R.string.turn_on_body)
                .setPositiveButton(R.string.turn_on, (d, w) -> App.chats.turn(c, true))
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void askKey() {
        LinearLayout v = box(true);
        v.setPadding(dp(24), dp(8), dp(24), 0);
        v.addView(text(getString(R.string.key_body), 15, INK));
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setHint("API key");
        v.addView(e, row(12));
        TextView status = text("", 14, MUTED);
        v.addView(status, row(4));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(R.string.key_title).setView(v)
                .setPositiveButton(R.string.save, null)
                .setNeutralButton(R.string.key_get, null)
                .setNegativeButton(R.string.cancel, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b ->
                open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))));
        View save = d.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setOnClickListener(b -> {
            String k = e.getText().toString().trim();
            if (k.isEmpty()) return;
            enable(save, false);
            status.setTextColor(MUTED);
            status.setText(R.string.key_checking);
            App.translator.check(k, (text, fail) -> {
                if (isDestroyed() || !d.isShowing()) return;
                enable(save, true);
                // limit එකට ගිහින් නම් key එක හරි: save කරනවා
                if (text == null && fail != Prompts.Fail.QUOTA) {
                    status.setTextColor(RED);
                    status.setText(Translator.message(fail));
                    return;
                }
                App.translator.setKey(k);
                toast(getString(R.string.key_ok));
                d.dismiss();
                draw();
            });
        });
    }

    private void openAccess() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 30) {
            i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    new ComponentName(this, Listener.class).flattenToString());
            try {
                startActivity(i);
                return;
            } catch (ActivityNotFoundException e) {
                // සමහර phones වල මේ screen එක නෑ
            }
        }
        open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }

    private void askNotifications() {
        if (Build.VERSION.SDK_INT < 33) return;
        android.content.SharedPreferences p = getSharedPreferences("app", MODE_PRIVATE);
        // එක පාරක් "Don't allow" කළොත් system එක ආයෙත් අහන්නෑ: Settings අරිනවා
        if (p.getBoolean("askedNotif", false) && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            return;
        }
        p.edit().putBoolean("askedNotif", true).apply();
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast(getString(R.string.err_other));
        }
    }
}
