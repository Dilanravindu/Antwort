package com.dilan.antwort;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Gemini API එකෙන් පරිවර්තනය. උත්තරේ හැමවෙලේම main thread එකට එනවා. */
class Translator {
    interface Done {
        /** text null නම් fail එකේ හේතුව තියෙනවා. */
        void on(String text, Prompts.Fail fail);
    }

    // පළවෙනි එක බැරි වුණොත් (limit / අයින් කරලා) ඊළඟ එක
    private static final String[] MODELS = {"gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-3.1-flash-lite"};
    private static final String API = "https://generativelanguage.googleapis.com/v1beta/models/";

    private final SharedPreferences prefs;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());

    Translator(Context c) { prefs = c.getSharedPreferences("app", Context.MODE_PRIVATE); }

    boolean hasKey() { return !key().isEmpty(); }
    private String key() { return prefs.getString("key", ""); }
    void setKey(String k) { prefs.edit().putString("key", k.trim()).apply(); }
    boolean sinhala() { return prefs.getBoolean("sinhala", true); }
    void setSinhala(boolean v) { prefs.edit().putBoolean("sinhala", v).apply(); }

    void toGerman(String text, boolean formal, List<String> context, Done d) {
        ask(key(), Prompts.toGerman(formal), Prompts.wrap(text, context), d);
    }

    /** ආපු message එකට, සහ අපේ German එකේ තේරුම check කරන්න. German එක විතරයි යවන්නේ: මුල් එක දුන්නොත් වැරදි හැංගෙනවා. */
    void toReader(String text, Done d) {
        ask(key(), Prompts.toReader(sinhala()), Prompts.wrap(text, null), d);
    }

    void check(String key, Done d) {
        ask(key.trim(), Prompts.toReader(false), Prompts.wrap("Guten Morgen", null), d);
    }

    private void ask(String key, String system, String user, Done d) {
        if (key.isEmpty()) {
            main.post(() -> d.on(null, Prompts.Fail.KEY));
            return;
        }
        pool.execute(() -> {
            String out = null;
            Prompts.Fail fail = Prompts.Fail.OTHER;
            try {
                String body = Prompts.body(system, user);
                for (String m : MODELS) {
                    HttpURLConnection h = (HttpURLConnection) new URL(API + m + ":generateContent").openConnection();
                    try {
                        h.setRequestMethod("POST");
                        h.setConnectTimeout(12000);
                        h.setReadTimeout(40000);
                        h.setDoOutput(true);
                        h.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                        h.setRequestProperty("x-goog-api-key", key);
                        h.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
                        int code = h.getResponseCode();
                        String r = read(code < 400 ? h.getInputStream() : h.getErrorStream());
                        if (code == 200) {
                            out = Prompts.answer(r);
                            break;
                        }
                        Prompts.Fail f = Prompts.fail(code, r);
                        if (fail != Prompts.Fail.QUOTA) fail = f;
                        if (!Prompts.tryNext(code)) break;
                    } finally {
                        h.disconnect();
                    }
                }
            } catch (IOException e) {
                fail = Prompts.Fail.NET;
            } catch (Exception e) {
                fail = Prompts.Fail.OTHER;
            }
            String o = out;
            Prompts.Fail f = fail;
            main.post(() -> d.on(o, o == null ? f : null));
        });
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream i = in) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = i.read(buf)) > 0; ) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    static int message(Prompts.Fail f) {
        switch (f) {
            case KEY: return R.string.err_key;
            case NET: return R.string.err_net;
            case QUOTA: return R.string.err_quota;
            default: return R.string.err_other;
        }
    }
}
