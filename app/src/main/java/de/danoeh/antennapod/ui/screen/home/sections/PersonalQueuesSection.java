package de.danoeh.antennapod.ui.screen.home.sections;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.databinding.PersonalQueueItemBinding;
import de.danoeh.antennapod.event.PersonalQueuesEvent;
import de.danoeh.antennapod.event.QueueEvent;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.ui.screen.home.HomeSection;
import de.danoeh.antennapod.ui.screen.queue.PersonalQueueDialogs;
import de.danoeh.antennapod.ui.screen.queue.PersonalQueueEditDialog;
import de.danoeh.antennapod.ui.screen.queue.QueueFragment;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.ArrayList;
import java.util.List;

public class PersonalQueuesSection extends HomeSection {
    public static final String TAG = "PersonalQueuesSection";
    private final QueuesAdapter adapter = new QueuesAdapter();
    private List<PersonalQueue> queues = new ArrayList<>();
    private Disposable disposable;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        final View view = super.onCreateView(inflater, container, savedInstanceState);
        viewBinding.recyclerView.setLayoutManager(
                new LinearLayoutManager(getContext(), RecyclerView.HORIZONTAL, false));
        viewBinding.recyclerView.setAdapter(adapter);
        int paddingHorizontal = (int) (12 * getResources().getDisplayMetrics().density);
        viewBinding.recyclerView.setPadding(paddingHorizontal, 0, paddingHorizontal, 0);
        viewBinding.emptyLabel.setText(R.string.home_personal_queues_empty_text);
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        loadItems();
    }

    @Override
    public void onStop() {
        super.onStop();
        if (disposable != null) {
            disposable.dispose();
        }
    }

    @Override
    protected void handleMoreClick() {
        new PersonalQueueEditDialog(requireContext(), null).show();
    }

    @Override
    protected String getSectionTitle() {
        return getString(R.string.home_personal_queues_title);
    }

    @Override
    protected String getMoreLinkTitle() {
        return getString(R.string.personal_queue_new);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onPersonalQueuesChanged(PersonalQueuesEvent event) {
        loadItems();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onQueueChanged(QueueEvent event) {
        loadItems();
    }

    private void loadItems() {
        if (disposable != null) {
            disposable.dispose();
        }
        disposable = Observable.fromCallable(DBReader::getPersonalQueues)
                .subscribeOn(Schedulers.computation())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(result -> {
                    queues = result;
                    adapter.notifyDataSetChanged();
                    viewBinding.emptyLabel.setVisibility(queues.isEmpty() ? View.VISIBLE : View.GONE);
                }, error -> Log.e(TAG, Log.getStackTraceString(error)));
    }

    private void openQueue(PersonalQueue queue) {
        DBWriter.activatePersonalQueue(requireContext().getApplicationContext(), queue.getId());
        ((MainActivity) requireActivity()).loadChildFragment(new QueueFragment());
    }

    private void showMenu(View anchor, PersonalQueue queue) {
        PopupMenu popupMenu = new PopupMenu(requireContext(), anchor);
        popupMenu.inflate(R.menu.personal_queue);
        popupMenu.getMenu().findItem(R.id.delete_personal_queue).setVisible(!queue.isActive());
        popupMenu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.edit_personal_queue) {
                new PersonalQueueEditDialog(requireContext(), queue).show();
                return true;
            } else if (item.getItemId() == R.id.delete_personal_queue) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.delete_label)
                        .setMessage(getString(R.string.personal_queue_delete_confirmation,
                                PersonalQueueDialogs.getDisplayName(requireContext(), queue)))
                        .setPositiveButton(R.string.delete_label, (dialog, which) ->
                                DBWriter.deletePersonalQueue(queue.getId()))
                        .setNegativeButton(R.string.cancel_label, null)
                        .show();
                return true;
            }
            return false;
        });
        popupMenu.show();
    }

    private class QueuesAdapter extends RecyclerView.Adapter<QueueViewHolder> {
        @NonNull
        @Override
        public QueueViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new QueueViewHolder(PersonalQueueItemBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull QueueViewHolder holder, int position) {
            PersonalQueue queue = queues.get(position);
            String count = getResources().getQuantityString(R.plurals.num_episodes, queue.getSize(), queue.getSize());
            holder.binding.nameLabel.setText(PersonalQueueDialogs.getDisplayName(requireContext(), queue));
            holder.binding.countLabel.setText(queue.isActive()
                    ? getString(R.string.personal_queue_active, count) : count);
            holder.binding.nextLabel.setText(queue.getNextEpisodeTitle());
            holder.binding.playButton.setEnabled(queue.getSize() > 0);
            holder.binding.playButton.setOnClickListener(v ->
                    PersonalQueueDialogs.activateAndPlay(requireContext(), queue));
            holder.binding.menuButton.setOnClickListener(v -> showMenu(v, queue));
            holder.binding.card.setOnClickListener(v -> openQueue(queue));
        }

        @Override
        public int getItemCount() {
            return queues.size();
        }
    }

    private static class QueueViewHolder extends RecyclerView.ViewHolder {
        private final PersonalQueueItemBinding binding;

        QueueViewHolder(PersonalQueueItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
