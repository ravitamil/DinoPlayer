package com.brouken.player;

import android.content.Context;
import android.util.AttributeSet;
import androidx.annotation.Nullable;
import androidx.media3.ui.DefaultTimeBar;

/** Standard accessible ExoPlayer seeking, including direct taps and drag scrubbing. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public class CustomDefaultTimeBar extends DefaultTimeBar {
    public CustomDefaultTimeBar(Context context) { this(context, null); }
    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs) { this(context, attrs, 0); }
    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }
}
