package com.dilan.antwort;

import android.app.Notification;
import android.app.Person;
import android.app.RemoteInput;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.List;

/** WhatsApp notifications විතරක් කියවනවා. අනිත් apps වල ඒවා බලන්නෙත් නෑ. */
public class Listener extends NotificationListenerService {
    @Override
    public void onListenerConnected() {
        try {
            StatusBarNotification[] now = getActiveNotifications();
            if (now != null) for (StatusBarNotification s : now) read(s);
        } catch (RuntimeException e) {
            // system එක තාම ලෑස්ති නෑ: ඊළඟ message එකෙන් එනවා
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification s) { read(s); }

    private void read(StatusBarNotification s) {
        String pkg = s.getPackageName();
        if (!pkg.equals("com.whatsapp") && !pkg.equals("com.whatsapp.w4b")) return;
        Notification n = s.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Notification.Action reply = replyAction(n);
        if (reply == null) return;   // calls, backup, "WhatsApp Web" වගේ ඒවා
        Bundle x = n.extras;
        CharSequence title = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
        if (title == null) title = x.getCharSequence(Notification.EXTRA_TITLE);
        String name = Prompts.cleanTitle(title == null ? null : title.toString());
        if (name.isEmpty()) return;

        String id = n.getShortcutId() != null ? n.getShortcutId() : name;
        Chat c = App.chats.chat(pkg + "|" + id, name, pkg);
        App.chats.reply(c, reply);
        boolean fresh = false;
        Parcelable[] raw = x.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (raw != null && raw.length > 0) {
            boolean group = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION);
            Person me = x.getParcelable(Notification.EXTRA_MESSAGING_PERSON);
            List<Notification.MessagingStyle.Message> l =
                    Notification.MessagingStyle.Message.getMessagesFromBundleArray(raw);
            for (Notification.MessagingStyle.Message m : l) {
                Person p = m.getSenderPerson();
                if (p == null || p.equals(me) || m.getText() == null) continue;   // මම යවපු ඒවා
                String t = m.getText().toString();
                if (group && p.getName() != null) t = p.getName() + ": " + t;
                fresh |= c.incoming(m.getTimestamp(), t) != null;
            }
        } else {
            CharSequence t = x.getCharSequence(Notification.EXTRA_TEXT);
            if (t != null) fresh = c.incoming(n.when, t.toString()) != null;
        }
        if (!fresh) return;
        if (c.on) App.chats.translateMissing(c, true);
        App.chats.changed();
    }

    private static Notification.Action replyAction(Notification n) {
        if (n.actions == null) return null;
        for (Notification.Action a : n.actions) {
            if (a.getRemoteInputs() == null) continue;
            for (RemoteInput r : a.getRemoteInputs()) if (r.getAllowFreeFormInput()) return a;
        }
        return null;
    }
}
