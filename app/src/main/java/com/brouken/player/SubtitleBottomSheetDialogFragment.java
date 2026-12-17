package com.brouken.player;

import android.content.Context;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class SubtitleBottomSheetDialogFragment extends AppBottomSheetDialogFragment {

    public static class SubtitleTrackItem {
        public final int trackIndex;
        public final String name;
        public final String language;
        public final String codec;
        public final boolean isSelected;

        public SubtitleTrackItem(int trackIndex, String name, String language, String codec, boolean isSelected) {
            this.trackIndex = trackIndex;
            this.name = name;
            this.language = language;
            this.codec = codec;
            this.isSelected = isSelected;
        }
    }

    public interface SubtitleDialogListener {
        void onSelectTrack(int trackIndex);
        void onLoadExternalFile();
        void onToggleAiCaptions();
        void onStopAiCaptions();
        void onRegenerateAiCaptions();
        void onOffsetChanged(long newOffsetMs);
        void onOpenAppearance();
        void onEditExportSubtitles();
        void onOpenLanguageSettings();
        long getCurrentOffsetMs();
        int getCurrentTrackIndex();
        boolean isAiCaptionsActive();
        boolean isAiCaptionsGenerating();
        int getAiCaptionsPercent();
        Uri getExternalUri();
        boolean hasSubtitleForEditing();
        List<SubtitleTrackItem> getAvailableTracks();
    }

    private SubtitleDialogListener mListener;
    private TextView mTextDelayValue;
    private long mCurrentOffset = 0;

    public static SubtitleBottomSheetDialogFragment newInstance() {
        return new SubtitleBottomSheetDialogFragment();
    }

    public void setListener(SubtitleDialogListener listener) {
        this.mListener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Context themedContext = new androidx.appcompat.view.ContextThemeWrapper(requireContext(), R.style.Theme_FolderBrowser);
        LayoutInflater themedInflater = inflater.cloneInContext(themedContext);
        return themedInflater.inflate(R.layout.sheet_subtitles, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ImageButton btnClose = view.findViewById(R.id.button_sheet_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dismiss());
        }

        if (mListener != null) {
            mCurrentOffset = mListener.getCurrentOffsetMs();
        }

        mTextDelayValue = view.findViewById(R.id.text_delay_value);
        updateDelayLabel();

        View btnMinus500 = view.findViewById(R.id.button_delay_minus_500);
        if (btnMinus500 != null) btnMinus500.setOnClickListener(v -> adjustOffset(-500));

        View btnMinus100 = view.findViewById(R.id.button_delay_minus_100);
        if (btnMinus100 != null) btnMinus100.setOnClickListener(v -> adjustOffset(-100));

        View btnPlus100 = view.findViewById(R.id.button_delay_plus_100);
        if (btnPlus100 != null) btnPlus100.setOnClickListener(v -> adjustOffset(100));

        View btnPlus500 = view.findViewById(R.id.button_delay_plus_500);
        if (btnPlus500 != null) btnPlus500.setOnClickListener(v -> adjustOffset(500));

        View btnReset = view.findViewById(R.id.button_delay_reset);
        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                mCurrentOffset = 0;
                updateDelayLabel();
                if (mListener != null) mListener.onOffsetChanged(0);
            });
        }

        View btnAppearance = view.findViewById(R.id.button_subtitle_appearance);
        if (btnAppearance != null) {
            btnAppearance.setOnClickListener(v -> {
                dismiss();
                if (mListener != null) mListener.onOpenAppearance();
            });
        }

        View btnEdit = view.findViewById(R.id.button_subtitle_edit);
        if (btnEdit != null) {
            boolean canEdit = mListener != null && mListener.hasSubtitleForEditing();
            btnEdit.setVisibility(canEdit ? View.VISIBLE : View.GONE);
            btnEdit.setOnClickListener(v -> {
                dismiss();
                if (mListener != null) mListener.onEditExportSubtitles();
            });
        }

        View btnRegenerate = view.findViewById(R.id.button_subtitle_regenerate);
        if (btnRegenerate != null) {
            boolean generating = mListener != null && mListener.isAiCaptionsGenerating();
            btnRegenerate.setVisibility(generating ? View.GONE : View.VISIBLE);
            btnRegenerate.setOnClickListener(v -> {
                dismiss();
                if (mListener != null) mListener.onRegenerateAiCaptions();
            });
        }

        View btnLanguage = view.findViewById(R.id.button_subtitle_language_settings);
        if (btnLanguage != null) {
            btnLanguage.setOnClickListener(v -> {
                dismiss();
                if (mListener != null) mListener.onOpenLanguageSettings();
            });
        }

        populateTracks(view);
    }

    private void adjustOffset(long delta) {
        mCurrentOffset += delta;
        updateDelayLabel();
        if (mListener != null) {
            mListener.onOffsetChanged(mCurrentOffset);
        }
    }

    private void updateDelayLabel() {
        if (mTextDelayValue != null) {
            String formatted = (mCurrentOffset > 0 ? "+" : "") + mCurrentOffset;
            mTextDelayValue.setText(getString(R.string.subtitle_offset_label, formatted));
        }
    }

    private void populateTracks(View rootView) {
        LinearLayout tracksContainer = rootView.findViewById(R.id.layout_subtitle_tracks);
        if (tracksContainer == null || getContext() == null) return;
        tracksContainer.removeAllViews();

        Context themedContext = new androidx.appcompat.view.ContextThemeWrapper(rootView.getContext(), R.style.Theme_FolderBrowser);
        LayoutInflater inflater = LayoutInflater.from(themedContext);

        int selectedTrack = mListener != null ? mListener.getCurrentTrackIndex() : Integer.MIN_VALUE;
        boolean aiActive = mListener != null && mListener.isAiCaptionsActive();
        boolean generating = mListener != null && mListener.isAiCaptionsGenerating();
        Uri externalUri = mListener != null ? mListener.getExternalUri() : null;

        // 1. "Off"
        boolean isOff = !aiActive && (selectedTrack == Integer.MIN_VALUE || selectedTrack < 0);
        addTrackRow(tracksContainer, inflater, themedContext, getString(R.string.subtitles_off), null, null, isOff, () -> {
            if (mListener != null) mListener.onSelectTrack(Integer.MIN_VALUE);
            dismiss();
        });

        // 2. Embedded / loaded Media3 tracks
        List<SubtitleTrackItem> tracks = mListener != null ? mListener.getAvailableTracks() : new ArrayList<>();
        for (SubtitleTrackItem track : tracks) {
            boolean isSelected = !aiActive && selectedTrack == track.trackIndex;
            String name = track.name != null ? track.name : ("Track " + (track.trackIndex + 1));
            addTrackRow(tracksContainer, inflater, themedContext, name, track.language, track.codec, isSelected, () -> {
                if (mListener != null) mListener.onSelectTrack(track.trackIndex);
                dismiss();
            });
        }

        // 3. External Subtitle File action
        String extTitle = externalUri != null ? "Replace external subtitle…" : "Load external subtitle file…";
        String extSub = externalUri != null ? SubtitleUtils.getFileName(themedContext, externalUri) : "SRT, VTT, ASS, TTML";
        addTrackRow(tracksContainer, inflater, themedContext, extTitle, extSub, "FILE", false, () -> {
            if (mListener != null) mListener.onLoadExternalFile();
            dismiss();
        });

        // 4. Offline AI Captions (Whisper)
        int percent = mListener != null ? mListener.getAiCaptionsPercent() : 0;
        Prefs prefs = new Prefs(themedContext);
        String aiTitle = generating
                ? "Stop AI Captions (" + percent + "%)"
                : "Offline AI Captions (Whisper)";
        String aiDetails = generating
                ? "Tap to cancel generation"
                : ((prefs.captionTranslate ? "Translate to English" : "Original speech") + " • 99 languages");
        addTrackRow(tracksContainer, inflater, themedContext, aiTitle, aiDetails, generating ? "STOP" : "AI", aiActive || generating, () -> {
            if (mListener != null) {
                if (generating) {
                    mListener.onStopAiCaptions();
                } else {
                    mListener.onToggleAiCaptions();
                }
            }
            dismiss();
        });
    }

    private void addTrackRow(LinearLayout parent, LayoutInflater inflater, Context ctx,
                             String title, String subtitle, String badge, boolean isSelected, Runnable onClick) {
        View row = inflater.inflate(R.layout.item_subtitle_track, parent, false);
        MaterialCardView card = row.findViewById(R.id.card_track);
        ImageView iconSelected = row.findViewById(R.id.icon_track_selected);
        TextView textName = row.findViewById(R.id.text_track_name);
        TextView textDetails = row.findViewById(R.id.text_track_details);
        TextView textBadge = row.findViewById(R.id.text_track_badge);

        textName.setText(title);

        if (subtitle != null && !subtitle.isEmpty()) {
            textDetails.setText(subtitle);
            textDetails.setVisibility(View.VISIBLE);
        } else {
            textDetails.setVisibility(View.GONE);
        }

        if (badge != null && !badge.isEmpty()) {
            textBadge.setText(badge);
            textBadge.setVisibility(View.VISIBLE);
        } else {
            textBadge.setVisibility(View.GONE);
        }

        int accent = DinoTheme.color(ctx);
        if (isSelected) {
            iconSelected.setImageResource(R.drawable.ic_check_circle_24dp);
            ImageViewCompat.setImageTintList(iconSelected, ColorStateList.valueOf(accent));
            card.setStrokeColor(accent);
            card.setStrokeWidth(Utils.dpToPx(2));
            card.setCardBackgroundColor(DinoTheme.soft(ctx));
            if (textBadge.getVisibility() == View.VISIBLE) {
                textBadge.setTextColor(accent);
            }
        } else {
            iconSelected.setImageResource(R.drawable.ic_check_circle_outline_24dp);
            ImageViewCompat.setImageTintList(iconSelected, ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.app_text_muted)));
            card.setStrokeColor(ContextCompat.getColor(ctx, R.color.app_border));
            card.setStrokeWidth(Utils.dpToPx(1));
            card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.app_surface));
        }

        AppBottomSheetHelper.styleLandscapeTrackRow(card, isSelected);
        card.setOnClickListener(v -> onClick.run());
        parent.addView(row);
    }
}
