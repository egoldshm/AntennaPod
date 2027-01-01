package de.danoeh.antennapod.model.feed;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class Transcript {
    private Set<String> speakers;
    private final ArrayList<TranscriptSegment> segments = new ArrayList<>();

    public void addSegment(TranscriptSegment segment) {
        int position = segments.size();
        while (position > 0 && segments.get(position - 1).getStartTime() > segment.getStartTime()) {
            position--;
        }
        segments.add(position, segment);
    }

    public int findSegmentIndexBefore(long time) {
        int a = 0;
        int b = segments.size() - 1;
        while (a < b) {
            int pivot = (a + b + 1) / 2;
            if (segments.get(pivot).getStartTime() > time) {
                b = pivot - 1;
            } else {
                a = pivot;
            }
        }
        return a;
    }

    public TranscriptSegment getSegmentAt(int index) {
        return segments.get(index);
    }

    public TranscriptSegment getSegmentAtTime(long time) {
        return getSegmentAt(findSegmentIndexBefore(time));
    }

    public Set<String> getSpeakers() {
        return speakers;
    }

    public void setSpeakers(Set<String> speakers) {
        this.speakers = speakers;
    }

    public List<Integer> findSegmentsContaining(String query) {
        List<Integer> positions = new ArrayList<>();
        for (int i = 0; i < segments.size() && !query.isEmpty(); i++) {
            if (StringUtils.containsIgnoreCase(segments.get(i).getWords(), query)) {
                positions.add(i);
            }
        }
        return positions;
    }

    public int getSegmentCount() {
        return segments.size();
    }
}
