package de.test.antennapod.ui;

import android.content.Intent;
import androidx.test.espresso.intent.rule.IntentsTestRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.ui.screen.home.HomeFragment;
import de.test.antennapod.EspressoTestUtils;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;

@RunWith(AndroidJUnit4.class)
public class EmptyHomeTest {
    @Rule
    public IntentsTestRule<MainActivity> activityRule = new IntentsTestRule<>(MainActivity.class, false, false);

    @Before
    public void setUp() {
        EspressoTestUtils.clearPreferences();
        EspressoTestUtils.clearDatabase();
        EspressoTestUtils.setLaunchScreen(HomeFragment.TAG);
        activityRule.launchActivity(new Intent());
    }

    @Test
    public void testQueuesCanBeCreatedWithoutPodcasts() {
        EspressoTestUtils.waitForViewGlobally(withText(R.string.home_welcome_title), 10000);
        EspressoTestUtils.waitForViewGlobally(withText(R.string.home_personal_queues_title), 5000);
        onView(withText(R.string.home_recently_played_title)).check(matches(not(isDisplayed())));
        onView(withText(R.string.personal_queue_new)).perform(click());
        EspressoTestUtils.waitForViewGlobally(withId(R.id.nameInput), 5000);
        onView(withId(R.id.nameInput)).perform(replaceText("Study"), closeSoftKeyboard());
        onView(withText(R.string.confirm_label)).perform(click());
        EspressoTestUtils.waitForViewGlobally(withText("Study"), 5000);
    }
}
