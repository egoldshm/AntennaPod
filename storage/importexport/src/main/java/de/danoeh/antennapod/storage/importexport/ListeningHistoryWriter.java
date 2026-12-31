package de.danoeh.antennapod.storage.importexport;

import android.util.JsonWriter;
import androidx.annotation.NonNull;
import de.danoeh.antennapod.model.feed.ListeningSession;

import java.io.IOException;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ListeningHistoryWriter {
    private static final String[] COLUMNS = {"start_time", "end_time", "podcast", "episode", "queue",
        "listened_minutes", "content_minutes", "start_position_seconds", "end_position_seconds",
        "episode_duration_seconds", "finished", "podcast_url", "episode_url"};

    private ListeningHistoryWriter() {
    }

    public static void writeCsv(@NonNull List<ListeningSession> sessions, @NonNull Writer writer) throws IOException {
        writer.write(String.join(",", COLUMNS));
        writer.write("\r\n");
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        for (ListeningSession session : sessions) {
            String[] values = {
                dateFormat.format(new Date(session.getStartTime())),
                dateFormat.format(new Date(session.getEndTime())),
                escape(session.getPodcastTitle()),
                escape(session.getEpisodeTitle()),
                escape(session.getQueueName()),
                toMinutes(session.getListenedDuration()),
                toMinutes(session.getContentDuration()),
                String.valueOf(session.getStartPosition() / 1000),
                String.valueOf(session.getEndPosition() / 1000),
                String.valueOf(session.getEpisodeDuration() / 1000),
                String.valueOf(session.isFinished()),
                escape(session.getPodcastUrl()),
                escape(session.getEpisodeUrl())
            };
            writer.write(String.join(",", values));
            writer.write("\r\n");
        }
        writer.flush();
    }

    public static void writeJson(@NonNull List<ListeningSession> sessions, @NonNull Writer writer) throws IOException {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US);
        JsonWriter json = new JsonWriter(writer);
        json.setIndent("  ");
        json.beginArray();
        for (ListeningSession session : sessions) {
            json.beginObject();
            json.name("start_time").value(dateFormat.format(new Date(session.getStartTime())));
            json.name("end_time").value(dateFormat.format(new Date(session.getEndTime())));
            json.name("podcast").value(session.getPodcastTitle());
            json.name("episode").value(session.getEpisodeTitle());
            json.name("queue").value(session.getQueueName());
            json.name("listened_seconds").value(session.getListenedDuration() / 1000);
            json.name("content_seconds").value(session.getContentDuration() / 1000);
            json.name("start_position_seconds").value(session.getStartPosition() / 1000);
            json.name("end_position_seconds").value(session.getEndPosition() / 1000);
            json.name("episode_duration_seconds").value(session.getEpisodeDuration() / 1000);
            json.name("finished").value(session.isFinished());
            json.name("podcast_url").value(session.getPodcastUrl());
            json.name("episode_url").value(session.getEpisodeUrl());
            json.endObject();
        }
        json.endArray();
        json.flush();
    }

    private static String toMinutes(long milliseconds) {
        return String.format(Locale.US, "%.1f", milliseconds / 60000.0);
    }

    private static String escape(String value) {
        String safeValue = value;
        if (!value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0) {
            safeValue = "'" + value;
        }
        return "\"" + safeValue.replace("\"", "\"\"") + "\"";
    }
}
