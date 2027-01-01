package de.danoeh.antennapod.ui.screen;


import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.Pair;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridView;
import android.widget.ProgressBar;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import com.google.android.material.appbar.MaterialToolbar;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.event.MessageEvent;
import de.danoeh.antennapod.ui.common.Keyboard;
import de.danoeh.antennapod.ui.episodeslist.EpisodeItemListAdapter;
import de.danoeh.antennapod.ui.screen.subscriptions.HorizontalFeedListAdapter;
import de.danoeh.antennapod.ui.MenuItemUtils;
import de.danoeh.antennapod.event.EpisodeDownloadEvent;
import de.danoeh.antennapod.event.FeedItemEvent;
import de.danoeh.antennapod.event.playback.PlaybackPositionEvent;
import de.danoeh.antennapod.event.PlayerStatusEvent;
import de.danoeh.antennapod.ui.episodeslist.EpisodeMultiSelectActionHandler;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.model.feed.PersonalQueue;
import de.danoeh.antennapod.ui.episodeslist.FeedItemMenuHandler;
import de.danoeh.antennapod.net.discovery.CombinedSearcher;
import de.danoeh.antennapod.net.discovery.PodcastSearchResult;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.ui.appstartintent.OnlineFeedviewActivityStarter;
import de.danoeh.antennapod.ui.discovery.OnlineSearchAdapter;
import de.danoeh.antennapod.ui.screen.feed.FeedItemlistFragment;
import de.danoeh.antennapod.ui.screen.queue.PersonalQueueDialogs;
import de.danoeh.antennapod.ui.common.EmptyViewHandler;
import de.danoeh.antennapod.ui.episodeslist.EpisodeItemListRecyclerView;
import de.danoeh.antennapod.ui.view.FloatingSelectMenu;
import de.danoeh.antennapod.ui.common.LiftOnScrollListener;
import de.danoeh.antennapod.ui.episodeslist.EpisodeItemViewHolder;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.functions.Consumer;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import de.danoeh.antennapod.ui.screen.subscriptions.FeedMenuHandler;
import de.danoeh.antennapod.event.FeedListUpdateEvent;


/**
 * Performs a search operation on all feeds or one specific feed and displays the search result.
 */
public class SearchFragment extends Fragment implements EpisodeItemListAdapter.OnSelectModeListener {
    private static final String TAG = "SearchFragment";
    private static final String ARG_QUERY = "query";
    private static final String ARG_FEED = "feed";
    private static final String ARG_FEED_NAME = "feedName";
    private static final String ARG_SCOPE = "scope";
    private static final String ARG_QUEUE = "queue";
    private static final long QUEUE_ACTIVE = 0;
    private static final long QUEUE_ALL = -1;
    private static final int SEARCH_DEBOUNCE_INTERVAL = 1500;

    private enum Scope {
        FEED, ARCHIVE, ALL, PODCASTS, EPISODES, QUEUES, ONLINE
    }

    private final Map<Scope, Chip> scopeChips = new EnumMap<>(Scope.class);
    private EpisodeItemListAdapter adapter;
    private OnlineSearchAdapter podcastResults;
    private GridView podcastList;
    private RecyclerView recyclerViewFeeds;
    private List<Feed> ownPodcasts = Collections.emptyList();
    private Disposable disposableQueues;
    private boolean searchInterrupted = false;
    private HorizontalFeedListAdapter adapterFeeds;
    private Disposable disposableFeeds;
    private Disposable disposableEpisodes;
    private ProgressBar progressBar;
    private EmptyViewHandler emptyViewHandler;
    private EpisodeItemListRecyclerView recyclerView;
    private List<FeedItem> results;
    private ChipGroup chipGroup;
    private SearchView searchView;
    private FloatingSelectMenu floatingSelectMenu;
    private Handler automaticSearchDebouncer;
    private long lastQueryChange = 0;
    private boolean isOtherViewInFoucus = false;


    /**
     * Create a new SearchFragment that searches all feeds.
     */
    public static SearchFragment newInstance() {
        SearchFragment fragment = new SearchFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_FEED, 0);
        fragment.setArguments(args);
        return fragment;
    }

    /**
     * Create a new SearchFragment that searches all feeds with pre-defined query.
     */
    public static SearchFragment newInstance(String query) {
        SearchFragment fragment = newInstance();
        fragment.getArguments().putString(ARG_QUERY, query);
        return fragment;
    }

    /**
     * Create a new SearchFragment that searches one specific feed.
     */
    public static SearchFragment newInstance(long feed, String feedTitle) {
        SearchFragment fragment = newInstance();
        fragment.getArguments().putLong(ARG_FEED, feed);
        fragment.getArguments().putString(ARG_FEED_NAME, feedTitle);
        fragment.getArguments().putString(ARG_SCOPE, Scope.FEED.name());
        return fragment;
    }

    public static SearchFragment newQueueInstance() {
        SearchFragment fragment = newInstance();
        fragment.getArguments().putString(ARG_SCOPE, Scope.QUEUES.name());
        return fragment;
    }

    public static SearchFragment newArchiveInstance() {
        SearchFragment fragment = newInstance();
        fragment.getArguments().putString(ARG_SCOPE, Scope.ARCHIVE.name());
        return fragment;
    }

    public static SearchFragment newOnlineInstance(String query) {
        SearchFragment fragment = newInstance(query);
        fragment.getArguments().putString(ARG_SCOPE, Scope.ONLINE.name());
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        automaticSearchDebouncer = new Handler(Looper.getMainLooper());
    }

    @Override
    public void onStart() {
        super.onStart();
        if (searchInterrupted) {
            searchInterrupted = false;
            search(true);
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        searchInterrupted = progressBar.getVisibility() == View.VISIBLE;
        if (disposableFeeds != null) {
            disposableFeeds.dispose();
        }
        if (disposableEpisodes != null) {
            disposableEpisodes.dispose();
        }
        if (disposableQueues != null) {
            disposableQueues.dispose();
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View layout = inflater.inflate(R.layout.search_fragment, container, false);
        setupToolbar(layout.findViewById(R.id.toolbar));
        progressBar = layout.findViewById(R.id.progressBar);
        recyclerView = layout.findViewById(R.id.recyclerView);
        floatingSelectMenu = layout.findViewById(R.id.floatingSelectMenu);
        registerForContextMenu(recyclerView);
        adapter = new EpisodeItemListAdapter(getActivity()) {
            @Override
            public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
                super.onCreateContextMenu(menu, v, menuInfo);
                if (!inActionMode()) {
                    menu.findItem(R.id.multi_select).setVisible(true);
                }
                MenuItemUtils.setOnClickListeners(menu, SearchFragment.this::onContextItemSelected);
            }

            @Override
            protected void onSelectedItemsUpdated() {
                super.onSelectedItemsUpdated();
                FeedItemMenuHandler.onPrepareMenu(floatingSelectMenu.getMenu(), getSelectedItems(),
                        R.id.remove_inbox_item);
                floatingSelectMenu.updateItemVisibility();
            }
        };
        adapter.setOnSelectModeListener(this);
        recyclerView.setAdapter(adapter);
        recyclerView.addOnScrollListener(new LiftOnScrollListener(layout.findViewById(R.id.appbar)));

        recyclerViewFeeds = layout.findViewById(R.id.recyclerViewFeeds);
        LinearLayoutManager layoutManagerFeeds = new LinearLayoutManager(getActivity());
        layoutManagerFeeds.setOrientation(RecyclerView.HORIZONTAL);
        recyclerViewFeeds.setLayoutManager(layoutManagerFeeds);
        adapterFeeds = new HorizontalFeedListAdapter((MainActivity) getActivity()) {
            @Override
            public void onCreateContextMenu(ContextMenu contextMenu, View view,
                                            ContextMenu.ContextMenuInfo contextMenuInfo) {
                super.onCreateContextMenu(contextMenu, view, contextMenuInfo);
                MenuItemUtils.setOnClickListeners(contextMenu, SearchFragment.this::onContextItemSelected);
            }

            @Override
            protected void onClick(Feed feed) {
                if (adapter != null && adapter.inActionMode()) {
                    adapter.endSelectMode();
                }
                super.onClick(feed);
            }
        };
        recyclerViewFeeds.setAdapter(adapterFeeds);

        emptyViewHandler = new EmptyViewHandler(getContext());
        emptyViewHandler.attachToRecyclerView(recyclerView);
        emptyViewHandler.setIcon(R.drawable.ic_search);
        emptyViewHandler.setTitle(R.string.type_to_search);
        EventBus.getDefault().register(this);

        chipGroup = layout.findViewById(R.id.filter_chips);
        podcastList = layout.findViewById(R.id.podcastList);
        podcastResults = new OnlineSearchAdapter(getActivity(), new ArrayList<>());
        podcastList.setAdapter(podcastResults);
        podcastList.setOnItemClickListener((parent, view, position, id) -> onPodcastClicked(position));
        setupScopeChips();
        search(true);
        searchView.setOnQueryTextFocusChangeListener((view, hasFocus) -> {
            if (hasFocus && !isOtherViewInFoucus) {
                Keyboard.show(getContext(), view.findFocus());
            }
        });
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    Keyboard.hide(getActivity());
                }
            }
        });
        floatingSelectMenu.inflate(R.menu.episodes_apply_action_speeddial);
        floatingSelectMenu.setOnMenuItemClickListener(menuItem -> {
            if (adapter.getSelectedCount() == 0) {
                EventBus.getDefault().post(new MessageEvent(getString(R.string.no_items_selected_message)));
                return false;
            }
            new EpisodeMultiSelectActionHandler(getActivity(), menuItem.getItemId())
                    .handleAction(adapter.getSelectedItems());
            adapter.endSelectMode();
            return true;
        });

        return layout;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        EventBus.getDefault().unregister(this);
        automaticSearchDebouncer.removeCallbacksAndMessages(null);
        adapter.endSelectMode();
    }

    private void setupToolbar(MaterialToolbar toolbar) {
        toolbar.setTitle(R.string.search_label);
        toolbar.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());
        toolbar.inflateMenu(R.menu.search);

        MenuItem item = toolbar.getMenu().findItem(R.id.action_search);
        item.expandActionView();
        searchView = (SearchView) item.getActionView();
        searchView.setQueryHint(getString(R.string.search_label));
        searchView.setQuery(getArguments().getString(ARG_QUERY), false);
        searchView.requestFocus();
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String s) {
                searchView.clearFocus();
                search(true);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String s) {
                automaticSearchDebouncer.removeCallbacksAndMessages(null);
                getArguments().putString(ARG_QUERY, s);
                if (s.isEmpty() || s.endsWith(" ") || (lastQueryChange != 0
                        && System.currentTimeMillis() > lastQueryChange + SEARCH_DEBOUNCE_INTERVAL)) {
                    search(false);
                } else {
                    automaticSearchDebouncer.postDelayed(() -> {
                        search(false);
                        lastQueryChange = 0; // Don't search instantly with first symbol after some pause
                    }, SEARCH_DEBOUNCE_INTERVAL / 2);
                }
                lastQueryChange = System.currentTimeMillis();
                return false;
            }
        });
        item.setOnActionExpandListener(new MenuItem.OnActionExpandListener() {
            @Override
            public boolean onMenuItemActionExpand(MenuItem item) {
                return true;
            }

            @Override
            public boolean onMenuItemActionCollapse(MenuItem item) {
                getParentFragmentManager().popBackStack();
                return true;
            }
        });
    }

    @Override
    public boolean onContextItemSelected(@NonNull MenuItem item) {
        Feed selectedFeedItem  = adapterFeeds.getLongPressedItem();
        if (selectedFeedItem != null
                && FeedMenuHandler.onMenuItemClicked(this, item.getItemId(), selectedFeedItem)) {
            return true;
        }
        FeedItem selectedItem = adapter.getLongPressedItem();
        if (selectedItem != null) {
            if (adapter.onContextItemSelected(item)) {
                return true;
            }
            if (FeedItemMenuHandler.onMenuItemClicked(this, item.getItemId(), selectedItem)) {
                return true;
            }
        }
        return super.onContextItemSelected(item);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onFeedListChanged(FeedListUpdateEvent event) {
        search(false);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onEventMainThread(FeedItemEvent event) {
        Log.d(TAG, "onEventMainThread() called with: " + "event = [" + event + "]");
        if (event.unreadStatusChanged && event.items.isEmpty()) {
            search(false);
            return;
        }
        if (results == null) {
            return;
        } else if (adapter == null) {
            search(false);
            return;
        }
        for (int i = 0, size = event.items.size(); i < size; i++) {
            FeedItem item = event.items.get(i);
            int pos = FeedItemEvent.indexOfItemWithId(results, item.getId());
            if (pos >= 0) {
                results.remove(pos);
                results.add(pos, item);
                adapter.notifyItemChangedCompat(pos);
            }
        }
    }

    @Subscribe(sticky = true, threadMode = ThreadMode.MAIN)
    public void onEventMainThread(EpisodeDownloadEvent event) {
        if (results == null) {
            return;
        }
        for (String downloadUrl : event.getUrls()) {
            int pos = EpisodeDownloadEvent.indexOfItemWithDownloadUrl(results, downloadUrl);
            if (pos >= 0) {
                adapter.notifyItemChangedCompat(pos);
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onEventMainThread(PlaybackPositionEvent event) {
        if (adapter != null) {
            for (int i = 0; i < adapter.getItemCount(); i++) {
                EpisodeItemViewHolder holder = (EpisodeItemViewHolder) recyclerView.findViewHolderForAdapterPosition(i);
                if (holder != null && holder.isPlayingItem()) {
                    holder.notifyPlaybackPositionUpdated(event);
                    break;
                }
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onPlayerStatusChanged(PlayerStatusEvent event) {
        search(false);
    }

    private Scope getScope() {
        return Scope.valueOf(getArguments().getString(ARG_SCOPE, Scope.ALL.name()));
    }

    private void setupScopeChips() {
        if (getArguments().getLong(ARG_FEED, 0) != 0) {
            addScopeChip(Scope.FEED, getArguments().getString(ARG_FEED_NAME, ""));
        }
        if (getScope() == Scope.ARCHIVE) {
            addScopeChip(Scope.ARCHIVE, getString(R.string.archive_feed_label_noun));
        }
        addScopeChip(Scope.ALL, getString(R.string.search_scope_all));
        addScopeChip(Scope.PODCASTS, getString(R.string.search_scope_podcasts));
        addScopeChip(Scope.EPISODES, getString(R.string.search_scope_episodes));
        addScopeChip(Scope.QUEUES, getString(R.string.search_scope_queues));
        addScopeChip(Scope.ONLINE, getString(R.string.search_scope_online));
        updateScopeChips();
        if (getScope() == Scope.QUEUES) {
            loadQueues(queues -> {
                long selected = getArguments().getLong(ARG_QUEUE, QUEUE_ACTIVE);
                if (selected == QUEUE_ALL) {
                    scopeChips.get(Scope.QUEUES).setText(R.string.search_all_queues);
                    updateQueryHint();
                }
                for (PersonalQueue queue : queues) {
                    if (queue.getId() == selected || (queue.isActive() && selected == QUEUE_ACTIVE)) {
                        scopeChips.get(Scope.QUEUES).setText(PersonalQueueDialogs.getDisplayName(
                                requireContext(), queue));
                        updateQueryHint();
                    }
                }
            });
        }
    }

    private void addScopeChip(Scope scope, String text) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_tag_chip, chipGroup, false);
        chip.setId(View.generateViewId());
        chip.setText(text);
        chip.setOnClickListener(v -> {
            updateScopeChips();
            if (scope == Scope.QUEUES) {
                chooseQueue();
            } else {
                selectScope(scope);
            }
        });
        chipGroup.addView(chip);
        scopeChips.put(scope, chip);
    }

    private void updateQueryHint() {
        searchView.setQueryHint(getString(R.string.search_in_scope, scopeChips.get(getScope()).getText()));
    }

    private void updateScopeChips() {
        for (Map.Entry<Scope, Chip> entry : scopeChips.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == getScope());
        }
    }

    private void selectScope(Scope scope) {
        if (adapter.inActionMode()) {
            adapter.endSelectMode();
        }
        getArguments().putString(ARG_SCOPE, scope.name());
        updateScopeChips();
        if (scope != Scope.QUEUES) {
            scopeChips.get(Scope.QUEUES).setText(R.string.search_scope_queues);
        }
        adapterFeeds.updateData(Collections.emptyList());
        showEpisodes(Collections.emptyList());
        podcastResults.clear();
        search(true);
    }

    private void loadQueues(Consumer<List<PersonalQueue>> callback) {
        if (disposableQueues != null) {
            disposableQueues.dispose();
        }
        disposableQueues = Observable.fromCallable(DBReader::getPersonalQueues)
                .subscribeOn(Schedulers.computation())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(callback, error -> Log.e(TAG, Log.getStackTraceString(error)));
    }

    private void chooseQueue() {
        loadQueues(queues -> {
            if (queues.size() <= 1) {
                selectQueue(QUEUE_ACTIVE, getString(R.string.queue_label));
                return;
            }
            String[] names = new String[queues.size() + 1];
            names[0] = getString(R.string.search_all_queues);
            for (int i = 0; i < queues.size(); i++) {
                names[i + 1] = PersonalQueueDialogs.getDisplayName(requireContext(), queues.get(i));
            }
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.search_choose_queue)
                    .setItems(names, (dialog, which) ->
                            selectQueue(which == 0 ? QUEUE_ALL : queues.get(which - 1).getId(), names[which]))
                    .setNegativeButton(R.string.cancel_label, null)
                    .show();
        });
    }

    private void selectQueue(long queueId, String name) {
        getArguments().putLong(ARG_QUEUE, queueId);
        scopeChips.get(Scope.QUEUES).setText(name);
        selectScope(Scope.QUEUES);
    }

    private void showEpisodes(List<FeedItem> items) {
        results = new ArrayList<>(items);
        adapter.updateItems(results);
    }

    private void search(boolean startedByUser) {
        final Scope scope = getScope();
        if (scope == Scope.ONLINE && !startedByUser) {
            return;
        }
        if (disposableFeeds != null) {
            disposableFeeds.dispose();
        }
        if (disposableEpisodes != null) {
            disposableEpisodes.dispose();
        }
        updateQueryHint();
        boolean showPodcastList = scope == Scope.PODCASTS || scope == Scope.ONLINE;
        podcastList.setVisibility(showPodcastList ? View.VISIBLE : View.GONE);
        recyclerViewFeeds.setVisibility(scope == Scope.ALL || scope == Scope.ARCHIVE ? View.VISIBLE : View.GONE);
        adapterFeeds.setEndButton(R.string.search_online,
                scope == Scope.ALL ? () -> selectScope(Scope.ONLINE) : null);

        String query = searchView.getQuery().toString().trim();
        if (query.isEmpty()) {
            progressBar.setVisibility(View.GONE);
            adapterFeeds.updateData(Collections.emptyList());
            podcastResults.clear();
            showEpisodes(Collections.emptyList());
            emptyViewHandler.setTitle(scope == Scope.ONLINE
                    ? R.string.search_online_hint : R.string.type_to_search);
            return;
        }
        if (startedByUser) {
            progressBar.setVisibility(View.VISIBLE);
            emptyViewHandler.hide();
        }
        if (scope == Scope.ONLINE) {
            searchOnline(query);
            return;
        }
        final FeedItemFilter filter = scope == Scope.ARCHIVE
                ? new FeedItemFilter(FeedItemFilter.INCLUDE_ARCHIVED) : FeedItemFilter.unfiltered();
        if (scope == Scope.PODCASTS) {
            disposableFeeds = Observable.fromCallable(() -> DBReader.searchFeeds(query, filter))
                    .subscribeOn(Schedulers.computation())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(feeds -> showOwnPodcasts(feeds, query),
                            error -> Log.e(TAG, Log.getStackTraceString(error)));
            return;
        }
        final long feed = scope == Scope.FEED ? getArguments().getLong(ARG_FEED, 0) : 0;
        final long queue = getArguments().getLong(ARG_QUEUE, QUEUE_ACTIVE);
        disposableEpisodes = Observable.fromCallable(() -> {
            List<Feed> feeds = scope == Scope.ALL || scope == Scope.ARCHIVE
                    ? DBReader.searchFeeds(query, filter) : Collections.<Feed>emptyList();
            if (scope != Scope.QUEUES) {
                return new Pair<>(feeds, DBReader.searchFeedItems(feed, query, filter, scope == Scope.EPISODES));
            }
            return new Pair<>(feeds, queue == QUEUE_ALL
                    ? DBReader.searchAllQueues(query) : DBReader.searchQueue(query, queue));
        })
                .subscribeOn(Schedulers.computation())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(found -> {
                    progressBar.setVisibility(View.GONE);
                    adapterFeeds.updateData(found.first);
                    emptyViewHandler.setTitle(getString(R.string.no_results_for_query, query));
                    showEpisodes(found.second);
                    if (!found.first.isEmpty()) {
                        emptyViewHandler.hide();
                    }
                }, error -> Log.e(TAG, Log.getStackTraceString(error)));
    }

    private void showOwnPodcasts(List<Feed> feeds, String query) {
        ownPodcasts = feeds;
        List<PodcastSearchResult> podcasts = new ArrayList<>();
        for (Feed feed : feeds) {
            podcasts.add(new PodcastSearchResult(feed.getTitle(), feed.getImageUrl(), null, feed.getAuthor()));
        }
        showPodcasts(podcasts, getString(R.string.no_results_for_query, query));
    }

    private void showPodcasts(List<PodcastSearchResult> podcasts, String emptyText) {
        progressBar.setVisibility(View.GONE);
        podcastResults.clear();
        podcastResults.addAll(podcasts);
        emptyViewHandler.setTitle(emptyText);
        emptyViewHandler.updateVisibility();
        if (!podcasts.isEmpty()) {
            emptyViewHandler.hide();
        }
    }

    private void searchOnline(String query) {
        searchView.clearFocus();
        Keyboard.hide(getActivity());
        if (query.matches("http[s]?://.*")) {
            progressBar.setVisibility(View.GONE);
            startActivity(new OnlineFeedviewActivityStarter(getContext(), query).getIntent());
            return;
        }
        podcastResults.clear();
        disposableFeeds = new CombinedSearcher().search(query).subscribe(
                podcasts -> showPodcasts(podcasts, getString(R.string.no_results_for_query, query)),
                error -> {
                    Log.e(TAG, Log.getStackTraceString(error));
                    showPodcasts(Collections.emptyList(), String.valueOf(error.getLocalizedMessage()));
                });
    }

    private void onPodcastClicked(int position) {
        if (getScope() == Scope.ONLINE) {
            startActivity(new OnlineFeedviewActivityStarter(getContext(),
                    podcastResults.getItem(position).feedUrl).getIntent());
        } else {
            ((MainActivity) getActivity()).loadChildFragment(
                    FeedItemlistFragment.newInstance(ownPodcasts.get(position).getId()));
        }
    }

    @Override
    public void onStartSelectMode() {
        searchViewFocusOff();
        floatingSelectMenu.setVisibility(View.VISIBLE);
        recyclerView.setPadding(recyclerView.getPaddingLeft(), recyclerView.getPaddingTop(),
                recyclerView.getPaddingRight(),
                (int) getResources().getDimension(R.dimen.floating_select_menu_height));
    }

    @Override
    public void onEndSelectMode() {
        floatingSelectMenu.setVisibility(View.GONE);
        recyclerView.setPadding(recyclerView.getPaddingLeft(), recyclerView.getPaddingTop(),
                recyclerView.getPaddingRight(), 0);
        searchViewFocusOn();
    }

    private void searchViewFocusOff() {
        isOtherViewInFoucus = true;
        searchView.clearFocus();
    }

    private void searchViewFocusOn() {
        isOtherViewInFoucus = false;
        searchView.requestFocus();
    }
}
