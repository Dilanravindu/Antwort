package com.dilan.antwort;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Gemini API එකෙන් පරිවර්තනය. උත්තරේ හැමවෙලේම main thread එකට එනවා. */
class Translator {
    interface Done {
        /** text null නම් fail එකේ හේතුව තියෙනවා. */
        void on(String text, Prompts.Fail fail);
    }

    // වේගවත්ම එක මුලින්
    private static final String[] MODELS = {"gemini-3.5-flash-lite", "gemini-3.1-flash-lite", "gemini-3.6-flash"};
    private static final long PATIENCE = 3000, LIMIT = 20000;
    private final Map<String, Long> resting = new ConcurrentHashMap<>();
    /** අන්තිම පරිවර්තනයට ගිය වෙලාව (Settings එකේ පෙන්නනවා). */
    volatile String last;

    private final SharedPreferences prefs;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final Handler main = new Handler(Looper.getMainLooper());

    Translator(Context c) {
        prefs = Langs.prefs(c);
        // Build 3 සහ පරණ ඒවා: සිංහල/English තේරීම එහෙමම තියාගන්නවා
        if (!prefs.contains("my") && (hasKey() || prefs.contains("sinhala"))) {
            setMine(prefs.getBoolean("sinhala", true) ? "si" : "en");
        }
    }

    boolean hasKey() { return !key().isEmpty(); }
    private String key() { return prefs.getString("key", ""); }
    void setKey(String k) { prefs.edit().putString("key", k.trim()).apply(); }
    /** මගේ භාෂාව: තාම තෝරලා නැත්නම් phone එකේ එක. */
    String mine() { return prefs.getString("my", Langs.phone()); }
    boolean picked() { return prefs.contains("my"); }
    void setMine(String c) { prefs.edit().putString("my", c).apply(); }
    String theirs() { return prefs.getString("their", "de"); }
    void setTheirs(String c) { prefs.edit().putString("their", c).apply(); }

    void toTheirs(String text, boolean formal, List<String> context, Done d) {
        ask(key(), Prompts.toTheirs(Langs.english(mine()), Langs.english(theirs()), formal), Prompts.wrap(text, context), d);
    }

    /** ආපු message එකට, සහ අපේ reply එකේ තේරුම check කරන්න. පරිවර්තනය විතරයි යවන්නේ: මුල් එක දුන්නොත් වැරදි හැංගෙනවා. */
    void toReader(String text, Done d) {
        ask(key(), Prompts.toReader(Langs.english(mine())), Prompts.wrap(text, null), d);
    }

    void check(String key, Done d) {
        ask(key.trim(), Prompts.toReader("English"), Prompts.wrap("Guten Morgen", null), d);
    }

    private static class ApiError extends IOException {
        final Prompts.Fail fail;
        ApiError(Prompts.Fail f) { fail = f; }
    }

    private void ask(String key, String system, String user, Done d) {
        if (key.isEmpty()) {
            main.post(() -> d.on(null, Prompts.Fail.KEY));
            return;
        }
        pool.execute(() -> {
            long t0 = SystemClock.elapsedRealtime();
            List<Throwable> errors = new CopyOnWriteArrayList<>();
            String out = null;
            try {
                String body = Prompts.body(system, user);
                List<String> order = order();
                List<Callable<String[]>> tries = new ArrayList<>();
                for (String m : order) tries.add(() -> call(m, key, body));
                String[] win = Race.run(tries, PATIENCE, LIMIT, pool, errors);
                if (win != null) {
                    out = win[1];
                    // පරක්කු වුණ එක ටික වෙලාවක් අන්තිමට: ඊළඟ message එකට ආයෙත් බලන් ඉන්න ඕන නෑ
                    for (String m : order) {
                        if (m.equals(win[0])) break;
                        rest(m, 120);
                    }
                    last = String.format(Locale.US, "%.1f s (%s)", (SystemClock.elapsedRealtime() - t0) / 1000f, win[0]);
                }
            } catch (Exception e) {
                errors.add(e);
            }
            String o = out;
            Prompts.Fail f = worst(errors);
            main.post(() -> d.on(o, o == null ? f : null));
        });
    }

    private String[] call(String model, String key, String body) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(BuildConfig.API + model + ":generateContent").openConnection();
        h.setRequestMethod("POST");
        h.setConnectTimeout(8000);
        h.setReadTimeout((int) LIMIT);
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        h.setRequestProperty("x-goog-api-key", key);
        h.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
        int code = h.getResponseCode();
        // disconnect() කරන්නෑ: එකම connection එක ඊළඟ එකටත් ගන්න පුළුවන්, ඒක වේගවත්
        String r = read(code < 400 ? h.getInputStream() : h.getErrorStream());
        if (code == 200) {
            String a = Prompts.answer(r);
            if (a == null) throw new ApiError(Prompts.Fail.OTHER);
            return new String[]{model, a};
        }
        if (code == 404) rest(model, 24 * 3600);
        else if (code == 429 || code >= 500) rest(model, 120);
        throw new ApiError(Prompts.fail(code, r));
    }

    private void rest(String model, int seconds) {
        resting.merge(model, SystemClock.elapsedRealtime() + seconds * 1000L, Math::max);
    }

    private List<String> order() {
        long now = SystemClock.elapsedRealtime();
        List<String> ok = new ArrayList<>(), tired = new ArrayList<>();
        for (String m : MODELS) (resting.getOrDefault(m, 0L) > now ? tired : ok).add(m);
        ok.addAll(tired);
        return ok;
    }

    private static Prompts.Fail worst(List<Throwable> errors) {
        Prompts.Fail f = errors.isEmpty() ? Prompts.Fail.NET : Prompts.Fail.OTHER;   // හිස් = කාලය ඉවරයි
        for (Throwable e : errors) {
            Prompts.Fail x = e instanceof ApiError ? ((ApiError) e).fail
                    : e instanceof IOException ? Prompts.Fail.NET : Prompts.Fail.OTHER;
            if (x == Prompts.Fail.KEY) return x;
            if (x == Prompts.Fail.QUOTA || (x == Prompts.Fail.NET && f == Prompts.Fail.OTHER)) f = x;
        }
        return f;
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
