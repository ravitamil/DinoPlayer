package com.brouken.player;

import android.content.Context;
import android.net.Uri;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.ProgressBar;
import java.util.Map;

import androidx.annotation.NonNull;
import androidx.documentfile.provider.DocumentFile;
import androidx.recyclerview.widget.RecyclerView;
import androidx.core.content.ContextCompat;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.Date;
import java.util.List;

public class FolderBrowserAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static class BrowserItem {
        public static final int TYPE_FOLDER = 1;
        public static final int TYPE_VIDEO = 2;

        MediaScanner.VideoItem video;
        String branch;
        BrowserItem(MediaScanner.VideoItem source) {
            this(TYPE_VIDEO, source.uri, source.name, source.path, source.size, source.dateAdded,
                    source.duration, source.isHidden, 0, null);
            video = source;
        }

        public final int type;
        public final Uri uri;
        public final DocumentFile file;
        public final String name;
        public final String path;
        public final long size;
        public final long lastModified;
        public final long duration;
        public final boolean isHidden;
        public final int videoCount;
        public final MediaScanner.VideoFolder folder;

        public BrowserItem(int type, Uri uri, String name, String path, long size, long lastModified, long duration, boolean isHidden, int videoCount, MediaScanner.VideoFolder folder) {
            this.type = type;
            this.uri = uri;
            this.file = null;
            this.name = name;
            this.path = path;
            this.size = size;
            this.lastModified = lastModified;
            this.duration = duration;
            this.isHidden = isHidden;
            this.videoCount = videoCount;
            this.folder = folder;
        }

        public BrowserItem(int type, DocumentFile file, String name, long size, long lastModified, boolean isHidden) {
            this.type = type;
            this.uri = file != null ? file.getUri() : null;
            this.file = file;
            this.name = name;
            this.path = file != null ? file.getUri().toString() : "";
            this.size = size;
            this.lastModified = lastModified;
            this.duration = 0;
            this.isHidden = isHidden;
            this.videoCount = 0;
            this.folder = null;
        }
    }

    public interface OnItemClickListener {
        void onFolderClick(BrowserItem folderItem);
        default void onFolderLongClick(BrowserItem folderItem) {}
        void onVideoClick(BrowserItem videoItem);
        void onVideoActions(BrowserItem videoItem);
        default void onVideoLongClick(BrowserItem videoItem) {}
    }

    private LibraryOptions display;
    private final Context context;
    private final List<BrowserItem> items = new ArrayList<>();
    private final OnItemClickListener listener;
    private final DateFormat dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM);
    private Map<String, WatchHistory.Entry> history;
    private String lastWatched;
    private Map<String,CaptionWorkStore.Entry> captionStates=new java.util.HashMap<>();
    private java.util.Set<String> historyScope;

    public FolderBrowserAdapter(Context context, OnItemClickListener listener) {
        this.context = context;
        display = new LibraryOptions(context, new Prefs(context).sortMode);
        this.listener = listener;
        history = new WatchHistory(context).snapshot();
    }

    List<BrowserItem> orderedVideos(MediaScanner.VideoFolder folder) {
        List<BrowserItem> source = new ArrayList<>();
        for (MediaScanner.VideoItem video : folder.videos) source.add(new BrowserItem(video));
        return display.project(source, false, history);
    }

    void display(LibraryOptions options, List<BrowserItem> source, boolean root) {
        display = options;
        List<BrowserItem> projected = options.project(source, root, history);
        setHistoryScope(projected);
        setItems(projected);
    }

    private View inflateRow(android.view.LayoutInflater inflater, int resource, ViewGroup parent) {
        View card = inflater.inflate(resource, parent, false);
        if (display.layout == 0) return card;
        android.widget.LinearLayout row = (android.widget.LinearLayout) ((ViewGroup) card).getChildAt(0);
        row.setOrientation(android.widget.LinearLayout.VERTICAL);
        row.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        ViewGroup.MarginLayoutParams cardParams = (ViewGroup.MarginLayoutParams) card.getLayoutParams();
        cardParams.setMarginStart(Utils.dpToPx(4));
        cardParams.setMarginEnd(Utils.dpToPx(4));
        row.getChildAt(0).setLayoutParams(new android.widget.LinearLayout.LayoutParams(-1, Utils.dpToPx(92)));
        android.widget.LinearLayout.LayoutParams info = new android.widget.LinearLayout.LayoutParams(-1,-2);
        info.topMargin = Utils.dpToPx(8);
        row.getChildAt(1).setLayoutParams(info);
        if (resource == R.layout.item_browser_folder) row.getChildAt(2).setVisibility(View.GONE);
        else {
            View more = row.getChildAt(2);
            row.removeView(more);
            android.widget.FrameLayout.LayoutParams button = new android.widget.FrameLayout.LayoutParams(
                    Utils.dpToPx(40), Utils.dpToPx(40), android.view.Gravity.END | android.view.Gravity.TOP);
            more.setBackgroundColor(0x77000000);
            ((android.widget.FrameLayout) card).addView(more, button);
        }
        return card;
    }

    public void setItems(List<BrowserItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        captionStates=new CaptionWorkStore(context).snapshot(CaptionPackages.get(context).selected(),items);
        updateLastWatched();
        notifyDataSetChanged();
    }

    public void refreshHistory() {
        history = new WatchHistory(context).snapshot();
        captionStates=new CaptionWorkStore(context).snapshot(CaptionPackages.get(context).selected(),items);
        updateLastWatched();
        notifyDataSetChanged();
    }

    public void refreshCaptionStates() {
        captionStates=new CaptionWorkStore(context).snapshot(CaptionPackages.get(context).selected(),items);
        if(!items.isEmpty())notifyItemRangeChanged(0,items.size(),"captions");
    }

    @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder,int position,java.util.List<Object> payloads) {
        if(!payloads.isEmpty() && holder instanceof VideoViewHolder)((VideoViewHolder)holder).bindCaption(items.get(position));
        else onBindViewHolder(holder,position);
    }

    public void setHistoryScope(List<BrowserItem> scope) {
        historyScope = scope == null ? null : new java.util.HashSet<>();
        if (scope != null) for (BrowserItem item : scope) {
            if (item.uri != null) historyScope.add(item.uri.toString());
        }
        updateLastWatched();
    }

    private void updateLastWatched() {
        lastWatched = null;
        long latest = 0;
        for (Map.Entry<String, WatchHistory.Entry> saved : history.entrySet()) {
            String key = saved.getKey();
            WatchHistory.Entry entry = saved.getValue();
            if ((historyScope == null || historyScope.contains(key)) && entry.updated > latest) {
                latest = entry.updated;
                lastWatched = key;
            }
        }
    }

    public interface SelectionListener {
        void onSelectionChanged(int count);
    }

    private boolean isSelectionMode = false;
    private final Set<Uri> selectedUris = new LinkedHashSet<>();
    private SelectionListener selectionListener;

    public void setSelectionListener(SelectionListener listener) {
        this.selectionListener = listener;
    }

    public boolean isSelectionMode() {
        return isSelectionMode;
    }

    public void setSelectionMode(boolean enabled) {
        if (this.isSelectionMode != enabled) {
            this.isSelectionMode = enabled;
            if (!enabled) {
                selectedUris.clear();
                if (selectionListener != null) {
                    selectionListener.onSelectionChanged(0);
                }
            }
            notifyDataSetChanged();
        }
    }

    public void toggleSelection(Uri uri) {
        if (uri == null) return;
        if (selectedUris.contains(uri)) {
            selectedUris.remove(uri);
        } else {
            selectedUris.add(uri);
        }
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(selectedUris.size());
        }
    }

    public int getSelectedCount() {
        return selectedUris.size();
    }

    public int getVideoCount() {
        int count = 0;
        for (BrowserItem item : items) {
            if (item.type == BrowserItem.TYPE_VIDEO) count++;
        }
        return count;
    }

    public boolean areAllVideosSelected() {
        int count = getVideoCount();
        return count > 0 && selectedUris.size() >= count;
    }

    public void toggleSelectAllVideos() {
        if (areAllVideosSelected()) {
            clearSelection();
        } else {
            selectAllVideos();
        }
    }

    public void selectAllVideos() {
        for (BrowserItem item : items) {
            if (item.type == BrowserItem.TYPE_VIDEO && item.uri != null) {
                selectedUris.add(item.uri);
            }
        }
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(selectedUris.size());
        }
    }

    public void clearSelection() {
        selectedUris.clear();
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(0);
        }
    }

    public List<Uri> getSelectedUris() {
        return new ArrayList<>(selectedUris);
    }

    public List<BrowserItem> getSelectedItems() {
        List<BrowserItem> result = new ArrayList<>();
        for (BrowserItem item : items) {
            Uri videoUri = item.uri != null ? item.uri : (item.file != null ? item.file.getUri() : null);
            if (item.type == BrowserItem.TYPE_VIDEO && videoUri != null && selectedUris.contains(videoUri)) {
                result.add(item);
            }
        }
        return result;
    }

    public List<BrowserItem> getItems() {
        return items;
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == BrowserItem.TYPE_FOLDER) {
            View view = inflateRow(inflater, R.layout.item_browser_folder, parent);
            return new FolderViewHolder(view);
        } else {
            View view = inflateRow(inflater, R.layout.item_browser_video, parent);
            return new VideoViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        BrowserItem item = items.get(position);
        if (holder instanceof FolderViewHolder) {
            ((FolderViewHolder) holder).bind(item);
        } else if (holder instanceof VideoViewHolder) {
            ((VideoViewHolder) holder).bind(item);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class FolderViewHolder extends RecyclerView.ViewHolder {
        private final TextView textName;
        private final TextView textInfo;
        private final ImageView imagePoster;
        private final ImageView imageIcon;

        FolderViewHolder(@NonNull View itemView) {
            super(itemView);
            textName = itemView.findViewById(R.id.text_folder_name);
            textInfo = itemView.findViewById(R.id.text_folder_info);
            imagePoster = itemView.findViewById(R.id.image_folder_poster);
            imageIcon = itemView.findViewById(R.id.image_folder_icon);
        }

        void bind(BrowserItem item) {
            textName.setText(item.name);

            StringBuilder info = new StringBuilder();
            if (item.videoCount > 0) {
                info.append(item.videoCount).append(item.videoCount == 1 ? " video" : " videos");
            } else {
                info.append(context.getString(R.string.folder));
            }

            if (item.isHidden) {
                info.append(" • ").append(context.getString(R.string.hidden_folder));
                textInfo.setTextColor(DinoTheme.color(context));
            } else {
                textInfo.setTextColor(context.getResources().getColor(R.color.app_text_secondary));
            }
            if (display.has(LibraryOptions.PATH) && item.path != null)
                info.append("  /  ").append(item.path);
            textInfo.setText(info.toString());

            if (display.has(LibraryOptions.THUMB) && item.uri != null) {
                ThumbnailLoader.getInstance().load(context, item.uri, imagePoster, null, null, null, thumbnailVersion(item));
                imagePoster.setVisibility(View.VISIBLE);
                imageIcon.setAlpha(0.6f);
            } else {
                imagePoster.setTag(null);
                imagePoster.setImageDrawable(null);
                imagePoster.setVisibility(View.GONE);
                imageIcon.setAlpha(1.0f);
            }

            itemView.setClickable(true);
            itemView.setLongClickable(true);
            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onFolderClick(item);
                }
            });
            itemView.setOnLongClickListener(v -> {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                if (listener != null) {
                    listener.onFolderLongClick(item);
                }
                return true;
            });
        }
    }

    class VideoViewHolder extends RecyclerView.ViewHolder {
        private final TextView textName;
        private final TextView textInfo;
        private final ImageView imageThumbnail;
        private final TextView textDuration;
        private final TextView textResolution;
        private final ProgressBar watchProgress;
        private final TextView captionStatus;
        private final com.google.android.material.card.MaterialCardView cardVideo;
        private final ImageView imageSelectionCheck;
        private final View videoActions;

        VideoViewHolder(@NonNull View itemView) {
            super(itemView);
            cardVideo = itemView instanceof com.google.android.material.card.MaterialCardView ? (com.google.android.material.card.MaterialCardView) itemView : null;
            imageSelectionCheck = itemView.findViewById(R.id.image_selection_check);
            videoActions = itemView.findViewById(R.id.video_actions);
            textName = itemView.findViewById(R.id.text_video_name);
            textInfo = itemView.findViewById(R.id.text_video_info);
            imageThumbnail = itemView.findViewById(R.id.image_video_thumbnail);
            textDuration = itemView.findViewById(R.id.text_video_duration);
            textResolution = itemView.findViewById(R.id.text_video_resolution);
            watchProgress = itemView.findViewById(R.id.watch_progress);
            captionStatus=itemView.findViewById(R.id.caption_work_status);
        }

        void bindCaption(BrowserItem item) {
            CaptionWorkStore.Entry state=item.uri==null?null:captionStates.get(item.uri.toString());
            captionStatus.setText(state==null?"":state.label());captionStatus.setVisibility(state==null?View.GONE:View.VISIBLE);
        }

        void bind(BrowserItem item) {
            textName.setText(display.has(LibraryOptions.EXT) ? item.name :
                    item.name.substring(0,item.name.length()-LibraryOptions.extension(item.name).length()));
            bindCaption(item);

            Uri videoUri = item.uri != null ? item.uri : (item.file != null ? item.file.getUri() : null);
            boolean isSelected = videoUri != null && selectedUris.contains(videoUri);

            if (isSelectionMode) {
                if (imageSelectionCheck != null) {
                    imageSelectionCheck.setVisibility(View.VISIBLE);
                    int accentColor = DinoTheme.color(context);
                    if (isSelected) {
                        imageSelectionCheck.setImageResource(R.drawable.ic_check_circle_24dp);
                        imageSelectionCheck.setColorFilter(accentColor);
                    } else {
                        imageSelectionCheck.setImageResource(R.drawable.ic_check_circle_outline_24dp);
                        imageSelectionCheck.setColorFilter(0xCCFFFFFF);
                    }
                    imageSelectionCheck.setBackgroundResource(R.drawable.circular_control_small_background);
                }
                if (cardVideo != null) {
                    int accentColor = DinoTheme.color(context);
                    int borderColor = ContextCompat.getColor(context, R.color.app_border);
                    cardVideo.setStrokeColor(isSelected ? accentColor : borderColor);
                    cardVideo.setStrokeWidth(isSelected ? Utils.dpToPx(2) : Utils.dpToPx(1));
                    cardVideo.setCardBackgroundColor(isSelected ? 0x223DDC84 : ContextCompat.getColor(context, R.color.app_surface));
                }
                if (videoActions != null) {
                    videoActions.setVisibility(View.GONE);
                }
                itemView.setClickable(true);
                itemView.setLongClickable(true);
                itemView.setOnClickListener(v -> {
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                    toggleSelection(videoUri);
                });
                itemView.setOnLongClickListener(v -> {
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                    toggleSelection(videoUri);
                    return true;
                });
            } else {
                if (imageSelectionCheck != null) {
                    imageSelectionCheck.setVisibility(View.GONE);
                }
                if (cardVideo != null) {
                    cardVideo.setStrokeColor(ContextCompat.getColor(context, R.color.app_border));
                    cardVideo.setStrokeWidth(Utils.dpToPx(1));
                    cardVideo.setCardBackgroundColor(ContextCompat.getColor(context, R.color.app_surface));
                }
                if (videoActions != null) {
                    videoActions.setVisibility(View.VISIBLE);
                    videoActions.setOnClickListener(v -> listener.onVideoActions(item));
                }
                itemView.setClickable(true);
                itemView.setLongClickable(true);
                itemView.setOnLongClickListener(v -> {
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                    if (listener != null) {
                        listener.onVideoLongClick(item);
                    }
                    return true;
                });
                itemView.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onVideoClick(item);
                    }
                });
            }

            StringBuilder info = new StringBuilder();
            if (item.isHidden) {
                info.append(".hidden • ");
            }
            if (display.has(LibraryOptions.SIZE) && item.size > 0) {
                info.append(Formatter.formatFileSize(context, item.size));
            }
            if (display.has(LibraryOptions.DATE) && item.lastModified > 0) {
                if (info.length() > 0 && !info.toString().endsWith("• ")) {
                    info.append(" • ");
                }
                info.append(dateFormat.format(new Date(item.lastModified)));
            }

            WatchHistory.Entry watched = videoUri == null ? null : history.get(videoUri.toString());
            boolean last = videoUri != null && videoUri.toString().equals(lastWatched);
            boolean completed = watched != null && watched.completed;
            itemView.setAlpha(completed && !last ? 0.70f : 1f);
            imageThumbnail.setAlpha(completed && !last ? 0.65f : 1f);
            int percent = (watched == null) ? 0 : WatchProgress.percent(watched.position, watched.duration, completed);
            watchProgress.setProgress(percent);
            watchProgress.setVisibility(percent > 0 ? View.VISIBLE : View.GONE);
            String accessibility = item.name;
            if (watched != null) {
                String status = watched.completed ? context.getString(R.string.watched)
                        : context.getString(R.string.continue_from, formatPosition(watched.position));
                if (last) {
                    status = context.getString(R.string.last_watched) + " · " + status;
                }
                accessibility += ", " + status;
            }
            itemView.setContentDescription(accessibility);
            boolean thumb = display.has(LibraryOptions.THUMB) || isSelectionMode;
            View preview = (View) imageThumbnail.getParent().getParent();
            preview.setVisibility(thumb ? View.VISIBLE : View.GONE);
            if (display.has(LibraryOptions.PLAYED) && watched != null)
                appendField(info, dateFormat.format(new Date(watched.updated)));
            if (display.has(LibraryOptions.PATH)) appendField(info, item.path);
            if (display.has(LibraryOptions.FPS) && item.video != null && item.video.fps > 0)
                appendField(info, Math.round(item.video.fps) + " fps");
            if (!thumb && display.has(LibraryOptions.LENGTH) && item.duration > 0)
                appendField(info, formatPosition(item.duration));
            if (!thumb && display.has(LibraryOptions.RES) && item.video != null && item.video.width > 0)
                appendField(info, item.video.width + " x " + item.video.height);
            textInfo.setText(info);
            textInfo.setVisibility(info.length() == 0 ? View.GONE : View.VISIBLE);
            textDuration.setVisibility(View.GONE);
            textResolution.setVisibility(View.GONE);
            if (thumb) ThumbnailLoader.getInstance().load(context, videoUri, imageThumbnail,
                    display.has(LibraryOptions.LENGTH) ? textDuration : null,
                    display.has(LibraryOptions.RES) ? textResolution : null, null, null, thumbnailVersion(item));
        }

        private void appendField(StringBuilder info, String value) {
            if (value == null || value.isEmpty()) return;
            if (info.length() > 0) info.append(" \u2022 ");
            info.append(value);
        }
    }

    public static String thumbnailVersion(BrowserItem item) {
        if (item.branch != null) return item.branch;
        if (item.folder != null) for (MediaScanner.VideoItem video : item.folder.videos) {
            if (video.uri.equals(item.uri)) return video.size + ":" + video.dateAdded;
        }
        return item.size + ":" + item.lastModified;
    }

    private static String formatPosition(long millis) {
        long seconds = millis / 1000;
        return seconds >= 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d",
                seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
