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

    @Test
    public void testJsonWithOneWordPerSegment() {
        Transcript transcript = TranscriptParser.parse("{\"version\":\"1.0.0\",\"segments\":["
                + word("SPEAKER_03", 0.034, 1.237, "ילדות") + "," + word("SPEAKER_03", 1.257, 1.398, "וילדים,") + ","
                + word("SPEAKER_03", 1.699, 3.062, "בתוכנית") + "," + word("SPEAKER_03", 3.082, 7.9, "של") + ","
                + word("SPEAKER_03", 7.9, 8, "") + "," + word("SPEAKER_11", 8, 9, "היום") + "]}", "application/json");
        assertEquals(2, transcript.getSegmentCount());
        assertEquals("ילדות וילדים, בתוכנית של", transcript.getSegmentAt(0).getWords().trim());
        assertEquals("SPEAKER_03", transcript.getSegmentAt(0).getSpeaker());
        assertEquals("היום", transcript.getSegmentAt(1).getWords().trim());
        assertEquals("SPEAKER_11", transcript.getSegmentAt(1).getSpeaker());
    }

    @Test
    public void testVttWithHebrewSpeakersAndOverlappingCues() {
        Transcript transcript = TranscriptParser.parse("WEBVTT\n\n"
                + "00:00:00.000 --> 00:00:04.000\nתמלול אוטומטי\n\n"
                + "00:00:00.000 --> 00:00:09.000\n<v קריינית>ברוכים הבאים\n\n"
                + "00:00:09.000 --> 00:00:13.000\n<v רן>שלום לכולם\n", "text/vtt");
        assertEquals(3, transcript.getSegmentCount());
        assertEquals("קריינית", transcript.getSegmentAt(1).getSpeaker());
        assertEquals("ברוכים הבאים", transcript.getSegmentAt(1).getWords());
        assertEquals("רן", transcript.getSegmentAt(2).getSpeaker());
        assertEquals(1, transcript.findSegmentIndexBefore(5000));
        assertEquals(2, transcript.findSegmentIndexBefore(10000));
    }

    @Test
    public void testVttWithCuesOutOfOrder() {
        Transcript transcript = TranscriptParser.parse("WEBVTT\n\n"
                + "00:00:10.000 --> 00:00:16.000\n<v רן>שני\n\n"
                + "00:00:09.500 --> 00:00:10.500\n<v אורי>ראשון\n\n"
                + "00:00:16.000 --> 00:00:22.000\n<v רן>שלישי\n", "text/vtt");
        assertEquals(3, transcript.getSegmentCount());
        assertEquals("ראשון", transcript.getSegmentAt(0).getWords());
        assertEquals("שני", transcript.getSegmentAt(1).getWords());
        assertEquals("שלישי", transcript.getSegmentAt(2).getWords());
    }

    @Test
    public void testVttSkipsBrokenAndEmptyCues() {
        Transcript transcript = TranscriptParser.parse("WEBVTT\n\n"
                + "00:00:00.000 --> 00:00:06.000\nראשון\n\n"
                + "not a time --> 00:00:09.000\nפגום\n\n"
                + "00:00:09.000 --> 00:00:12.000\n<v רן></v>\n\n"
                + "00:00:12.000 --> 00:00:18.000\nאחרון\n", "text/vtt; charset=utf-8");
        assertEquals(2, transcript.getSegmentCount());
        assertEquals("ראשון", transcript.getSegmentAt(0).getWords());
        assertEquals("אחרון", transcript.getSegmentAt(1).getWords());
    }

    private String word(String speaker, double start, double end, String body) {
        return "{\"speaker\":\"" + speaker + "\",\"startTime\":" + start + ",\"endTime\":" + end
                + ",\"body\":\"" + body + "\"}";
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
