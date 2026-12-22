package com.whatsapp;

import android.app.RemoteInput;
import android.content.*;
import android.util.Log;

public class Reply extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Log.i("FAKEWA", "reply to=" + i.getStringExtra("to") + " text=" + RemoteInput.getResultsFromIntent(i).getCharSequence("txt"));
    }
}
