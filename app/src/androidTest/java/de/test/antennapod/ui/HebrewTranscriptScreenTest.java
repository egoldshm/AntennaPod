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
import de.danoeh.antennapod.playback.service.PlaybackServiceStarter;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.storage.preferences.PlaybackPreferences;
import de.danoeh.antennapod.ui.screen.home.HomeFragment;
import de.danoeh.antennapod.ui.screen.playback.TranscriptDialogFragment;
import de.test.antennapod.EspressoTestUtils;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.awaitility.Awaitility;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertFalse;

@RunWith(AndroidJUnit4.class)
public class HebrewTranscriptScreenTest {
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
    public void testHebrewTranscriptFollowsPlayback() throws Exception {
        uiTestUtils.addHostedFeedData();
        for (Feed feed : uiTestUtils.hostedFeeds) {
            for (FeedItem item : feed.getItems()) {
                item.getMedia().setId(0);
            }
        }
        String[] lines = {
            "שלום וברוכים הבאים לשיעור היומי.",
            "היום נלמד על שמירת הלשון, ונתחיל מהמקורות.",
            "הפרק מתפרסם גם דרך Podcasting 2.0 עם תמלול.",
            "This sentence is entirely in English.",
            "נחזור עכשיו לנושא המרכזי של השיעור.",
            "בסיום נסכם את שלושת העקרונות שלמדנו."
        };
        StringBuilder vtt = new StringBuilder("WEBVTT\n\n");
        for (int i = 0; i < lines.length; i++) {
            vtt.append(String.format(Locale.US, "00:00:%02d.000 --> 00:00:%02d.000%n%s%n%n",
                    i * 9, i * 9 + 9, lines[i]));
        }
        File transcript = new File(context.getCacheDir(), "hebrew.vtt");
        FileUtils.writeStringToFile(transcript, vtt.toString(), StandardCharsets.UTF_8);
        File audio = new File(context.getCacheDir(), "silence.wav");
        writeSilence(audio, 60);
        FeedItem item = uiTestUtils.hostedFeeds.get(0).getItems().get(0);
        item.setTranscriptUrl("text/vtt", uiTestUtils.hostFile(transcript));
        uiTestUtils.addLocalFeedData(false);
        item.getMedia().setLocalFileUrl(audio.getAbsolutePath());
        item.getMedia().setDownloaded(true, System.currentTimeMillis());
        DBWriter.setFeedMedia(item.getMedia()).get();

        activityRule.launchActivity(new Intent());
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                new PlaybackServiceStarter(context, item.getMedia()).start());
        Awaitility.await().atMost(20, TimeUnit.SECONDS).until(() ->
                PlaybackPreferences.getCurrentlyPlayingFeedMediaId() == item.getMedia().getId()
                        && DBReader.getFeedMedia(item.getMedia().getId()).getPosition() > 0);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                new TranscriptDialogFragment().show(activityRule.getActivity().getSupportFragmentManager(), "t"));
        EspressoTestUtils.waitForViewGlobally(withText(lines[0]), 10000);
        screenshot("transcript");

        onView(withText(lines[2])).perform(click());
        Awaitility.await().atMost(10, TimeUnit.SECONDS).until(() -> isHighlighted(lines[2]));
        assertFalse(isHighlighted(lines[0]));
        screenshot("transcript-after-click");
        Awaitility.await().atMost(20, TimeUnit.SECONDS).until(() -> isHighlighted(lines[3]));
        screenshot("transcript-advanced");

        onView(withId(R.id.action_search)).perform(click());
        onView(withId(R.id.searchInput)).perform(replaceText("השיעור"));
        onView(withId(R.id.resultCountLabel)).check(matches(withText("1/1")));
        screenshot("transcript-search");
        EspressoTestUtils.tryKillPlaybackService();
    }

    private boolean isHighlighted(String line) {
        boolean[] result = {false};
        try {
            onView(withText(line)).check((view, error) -> result[0] = view != null && view.getAlpha() == 1.0f);
        } catch (RuntimeException e) {
            return false;
        }
        return result[0];
    }

    private void writeSilence(File file, int seconds) throws Exception {
        int length = seconds * 16000;
        ByteBuffer buffer = ByteBuffer.allocate(44 + length).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + length);
        buffer.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16);
        buffer.putShort((short) 1).putShort((short) 1).putInt(8000).putInt(16000);
        buffer.putShort((short) 2).putShort((short) 16);
        buffer.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(length);
        FileUtils.writeByteArrayToFile(file, buffer.array());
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
