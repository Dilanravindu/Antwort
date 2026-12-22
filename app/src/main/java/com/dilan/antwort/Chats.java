package com.dilan.antwort;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;

/** Chats ඔක්කොම. Main thread එකෙන් විතරයි පාවිච්චි කරන්නේ. */
class Chats {
    private final Context app;
    private final AtomicFile file;
    private final List<Chat> all = new ArrayList<>();
    /** WhatsApp දුන්න reply button එක. Save කරන්න බෑ: process එක මැරුණොත් Listener ආයෙත් ගන්නවා. */
    private final Map<String, Notification.Action> replies = new HashMap<>();
    /** දැන් screen එකේ තියෙන chat එක: ඒකට notification එපා. */
    String open;
    Runnable changed;

    Chats(Context c) {
        app = c;
        file = new AtomicFile(new File(c.getFilesDir(), "chats.json"));
        try {
            JSONArray a = new JSONArray(new String(file.readFully(), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) all.add(Chat.from(a.getJSONObject(i)));
        } catch (Exception e) {
            // පළවෙනි වතාව
        }
    }

    Chat get(String key) {
        for (Chat c : all) if (c.key.equals(key)) return c;
        return null;
    }

    /** අලුත්ම chat එක උඩින්. */
    List<Chat> sorted() {
        List<Chat> l = new ArrayList<>(all);
        l.sort((a, b) -> a.on != b.on ? (a.on ? -1 : 1) : Long.compare(b.last, a.last));
        return l;
    }

    Chat chat(String key, String name, String pkg) {
        Chat c = get(key);
        if (c == null) {
            c = new Chat();
            c.key = key;
            c.pkg = pkg;
            all.add(c);
        }
        c.name = name;
        return c;
    }

    void reply(Chat c, Notification.Action a) { replies.put(c.key, a); }

    void turn(Chat c, boolean on) {
        c.on = on;
        if (on) translateMissing(c, false);
        changed();
    }

    void remove(Chat c) {
        all.remove(c);
        replies.remove(c.key);
        app.getSystemService(NotificationManager.class).cancel(c.key, 1);
        changed();
    }

    void translateMissing(Chat c, boolean notify) {
        for (Chat.Msg m : new ArrayList<>(c.msgs)) if (!m.mine && m.reader == null && !m.busy) translate(c, m, notify);
    }

    private void translate(Chat c, Chat.Msg m, boolean notify) {
        m.busy = true;
        m.fail = null;
        App.translator.toReader(m.german, (text, fail) -> {
            m.busy = false;
            m.reader = text;
            m.fail = fail;
            // පරිවර්තනය බැරි වුණත් message එකක් ආව බව කියනවා
            if (notify && c.on && !c.key.equals(open)) notifyUser(c, text != null ? text : m.german);
            changed();
        });
    }

    void changed() {
        JSONArray a = new JSONArray();
        FileOutputStream o = null;
        try {
            for (Chat c : all) a.put(c.json());
            o = file.startWrite();
            o.write(a.toString().getBytes(StandardCharsets.UTF_8));
            file.finishWrite(o);
        } catch (Exception e) {
            if (o != null) file.failWrite(o);
        }
        if (changed != null) changed.run();
    }

    private void notifyUser(Chat c, String text) {
        Intent i = new Intent(app, ChatActivity.class).putExtra("key", c.key)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent p = PendingIntent.getActivity(app, c.key.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(app, App.CHANNEL)
                .setSmallIcon(R.drawable.ic_reply)
                .setColor(app.getColor(R.color.gold))
                .setContentTitle(c.name)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(p)
                .setAutoCancel(true)
                .build();
        app.getSystemService(NotificationManager.class).notify(c.key, 1, n);
    }

    /** WhatsApp notification එකේ Reply button එක හරහා යවනවා. false = link එක නෑ / ඉකුත් වෙලා. */
    boolean send(Chat c, String german) {
        Notification.Action a = replies.get(c.key);
        if (a == null || a.getRemoteInputs() == null) return false;
        Intent i = new Intent();
        Bundle b = new Bundle();
        for (RemoteInput r : a.getRemoteInputs()) if (r.getAllowFreeFormInput()) b.putCharSequence(r.getResultKey(), german);
        RemoteInput.addResultsToIntent(a.getRemoteInputs(), i, b);
        RemoteInput.setResultsSource(i, RemoteInput.SOURCE_FREE_FORM_INPUT);
        try {
            a.actionIntent.send(app, 0, i);
            return true;
        } catch (PendingIntent.CanceledException e) {
            replies.remove(c.key);
            return false;
        }
    }
}
