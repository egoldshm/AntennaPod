package de.danoeh.antennapod.storage.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.model.feed.FeedMedia;
import de.danoeh.antennapod.model.feed.FeedPreferences;
import de.danoeh.antennapod.model.feed.ListeningSession;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.net.download.serviceinterface.AutoDownloadManager;
import de.danoeh.antennapod.net.download.serviceinterface.DownloadServiceInterface;
import de.danoeh.antennapod.net.download.serviceinterface.DownloadServiceInterfaceStub;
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
        DownloadServiceInterface.setImpl(new DownloadServiceInterfaceStub());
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

        DBWriter.markItemsPlayed(FeedItem.PLAYED, false,
                Collections.singletonList(study.getItems().get(0))).get();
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
        DBWriter.markListeningFinished(feed.getItems().get(0).getId(), start + 3600000).get();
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

    @Test
    public void testOldestFirstQueueReachesEveryEpisode() throws Exception {
        Feed feed = saveFeed("course", 50);
        PersonalQueue queue = new PersonalQueue(0, "Course", false,
                Collections.singleton(feed.getId()), Collections.emptySet());
        queue.setOldestFirst(true);
        DBWriter.savePersonalQueue(context, queue).get();
        DBWriter.activatePersonalQueue(context, queue.getId()).get();
        for (int i = 0; i < 50; i++) {
            List<FeedItem> items = DBReader.getQueue();
            assertEquals(Math.min(20, 50 - i), items.size());
            assertEquals("course" + i, items.get(0).getTitle());
            DBWriter.markItemsPlayed(FeedItem.PLAYED, false, Collections.singletonList(items.get(0))).get();
            DBWriter.removeQueueItem(context, false, items.get(0)).get();
            DBWriter.fillPersonalQueues(context).get();
        }
        assertEquals(0, DBReader.getQueue().size());
    }

    @Test
    public void testNewestFirstQueuePutsNewEpisodesAtTheFront() throws Exception {
        for (boolean active : new boolean[] {false, true}) {
            String title = active ? "active" : "waiting";
            Feed feed = saveFeed(title, 30);
            PersonalQueue queue = new PersonalQueue(0, title, false,
                    Collections.singleton(feed.getId()), Collections.emptySet());
            DBWriter.savePersonalQueue(context, queue).get();
            if (active) {
                DBWriter.activatePersonalQueue(context, queue.getId()).get();
            }
            assertEquals(20, find(title).getSize());
            assertEquals(title + 29, find(title).getNextEpisodeTitle());
            addEpisode(feed, title + 30, 30);
            DBWriter.fillPersonalQueues(context).get();
            assertEquals(21, find(title).getSize());
            assertEquals(title + 30, find(title).getNextEpisodeTitle());
        }
    }

    @Test
    public void testManuallyRemovedEpisodesStayRemoved() throws Exception {
        Feed feed = saveFeed("a", 5);
        PersonalQueue queue = new PersonalQueue(0, "Auto", false,
                Collections.singleton(feed.getId()), Collections.emptySet());
        DBWriter.savePersonalQueue(context, queue).get();
        DBWriter.activatePersonalQueue(context, queue.getId()).get();
        DBWriter.removeQueueItem(context, false, feed.getItems().get(2)).get();
        DBWriter.fillPersonalQueues(context).get();
        assertEquals(titles(feed, 4, 3, 1, 0), queueTitles());
    }

    @Test
    public void testRemovingSourceKeepsManuallyAddedEpisodes() throws Exception {
        Feed automatic = saveFeed("automatic", 3);
        Feed manual = saveFeed("manual", 3);
        for (boolean active : new boolean[] {false, true}) {
            PersonalQueue queue = new PersonalQueue(0, "Mixed" + active, false,
                    Collections.singleton(automatic.getId()), Collections.emptySet());
            DBWriter.savePersonalQueue(context, queue).get();
            DBWriter.addToPersonalQueue(context, queue, manual.getItems().get(1)).get();
            if (active) {
                DBWriter.activatePersonalQueue(context, queue.getId()).get();
            }
            assertEquals(4, find(queue.getName()).getSize());
            PersonalQueue edited = find(queue.getName()).copy();
            edited.getFeedIds().clear();
            DBWriter.savePersonalQueue(context, edited).get();
            assertEquals(1, find(queue.getName()).getSize());
            assertEquals("manual1", find(queue.getName()).getNextEpisodeTitle());
            edited.getFeedIds().add(automatic.getId());
            DBWriter.savePersonalQueue(context, edited).get();
            assertEquals(4, find(queue.getName()).getSize());
        }
    }

    @Test
    public void testEpisodeLimitCanBeChanged() throws Exception {
        Feed feed = saveFeed("a", 130);
        for (boolean active : new boolean[] {false, true}) {
            PersonalQueue queue = new PersonalQueue(0, "Limit" + active, false,
                    Collections.singleton(feed.getId()), Collections.emptySet());
            queue.setOldestFirst(true);
            DBWriter.savePersonalQueue(context, queue).get();
            if (active) {
                DBWriter.activatePersonalQueue(context, queue.getId()).get();
            }
            for (int limit : new int[] {20, 50, PersonalQueue.EPISODE_LIMIT_UNLIMITED, 50, 20}) {
                PersonalQueue edited = find(queue.getName()).copy();
                edited.setEpisodeLimit(limit);
                DBWriter.savePersonalQueue(context, edited).get();
                assertEquals(limit, find(queue.getName()).getEpisodeLimit());
                assertEquals(Math.min(limit, 130), find(queue.getName()).getSize());
                assertEquals("a0", find(queue.getName()).getNextEpisodeTitle());
            }
        }
    }

    @Test
    public void testUpgradeFromSecondVersionKeepsContent() throws Exception {
        Feed feed = saveFeed("a", 3);
        PersonalQueue queue = new PersonalQueue(0, "Auto", false,
                Collections.singleton(feed.getId()), Collections.emptySet());
        queue.setOldestFirst(true);
        DBWriter.savePersonalQueue(context, queue).get();
        PodDBAdapter.tearDownTests();
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(context.getDatabasePath(PodDBAdapter.DATABASE_NAME)
                .getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            db.execSQL("UPDATE PersonalSchema SET version = 2");
            db.execSQL("ALTER TABLE PersonalQueues RENAME TO Old");
            db.execSQL("CREATE TABLE PersonalQueues (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL,"
                    + " active INTEGER NOT NULL DEFAULT 0, feeds TEXT NOT NULL DEFAULT '',"
                    + " tags TEXT NOT NULL DEFAULT '', filled_feeds TEXT NOT NULL DEFAULT '',"
                    + " filled_until INTEGER NOT NULL DEFAULT 0, oldest_first INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("INSERT INTO PersonalQueues SELECT id, name, active, feeds, tags, filled_feeds,"
                    + " filled_until, oldest_first FROM Old");
            db.execSQL("DROP TABLE Old");
        }
        PodDBAdapter.init(context);
        assertEquals(3, find("Auto").getSize());
        assertTrue(find("Auto").isOldestFirst());
        assertEquals(PersonalQueue.DEFAULT_EPISODE_LIMIT, find("Auto").getEpisodeLimit());
    }

    @Test
    public void testChangingOrderRebuildsAutomaticPart() throws Exception {
        Feed feed = saveFeed("a", 3);
        PersonalQueue queue = new PersonalQueue(0, "Auto", false,
                Collections.singleton(feed.getId()), Collections.emptySet());
        DBWriter.savePersonalQueue(context, queue).get();
        assertEquals("a2", find("Auto").getNextEpisodeTitle());
        queue.setOldestFirst(true);
        DBWriter.savePersonalQueue(context, queue).get();
        assertEquals("a0", find("Auto").getNextEpisodeTitle());
        assertEquals(3, find("Auto").getSize());
    }

    @Test
    public void testRenamingTagKeepsQueueContent() throws Exception {
        Feed feed = saveFeed("a", 3);
        setTag(feed);
        saveQueue("Study", Collections.singleton("torah"));
        FeedPreferences preferences = DBReader.getFeed(feed.getId(), false, 0, 0).getPreferences();
        preferences.getTags().remove("torah");
        preferences.getTags().add("learning");
        DBWriter.setFeedPreferences(preferences).get();
        DBWriter.renameTagInPersonalQueues(context, "torah", "learning").get();
        assertEquals(3, find("Study").getSize());
        assertEquals(Collections.singleton("learning"), find("Study").getTags());
    }

    @Test
    public void testUnsubscribedFeedWithWaitingEpisodeIsKept() throws Exception {
        Feed kept = saveFeed("kept", 2);
        Feed deleted = saveFeed("deleted", 2);
        PersonalQueue queue = saveQueue("Waiting", Collections.emptySet());
        DBWriter.addToPersonalQueue(context, queue, kept.getItems().get(0)).get();
        for (Feed feed : new Feed[] {kept, deleted}) {
            feed.setState(Feed.STATE_NOT_SUBSCRIBED);
            feed.setLastRefreshAttempt(0);
            storeFeed(feed);
        }
        NonSubscribedFeedsCleaner.deleteOldNonSubscribedFeeds(context);
        assertEquals(1, find("Waiting").getSize());
        assertEquals(1, DBReader.getFeedList().size());
    }

    @Test
    public void testListeningAgainAfterFinishingIsNewSession() throws Exception {
        Feed feed = saveFeed("a", 1);
        FeedMedia media = feed.getItems().get(0).getMedia();
        long itemId = feed.getItems().get(0).getId();
        long start = 1000000000L;
        DBWriter.recordListening(media, 0, 10000, 1.0f, start).get();
        DBWriter.markListeningFinished(itemId, start).get();
        DBWriter.recordListening(media, 0, 5000, 1.0f, start + 6000).get();
        assertEquals(2, DBReader.getListeningSessions().size());
        assertTrue(DBReader.getListeningSessions().get(0).isFinished());
        assertFalse(DBReader.getListeningSessions().get(1).isFinished());
        DBWriter.markListeningFinished(itemId, start + 7 * 24 * 3600000L).get();
        assertFalse(DBReader.getListeningSessions().get(1).isFinished());
    }

    @Test
    public void testListeningIsAttributedToTheQueueOfTheEpisode() throws Exception {
        Feed feed = saveFeed("a", 3);
        PersonalQueue study = saveQueue("Study", Collections.emptySet());
        PersonalQueue relaxed = saveQueue("Relaxed", Collections.emptySet());
        DBWriter.addToPersonalQueue(context, study, feed.getItems().get(0)).get();
        DBWriter.addToPersonalQueue(context, relaxed, feed.getItems().get(1)).get();
        DBWriter.activatePersonalQueue(context, relaxed.getId()).get();
        for (int i = 0; i < 3; i++) {
            DBWriter.recordListening(feed.getItems().get(i).getMedia(), 0, 5000, 1.0f, 1000000L * (i + 1)).get();
        }
        List<ListeningSession> sessions = DBReader.getListeningSessions();
        assertEquals("Study", sessions.get(0).getQueueName());
        assertEquals("Relaxed", sessions.get(1).getQueueName());
        assertEquals("", sessions.get(2).getQueueName());
    }

    @Test
    public void testUpgradeFromFirstVersionKeepsContent() throws Exception {
        Feed feed = saveFeed("a", 3);
        saveQueue("Manual", Collections.emptySet());
        PodDBAdapter.tearDownTests();
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(context.getDatabasePath(PodDBAdapter.DATABASE_NAME)
                .getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            db.execSQL("DROP TABLE PersonalSchema");
            db.execSQL("DROP TABLE PersonalQueueOffered");
            db.execSQL("DROP TABLE PersonalQueues");
            db.execSQL("CREATE TABLE PersonalQueues (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL,"
                    + " active INTEGER NOT NULL DEFAULT 0, feeds TEXT NOT NULL DEFAULT '',"
                    + " tags TEXT NOT NULL DEFAULT '', filled_feeds TEXT NOT NULL DEFAULT '',"
                    + " filled_until INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("INSERT INTO PersonalQueues VALUES (1, 'Old', 0, '" + feed.getId() + "', '', '"
                    + feed.getId() + "', 1000)");
            db.execSQL("INSERT INTO PersonalQueueItems (queue, feeditem) VALUES (1, "
                    + feed.getItems().get(2).getId() + ")");
        }
        PodDBAdapter.init(context);
        assertEquals(1, find("Old").getSize());
        assertFalse(find("Old").isOldestFirst());
        PersonalQueue edited = find("Old").copy();
        edited.getFeedIds().clear();
        DBWriter.savePersonalQueue(context, edited).get();
        assertEquals(0, find("Old").getSize());
    }

    private void addEpisode(Feed feed, String title, int date) {
        FeedItem item = new FeedItem(0, title, title, "link", new Date(1000L * date), FeedItem.UNPLAYED, feed);
        item.setMedia(new FeedMedia(item, "http://example.com/" + title + ".mp3", 1, "audio/mp3"));
        feed.getItems().add(item);
        storeFeed(feed);
    }

    private void storeFeed(Feed feed) {
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setCompleteFeed(feed);
        adapter.close();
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
        storeFeed(feed);
        return feed;
    }
}
