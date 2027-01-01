package de.test.antennapod.ui;

import android.content.Context;
import android.content.Intent;
import androidx.test.espresso.contrib.DrawerActions;
import androidx.test.espresso.intent.rule.IntentsTestRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.ui.screen.home.HomeFragment;
import de.test.antennapod.EspressoTestUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.contrib.DrawerMatchers.isClosed;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

@RunWith(AndroidJUnit4.class)
public class SearchScopeTest {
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
        uiTestUtils.addLocalFeedData(false);
        PersonalQueue queue = new PersonalQueue(0, "Relaxed", false, Collections.emptySet(), Collections.emptySet());
        DBWriter.savePersonalQueue(context, queue).get();
        DBWriter.addToPersonalQueue(context, queue, uiTestUtils.hostedFeeds.get(2).getItems().get(3)).get();
        activityRule.launchActivity(new Intent());
        EspressoTestUtils.waitForViewGlobally(withId(R.id.searchBar), 5000);
        onView(withId(R.id.searchBar)).perform(click());
        EspressoTestUtils.waitForViewGlobally(withId(R.id.filter_chips), 5000);
    }

    @After
    public void tearDown() throws Exception {
        activityRule.finishActivity();
        uiTestUtils.tearDown();
    }

    @Test
    public void testSearchScopes() {
        onView(withId(androidx.appcompat.R.id.search_src_text)).perform(replaceText("Item 4"), closeSoftKeyboard());
        selectScope(R.string.search_scope_episodes);
        EspressoTestUtils.waitForViewGlobally(allOf(withText("Feed 1: Item 4"), isDisplayed()), 5000);

        selectScope(R.string.search_scope_queues);
        EspressoTestUtils.waitForViewGlobally(withText(R.string.search_all_queues), 5000);
        onView(withText("Relaxed")).perform(click());
        EspressoTestUtils.waitForViewGlobally(allOf(withText("Feed 3: Item 4"), isDisplayed()), 5000);
        onView(withText("Feed 1: Item 4")).check(doesNotExist());

        onView(withId(androidx.appcompat.R.id.search_src_text)).perform(replaceText("Title 1"), closeSoftKeyboard());
        selectScope(R.string.search_scope_podcasts);
        EspressoTestUtils.waitForViewGlobally(allOf(withText("Title 1"),
                isDescendantOfA(withId(R.id.podcastList)), isDisplayed()), 5000);
        onView(allOf(withText("Title 1"), isDescendantOfA(withId(R.id.podcastList)))).perform(click());
        EspressoTestUtils.waitForViewGlobally(allOf(withText("Title 1"),
                isDescendantOfA(withId(R.id.appBar)), isDisplayed()), 5000);
    }

    @Test
    public void testOnlineScopeWaitsForSubmit() {
        selectScope(R.string.search_scope_online);
        EspressoTestUtils.waitForViewGlobally(allOf(withText(R.string.search_online_hint), isDisplayed()), 5000);
    }

    @Test
    public void testSearchFromSideMenu() {
        activityRule.finishActivity();
        activityRule.launchActivity(new Intent());
        EspressoTestUtils.waitForViewGlobally(withId(R.id.drawer_layout), 5000);
        onView(withId(R.id.drawer_layout)).perform(DrawerActions.open());
        onView(withId(R.id.nav_search)).perform(click());
        EspressoTestUtils.waitForViewGlobally(allOf(withId(R.id.filter_chips), isDisplayed()), 5000);
        onView(withId(R.id.drawer_layout)).check(matches(isClosed()));
    }

    private void selectScope(int label) {
        onView(allOf(withText(label), isDescendantOfA(withId(R.id.filter_chips)))).perform(scrollTo(), click());
    }
}
