package de.danoeh.antennapod.ui.screen.home.sections;

import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.ui.screen.PlaybackHistoryFragment;

public class InProgressSection extends EpisodeRowSection {
    public static final String TAG = "InProgressSection";

    @Override
    protected FeedItemFilter getFilter() {
        return new FeedItemFilter(FeedItemFilter.PAUSED, FeedItemFilter.UNPLAYED,
                FeedItemFilter.INCLUDE_ALL_FEED_STATES);
    }

    @Override
    protected int getEmptyText() {
        return R.string.home_in_progress_empty_text;
    }

    @Override
    protected String getSectionTitle() {
        return getString(R.string.home_continue_title);
    }

    @Override
    protected String getMoreLinkTitle() {
        return getString(R.string.playback_history_label_short);
    }

    @Override
    protected void handleMoreClick() {
        ((MainActivity) requireActivity()).loadChildFragment(new PlaybackHistoryFragment());
    }
}
