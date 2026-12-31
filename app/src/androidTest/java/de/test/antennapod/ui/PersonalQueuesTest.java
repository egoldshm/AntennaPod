package de.test.antennapod.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.ParcelFileDescriptor;
import androidx.test.espresso.intent.rule.IntentsTestRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.ui.screen.home.HomeFragment;
import de.test.antennapod.EspressoTestUtils;
import org.apache.commons.io.IOUtils;
import org.awaitility.Awaitility;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.InputStream;
import java.util.Collections;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class PersonalQueuesTest {
    @Rule
    public IntentsTestRule<MainActivity> activityRule = new IntentsTestRule<>(MainActivity.class, false, false);

    private UITestUtils uiTestUtils;

    @Before
    public void setUp() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        EspressoTestUtils.clearPreferences();
        EspressoTestUtils.clearDatabase();
        EspressoTestUtils.setLaunchScreen(HomeFragment.TAG);
        uiTestUtils = new UITestUtils(context);
        uiTestUtils.setup();
        uiTestUtils.addHostedFeedData();
        for (Feed feed : uiTestUtils.hostedFeeds) {
            for (FeedItem item : feed.getItems()) {
                item.getMedia().setId(0);
            }
        }
        FeedItem started = uiTestUtils.hostedFeeds.get(4).getItems().get(5);
        started.getMedia().setDuration(3000);
        started.getMedia().setPosition(1500);
        started.getMedia().setLastPlayedTimeHistory(new Date());
        uiTestUtils.addLocalFeedData(true);

        DBWriter.savePersonalQueue(context, new PersonalQueue(0, "Relaxed", false,
                Collections.singleton(uiTestUtils.hostedFeeds.get(2).getId()), Collections.emptySet())).get();
        activityRule.launchActivity(new Intent());
    }

    @After
    public void tearDown() throws Exception {
        EspressoTestUtils.tryKillPlaybackService();
        activityRule.finishActivity();
        uiTestUtils.tearDown();
    }

    @Test
    public void testPlayingPersonalQueueRecordsListening() throws Exception {
        EspressoTestUtils.waitForViewGlobally(withText("Relaxed"), 10000);
        screenshot("1-home");

        onView(withText(R.string.personal_queue_new)).perform(click());
        EspressoTestUtils.waitForViewGlobally(withId(R.id.nameInput), 5000);
        onView(withId(R.id.nameInput)).perform(replaceText("Study"), closeSoftKeyboard());
        screenshot("2-new-queue");
        onView(withId(R.id.feedsButton)).perform(click());
        onView(withText("Title 0")).perform(click());
        screenshot("3-podcasts");
        onView(withText(R.string.confirm_label)).perform(click());
        onView(withText(R.string.confirm_label)).perform(click());
        Awaitility.await().atMost(10, TimeUnit.SECONDS).until(() -> DBReader.getPersonalQueues().size() == 3);

        onView(allOf(withId(R.id.card), hasDescendant(withText("Relaxed"))))
                .check((view, error) -> view.findViewById(R.id.playButton).performClick());
        Awaitility.await().atMost(30, TimeUnit.SECONDS).until(() -> DBReader.getListeningSessions().size() >= 2);
        assertEquals("Relaxed", DBReader.getListeningSessions().get(0).getQueueName());
        assertEquals("Title 2", DBReader.getListeningSessions().get(0).getPodcastTitle());
        screenshot("4-playing");

        onView(allOf(withId(R.id.card), hasDescendant(withText("Relaxed"))))
                .check((view, error) -> view.performClick());
        EspressoTestUtils.waitForViewGlobally(withId(R.id.switch_personal_queue), 5000);
        EspressoTestUtils.waitForViewGlobally(allOf(withText("Relaxed"), isDescendantOfA(withId(R.id.toolbar))), 5000);
        screenshot("5-queue");
        onView(withId(R.id.switch_personal_queue)).perform(click());
        EspressoTestUtils.waitForViewGlobally(withText(startsWith("Study · ")), 5000);
        screenshot("6-switch");
        onView(withText(startsWith("Study · "))).perform(click());
        EspressoTestUtils.waitForViewGlobally(allOf(withText("Study"), isDescendantOfA(withId(R.id.toolbar))), 5000);
        for (FeedItem item : DBReader.getQueue()) {
            assertEquals("Title 0", item.getFeed().getTitle());
        }
    }

    private void screenshot(String name) throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.waitForIdleSync();
        Thread.sleep(1500);
        try (InputStream stream = new ParcelFileDescriptor.AutoCloseInputStream(instrumentation.getUiAutomation()
                .executeShellCommand("screencap -p /data/local/tmp/" + name + ".png"))) {
            IOUtils.toByteArray(stream);
        }
    }
}
