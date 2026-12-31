package de.danoeh.antennapod.model.feed;

import androidx.annotation.NonNull;

public class ListeningSession {
    private final String podcastTitle;
    private final String podcastUrl;
    private final String episodeTitle;
    private final String episodeUrl;
    private final String queueName;
    private final long startTime;
    private final long endTime;
    private final long listenedDuration;
    private final long contentDuration;
    private final int startPosition;
    private final int endPosition;
    private final int episodeDuration;
    private final boolean finished;

    public ListeningSession(@NonNull String podcastTitle, @NonNull String podcastUrl,
                            @NonNull String episodeTitle, @NonNull String episodeUrl, @NonNull String queueName,
                            long startTime, long endTime, long listenedDuration, long contentDuration,
                            int startPosition, int endPosition, int episodeDuration, boolean finished) {
        this.podcastTitle = podcastTitle;
        this.podcastUrl = podcastUrl;
        this.episodeTitle = episodeTitle;
        this.episodeUrl = episodeUrl;
        this.queueName = queueName;
        this.startTime = startTime;
        this.endTime = endTime;
        this.listenedDuration = listenedDuration;
        this.contentDuration = contentDuration;
        this.startPosition = startPosition;
        this.endPosition = endPosition;
        this.episodeDuration = episodeDuration;
        this.finished = finished;
    }

    @NonNull
    public String getPodcastTitle() {
        return podcastTitle;
    }

    @NonNull
    public String getPodcastUrl() {
        return podcastUrl;
    }

    @NonNull
    public String getEpisodeTitle() {
        return episodeTitle;
    }

    @NonNull
    public String getEpisodeUrl() {
        return episodeUrl;
    }

    @NonNull
    public String getQueueName() {
        return queueName;
    }

    public long getStartTime() {
        return startTime;
    }

    public long getEndTime() {
        return endTime;
    }

    public long getListenedDuration() {
        return listenedDuration;
    }

    public long getContentDuration() {
        return contentDuration;
    }

    public int getStartPosition() {
        return startPosition;
    }

    public int getEndPosition() {
        return endPosition;
    }

    public int getEpisodeDuration() {
        return episodeDuration;
    }

    public boolean isFinished() {
        return finished;
    }
}
