package com.dilan.antwort;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** එක WhatsApp chat එකක්. Android නැතුව test කරන්න පුළුවන්. */
class Chat {
    static final int KEEP = 60;

    static class Msg {
        boolean mine;
        String theirs;      // එහා කෙනා දකින එක
        String reader;      // Dilan කියවන / ලියපු එක (null = තාම නෑ)
        long time;
        boolean busy;       // save කරන්නෑ
        Prompts.Fail fail;  // save කරන්නෑ
    }

    String key, name, pkg;
    boolean on, formal = true;
    long last;
    /** On නම් save වෙනවා. Off නම් memory එකේ විතරයි, phone එකේ ලියන්නෙත් යවන්නෙත් නෑ. */
    final List<Msg> msgs = new ArrayList<>();
    private final List<String> seen = new ArrayList<>();

    /** Notification එක update වෙන හැම වෙලේම පරණ messages ආයෙත් එනවා: අලුත් ඒවා විතරක් ගන්නවා. */
    Msg incoming(long time, String text) {
        if (text == null || text.trim().isEmpty()) return null;
        String id = time + ":" + text.hashCode();
        if (seen.contains(id)) return null;
        seen.add(id);
        while (seen.size() > KEEP) seen.remove(0);
        Msg m = new Msg();
        m.theirs = text.trim();
        m.time = time;
        add(m);
        return m;
    }

    void outgoing(String original, String theirs, long time) {
        Msg m = new Msg();
        m.mine = true;
        m.theirs = theirs;
        m.reader = original;
        m.time = time;
        add(m);
    }

    private void add(Msg m) {
        msgs.add(m);
        while (msgs.size() > KEEP) msgs.remove(0);
        last = Math.max(last, m.time);
    }

    /** අන්තිම messages 4: "ඒක", "හෙට" වගේ දේවල් තේරෙන්න. */
    List<String> context() {
        List<String> c = new ArrayList<>();
        for (Msg m : msgs.subList(Math.max(0, msgs.size() - 4), msgs.size())) {
            c.add((m.mine ? "Me: " : "Them: ") + m.theirs);
        }
        return c;
    }

    JSONObject json() throws JSONException {
        JSONArray a = new JSONArray();
        if (on) for (Msg m : msgs) {
            JSONObject o = new JSONObject().put("mine", m.mine).put("de", m.theirs).put("t", m.time);
            if (m.reader != null) o.put("rd", m.reader);
            a.put(o);
        }
        JSONArray s = new JSONArray();
        if (on) for (String x : seen) s.put(x);
        return new JSONObject().put("key", key).put("name", name).put("pkg", pkg).put("on", on)
                .put("formal", formal).put("last", last).put("msgs", a).put("seen", s);
    }

    static Chat from(JSONObject o) throws JSONException {
        Chat c = new Chat();
        c.key = o.getString("key");
        c.name = o.getString("name");
        c.pkg = o.getString("pkg");
        c.on = o.getBoolean("on");
        c.formal = o.optBoolean("formal", true);
        c.last = o.optLong("last");
        JSONArray a = o.getJSONArray("msgs");
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.getJSONObject(i);
            Msg m = new Msg();
            m.mine = j.getBoolean("mine");
            m.theirs = j.getString("de");
            m.reader = j.has("rd") ? j.getString("rd") : null;
            m.time = j.getLong("t");
            c.msgs.add(m);
        }
        JSONArray s = o.getJSONArray("seen");
        for (int i = 0; i < s.length(); i++) c.seen.add(s.getString(i));
        return c;
    }
}
