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
        JSONObject o = new JSONObject(Prompts.body(Prompts.toGerman(true), Prompts.wrap(t, Arrays.asList("Them: Hallo"))));
        String sent = o.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text");
        assertTrue(sent.contains(t));
        assertTrue(sent.contains("Them: Hallo"));
        assertTrue(Prompts.toGerman(true).contains("Sie"));
        assertTrue(Prompts.toGerman(false).contains("du/dir"));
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
        assertTrue(Prompts.tryNext(404));
        assertFalse(Prompts.tryNext(400));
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
}
