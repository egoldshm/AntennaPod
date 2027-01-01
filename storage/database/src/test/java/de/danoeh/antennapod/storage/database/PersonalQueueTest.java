package de.danoeh.antennapod.storage.database;

import android.content.Context;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.model.feed.FeedMedia;
import de.danoeh.antennapod.model.feed.FeedPreferences;
import de.danoeh.antennapod.model.feed.ListeningSession;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.net.download.serviceinterface.AutoDownloadManager;
import de.danoeh.antennapod.storage.preferences.PlaybackPreferences;
import de.danoeh.antennapod.storage.preferences.UserPreferences;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Future;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class PersonalQueueTest {
    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        UserPreferences.init(context);
        PlaybackPreferences.init(context);
        PodDBAdapter.init(context);
        PodDBAdapter.deleteDatabase();
        AutoDownloadManager.setInstance(new AutoDownloadManager() {
            @Override
            public Future<?> autodownloadUndownloadedItems(Context context) {
                return null;
            }

            @Override
            public void performAutoCleanup(Context context) {
            }
        });
    }

    @After
    public void tearDown() {
        DBWriter.tearDownTests();
        PodDBAdapter.tearDownTests();
    }

    @Test
    public void testSwitchingKeepsBothQueues() throws Exception {
        Feed feed = saveFeed("a", 4);
        DBWriter.addQueueItem(context, feed.getItems().get(0), feed.getItems().get(1)).get();
        PersonalQueue relaxed = saveQueue("Relaxed", Collections.emptySet());
        DBWriter.addToPersonalQueue(context, relaxed, feed.getItems().get(3)).get();
        assertEquals(titles(feed, 0, 1), queueTitles());

        DBWriter.activatePersonalQueue(context, relaxed.getId()).get();
        assertEquals(titles(feed, 3), queueTitles());
        assertEquals(2, find("").getSize());
        assertFalse(find("").isActive());
        assertTrue(find("Relaxed").isActive());
        assertEquals(2, DBReader.getItemIdsWaitingInPersonalQueues().size());

        DBWriter.activatePersonalQueue(context, find("").getId()).get();
        assertEquals(titles(feed, 0, 1), queueTitles());
        assertEquals(1, find("Relaxed").getSize());
    }

    @Test
    public void testFillsFromTagsWithoutReAddingRemovedEpisodes() throws Exception {
        Feed study = saveFeed("study", 3);
        saveFeed("other", 3);
        setTag(study);
        PersonalQueue queue = saveQueue("Study", Collections.singleton("torah"));
        assertEquals(3, find("Study").getSize());

        DBWriter.removeFromWaitingPersonalQueues(study.getItems().get(0).getId()).get();
        DBWriter.fillPersonalQueues(context).get();
        assertEquals(2, find("Study").getSize());

        Feed taggedLater = saveFeed("later", 2);
        setTag(taggedLater);
        DBWriter.fillPersonalQueues(context).get();
        assertEquals(4, find("Study").getSize());

        DBWriter.activatePersonalQueue(context, queue.getId()).get();
        assertEquals(4, DBReader.getQueue().size());
        DBWriter.fillPersonalQueues(context).get();
        assertEquals(4, DBReader.getQueue().size());
    }

    @Test
    public void testSearchCanBeLimitedToTitlesAndQueues() throws Exception {
        Feed feed = saveFeed("lesson", 4);
        feed.getItems().get(2).setDescriptionIfLonger("Mentions lesson0 in the description");
        DBWriter.setFeedItem(feed.getItems().get(2), false).get();
        assertEquals(2, DBReader.searchFeedItems(0, "lesson0", FeedItemFilter.unfiltered(), false).size());
        assertEquals(1, DBReader.searchFeedItems(0, "lesson0", FeedItemFilter.unfiltered(), true).size());

        PersonalQueue waiting = saveQueue("Waiting", Collections.emptySet());
        DBWriter.addQueueItem(context, feed.getItems().get(0)).get();
        DBWriter.addToPersonalQueue(context, waiting, feed.getItems().get(1)).get();
        assertEquals("lesson0", DBReader.searchQueue("lesson", 0).get(0).getTitle());
        assertEquals(1, DBReader.searchQueue("lesson", find("").getId()).size());
        assertEquals("lesson1", DBReader.searchQueue("lesson", waiting.getId()).get(0).getTitle());
        assertEquals(2, DBReader.searchAllQueues("lesson").size());
        assertEquals(0, DBReader.searchAllQueues("lesson3").size());
    }

    @Test
    public void testOnlyWaitingQueuesCanBeDeleted() throws Exception {
        PersonalQueue queue = saveQueue("Temporary", Collections.emptySet());
        DBWriter.deletePersonalQueue(find("").getId()).get();
        assertEquals(2, DBReader.getPersonalQueues().size());
        DBWriter.deletePersonalQueue(queue.getId()).get();
        assertEquals(1, DBReader.getPersonalQueues().size());
    }

    @Test
    public void testListeningSessionsAreMergedAcrossShortPauses() throws Exception {
        Feed feed = saveFeed("a", 2);
        FeedMedia media = feed.getItems().get(0).getMedia();
        long start = 1000000000L;
        DBWriter.recordListening(media, 0, 10000, 2.0f, start).get();
        DBWriter.recordListening(media, 10000, 20000, 2.0f, start + 60000).get();
        DBWriter.recordListening(media, 20000, 30000, 1.0f, start + 3600000).get();
        DBWriter.markListeningFinished(feed.getItems().get(0).getId()).get();
        DBWriter.recordListening(feed.getItems().get(1).getMedia(), 0, 5000, 1.0f, start + 3605000).get();

        List<ListeningSession> sessions = DBReader.getListeningSessions();
        assertEquals(3, sessions.size());
        assertEquals(10000, sessions.get(0).getListenedDuration());
        assertEquals(20000, sessions.get(0).getContentDuration());
        assertEquals(start - 5000, sessions.get(0).getStartTime());
        assertFalse(sessions.get(0).isFinished());
        assertTrue(sessions.get(1).isFinished());
        assertEquals("a", sessions.get(2).getPodcastTitle());
    }

    private PersonalQueue saveQueue(String name, Set<String> tags) throws Exception {
        PersonalQueue queue = new PersonalQueue(0, name, false, Collections.emptySet(), tags);
        DBWriter.savePersonalQueue(context, queue).get();
        return queue;
    }

    private PersonalQueue find(String name) {
        for (PersonalQueue queue : DBReader.getPersonalQueues()) {
            if (queue.getName().equals(name)) {
                return queue;
            }
        }
        throw new AssertionError("No queue named " + name);
    }

    private void setTag(Feed feed) throws Exception {
        FeedPreferences preferences = DBReader.getFeed(feed.getId(), false, 0, 0).getPreferences();
        preferences.getTags().add("torah");
        DBWriter.setFeedPreferences(preferences).get();
    }

    private List<String> titles(Feed feed, int... positions) {
        List<String> titles = new ArrayList<>();
        for (int position : positions) {
            titles.add(feed.getItems().get(position).getTitle());
        }
        return titles;
    }

    private List<String> queueTitles() {
        List<String> titles = new ArrayList<>();
        for (FeedItem item : DBReader.getQueue()) {
            titles.add(item.getTitle());
        }
        return titles;
    }

    private Feed saveFeed(String title, int numItems) {
        Feed feed = new Feed(0, null, title, "link", "d", null, null, null, "rss", title, null, null,
                "http://example.com/" + title, System.currentTimeMillis());
        feed.setItems(new ArrayList<>());
        for (int i = 0; i < numItems; i++) {
            FeedItem item = new FeedItem(0, title + i, title + i, "link", new Date(1000L * i), FeedItem.UNPLAYED, feed);
            item.setMedia(new FeedMedia(item, "http://example.com/" + title + i + ".mp3", 1, "audio/mp3"));
            feed.getItems().add(item);
        }
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setCompleteFeed(feed);
        adapter.close();
        return feed;
    }
}
