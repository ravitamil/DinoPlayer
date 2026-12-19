package com.brouken.player;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.Build;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.TextView;

import androidx.core.view.GestureDetectorCompat;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.SeekParameters;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.util.Collections;
import java.util.Locale;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public class CustomStyledPlayerView extends PlayerView implements GestureDetector.OnGestureListener, ScaleGestureDetector.OnScaleGestureListener {

    private final GestureDetectorCompat mDetector;

    private Orientation gestureOrientation = Orientation.UNKNOWN;
    private float gestureScrollY = 0f;
    private float gestureScrollX = 0f;
    private boolean handleTouch;
    private long seekStart;
    private long seekChange;
    private long seekMax;
    private boolean canBoostVolume = false;
    private boolean canSetAutoBrightness = false;

    private final float IGNORE_BORDER = Utils.dpToPx(24);
    private final float SCROLL_STEP = Utils.dpToPx(16);
    @SuppressWarnings("FieldCanBeLocal")
    private float dragDistance;
    public static final int MESSAGE_TIMEOUT_TOUCH = 400;
    public static final int MESSAGE_TIMEOUT_KEY = 800;

    private boolean restorePlayState;
    private boolean canScale = true;

    private final ScaleGestureDetector mScaleDetector;
    private float mScaleFactor = 1.f;
    private float mScaleFactorFit = 1.f;
    private final Rect systemGestureExclusionRect = new Rect();

    private boolean isTapAndHoldActive = false;
    private float originalPlaybackSpeed = 1.0f;
    private float tapAndHoldSpeed = 2.0f;
    private boolean wasPlayingBeforeTapAndHold = false;
    private float speedDragLastX = 0f;
    private float speedAccumulatedDeltaX = 0f;
    private long tapAndHoldEndTime = 0;
    private final float SPEED_STEP_PX = Utils.dpToPx(36);
    private static final float MIN_SPEED = 0.5f;
    private static final float MAX_SPEED = 4.0f;

    private PlayerControllerBridge mBridge;

    public void setControllerBridge(PlayerControllerBridge bridge) {
        this.mBridge = bridge;
    }

    public PlayerControllerBridge getControllerBridge() {
        return mBridge;
    }

    private ExoPlayer getPlayerInstance() {
        if (mBridge != null) {
            return mBridge.getPlayer();
        }
        Player player = getPlayer();
        if (player instanceof ExoPlayer) {
            return (ExoPlayer) player;
        }
        return null;
    }

    private boolean hasMedia() {
        return mBridge != null && mBridge.hasMedia();
    }

    private PlayerHudOverlay getHud() {
        return mBridge != null ? mBridge.getHudOverlay() : null;
    }

    public boolean isTapAndHoldActive() {
        return isTapAndHoldActive;
    }

    boolean isSwipeSeeking() {
        return gestureOrientation == Orientation.HORIZONTAL;
    }

    public void cancelPendingGestures() {
        removeCallbacks(textClearRunnable);
        ExoPlayer player = getPlayerInstance();
        if (isTapAndHoldActive && player != null) {
            player.setPlaybackParameters(
                    player.getPlaybackParameters().withSpeed(originalPlaybackSpeed));
        }
        if (gestureOrientation == Orientation.HORIZONTAL && player != null) {
            player.setSeekParameters(SeekParameters.DEFAULT);
        }
        isTapAndHoldActive = false;
        restorePlayState = false;
        handleTouch = false;
        gestureOrientation = Orientation.UNKNOWN;
        PlayerHudOverlay hud = getHud();
        if (hud != null) {
            hud.hideImmediately();
        }
        setControllerAutoShow(true);
    }

    public final Runnable textClearRunnable = () -> {
        setCustomErrorMessage(null);
        clearIcon();
    };

    private final AudioManager mAudioManager;

    private final TextView exoErrorMessage;
    private final View exoProgress;

    public CustomStyledPlayerView(Context context) {
        this(context, null);
    }

    public CustomStyledPlayerView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CustomStyledPlayerView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mDetector = new GestureDetectorCompat(context, this);

        mAudioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);

        exoErrorMessage = findViewById(R.id.exo_error_message);
        exoProgress = findViewById(R.id.exo_progress);

        mScaleDetector = new ScaleGestureDetector(context, this);
    }

    public void clearIcon() {
        if (exoErrorMessage != null) {
            exoErrorMessage.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
        }
        setHighlight(false);
    }

    public boolean isLocked = false;
    public Runnable onLockedTouchCallback = null;

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (isLocked) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && onLockedTouchCallback != null) {
                onLockedTouchCallback.run();
            }
            return true;
        }

        if (mBridge != null && mBridge.isRestoreControllerTimeout()) {
            setControllerShowTimeoutMs(PlayerControllerBridge.CONTROLLER_TIMEOUT);
            mBridge.setRestoreControllerTimeout(false);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && gestureOrientation == Orientation.UNKNOWN && !isTapAndHoldActive) {
            mScaleDetector.onTouchEvent(ev);
        }

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (mBridge != null && mBridge.dismissSnackbar()) {
                    handleTouch = false;
                } else {
                    removeCallbacks(textClearRunnable);
                    handleTouch = true;
                }
                break;

            case MotionEvent.ACTION_MOVE:
                if (isTapAndHoldActive) {
                    float currentX = ev.getX();
                    float deltaX = currentX - speedDragLastX;
                    speedAccumulatedDeltaX += deltaX;
                    speedDragLastX = currentX;

                    if (Math.abs(speedAccumulatedDeltaX) >= SPEED_STEP_PX) {
                        int steps = (int) (speedAccumulatedDeltaX / SPEED_STEP_PX);
                        if (steps != 0) {
                            speedAccumulatedDeltaX -= steps * SPEED_STEP_PX;
                            float newSpeed = tapAndHoldSpeed + (steps * 0.5f);
                            newSpeed = Math.round(newSpeed * 2.0f) / 2.0f;
                            newSpeed = Math.max(MIN_SPEED, Math.min(newSpeed, MAX_SPEED));

                            if (Math.abs(newSpeed - tapAndHoldSpeed) >= 0.01f) {
                                tapAndHoldSpeed = newSpeed;
                                ExoPlayer player = getPlayerInstance();
                                if (player != null) {
                                    player.setPlaybackParameters(
                                            player.getPlaybackParameters().withSpeed(tapAndHoldSpeed)
                                    );
                                }
                                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                                updateSpeedDisplay(tapAndHoldSpeed);
                            }
                        }
                    }
                    return true;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isTapAndHoldActive) {
                    isTapAndHoldActive = false;
                    tapAndHoldEndTime = SystemClock.uptimeMillis();
                    ExoPlayer player = getPlayerInstance();
                    if (player != null) {
                        player.setPlaybackParameters(
                                player.getPlaybackParameters().withSpeed(originalPlaybackSpeed)
                        );
                        if (!wasPlayingBeforeTapAndHold && player.isPlaying()) {
                            player.pause();
                        }
                    }
                    PlayerHudOverlay hud = getHud();
                    if (hud != null) {
                        hud.hideImmediately();
                    } else {
                        setCustomErrorMessage(null);
                        clearIcon();
                    }
                    setControllerAutoShow(true);
                    return true;
                }

                if (handleTouch) {
                    ExoPlayer player = getPlayerInstance();
                    if (gestureOrientation == Orientation.HORIZONTAL) {
                        if (player != null && hasMedia()) {
                            long finalTarget = Math.max(0L, seekStart + seekChange);
                            if (seekMax != C.TIME_UNSET && seekMax > 0) {
                                finalTarget = Math.min(seekMax, finalTarget);
                            }
                            if (ev.getActionMasked() == MotionEvent.ACTION_UP && finalTarget != seekStart) {
                                mBridge.interactiveSeek().seekTo(finalTarget);
                            }
                        }
                        PlayerHudOverlay hud = getHud();
                        if (hud != null) {
                            hud.hideImmediately();
                        } else {
                            setCustomErrorMessage(null);
                        }
                    } else if (getHud() == null) {
                        postDelayed(textClearRunnable, MESSAGE_TIMEOUT_TOUCH);
                    }

                    if (restorePlayState) {
                        restorePlayState = false;
                        if (player != null) {
                            player.play();
                        }
                    }

                    gestureOrientation = Orientation.UNKNOWN;
                    setControllerAutoShow(true);
                    break;
                }
        }

        if (handleTouch && !isTapAndHoldActive) {
            mDetector.onTouchEvent(ev);
        }

        return true;
    }

    @Override
    public boolean onDown(MotionEvent motionEvent) {
        gestureScrollY = 0;
        gestureScrollX = 0;
        gestureOrientation = Orientation.UNKNOWN;
        return false;
    }

    @Override
    public void onShowPress(MotionEvent motionEvent) {
    }

    @Override
    public boolean onSingleTapUp(MotionEvent motionEvent) {
        return shouldHandleSingleTapUp() && tap();
    }

    protected boolean shouldHandleSingleTapUp() {
        return true;
    }

    public boolean tap() {
        if (isTapAndHoldActive || SystemClock.uptimeMillis() - tapAndHoldEndTime < 500) {
            return false;
        }
        if (!isControllerFullyVisible()) {
            showController();
            return true;
        } else if (hasMedia()) {
            hideController();
            return true;
        }
        return false;
    }

    @Override
    public boolean onScroll(MotionEvent motionEvent, MotionEvent motionEvent1, float distanceX, float distanceY) {
        ExoPlayer player = getPlayerInstance();
        if (motionEvent == null || mScaleDetector.isInProgress() || player == null || isTapAndHoldActive)
            return false;

        // Exclude edge areas
        if (motionEvent.getY() < IGNORE_BORDER || motionEvent.getX() < IGNORE_BORDER ||
                motionEvent.getY() > getHeight() - IGNORE_BORDER || motionEvent.getX() > getWidth() - IGNORE_BORDER)
            return false;

        if (gestureOrientation == Orientation.HORIZONTAL || gestureOrientation == Orientation.UNKNOWN) {
            gestureScrollX += distanceX;
            if (gestureOrientation == Orientation.HORIZONTAL ||
                    (Math.abs(gestureScrollX) > SCROLL_STEP && Math.abs(gestureScrollX) >= Math.abs(gestureScrollY + distanceY))) {
                if (gestureOrientation == Orientation.UNKNOWN) {
                    if (mBridge == null || mBridge.interactiveSeek() == null || !player.isCurrentMediaItemSeekable()) return false;
                    setControllerAutoShow(false);
                    dragDistance = 0;
                    gestureOrientation = Orientation.HORIZONTAL;
                    if (player.getPlayWhenReady()) {
                        restorePlayState = true;
                        player.pause();
                    }
                    clearIcon();
                    seekStart = mBridge.interactiveSeek().getCurrentPosition();
                    seekChange = 0L;
                    seekMax = player.getDuration();
                }

                if (hasMedia()) {
                    dragDistance -= gestureScrollX;
                    long targetPos = SwipeSeek.target(seekStart, seekMax, dragDistance, getWidth());
                    seekChange = targetPos - seekStart;
                    PlayerHudOverlay hud = getHud();
                    if (hud != null) {
                        hud.showSeek(targetPos, seekChange, true);
                    } else {
                        setCustomErrorMessage(Utils.formatMilisSign(seekChange));
                    }
                    gestureScrollX = 0f;
                }
            }
        }

        // LEFT = Brightness  |  RIGHT = Volume
        if (gestureOrientation == Orientation.VERTICAL || gestureOrientation == Orientation.UNKNOWN) {
            gestureScrollY += distanceY;
            if (Math.abs(gestureScrollY) > SCROLL_STEP) {
                BrightnessControl brightnessControl = mBridge != null ? mBridge.getBrightnessControl() : null;
                if (gestureOrientation == Orientation.UNKNOWN) {
                    canBoostVolume = Utils.isVolumeMax(mAudioManager);
                    canSetAutoBrightness = brightnessControl != null && brightnessControl.currentBrightnessLevel <= 0;
                }
                gestureOrientation = Orientation.VERTICAL;

                if (motionEvent.getX() < (float) (getWidth() / 2)) {
                    if (brightnessControl != null) {
                        brightnessControl.changeBrightness(this, gestureScrollY > 0, canSetAutoBrightness);
                    }
                } else {
                    Utils.adjustVolume(mAudioManager, this, gestureScrollY > 0, canBoostVolume);
                }

                gestureScrollY = 0f;
            }
        }

        return true;
    }

    @Override
    public void onLongPress(MotionEvent motionEvent) {
        ExoPlayer player = getPlayerInstance();
        if (player == null || !hasMedia())
            return;

        if (motionEvent.getY() < IGNORE_BORDER || motionEvent.getX() < IGNORE_BORDER ||
                motionEvent.getY() > getHeight() - IGNORE_BORDER || motionEvent.getX() > getWidth() - IGNORE_BORDER)
            return;

        if (gestureOrientation != Orientation.UNKNOWN || mScaleDetector.isInProgress())
            return;

        isTapAndHoldActive = true;
        wasPlayingBeforeTapAndHold = player.isPlaying();
        try {
            originalPlaybackSpeed = player.getPlaybackParameters().speed;
        } catch (Exception e) {
            originalPlaybackSpeed = 1.0f;
        }
        tapAndHoldSpeed = originalPlaybackSpeed >= 1.95f ? Math.min(MAX_SPEED, originalPlaybackSpeed + 1.0f) : 2.0f;
        speedDragLastX = motionEvent.getX();
        speedAccumulatedDeltaX = 0f;

        if (mBridge != null && mBridge.isControllerVisible()) {
            hideController();
        }
        setControllerAutoShow(false);

        player.setPlaybackParameters(
                player.getPlaybackParameters().withSpeed(tapAndHoldSpeed)
        );

        if (!wasPlayingBeforeTapAndHold) {
            player.play();
        }

        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        updateSpeedDisplay(tapAndHoldSpeed);
    }

    private void updateSpeedDisplay(float speed) {
        PlayerHudOverlay hud = getHud();
        if (hud != null) {
            hud.showSpeedHold(speed);
            return;
        }
        removeCallbacks(textClearRunnable);
        clearIcon();
        setCustomErrorMessage(String.format(Locale.US, "%.1fx Ã‚Â»", speed));
    }

    @Override
    public boolean onFling(MotionEvent motionEvent, MotionEvent motionEvent1, float v, float v1) {
        return false;
    }

    @Override
    public boolean onScale(ScaleGestureDetector scaleGestureDetector) {
        if (canScale) {
            final float previousScaleFactor = mScaleFactor;
            mScaleFactor *= scaleGestureDetector.getScaleFactor();
            mScaleFactor = Math.max(0.25f, Math.min(mScaleFactor, 2.0f));

            if (isCrossingThreshold(previousScaleFactor, mScaleFactor, 1.0f) ||
                    isCrossingThreshold(previousScaleFactor, mScaleFactor, mScaleFactorFit))
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);

            setScale(mScaleFactor);
            restoreSurfaceView();
            PlayerHudOverlay hud = getHud();
            if (hud != null) {
                hud.showZoom(mScaleFactor);
            } else {
                clearIcon();
                setCustomErrorMessage((int) (mScaleFactor * 100) + "%");
            }
            return true;
        }
        return false;
    }

    private boolean isCrossingThreshold(final float val1, final float val2, final float threshold) {
        return (val1 < threshold && val2 >= threshold) || (val1 > threshold && val2 <= threshold);
    }

    @Override
    public boolean onScaleBegin(ScaleGestureDetector scaleGestureDetector) {
        View surface = getVideoSurfaceView();
        if (surface == null) return false;
        mScaleFactor = surface.getScaleX();
        if (getResizeMode() != AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            canScale = false;
            setAspectRatioListener((targetAspectRatio, naturalAspectRatio, aspectRatioMismatch) -> {
                setAspectRatioListener(null);
                mScaleFactor = getScaleFit();
                canScale = true;
                restoreSurfaceView();
            });
            surface.setAlpha(0f);
            setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
            if (mBridge != null) {
                mBridge.onResizeModeChangedByGesture(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
            }
            // Fallback in case layout ratio callback doesn't fire (same aspect ratio)
            post(() -> {
                if (!canScale) {
                    setAspectRatioListener(null);
                    mScaleFactor = getScaleFit();
                    canScale = true;
                    restoreSurfaceView();
                }
            });
        } else {
            mScaleFactorFit = getScaleFit();
            canScale = true;
        }
        return true;
    }

    @Override
    public void onScaleEnd(ScaleGestureDetector scaleGestureDetector) {
        restoreSurfaceView();
    }

    private void restoreSurfaceView() {
        View surface = getVideoSurfaceView();
        if (surface != null && surface.getAlpha() != 1f) {
            surface.setAlpha(1f);
        }
    }

    private float getScaleFit() {
        View surface = getVideoSurfaceView();
        if (surface == null || surface.getHeight() <= 0 || surface.getWidth() <= 0) {
            return 1.f;
        }
        return Math.min((float) getHeight() / (float) surface.getHeight(),
                (float) getWidth() / (float) surface.getWidth());
    }

    private enum Orientation {
        HORIZONTAL, VERTICAL, UNKNOWN
    }

    public void setIconVolume(boolean volumeActive) {
        if (exoErrorMessage != null) {
            exoErrorMessage.setCompoundDrawablesWithIntrinsicBounds(volumeActive ? R.drawable.ic_volume_up_24dp : R.drawable.ic_volume_off_24dp, 0, 0, 0);
        }
    }

    public void setHighlight(boolean active) {
        if (exoErrorMessage != null && exoErrorMessage.getBackground() != null) {
            if (active)
                exoErrorMessage.getBackground().setTint(Color.RED);
            else
                exoErrorMessage.getBackground().setTintList(null);
        }
    }

    public void setIconBrightness() {
        if (exoErrorMessage != null) {
            exoErrorMessage.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_brightness_medium_24, 0, 0, 0);
        }
    }

    public void setIconBrightnessAuto() {
        if (exoErrorMessage != null) {
            exoErrorMessage.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_brightness_auto_24dp, 0, 0, 0);
        }
    }

    public void setScale(final float scale) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            final View videoSurfaceView = getVideoSurfaceView();
            if (videoSurfaceView != null) {
                videoSurfaceView.setScaleX(scale);
                videoSurfaceView.setScaleY(scale);
            }
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (Build.VERSION.SDK_INT >= 29) {
            if (exoProgress != null && exoProgress.getVisibility() == VISIBLE
                    && exoProgress.getGlobalVisibleRect(systemGestureExclusionRect)) {
                systemGestureExclusionRect.left = left;
                systemGestureExclusionRect.right = right;
                setSystemGestureExclusionRects(Collections.singletonList(systemGestureExclusionRect));
            } else {
                setSystemGestureExclusionRects(Collections.emptyList());
            }
        }
    }
}
