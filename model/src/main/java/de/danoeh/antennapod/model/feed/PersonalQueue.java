package de.danoeh.antennapod.model.feed;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashSet;
import java.util.Set;

public class PersonalQueue {
    public static final int DEFAULT_EPISODE_LIMIT = 20;
    public static final int EPISODE_LIMIT_UNLIMITED = Integer.MAX_VALUE;
    private long id;
    private String name;
    private final boolean active;
    private final Set<Long> feedIds;
    private final Set<String> tags;
    private boolean oldestFirst = false;
    private int episodeLimit = DEFAULT_EPISODE_LIMIT;
    private int size = 0;
    private String nextEpisodeTitle = null;

    public PersonalQueue(long id, @NonNull String name, boolean active,
                         @NonNull Set<Long> feedIds, @NonNull Set<String> tags) {
        this.id = id;
        this.name = name;
        this.active = active;
        this.feedIds = new HashSet<>(feedIds);
        this.tags = new HashSet<>(tags);
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    @NonNull
    public String getName() {
        return name;
    }

    public void setName(@NonNull String name) {
        this.name = name;
    }

    public boolean isActive() {
        return active;
    }

    @NonNull
    public Set<Long> getFeedIds() {
        return feedIds;
    }

    @NonNull
    public Set<String> getTags() {
        return tags;
    }

    public boolean isFilledAutomatically() {
        return !feedIds.isEmpty() || !tags.isEmpty();
    }

    public boolean isOldestFirst() {
        return oldestFirst;
    }

    public void setOldestFirst(boolean oldestFirst) {
        this.oldestFirst = oldestFirst;
    }

    public int getEpisodeLimit() {
        return episodeLimit;
    }

    public void setEpisodeLimit(int episodeLimit) {
        this.episodeLimit = episodeLimit;
    }

    @NonNull
    public PersonalQueue copy() {
        PersonalQueue copy = new PersonalQueue(id, name, active, feedIds, tags);
        copy.setOldestFirst(oldestFirst);
        copy.setEpisodeLimit(episodeLimit);
        copy.setContent(size, nextEpisodeTitle);
        return copy;
    }

    public int getSize() {
        return size;
    }

    @Nullable
    public String getNextEpisodeTitle() {
        return nextEpisodeTitle;
    }

    public void setContent(int size, @Nullable String nextEpisodeTitle) {
        this.size = size;
        this.nextEpisodeTitle = nextEpisodeTitle;
    }
}
