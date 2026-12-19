package com.brouken.player;

import android.media.audiofx.LoudnessEnhancer;
import androidx.annotation.Nullable;
import androidx.media3.exoplayer.ExoPlayer;

public interface PlayerControllerBridge {
    int CONTROLLER_TIMEOUT = 5000;

    ExoPlayer getPlayer();
    InteractiveSeek interactiveSeek();
    boolean hasMedia();
    boolean isControllerVisible();
    boolean isRestoreControllerTimeout();
    void setRestoreControllerTimeout(boolean restore);
    boolean dismissSnackbar();
    BrightnessControl getBrightnessControl();
    LoudnessEnhancer getLoudnessEnhancer();
    int getBoostLevel();
    void setBoostLevel(int level);
    void setFocusPlay(boolean focusPlay);

    @Nullable
    PlayerHudOverlay getHudOverlay();
    void onResizeModeChangedByGesture(int resizeMode);
}
