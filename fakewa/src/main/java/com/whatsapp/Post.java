package com.whatsapp;

import android.app.*;
import android.content.Intent;
import android.os.Bundle;
import java.util.*;

/** Test only: posts a chat notification with a direct-reply action. The whole history is re-sent each time, like the real app. */
public class Post extends Activity {
    static final Map<String, List<String>> HISTORY = new HashMap<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String from = getIntent().getStringExtra("from"), text = getIntent().getStringExtra("text");
        List<String> h = HISTORY.computeIfAbsent(from, k -> new ArrayList<>());
        h.add(text);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("m", "Messages", NotificationManager.IMPORTANCE_HIGH));
        Notification.MessagingStyle s = new Notification.MessagingStyle(new Person.Builder().setName("You").build());
        Person p = new Person.Builder().setName(from).build();
        for (int i = 0; i < h.size(); i++) s.addMessage(h.get(i), 1700000000000L + i * 1000, p);
        PendingIntent r = PendingIntent.getBroadcast(this, from.hashCode(), new Intent(this, Reply.class).putExtra("to", from),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        Notification.Action a = new Notification.Action.Builder(null, "Reply", r)
                .addRemoteInput(new RemoteInput.Builder("txt").setLabel("Reply").build()).build();
        nm.notify(from.hashCode(), new Notification.Builder(this, "m").setSmallIcon(android.R.drawable.sym_action_chat)
                .setContentTitle(from).setContentText(text).setStyle(s).addAction(a).build());
        finish();
    }
}
