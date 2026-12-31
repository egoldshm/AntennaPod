package de.danoeh.antennapod.ui.screen.home.sections;

import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.ui.screen.PlaybackHistoryFragment;

public class RecentlyPlayedSection extends EpisodeRowSection {
    public static final String TAG = "RecentlyPlayedSection";

    @Override
    protected FeedItemFilter getFilter() {
        return new FeedItemFilter(FeedItemFilter.IS_IN_HISTORY, FeedItemFilter.INCLUDE_ALL_FEED_STATES);
    }

    @Override
    protected int getEmptyText() {
        return R.string.home_recently_played_empty_text;
    }

    @Override
    protected String getSectionTitle() {
        return getString(R.string.home_recently_played_title);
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
