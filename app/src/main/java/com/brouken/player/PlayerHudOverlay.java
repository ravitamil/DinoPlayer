package com.brouken.player;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.Locale;

/**
 * Dedicated upper-center translucent OSD HUD pill rendered above player controls,
 * keeping Brightness, Volume/Boost, Seek Target+Delta, 2x Hold Speed, and Quick Actions
 * cleanly separated from ExoPlayer's playback error view.
 */
public class PlayerHudOverlay extends FrameLayout {

    public static final long DEFAULT_TIMEOUT_MS = 1000L;

    private final LinearLayout hudPill;
    private final ImageView hudIcon;
    private final View barContainer;
    private final ProgressBar hudProgress;
    private final TextView hudTitle;
    private final TextView hudDelta;
    private final TextView hudSubtitle;

    private int topSafeInsetPx = 0;
    private int topBarHeightPx = 0;
    private boolean controlsVisible = false;

    private final Runnable hideRunnable = this::fadeOut;

    public PlayerHudOverlay(@NonNull Context context) {
        this(context, null);
    }

    public PlayerHudOverlay(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PlayerHudOverlay(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        LayoutInflater.from(context).inflate(R.layout.view_player_hud, this, true);
        hudPill = findViewById(R.id.hud_pill);
        hudIcon = findViewById(R.id.hud_icon);
        barContainer = findViewById(R.id.hud_bar_container);
        hudProgress = findViewById(R.id.hud_progress);
        hudTitle = findViewById(R.id.hud_title);
        hudDelta = findViewById(R.id.hud_delta);
        hudSubtitle = findViewById(R.id.hud_subtitle);

        updateTopPosition();
    }

    public void setLayoutInsets(int topInsetPx, int topBarContentHeightPx, boolean controlsAreVisible) {
        this.topSafeInsetPx = Math.max(0, topInsetPx);
        this.topBarHeightPx = Math.max(0, topBarContentHeightPx);
        this.controlsVisible = controlsAreVisible;
        updateTopPosition();
    }

    public void setControlsVisible(boolean controlsAreVisible) {
        if (this.controlsVisible != controlsAreVisible) {
            this.controlsVisible = controlsAreVisible;
            updateTopPosition();
        }
    }

    private void updateTopPosition() {
        LayoutParams lp = (LayoutParams) hudPill.getLayoutParams();
        int marginTop = topSafeInsetPx + Utils.dpToPx(14);
        if (controlsVisible && topBarHeightPx > 0) {
            marginTop = topSafeInsetPx + topBarHeightPx + Utils.dpToPx(10);
        }
        if (lp.topMargin != marginTop) {
            lp.topMargin = marginTop;
            hudPill.setLayoutParams(lp);
        }
    }

    public void showBrightness(int level, boolean isAuto) {
        removeCallbacks(hideRunnable);
        int iconRes = isAuto ? R.drawable.ic_brightness_auto_24dp : R.drawable.ic_brightness_medium_24;
        setIcon(iconRes, Color.WHITE);
        int accent = DinoTheme.color(getContext());
        hudProgress.setProgressTintList(ColorStateList.valueOf(accent));
        barContainer.setVisibility(VISIBLE);
        if (isAuto) {
            hudProgress.setProgress(0);
            hudTitle.setText(R.string.video_orientation_auto);
        } else {
            int pct = Math.max(0, Math.min(100, Math.round(level * 100f / 30f)));
            hudProgress.setProgress(pct);
            hudTitle.setText(pct + "%");
        }
        hudDelta.setVisibility(GONE);
        hudSubtitle.setVisibility(GONE);
        reveal(DEFAULT_TIMEOUT_MS);
    }

    public void showVolume(int volume, int maxVolume, int boostLevel) {
        removeCallbacks(hideRunnable);
        boolean active = volume > 0 || boostLevel > 0;
        boolean boosted = boostLevel > 0;
        int accent = DinoTheme.color(getContext());
        int boostColor = ContextCompat.getColor(getContext(), R.color.player_hud_boost);

        setIcon(active ? R.drawable.ic_volume_up_24dp : R.drawable.ic_volume_off_24dp,
                boosted ? boostColor : Color.WHITE);
        hudProgress.setProgressTintList(ColorStateList.valueOf(boosted ? boostColor : accent));
        barContainer.setVisibility(VISIBLE);

        int pct = maxVolume > 0 ? Math.max(0, Math.min(100, Math.round(volume * 100f / maxVolume))) : 0;
        if (boosted) {
            hudProgress.setProgress(100);
            hudTitle.setText((100 + boostLevel * 10) + "%");
            hudDelta.setText("+" + (boostLevel * 10) + "% Boost");
            hudDelta.setTextColor(boostColor);
            hudDelta.setVisibility(VISIBLE);
        } else {
            hudProgress.setProgress(pct);
            hudTitle.setText(pct + "%");
            hudDelta.setVisibility(GONE);
        }
        hudSubtitle.setVisibility(GONE);
        reveal(DEFAULT_TIMEOUT_MS);
    }

    private long seekSecond = Long.MIN_VALUE;
    private long deltaSecond = Long.MIN_VALUE;

    public void showSeek(long targetMs, long deltaMs, boolean sticky) {
        // Both labels display whole seconds. Avoid reformatting on every motion event.
        if (sticky && seekSecond == targetMs / 1000 && deltaSecond == deltaMs / 1000) return;
        seekSecond = targetMs / 1000;
        deltaSecond = deltaMs / 1000;
        removeCallbacks(hideRunnable);
        hudIcon.setVisibility(GONE);
        barContainer.setVisibility(GONE);
        hudTitle.setText(Utils.formatMilis(Math.max(0, targetMs)));
        hudDelta.setText("(" + Utils.formatMilisSign(deltaMs) + ")");
        hudDelta.setTextColor(DinoTheme.color(getContext()));
        hudDelta.setVisibility(VISIBLE);
        hudSubtitle.setVisibility(GONE);
        reveal(sticky ? -1L : 700L);
    }

    public void showSpeedHold(float speed) {
        removeCallbacks(hideRunnable);
        int accent = DinoTheme.color(getContext());
        setIcon(R.drawable.ic_speed_24dp, accent);
        barContainer.setVisibility(GONE);
        hudTitle.setText(String.format(Locale.US, "%.1fx »", speed));
        hudDelta.setVisibility(GONE);
        hudSubtitle.setText("Slide left / right to adjust");
        hudSubtitle.setVisibility(VISIBLE);
        reveal(-1L);
    }

    public void showZoom(float scaleFactor) {
        removeCallbacks(hideRunnable);
        setIcon(R.drawable.ic_aspect_ratio_24dp, Color.WHITE);
        barContainer.setVisibility(GONE);
        hudTitle.setText(Math.round(scaleFactor * 100f) + "%");
        hudDelta.setVisibility(GONE);
        hudSubtitle.setVisibility(GONE);
        reveal(800L);
    }

    public void showMessage(@NonNull CharSequence message, @DrawableRes int iconRes, long timeoutMs) {
        removeCallbacks(hideRunnable);
        if (iconRes != 0) {
            setIcon(iconRes, DinoTheme.color(getContext()));
        } else {
            hudIcon.setVisibility(GONE);
        }
        barContainer.setVisibility(GONE);
        hudTitle.setText(message);
        hudDelta.setVisibility(GONE);
        hudSubtitle.setVisibility(GONE);
        reveal(timeoutMs > 0 ? timeoutMs : DEFAULT_TIMEOUT_MS);
    }

    public void hideImmediately() {
        seekSecond = Long.MIN_VALUE;
        removeCallbacks(hideRunnable);
        hudPill.animate().cancel();
        hudPill.setVisibility(GONE);
        hudPill.setAlpha(0f);
    }

    private void setIcon(@DrawableRes int resId, int tintColor) {
        hudIcon.setImageResource(resId);
        hudIcon.setImageTintList(ColorStateList.valueOf(tintColor));
        hudIcon.setVisibility(VISIBLE);
    }

    private void reveal(long timeoutMs) {
        if (timeoutMs >= 0 || hudIcon.getVisibility() == VISIBLE) seekSecond = Long.MIN_VALUE;
        if (timeoutMs < 0) {
            if (hudPill.getVisibility() != VISIBLE || hudPill.getAlpha() < 1f) {
                hudPill.animate().cancel();
                hudPill.setAlpha(1f);
                hudPill.setVisibility(VISIBLE);
            }
            return;
        }
        hudPill.animate().cancel();
        if (hudPill.getVisibility() != VISIBLE) {
            hudPill.setAlpha(0f);
            hudPill.setVisibility(VISIBLE);
        }
        hudPill.animate().alpha(1f).setDuration(120).withEndAction(null).start();
        if (timeoutMs > 0) {
            postDelayed(hideRunnable, timeoutMs);
        }
    }

    private void fadeOut() {
        if (hudPill.getVisibility() != VISIBLE) return;
        hudPill.animate().cancel();
        hudPill.animate().alpha(0f).setDuration(180).withEndAction(() -> hudPill.setVisibility(GONE)).start();
    }
}
