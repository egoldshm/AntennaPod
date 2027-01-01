package de.danoeh.antennapod.storage.importexport;

import de.danoeh.antennapod.model.feed.ListeningSession;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.StringWriter;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class ListeningHistoryWriterTest {
    private static final List<ListeningSession> SESSIONS = Collections.singletonList(new ListeningSession(
            "1000000-7", "הסכת, \"יומי\"", "=1+1", "לימוד",
            1000000, 1600000, 600000, 900000, 0, 900000, 1800000, true));

    @Test
    public void testCsvEscaping() throws Exception {
        StringWriter writer = new StringWriter();
        ListeningHistoryWriter.writeCsv(SESSIONS, writer);
        String[] lines = writer.toString().split("\r\n");
        assertEquals(2, lines.length);
        assertTrue(lines[1].contains("\"הסכת, \"\"יומי\"\"\",\"'=1+1\",\"לימוד\",600,900,0,900,1800,true"));
        assertTrue(lines[0].startsWith("\uFEFFsession_id,"));
        assertTrue(lines[1].startsWith("1000000-7,"));
        assertEquals(lines[0].split(",").length, 13);
    }

    @Test
    public void testJson() throws Exception {
        StringWriter writer = new StringWriter();
        ListeningHistoryWriter.writeJson(SESSIONS, writer);
        JSONObject session = new JSONArray(writer.toString()).getJSONObject(0);
        assertEquals("הסכת, \"יומי\"", session.getString("podcast"));
        assertEquals(600, session.getInt("listened_seconds"));
        assertTrue(session.getBoolean("finished"));
    }
}
