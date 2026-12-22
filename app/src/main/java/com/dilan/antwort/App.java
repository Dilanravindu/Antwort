package com.dilan.antwort;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;

public class App extends Application {
    static final String CHANNEL = "translated";
    static Chats chats;
    static Translator translator;

    @Override
    public void onCreate() {
        super.onCreate();
        translator = new Translator(this);
        chats = new Chats(this);
        // WhatsApp එකම සද්ද කරන නිසා අපේ එක සද්ද නැතුව
        NotificationChannel c = new NotificationChannel(CHANNEL, getString(R.string.channel),
                NotificationManager.IMPORTANCE_DEFAULT);
        c.setSound(null, null);
        c.enableVibration(false);
        getSystemService(NotificationManager.class).createNotificationChannel(c);
    }
}
