package de.danoeh.antennapod.parser.transcript;

import de.danoeh.antennapod.model.feed.Transcript;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
public class HebrewTranscriptTest {
    private static final String FIRST = "שלום וברוכים הבאים לשיעור היומי.";
    private static final String SECOND = "היום נלמד על Podcasting 2.0, בפרק מס' 12.";

    @Test
    public void testVtt() {
        check(TranscriptParser.parse("\uFEFFWEBVTT\r\n\r\n1\r\n00:00:00.000 --> 00:00:06.000\r\n" + FIRST
                + "\r\n\r\n2\r\n00:00:06.000 --> 00:00:12.000\r\n" + SECOND + "\r\n", "text/vtt"));
    }

    @Test
    public void testSrt() {
        check(TranscriptParser.parse("\uFEFF1\r\n00:00:00,000 --> 00:00:06,000\r\n" + FIRST
                + "\r\n\r\n2\r\n00:00:06,000 --> 00:00:12,000\r\n" + SECOND + "\r\n", "application/x-subrip"));
    }

    @Test
    public void testJson() {
        check(TranscriptParser.parse("{\"version\":\"1.0.0\",\"segments\":["
                + "{\"startTime\":0,\"endTime\":6,\"body\":\"" + FIRST + "\"},"
                + "{\"startTime\":6,\"endTime\":12,\"body\":\"" + SECOND + "\"}]}", "application/json"));
    }

    private void check(Transcript transcript) {
        assertEquals(2, transcript.getSegmentCount());
        assertEquals(FIRST, transcript.getSegmentAt(0).getWords().trim());
        assertEquals(SECOND, transcript.getSegmentAt(1).getWords().trim());
        assertEquals(6000, transcript.getSegmentAt(1).getStartTime());
        assertEquals(0, transcript.findSegmentIndexBefore(3000));
        assertEquals(1, transcript.findSegmentIndexBefore(7000));
    }
}
