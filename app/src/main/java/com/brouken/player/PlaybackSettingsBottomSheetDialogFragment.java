package com.brouken.player;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.media3.ui.AspectRatioFrameLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public class PlaybackSettingsBottomSheetDialogFragment extends AppBottomSheetDialogFragment {
    private static final String ARG_AUDIO_ONLY = "audio_only";

    public static final int ORIENTATION_AUTO = 0;
    public static final int ORIENTATION_LANDSCAPE = 1;
    public static final int ORIENTATION_PORTRAIT = 2;

    public static class AudioTrackItem {
        public final int id;
        public final String title;
        public final String subtitle;
        public final String badge;
        public final boolean isSelected;

        public AudioTrackItem(int id, String title, String subtitle, String badge, boolean isSelected) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.badge = badge;
            this.isSelected = isSelected;
        }
    }

    public interface Listener {
        float getPlaybackSpeed();
        void onSpeedChanged(float speed);

        int getBoostLevel();
        boolean isBoostSupported();
        void onBoostChanged(int level);

        List<AudioTrackItem> getAudioTracks();
        void onSelectAudioTrack(int trackId);

        int getResizeMode();
        void onResizeModeSelected(int resizeMode);

        int getOrientationState();
        void onOrientationSelected(int orientationState);

        boolean isAutoplayNext();
        void onAutoplayNextChanged(boolean enabled);

        boolean isAutoPiP();
        void onAutoPiPChanged(boolean enabled);

        boolean hasMedia();
        void onOpenVideoDetails();
        void onOpenGestureGuide();
        void onOpenAllSettings();
    }

    private static final float[] QUICK_SPEEDS = new float[]{0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
    private static final float MIN_SPEED = 0.25f;
    private static final float SPEED_STEP = 0.05f;

    @Nullable
    private Listener mListener;

    private TextView mTextSpeedValue;
    private SeekBar mSeekbarSpeed;
    private final List<MaterialButton> mSpeedPresetButtons = new ArrayList<>();

    private TextView mTextBoostValue;
    private SeekBar mSeekbarBoost;

    private MaterialButton mBtnResizeFit;
    private MaterialButton mBtnResizeCrop;
    private MaterialButton mBtnResizeFill;

    private MaterialButton mBtnOrientAuto;
    private MaterialButton mBtnOrientLandscape;
    private MaterialButton mBtnOrientPortrait;

    private LinearLayout mLayoutAudioTracks;

    private int mSelectedAudioTrackId = -1;
    private float mCurrentSpeed = 1.0f;
    private int mCurrentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
    private int mCurrentOrientState = ORIENTATION_AUTO;
    private boolean mUpdatingSeekbarProgrammatically = false;

    public static PlaybackSettingsBottomSheetDialogFragment newInstance() {
        return newInstance(false);
    }

    public static PlaybackSettingsBottomSheetDialogFragment newInstance(boolean audioOnly) {
        PlaybackSettingsBottomSheetDialogFragment sheet = new PlaybackSettingsBottomSheetDialogFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_AUDIO_ONLY, audioOnly);
        sheet.setArguments(args);
        return sheet;
    }

    private boolean isAudioOnly() {
        return getArguments() != null && getArguments().getBoolean(ARG_AUDIO_ONLY);
    }

    public void setListener(@Nullable Listener listener) {
        this.mListener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Context themedContext = new androidx.appcompat.view.ContextThemeWrapper(requireContext(), R.style.Theme_FolderBrowser);
        LayoutInflater themedInflater = inflater.cloneInContext(themedContext);
        return themedInflater.inflate(isAudioOnly() ? R.layout.sheet_audio_tracks : R.layout.sheet_playback_settings,
                container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ImageButton btnClose = view.findViewById(R.id.button_sheet_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dismiss());
        }

        setupAudioTracksSection(view);
        if (isAudioOnly()) return;
        setupSpeedSection(view);
        setupBoostSection(view);
        setupDisplaySection(view);
        setupShortcutsSection(view);
    }

    private void setupSpeedSection(@NonNull View root) {
        mTextSpeedValue = root.findViewById(R.id.text_speed_value);
        mSeekbarSpeed = root.findViewById(R.id.seekbar_speed);
        View btnReset = root.findViewById(R.id.button_speed_reset);
        LinearLayout presetsContainer = root.findViewById(R.id.layout_speed_presets);

        mCurrentSpeed = mListener != null ? mListener.getPlaybackSpeed() : 1.0f;

        if (presetsContainer != null) {
            presetsContainer.removeAllViews();
            mSpeedPresetButtons.clear();
            Context ctx = presetsContainer.getContext();
            for (float preset : QUICK_SPEEDS) {
                MaterialButton btn = new MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, Utils.dpToPx(34));
                lp.setMarginEnd(Utils.dpToPx(6));
                btn.setLayoutParams(lp);
                btn.setInsetTop(0);
                btn.setInsetBottom(0);
                btn.setMinWidth(Utils.dpToPx(50));
                btn.setMinimumWidth(0);
                btn.setPadding(Utils.dpToPx(10), 0, Utils.dpToPx(10), 0);
                btn.setAllCaps(false);
                btn.setTextSize(12f);
                btn.setCornerRadius(Utils.dpToPx(10));
                btn.setText(formatSpeed(preset));
                btn.setTag(preset);
                btn.setOnClickListener(v -> applySpeed(preset, true));
                presetsContainer.addView(btn);
                mSpeedPresetButtons.add(btn);
            }
        }

        if (mSeekbarSpeed != null) {
            mSeekbarSpeed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser || mUpdatingSeekbarProgrammatically) return;
                    float speed = MIN_SPEED + (progress * SPEED_STEP);
                    applySpeed(speed, false);
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) { }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) { }
            });
        }

        if (btnReset != null) {
            btnReset.setOnClickListener(v -> applySpeed(1.0f, true));
        }

        applySpeed(mCurrentSpeed, true);
    }

    private void applySpeed(float rawSpeed, boolean updateSeekbar) {
        float clamped = Math.max(MIN_SPEED, Math.min(3.0f, Math.round(rawSpeed * 20f) / 20f));
        mCurrentSpeed = clamped;
        if (mTextSpeedValue != null) {
            mTextSpeedValue.setText(formatSpeed(clamped));
        }
        if (updateSeekbar && mSeekbarSpeed != null) {
            mUpdatingSeekbarProgrammatically = true;
            int progress = Math.round((clamped - MIN_SPEED) / SPEED_STEP);
            mSeekbarSpeed.setProgress(Math.max(0, Math.min(mSeekbarSpeed.getMax(), progress)));
            mUpdatingSeekbarProgrammatically = false;
        }
        for (MaterialButton btn : mSpeedPresetButtons) {
            float tag = (float) btn.getTag();
            styleToggleButton(btn, Math.abs(tag - clamped) < 0.02f);
        }
        if (mListener != null && Math.abs(mListener.getPlaybackSpeed() - clamped) > 0.01f) {
            mListener.onSpeedChanged(clamped);
        }
    }

    private void setupBoostSection(@NonNull View root) {
        mTextBoostValue = root.findViewById(R.id.text_boost_value);
        mSeekbarBoost = root.findViewById(R.id.seekbar_boost);
        TextView hint = root.findViewById(R.id.text_boost_hint);

        int level = mListener != null ? Math.max(0, Math.min(10, mListener.getBoostLevel())) : 0;
        boolean supported = mListener == null || mListener.isBoostSupported();

        updateBoostLabel(level);
        if (mSeekbarBoost != null) {
            mSeekbarBoost.setProgress(level);
            mSeekbarBoost.setEnabled(supported);
            mSeekbarBoost.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    updateBoostLabel(progress);
                    if (fromUser && mListener != null) {
                        mListener.onBoostChanged(progress);
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) { }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) { }
            });
        }
        if (!supported && hint != null) {
            hint.setText("Unavailable");
        }
    }

    private void updateBoostLabel(int level) {
        if (mTextBoostValue == null) return;
        if (level <= 0) {
            mTextBoostValue.setText(getString(R.string.subtitles_off));
        } else {
            mTextBoostValue.setText("+" + (level * 10) + "%");
        }
    }

    private void setupAudioTracksSection(@NonNull View root) {
        View header = root.findViewById(R.id.header_audio_tracks);
        mLayoutAudioTracks = root.findViewById(R.id.layout_audio_tracks);
        if (mLayoutAudioTracks == null || getContext() == null) return;

        List<AudioTrackItem> tracks = mListener != null ? mListener.getAudioTracks() : new ArrayList<>();
        if (tracks == null || tracks.isEmpty()) {
            View empty = root.findViewById(R.id.audio_tracks_empty);
            if (empty != null) empty.setVisibility(View.VISIBLE);
            if (header != null) header.setVisibility(View.GONE);
            mLayoutAudioTracks.setVisibility(View.GONE);
            return;
        }
        if (header != null) header.setVisibility(View.VISIBLE);
        mLayoutAudioTracks.setVisibility(View.VISIBLE);
        for (AudioTrackItem item : tracks) {
            if (item.isSelected) {
                mSelectedAudioTrackId = item.id;
                break;
            }
        }
        renderAudioTracks(tracks);
    }

    private void renderAudioTracks(@NonNull List<AudioTrackItem> tracks) {
        if (mLayoutAudioTracks == null) return;
        mLayoutAudioTracks.removeAllViews();
        Context ctx = mLayoutAudioTracks.getContext();
        LayoutInflater inflater = LayoutInflater.from(ctx);

        for (AudioTrackItem item : tracks) {
            View row = inflater.inflate(R.layout.item_subtitle_track, mLayoutAudioTracks, false);
            MaterialCardView card = row.findViewById(R.id.card_track);
            ImageView iconSelected = row.findViewById(R.id.icon_track_selected);
            TextView textName = row.findViewById(R.id.text_track_name);
            TextView textDetails = row.findViewById(R.id.text_track_details);
            TextView textBadge = row.findViewById(R.id.text_track_badge);

            textName.setText(item.title);
            if (item.subtitle != null && !item.subtitle.isEmpty()) {
                textDetails.setText(item.subtitle);
                textDetails.setVisibility(View.VISIBLE);
            } else {
                textDetails.setVisibility(View.GONE);
            }
            if (item.badge != null && !item.badge.isEmpty()) {
                textBadge.setText(item.badge);
                textBadge.setVisibility(View.VISIBLE);
            } else {
                textBadge.setVisibility(View.GONE);
            }

            boolean selected = item.id == mSelectedAudioTrackId;
            int accent = DinoTheme.color(ctx);
            if (selected) {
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

            AppBottomSheetHelper.styleLandscapeTrackRow(card, selected);
            card.setOnClickListener(v -> {
                mSelectedAudioTrackId = item.id;
                renderAudioTracks(tracks);
                if (mListener != null) {
                    mListener.onSelectAudioTrack(item.id);
                }
            });
            mLayoutAudioTracks.addView(row);
        }
    }

    private void setupDisplaySection(@NonNull View root) {
        mBtnResizeFit = root.findViewById(R.id.button_resize_fit);
        mBtnResizeCrop = root.findViewById(R.id.button_resize_crop);
        mBtnResizeFill = root.findViewById(R.id.button_resize_fill);

        mBtnOrientAuto = root.findViewById(R.id.button_orient_auto);
        mBtnOrientLandscape = root.findViewById(R.id.button_orient_landscape);
        mBtnOrientPortrait = root.findViewById(R.id.button_orient_portrait);

        mCurrentResizeMode = mListener != null ? mListener.getResizeMode() : AspectRatioFrameLayout.RESIZE_MODE_FIT;
        mCurrentOrientState = mListener != null ? mListener.getOrientationState() : ORIENTATION_AUTO;

        if (mBtnResizeFit != null) mBtnResizeFit.setOnClickListener(v -> selectResize(AspectRatioFrameLayout.RESIZE_MODE_FIT));
        if (mBtnResizeCrop != null) mBtnResizeCrop.setOnClickListener(v -> selectResize(AspectRatioFrameLayout.RESIZE_MODE_ZOOM));
        if (mBtnResizeFill != null) mBtnResizeFill.setOnClickListener(v -> selectResize(AspectRatioFrameLayout.RESIZE_MODE_FILL));

        if (mBtnOrientAuto != null) mBtnOrientAuto.setOnClickListener(v -> selectOrientation(ORIENTATION_AUTO));
        if (mBtnOrientLandscape != null) mBtnOrientLandscape.setOnClickListener(v -> selectOrientation(ORIENTATION_LANDSCAPE));
        if (mBtnOrientPortrait != null) mBtnOrientPortrait.setOnClickListener(v -> selectOrientation(ORIENTATION_PORTRAIT));

        updateResizeButtons();
        updateOrientationButtons();

        SwitchMaterial switchAutoplay = root.findViewById(R.id.switch_autoplay_next);
        if (switchAutoplay != null) {
            switchAutoplay.setChecked(mListener != null && mListener.isAutoplayNext());
            switchAutoplay.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (mListener != null) mListener.onAutoplayNextChanged(isChecked);
            });
        }

        SwitchMaterial switchAutoPip = root.findViewById(R.id.switch_auto_pip);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (switchAutoPip != null) switchAutoPip.setVisibility(View.GONE);
        } else if (switchAutoPip != null) {
            switchAutoPip.setChecked(mListener != null && mListener.isAutoPiP());
            switchAutoPip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (mListener != null) mListener.onAutoPiPChanged(isChecked);
            });
        }
    }

    private void selectResize(int mode) {
        mCurrentResizeMode = mode;
        updateResizeButtons();
        if (mListener != null) {
            mListener.onResizeModeSelected(mode);
        }
    }

    private void updateResizeButtons() {
        styleToggleButton(mBtnResizeFit, mCurrentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT);
        styleToggleButton(mBtnResizeCrop, mCurrentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
        styleToggleButton(mBtnResizeFill, mCurrentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FILL);
    }

    private void selectOrientation(int state) {
        mCurrentOrientState = state;
        updateOrientationButtons();
        if (mListener != null) {
            mListener.onOrientationSelected(state);
        }
    }

    private void updateOrientationButtons() {
        styleToggleButton(mBtnOrientAuto, mCurrentOrientState == ORIENTATION_AUTO);
        styleToggleButton(mBtnOrientLandscape, mCurrentOrientState == ORIENTATION_LANDSCAPE);
        styleToggleButton(mBtnOrientPortrait, mCurrentOrientState == ORIENTATION_PORTRAIT);
    }

    private void setupShortcutsSection(@NonNull View root) {
        View rowDetails = root.findViewById(R.id.row_video_details);
        View rowGestures = root.findViewById(R.id.row_gesture_guide);
        View rowSettings = root.findViewById(R.id.row_all_settings);

        if (rowDetails != null) {
            boolean hasMedia = mListener != null && mListener.hasMedia();
            rowDetails.setVisibility(hasMedia ? View.VISIBLE : View.GONE);
            rowDetails.setOnClickListener(v -> {
                dismiss();
                if (mListener != null) mListener.onOpenVideoDetails();
            });
        }
        if (rowGestures != null) {
            rowGestures.setOnClickListener(v -> {
                dismiss();
                if (mListener != null) mListener.onOpenGestureGuide();
            });
        }
        if (rowSettings != null) {
            rowSettings.setOnClickListener(v -> {
                dismiss();
                if (mListener != null) mListener.onOpenAllSettings();
            });
        }
    }

    private void styleToggleButton(@Nullable MaterialButton button, boolean selected) {
        if (button == null) return;
        Context ctx = button.getContext();
        int accent = DinoTheme.color(ctx);
        if (selected) {
            button.setTextColor(accent);
            button.setStrokeColor(ColorStateList.valueOf(accent));
            button.setStrokeWidth(Utils.dpToPx(2));
            button.setBackgroundTintList(ColorStateList.valueOf(DinoTheme.soft(ctx)));
        } else {
            button.setTextColor(ContextCompat.getColor(ctx, R.color.app_text));
            button.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.app_border)));
            button.setStrokeWidth(Utils.dpToPx(1));
            button.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, android.R.color.transparent)));
        }
    }

    private static String formatSpeed(float speed) {
        float rounded = Math.round(speed * 100f) / 100f;
        if (Math.abs(rounded - Math.round(rounded)) < 0.01f) {
            return String.format(Locale.US, "%.1fx", rounded);
        } else if (Math.abs(rounded * 10f - Math.round(rounded * 10f)) < 0.01f) {
            return String.format(Locale.US, "%.1fx", rounded);
        } else {
            return String.format(Locale.US, "%.2fx", rounded);
        }
    }
}
