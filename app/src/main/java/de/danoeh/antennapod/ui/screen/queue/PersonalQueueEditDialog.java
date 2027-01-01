package de.danoeh.antennapod.ui.screen.queue;

import android.content.Context;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.databinding.PersonalQueueEditDialogBinding;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedPreferences;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

public class PersonalQueueEditDialog {
    private static final String TAG = "PersonalQueueEditDialog";
    private final Context context;
    private final PersonalQueue queue;
    private final PersonalQueueEditDialogBinding binding;

    public PersonalQueueEditDialog(@NonNull Context context, @Nullable PersonalQueue queue) {
        this.context = context;
        this.queue = queue != null ? queue.copy()
                : new PersonalQueue(0, "", false, Collections.emptySet(), Collections.emptySet());
        binding = PersonalQueueEditDialogBinding.inflate(LayoutInflater.from(context));
    }

    public void show() {
        Single.fromCallable(DBReader::getFeedList)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(this::showWithFeeds, error -> Log.e(TAG, Log.getStackTraceString(error)));
    }

    private void showWithFeeds(List<Feed> allFeeds) {
        List<Feed> feeds = new ArrayList<>();
        TreeSet<String> tagSet = new TreeSet<>(queue.getTags());
        for (Feed feed : allFeeds) {
            if (feed.getState() == Feed.STATE_SUBSCRIBED) {
                feeds.add(feed);
                tagSet.addAll(feed.getPreferences().getTags());
            }
        }
        tagSet.remove(FeedPreferences.TAG_ROOT);
        List<String> tags = new ArrayList<>(tagSet);

        binding.nameInput.setText(queue.getId() == 0 ? ""
                : PersonalQueueDialogs.getDisplayName(context, queue));
        binding.tagsButton.setEnabled(!tags.isEmpty());
        binding.tagsButton.setOnClickListener(v -> chooseTags(tags));
        binding.feedsButton.setOnClickListener(v -> chooseFeeds(feeds));
        binding.orderGroup.check(queue.isOldestFirst() ? R.id.oldestFirstRadio : R.id.newestFirstRadio);
        if (queue.getEpisodeLimit() == PersonalQueue.EPISODE_LIMIT_UNLIMITED) {
            binding.limitGroup.check(R.id.limitAllRadio);
        } else {
            binding.limitGroup.check(queue.getEpisodeLimit() == 50 ? R.id.limit50Radio : R.id.limit20Radio);
        }
        binding.limitGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.limitAllRadio) {
                queue.setEpisodeLimit(PersonalQueue.EPISODE_LIMIT_UNLIMITED);
            } else {
                queue.setEpisodeLimit(checkedId == R.id.limit50Radio ? 50 : PersonalQueue.DEFAULT_EPISODE_LIMIT);
            }
            updateLabels();
        });
        updateLabels();

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(queue.getId() == 0 ? R.string.personal_queue_new : R.string.personal_queue_edit)
                .setView(binding.getRoot())
                .setPositiveButton(R.string.confirm_label, null)
                .setNegativeButton(R.string.cancel_label, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = String.valueOf(binding.nameInput.getText()).trim();
            if (name.isEmpty()) {
                binding.nameLayout.setError(context.getString(R.string.personal_queue_name_missing));
                return;
            }
            queue.setName(name);
            queue.setOldestFirst(binding.oldestFirstRadio.isChecked());
            DBWriter.savePersonalQueue(context.getApplicationContext(), queue);
            dialog.dismiss();
        });
    }

    private void updateLabels() {
        binding.tagsButton.setText(context.getString(R.string.personal_queue_choose_tags, queue.getTags().size()));
        binding.feedsButton.setText(context.getString(R.string.personal_queue_choose_podcasts,
                queue.getFeedIds().size()));
        boolean automatic = queue.isFilledAutomatically();
        binding.orderGroup.setVisibility(automatic ? View.VISIBLE : View.GONE);
        binding.limitLabel.setVisibility(automatic ? View.VISIBLE : View.GONE);
        binding.limitGroup.setVisibility(automatic ? View.VISIBLE : View.GONE);
        if (!automatic) {
            binding.explanationLabel.setText(R.string.personal_queue_manual_explanation);
        } else if (queue.getEpisodeLimit() == PersonalQueue.EPISODE_LIMIT_UNLIMITED) {
            binding.explanationLabel.setText(R.string.personal_queue_unlimited_explanation);
        } else {
            binding.explanationLabel.setText(context.getString(R.string.personal_queue_automatic_explanation,
                    queue.getEpisodeLimit()));
        }
    }

    private void chooseTags(List<String> tags) {
        boolean[] checked = new boolean[tags.size()];
        for (int i = 0; i < checked.length; i++) {
            checked[i] = queue.getTags().contains(tags.get(i));
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.personal_queue_tags_title)
                .setMultiChoiceItems(tags.toArray(new String[0]), checked,
                        (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(R.string.confirm_label, (dialog, which) -> {
                    queue.getTags().clear();
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) {
                            queue.getTags().add(tags.get(i));
                        }
                    }
                    updateLabels();
                })
                .setNegativeButton(R.string.cancel_label, null)
                .show();
    }

    private void chooseFeeds(List<Feed> feeds) {
        String[] titles = new String[feeds.size()];
        boolean[] checked = new boolean[feeds.size()];
        for (int i = 0; i < checked.length; i++) {
            titles[i] = feeds.get(i).getTitle();
            checked[i] = queue.getFeedIds().contains(feeds.get(i).getId());
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.personal_queue_podcasts_title)
                .setMultiChoiceItems(titles, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(R.string.confirm_label, (dialog, which) -> {
                    queue.getFeedIds().clear();
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) {
                            queue.getFeedIds().add(feeds.get(i).getId());
                        }
                    }
                    updateLabels();
                })
                .setNegativeButton(R.string.cancel_label, null)
                .show();
    }
}
