package com.brouken.player;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.List;

public class QueueBottomSheetDialogFragment extends AppBottomSheetDialogFragment {

    public interface Listener {
        void onSelectQueueItem(@NonNull Uri uri);
    }

    @Nullable
    private Listener mListener;
    @Nullable
    private Uri mCurrentUri;

    public static QueueBottomSheetDialogFragment newInstance(@Nullable Uri currentUri) {
        QueueBottomSheetDialogFragment f = new QueueBottomSheetDialogFragment();
        Bundle args = new Bundle();
        if (currentUri != null) {
            args.putParcelable("current_uri", currentUri);
        }
        f.setArguments(args);
        return f;
    }

    public void setListener(@Nullable Listener listener) {
        this.mListener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Context themedContext = new androidx.appcompat.view.ContextThemeWrapper(requireContext(), R.style.Theme_FolderBrowser);
        LayoutInflater themedInflater = inflater.cloneInContext(themedContext);
        return themedInflater.inflate(R.layout.sheet_queue, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            mCurrentUri = getArguments().getParcelable("current_uri");
        }

        ImageButton btnClose = view.findViewById(R.id.button_sheet_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dismiss());
        }

        Context ctx = view.getContext();
        PlaylistManager.restore(ctx);
        List<Uri> items = PlaylistManager.getItems();
        if (items.isEmpty() && mCurrentUri != null) {
            items.add(mCurrentUri);
        }

        TextView textCount = view.findViewById(R.id.text_queue_count);
        RecyclerView recyclerView = view.findViewById(R.id.recycler_queue);
        TextView emptyView = view.findViewById(R.id.text_queue_empty);

        if (items.isEmpty()) {
            if (recyclerView != null) recyclerView.setVisibility(View.GONE);
            if (emptyView != null) emptyView.setVisibility(View.VISIBLE);
            return;
        }

        int currentIndex = -1;
        if (mCurrentUri != null) {
            for (int i = 0; i < items.size(); i++) {
                if (mCurrentUri.equals(items.get(i))) {
                    currentIndex = i;
                    break;
                }
            }
        }

        if (textCount != null) {
            if (currentIndex >= 0) {
                textCount.setText((currentIndex + 1) + " / " + items.size());
            } else {
                textCount.setText(items.size() + " videos");
            }
            textCount.setVisibility(View.VISIBLE);
        }

        if (recyclerView != null) {
            LinearLayoutManager lm = new LinearLayoutManager(ctx);
            recyclerView.setLayoutManager(lm);
            QueueAdapter adapter = new QueueAdapter(items, mCurrentUri, uri -> {
                if (mListener != null) {
                    mListener.onSelectQueueItem(uri);
                }
                dismiss();
            });
            recyclerView.setAdapter(adapter);
            if (currentIndex > 0) {
                int target = currentIndex;
                recyclerView.post(() -> lm.scrollToPositionWithOffset(target, Utils.dpToPx(24)));
            }
        }
    }

    private static final class QueueAdapter extends RecyclerView.Adapter<QueueAdapter.VH> {
        private final List<Uri> items;
        @Nullable
        private final Uri currentUri;
        private final Listener listener;

        QueueAdapter(List<Uri> items, @Nullable Uri currentUri, Listener listener) {
            this.items = items;
            this.currentUri = currentUri;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_queue_video, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Uri uri = items.get(position);
            Context ctx = holder.itemView.getContext();
            String name = Utils.getFileName(ctx, uri);
            if (name == null || name.isEmpty()) {
                name = uri.getLastPathSegment() != null ? uri.getLastPathSegment() : uri.toString();
            }
            holder.title.setText(name);

            boolean isCurrent = currentUri != null && currentUri.equals(uri);
            int accent = DinoTheme.color(ctx);
            if (isCurrent) {
                holder.index.setVisibility(View.GONE);
                holder.playingIcon.setVisibility(View.VISIBLE);
                holder.status.setText("Now playing");
                holder.status.setVisibility(View.VISIBLE);
                holder.title.setTextColor(accent);
                holder.card.setStrokeColor(accent);
                holder.card.setStrokeWidth(0);
                holder.status.setTextColor(accent);
                holder.playingIcon.setColorFilter(accent);
                holder.card.setCardBackgroundColor(android.graphics.Color.TRANSPARENT);
            } else {
                holder.index.setText(String.valueOf(position + 1));
                holder.index.setVisibility(View.VISIBLE);
                holder.playingIcon.setVisibility(View.GONE);
                holder.status.setVisibility(View.GONE);
                holder.title.setTextColor(ContextCompat.getColor(ctx, R.color.app_text));
                holder.card.setStrokeColor(ContextCompat.getColor(ctx, R.color.app_border));
                holder.card.setStrokeWidth(0);
                holder.card.setCardBackgroundColor(android.graphics.Color.TRANSPARENT);
            }

            holder.card.setOnClickListener(v -> listener.onSelectQueueItem(uri));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static final class VH extends RecyclerView.ViewHolder {
            final MaterialCardView card;
            final TextView index;
            final ImageView playingIcon;
            final TextView title;
            final TextView status;

            VH(@NonNull View itemView) {
                super(itemView);
                card = itemView.findViewById(R.id.card_queue_item);
                index = itemView.findViewById(R.id.text_queue_index);
                playingIcon = itemView.findViewById(R.id.icon_queue_playing);
                title = itemView.findViewById(R.id.text_queue_title);
                status = itemView.findViewById(R.id.text_queue_status);
            }
        }
    }
}
