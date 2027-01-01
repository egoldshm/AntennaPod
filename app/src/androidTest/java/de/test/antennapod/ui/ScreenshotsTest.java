package de.test.antennapod.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.ParcelFileDescriptor;
import androidx.test.espresso.contrib.DrawerActions;
import androidx.test.espresso.intent.rule.IntentsTestRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedPreferences;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.ui.screen.home.HomeFragment;
import de.danoeh.antennapod.ui.screen.queue.QueueFragment;
import de.test.antennapod.EspressoTestUtils;
import org.apache.commons.io.IOUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.InputStream;
import java.util.Collections;
import java.util.Date;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

@RunWith(AndroidJUnit4.class)
public class ScreenshotsTest {
    @Rule
    public IntentsTestRule<MainActivity> activityRule = new IntentsTestRule<>(MainActivity.class, false, false);

    private Context context;
    private UITestUtils uiTestUtils;

    @Before
    public void setUp() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        EspressoTestUtils.clearPreferences();
        EspressoTestUtils.clearDatabase();
        EspressoTestUtils.setLaunchScreen(HomeFragment.TAG);
        shell("cmd locale set-app-locales " + context.getPackageName() + " --locales iw");
        uiTestUtils = new UITestUtils(context);
        uiTestUtils.setup();
    }

    @After
    public void tearDown() throws Exception {
        activityRule.finishActivity();
        uiTestUtils.tearDown();
    }

    @Test
    public void testEmptyHome() throws Exception {
        activityRule.launchActivity(new Intent());
        screenshot("home-empty");
    }

    @Test
    public void testScreens() throws Exception {
        uiTestUtils.addHostedFeedData();
        FeedItem started = uiTestUtils.hostedFeeds.get(4).getItems().get(5);
        for (Feed feed : uiTestUtils.hostedFeeds) {
            for (FeedItem item : feed.getItems()) {
                item.getMedia().setId(0);
            }
        }
        started.getMedia().setDuration(1800000);
        started.getMedia().setPosition(900000);
        started.getMedia().setLastPlayedTimeHistory(new Date());
        uiTestUtils.addLocalFeedData(false);
        for (int i = 0; i < 2; i++) {
            FeedPreferences preferences = DBReader.getFeedList().get(i).getPreferences();
            preferences.getTags().clear();
            preferences.getTags().add("לימוד תורה");
            DBWriter.setFeedPreferences(preferences).get();
        }
        DBWriter.savePersonalQueue(context, new PersonalQueue(0, "לימוד יומי", false,
                Collections.emptySet(), Collections.singleton("לימוד תורה"))).get();
        PersonalQueue history = new PersonalQueue(0, "היסטוריה רגועה", false,
                Collections.emptySet(), Collections.emptySet());
        DBWriter.savePersonalQueue(context, history).get();
        DBWriter.addToPersonalQueue(context, history, started).get();
        activityRule.launchActivity(new Intent());
        EspressoTestUtils.waitForViewGlobally(allOf(withText(started.getTitle()),
                isDescendantOfA(withId(R.id.home_section_in_progress))), 10000);
        screenshot("home");

        onView(withId(R.id.drawer_layout)).perform(DrawerActions.open());
        screenshot("side-menu");
        onView(withId(R.id.nav_list)).perform(swipeUp());
        screenshot("side-menu-podcasts");
        onView(withId(R.id.nav_search)).perform(click());
        screenshot("search-start");
        onView(withId(androidx.appcompat.R.id.search_src_text)).perform(replaceText("e"), closeSoftKeyboard());
        screenshot("search-all");
        selectScope(R.string.search_scope_podcasts);
        screenshot("search-podcasts");
        selectScope(R.string.search_scope_episodes);
        screenshot("search-episodes");
        selectScope(R.string.search_scope_queues);
        screenshot("search-choose-queue");
        pressBack();

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                activityRule.getActivity().loadFragment(QueueFragment.TAG, null));
        screenshot("queue");
        onView(withId(R.id.switch_personal_queue)).perform(click());
        screenshot("queue-switch");
        onView(withText(activityRule.getActivity().getString(R.string.personal_queue_new))).perform(click());
        screenshot("queue-new");
        onView(withId(R.id.feedsButton)).perform(click());
        onView(withText(DBReader.getFeedList().get(0).getTitle())).inRoot(isDialog()).perform(click());
        onView(withText(R.string.confirm_label)).inRoot(isDialog()).perform(click());
        screenshot("queue-new-automatic");
        onView(withId(R.id.limitAllRadio)).perform(scrollTo(), click());
        screenshot("queue-new-all");
    }

    private void selectScope(int label) {
        onView(allOf(withText(activityRule.getActivity().getString(label)),
                isDescendantOfA(withId(R.id.filter_chips)))).perform(scrollTo(), click());
    }

    private void screenshot(String name) throws Exception {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        Thread.sleep(2500);
        shell("screencap -p /data/local/tmp/" + name + ".png");
    }

    private void shell(String command) throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        try (InputStream stream = new ParcelFileDescriptor.AutoCloseInputStream(
                instrumentation.getUiAutomation().executeShellCommand(command))) {
            IOUtils.toByteArray(stream);
        }
    }
}
