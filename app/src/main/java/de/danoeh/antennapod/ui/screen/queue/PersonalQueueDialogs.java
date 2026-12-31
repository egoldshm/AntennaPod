package de.danoeh.antennapod.ui.screen.queue;

import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.playback.service.PlaybackServiceStarter;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;

import java.util.List;

public class PersonalQueueDialogs {
    private static final String TAG = "PersonalQueueDialogs";

    private PersonalQueueDialogs() {
    }

    @NonNull
    public static String getDisplayName(@NonNull Context context, @NonNull PersonalQueue queue) {
        return queue.getName().isEmpty() ? context.getString(R.string.personal_queue_main) : queue.getName();
    }

    public static void showSwitchDialog(@NonNull Context context) {
        Single.fromCallable(DBReader::getPersonalQueues)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(queues -> {
                    if (queues.isEmpty()) {
                        new PersonalQueueEditDialog(context, null).show();
                        return;
                    }
                    int activePosition = -1;
                    for (int i = 0; i < queues.size(); i++) {
                        if (queues.get(i).isActive()) {
                            activePosition = i;
                        }
                    }
                    new MaterialAlertDialogBuilder(context)
                            .setTitle(R.string.personal_queue_switch)
                            .setSingleChoiceItems(getLabels(context, queues), activePosition, (dialog, which) -> {
                                DBWriter.activatePersonalQueue(context.getApplicationContext(),
                                        queues.get(which).getId());
                                dialog.dismiss();
                            })
                            .setNeutralButton(R.string.personal_queue_new, (dialog, which) ->
                                    new PersonalQueueEditDialog(context, null).show())
                            .setNegativeButton(R.string.cancel_label, null)
                            .show();
                }, error -> Log.e(TAG, Log.getStackTraceString(error)));
    }

    public static void showAddDialog(@NonNull Context context, @NonNull FeedItem item) {
        Single.fromCallable(DBReader::getPersonalQueues)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(queues -> {
                    if (queues.isEmpty()) {
                        new PersonalQueueEditDialog(context, null).show();
                        return;
                    }
                    new MaterialAlertDialogBuilder(context)
                            .setTitle(R.string.personal_queue_add_episode)
                            .setItems(getLabels(context, queues), (dialog, which) ->
                                    DBWriter.addToPersonalQueue(context.getApplicationContext(),
                                            queues.get(which), item))
                            .setNegativeButton(R.string.cancel_label, null)
                            .show();
                }, error -> Log.e(TAG, Log.getStackTraceString(error)));
    }

    public static void activateAndPlay(@NonNull Context context, @NonNull PersonalQueue queue) {
        Context appContext = context.getApplicationContext();
        Observable.fromCallable(() -> {
            DBWriter.activatePersonalQueue(appContext, queue.getId()).get();
            return DBReader.getQueue();
        })
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(items -> {
                    if (!items.isEmpty() && items.get(0).getMedia() != null) {
                        new PlaybackServiceStarter(appContext, items.get(0).getMedia()).start();
                    }
                }, error -> Log.e(TAG, Log.getStackTraceString(error)));
    }

    private static String[] getLabels(@NonNull Context context, @NonNull List<PersonalQueue> queues) {
        String[] labels = new String[queues.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = getDisplayName(context, queues.get(i)) + " · " + context.getResources().getQuantityString(
                    R.plurals.num_episodes, queues.get(i).getSize(), queues.get(i).getSize());
        }
        return labels;
    }
}
