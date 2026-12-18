package com.brouken.player;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.media3.ui.SubtitleView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.Collections;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public class SubtitleAppearanceBottomSheet extends AppBottomSheetDialogFragment {

    @Nullable
    private Runnable onChangedCallback;

    private SubtitleStylePreferences prefs;
    private SubtitleStyleOptions current;

    private SubtitleView previewView;
    private SwitchMaterial switchAndroid;
    private View customContainer;
    private MaterialButton[] sizeButtons;
    private MaterialButton[] colorButtons;
    private SwitchMaterial switchOutline;
    private TextView opacityLabel;
    private SeekBar seekbarOpacity;
    private TextView bottomLabel;
    private SeekBar seekbarBottom;

    public static SubtitleAppearanceBottomSheet newInstance() {
        return new SubtitleAppearanceBottomSheet();
    }

    public void setOnChangedCallback(@Nullable Runnable onChanged) {
        this.onChangedCallback = onChanged;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Context themedContext = new androidx.appcompat.view.ContextThemeWrapper(requireContext(), R.style.Theme_FolderBrowser);
        LayoutInflater themedInflater = inflater.cloneInContext(themedContext);
        return themedInflater.inflate(R.layout.sheet_subtitle_appearance, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Context ctx = view.getContext();
        prefs = new SubtitleStylePreferences(ctx);
        current = prefs.read();

        ImageButton btnClose = view.findViewById(R.id.button_sheet_close);
        if (btnClose != null) btnClose.setOnClickListener(v -> dismiss());

        View btnDone = view.findViewById(R.id.button_done_appearance);
        if (btnDone != null) btnDone.setOnClickListener(v -> dismiss());

        previewView = view.findViewById(R.id.subtitle_preview);
        if (previewView != null) {
            previewView.setCues(Collections.singletonList(SubtitleAppearance.text(getString(R.string.subtitle_preview_text))));
        }

        switchAndroid = view.findViewById(R.id.switch_use_android);
        customContainer = view.findViewById(R.id.container_custom_style);
        switchOutline = view.findViewById(R.id.switch_outline);
        opacityLabel = view.findViewById(R.id.text_opacity_label);
        seekbarOpacity = view.findViewById(R.id.seekbar_opacity);
        bottomLabel = view.findViewById(R.id.text_bottom_label);
        seekbarBottom = view.findViewById(R.id.seekbar_bottom);

        String[] sizes = getResources().getStringArray(R.array.subtitle_sizes);
        String[] colors = getResources().getStringArray(R.array.subtitle_colors);

        sizeButtons = new MaterialButton[]{
                view.findViewById(R.id.button_size_small),
                view.findViewById(R.id.button_size_medium),
                view.findViewById(R.id.button_size_large)
        };
        for (int i = 0; i < sizeButtons.length; i++) {
            final int idx = i;
            MaterialButton b = sizeButtons[i];
            if (b == null) continue;
            if (i < sizes.length) b.setText(sizes[i]);
            b.setOnClickListener(v -> updateState(new SubtitleStyleOptions(
                    current.useAndroid, idx, current.color, current.opacity, current.outline, current.bottom)));
        }

        colorButtons = new MaterialButton[]{
                view.findViewById(R.id.button_color_white),
                view.findViewById(R.id.button_color_yellow),
                view.findViewById(R.id.button_color_green),
                view.findViewById(R.id.button_color_blue)
        };
        for (int i = 0; i < colorButtons.length; i++) {
            final int idx = i;
            MaterialButton b = colorButtons[i];
            if (b == null) continue;
            if (i < colors.length) b.setText(colors[i]);
            b.setOnClickListener(v -> updateState(new SubtitleStyleOptions(
                    current.useAndroid, current.size, idx, current.opacity, current.outline, current.bottom)));
        }

        if (switchAndroid != null) {
            switchAndroid.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked != current.useAndroid) {
                    updateState(new SubtitleStyleOptions(
                            isChecked, current.size, current.color, current.opacity, current.outline, current.bottom));
                }
            });
        }

        if (switchOutline != null) {
            switchOutline.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked != current.outline) {
                    updateState(new SubtitleStyleOptions(
                            current.useAndroid, current.size, current.color, current.opacity, isChecked, current.bottom));
                }
            });
        }

        if (seekbarOpacity != null) {
            seekbarOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    updateState(new SubtitleStyleOptions(
                            current.useAndroid, current.size, current.color, progress, current.outline, current.bottom));
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) { }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) { }
            });
        }

        if (seekbarBottom != null) {
            seekbarBottom.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    updateState(new SubtitleStyleOptions(
                            current.useAndroid, current.size, current.color, current.opacity, current.outline, progress + 4));
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) { }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) { }
            });
        }

        View btnReset = view.findViewById(R.id.button_reset_appearance);
        if (btnReset != null) {
            btnReset.setOnClickListener(v -> updateState(SubtitleStyleOptions.defaults()));
        }

        renderState(ctx);
    }

    private void updateState(@NonNull SubtitleStyleOptions next) {
        current = next;
        Context ctx = getContext();
        if (ctx != null) {
            prefs.save(next);
            renderState(ctx);
        }
        if (onChangedCallback != null) {
            onChangedCallback.run();
        }
    }

    private void renderState(@NonNull Context ctx) {
        if (previewView != null) {
            SubtitleAppearance.apply(ctx, previewView, false, false, 0);
        }
        if (switchAndroid != null) {
            switchAndroid.setChecked(current.useAndroid);
        }
        if (switchOutline != null) {
            switchOutline.setChecked(current.outline);
        }
        if (opacityLabel != null) {
            opacityLabel.setText(getString(R.string.subtitle_opacity_value, current.opacity));
        }
        if (seekbarOpacity != null && seekbarOpacity.getProgress() != current.opacity) {
            seekbarOpacity.setProgress(current.opacity);
        }
        if (bottomLabel != null) {
            bottomLabel.setText(getString(R.string.subtitle_bottom_value, current.bottom));
        }
        if (seekbarBottom != null && seekbarBottom.getProgress() != current.bottom - 4) {
            seekbarBottom.setProgress(current.bottom - 4);
        }

        int accent = DinoTheme.color(ctx);
        int border = ContextCompat.getColor(ctx, R.color.app_border);
        int soft = DinoTheme.soft(ctx);
        int text = ContextCompat.getColor(ctx, R.color.app_text);
        int transparent = ContextCompat.getColor(ctx, android.R.color.transparent);

        for (int i = 0; i < sizeButtons.length; i++) {
            MaterialButton b = sizeButtons[i];
            if (b == null) continue;
            boolean sel = i == current.size;
            b.setTextColor(sel ? accent : text);
            b.setStrokeColor(ColorStateList.valueOf(sel ? accent : border));
            b.setStrokeWidth(Utils.dpToPx(sel ? 2 : 1));
            b.setBackgroundTintList(ColorStateList.valueOf(sel ? soft : transparent));
        }

        for (int i = 0; i < colorButtons.length; i++) {
            MaterialButton b = colorButtons[i];
            if (b == null) continue;
            boolean sel = i == current.color;
            b.setStrokeColor(ColorStateList.valueOf(sel ? accent : border));
            b.setStrokeWidth(Utils.dpToPx(sel ? 2 : 1));
            b.setBackgroundTintList(ColorStateList.valueOf(sel ? soft : transparent));
        }

        boolean enabled = !current.useAndroid;
        if (customContainer != null) {
            customContainer.setAlpha(enabled ? 1f : 0.45f);
            setChildrenEnabled(customContainer, enabled);
        }
    }

    private static void setChildrenEnabled(@NonNull View view, boolean enabled) {
        view.setEnabled(enabled);
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                setChildrenEnabled(vg.getChildAt(i), enabled);
            }
        }
    }
}
