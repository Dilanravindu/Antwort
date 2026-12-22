package com.dilan.antwort;

import static org.junit.Assert.*;

import java.util.Arrays;
import org.json.JSONObject;
import org.junit.Test;

public class LogicTest {
    @Test public void titles() {
        assertEquals("Chef", Prompts.cleanTitle("Chef (3 messages)"));
        assertEquals("Team", Prompts.cleanTitle("Team (2 Nachrichten): Anna"));
        assertEquals("Anna (Arbeit)", Prompts.cleanTitle("Anna (Arbeit)"));
        assertEquals("", Prompts.cleanTitle(null));
    }

    @Test public void bodyKeepsSinhalaAndQuotes() throws Exception {
        String t = "මම \"හෙට\" එනවා\n8ට";
        JSONObject o = new JSONObject(Prompts.body(Prompts.toTheirs("Sinhala", "German", true), Prompts.wrap(t, Arrays.asList("Them: Hallo"))));
        String sent = o.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text");
        assertTrue(sent.contains(t));
        assertTrue(sent.contains("Them: Hallo"));
        assertTrue(Prompts.toTheirs("Sinhala", "German", true).contains("Sie"));
        assertTrue(Prompts.toTheirs("Sinhala", "German", false).contains("du/dir"));
        String tr = Prompts.toTheirs("Ukrainian", "Turkish", true);
        assertTrue(tr.contains("Turkish") && tr.contains("Ukrainian") && !tr.contains("Sie") && !tr.contains("German"));
    }

    @Test public void answers() throws Exception {
        assertEquals("Ja, gern.", Prompts.answer("{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{\"parts\":["
                + "{\"text\":\"hmm\",\"thought\":true},{\"text\":\" Ja, \"},{\"text\":\"gern.\\n\"}]}}]}"));
        assertNull(Prompts.answer("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}"));
        assertNull(Prompts.answer("{\"candidates\":[{\"finishReason\":\"MAX_TOKENS\",\"content\":{\"parts\":[{\"text\":\"Ja\"}]}}]}"));
    }

    @Test public void failures() {
        assertEquals(Prompts.Fail.KEY, Prompts.fail(400, "{\"reason\": \"API_KEY_INVALID\"}"));
        assertEquals(Prompts.Fail.QUOTA, Prompts.fail(429, ""));
        assertEquals(Prompts.Fail.OTHER, Prompts.fail(500, null));
    }

    @Test public void repeatedNotificationsAreNotNewMessages() throws Exception {
        Chat c = new Chat();
        c.key = "k"; c.name = "Chef"; c.pkg = "com.whatsapp"; c.on = true;
        assertNotNull(c.incoming(1000, "Können Sie morgen kommen?"));
        assertNull(c.incoming(1000, "Können Sie morgen kommen?"));
        assertNotNull(c.incoming(1000, "Um 8 Uhr"));   // එකම තත්පරේ messages දෙකක්
        c.outgoing("ඔව්", "Ja, ich komme.", 2000);
        Chat d = Chat.from(new JSONObject(c.json().toString()));
        assertEquals(3, d.msgs.size());
        assertNull(d.incoming(1000, "Um 8 Uhr"));       // app එක restart වුණාටත් පස්සේ
        assertNull(d.msgs.get(0).reader);
        assertEquals("Me: Ja, ich komme.", d.context().get(2));
    }

    @Test public void offChatsAreNeverSaved() throws Exception {
        Chat c = new Chat();
        c.key = "k"; c.name = "Mama"; c.pkg = "com.whatsapp";
        c.incoming(1, "private");
        assertFalse(c.json().toString().contains("private"));
    }

    private static java.util.concurrent.Callable<String> after(long ms, String v) {
        return () -> {
            Thread.sleep(ms);
            if (v == null) throw new java.io.IOException("x");
            return v;
        };
    }

    private static String race(long patience, long limit, java.util.List<Throwable> errors, java.util.List<java.util.concurrent.Callable<String>> t) throws Exception {
        java.util.concurrent.ExecutorService p = java.util.concurrent.Executors.newCachedThreadPool();
        try { return Race.run(t, patience, limit, p, errors); } finally { p.shutdownNow(); }
    }

    @Test(timeout = 5000) public void slowOrFailingModelDoesNotHoldUpTheAnswer() throws Exception {
        java.util.List<Throwable> e = new java.util.ArrayList<>();
        assertEquals("a", race(300, 3000, e, Arrays.asList(after(10, "a"), after(0, "b"))));
        assertEquals("b", race(100, 60000, e, Arrays.asList(after(30000, "a"), after(10, "b"))));
        assertTrue(e.isEmpty());
        assertEquals("b", race(60000, 60000, e, Arrays.asList(after(10, null), after(10, "b"))));   // වැරදුනොත් බලන් ඉන්නෑ
        assertEquals(1, e.size());
        assertNull(race(50, 60000, e, Arrays.asList(after(10, null), after(10, null))));
        assertNull(race(50, 200, e, Arrays.asList(after(30000, "a"))));
    }
}
