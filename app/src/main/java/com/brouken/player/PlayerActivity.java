package com.brouken.player;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.annotation.TargetApi;
import android.app.Activity;
import android.content.res.ColorStateList;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import android.app.AppOpsManager;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.UriPermission;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.media.audiofx.LoudnessEnhancer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.LocaleList;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.Formatter;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.Rational;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.OrientationEventListener;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.accessibility.CaptioningManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.WindowCompat;
import androidx.documentfile.provider.DocumentFile;
import androidx.lifecycle.ViewModelProvider;

import com.brouken.player.dtpv.DoubleTapPlayerView;
import com.brouken.player.dtpv.youtube.YouTubeOverlay;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.common.text.Cue;
import androidx.media3.common.text.CueGroup;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlaybackException;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.RenderersFactory;
import androidx.media3.exoplayer.SeekParameters;
import androidx.media3.exoplayer.text.TextOutput;
import androidx.media3.exoplayer.text.TextRenderer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.TrackGroupArray;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.exoplayer.trackselection.MappingTrackSelector;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.extractor.ts.TsExtractor;
import androidx.media3.session.MediaSession;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.CaptionStyleCompat;
import androidx.media3.ui.PlayerControlView;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.SubtitleView;
import androidx.media3.ui.TimeBar;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public class PlayerActivity extends AppCompatActivity implements PlayerControllerBridge {

    private PlaybackStateListener playbackStateListener;
    private BroadcastReceiver mReceiver;
    private AudioManager mAudioManager;
    private MediaSession mediaSession;
    private DefaultTrackSelector trackSelector;
    private LoudnessEnhancer loudnessEnhancer;

    private CustomStyledPlayerView playerView;
    private ExoPlayer player;

    private Object mPictureInPictureParamsBuilder;

    public Prefs mPrefs;
    private BrightnessControl mBrightnessControl;
    private boolean haveMedia;
    private boolean videoLoading;
    private boolean controllerVisible;
    private boolean controllerVisibleFully;
    private Snackbar snackbar;
    private PlaybackException errorToShow;
    private int boostLevel = 0;
    private boolean restoreOrientationLock;

    private final ActivityResultLauncher<Intent> videoChooserLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (restoreOrientationLock) {
                    try {
                        Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
                        restoreOrientationLock = false;
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                handleChooserVideoResult(result.getResultCode(), result.getData());
            });

    private final ActivityResultLauncher<Intent> subtitleChooserLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (restoreOrientationLock) {
                    try {
                        Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
                        restoreOrientationLock = false;
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                handleChooserSubtitleResult(result.getResultCode(), result.getData());
            });

    private final ActivityResultLauncher<Intent> scopeChooserLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (restoreOrientationLock) {
                    try {
                        Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
                        restoreOrientationLock = false;
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                handleChooserScopeResult(result.getResultCode(), result.getData());
            });

    private final ActivityResultLauncher<Intent> subtitleEditorLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                handleSubtitleEditorResult(result.getResultCode(), result.getData());
            });

    private static final int REQUEST_CHOOSER_VIDEO = 1;
    private static final int REQUEST_CHOOSER_SUBTITLE = 2;
    private static final int REQUEST_CHOOSER_SCOPE_DIR = 10;
    public static final int CONTROLLER_TIMEOUT = 5000;
    private final Runnable watchCheckpoint = new Runnable() {
        @Override public void run() {
            if (player != null && player.isPlaying()) {
                saveWatchHistory();
                playerView.postDelayed(this, 15000);
            }
        }
    };
    private static final String ACTION_MEDIA_CONTROL = "media_control";
    private static final String EXTRA_CONTROL_TYPE = "control_type";
    private static final int REQUEST_PLAY = 1;
    private static final int REQUEST_PAUSE = 2;
    private static final int CONTROL_TYPE_PLAY = 1;
    private static final int CONTROL_TYPE_PAUSE = 2;

    private CoordinatorLayout coordinatorLayout;
    private TextView titleView;
    private View emptyStateView;
    private PlayerHudOverlay hudOverlay;
    private View playerTopBar;
    private View playerTopBarContent;
    private View playerBottomBar;
    private View playerBottomScrim;
    private View exoCenterControls;
    private View exoControlsBackground;
    private View exoMinimalControls;
    private ImageButton buttonMinimalPlay;

    private View buttonPiP;
    private View buttonAspectRatio;
    private LinearLayout pillAspectBg;
    private ImageView iconAspect;
    private TextView textAspectRatio;
    private View buttonSpeed;
    private LinearLayout pillSpeedBg;
    private TextView textSpeed;
    private View buttonRotate;
    private LinearLayout pillRotateBg;
    private ImageView iconRotate;
    private TextView textRotate;
    private View buttonQueue;
    private ImageButton buttonSubtitle;
    private View indicatorSubtitleActive;
    private View buttonCancelCaptions;
    private TextView textCancelCaptions;
    private ImageButton buttonCast;
    private ImageButton buttonPlaybackSettings;
    private View buttonLock;
    private View buttonUnlock;
    private ImageButton exoPrev;
    private ImageButton exoNext;
    private TextView durationView;
    private boolean mShowRemainingTime = false;
    private PlayerViewModel playerViewModel;

    private final AtomicLong subtitleOffsetUs = new AtomicLong(0L);
    private final List<AudioTrackBinding> audioTrackBindings = new ArrayList<>();
    private int manualOrientationMode = PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_AUTO;
    private int safeLeftInset = 0;
    private int safeTopInset = 0;
    private int safeRightInset = 0;
    private int safeBottomInset = 0;
    private boolean lastAnimatedControlsVisible = false;

    private static final class AudioTrackBinding {
        final int rendererIndex;
        final int groupIndex;
        final int trackIndex;
        final boolean isFfmpeg;

        AudioTrackBinding(int rendererIndex, int groupIndex, int trackIndex, boolean isFfmpeg) {
            this.rendererIndex = rendererIndex;
            this.groupIndex = groupIndex;
            this.trackIndex = trackIndex;
            this.isFfmpeg = isFfmpeg;
        }
    }

    private final Runnable mHideUnlockRunnable = () -> {
        if (buttonUnlock != null) {
            buttonUnlock.animate().alpha(0f).setDuration(250)
                    .withEndAction(() -> buttonUnlock.setVisibility(View.GONE)).start();
        }
    };

    private void showUnlockButton() {
        if (buttonUnlock == null) return;
        buttonUnlock.removeCallbacks(mHideUnlockRunnable);
        buttonUnlock.setVisibility(View.VISIBLE);
        buttonUnlock.animate().alpha(1f).setDuration(250).start();
        buttonUnlock.postDelayed(mHideUnlockRunnable, 3000);
    }
    private ImageButton exoPlayPause;
    private ProgressBar loadingProgressBar;
    private PlayerControlView controlView;

    private boolean restorePlayState;
    private boolean play;
    private final Player.Listener consistentSubtitleOutput = new Player.Listener() {
        @Override
        public void onCues(@NonNull CueGroup cueGroup) {
            SubtitleView view = playerView.getSubtitleView();
            if (view != null) view.setCues(SubtitleAppearance.normalize(cueGroup.cues));
        }
    };
    private boolean isScrubbing;
    private boolean scrubbingNoticeable;
    private long scrubbingStart;
    private boolean resumeAfterScrub;
    private Uri pausedMedia;
    private boolean alive;
    private boolean focusPlay = false;
    private Uri nextUri;
    private boolean restoreControllerTimeout = false;
    private boolean shortControllerTimeout = false;
    private OrientationEventListener orientationEventListener;
    private String mVideoPath = null;
    private LiveSubtitleController liveSubtitles;
    private long mSubtitleOffsetMs = 0L;
    private boolean manualOrientation;

    final Rational rationalLimitWide = new Rational(239, 100);
    final Rational rationalLimitTall = new Rational(100, 239);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PlaylistManager.restore(this);
        // Rotate ASAP, before super/inflating to avoid glitches with activity launch animation
        mPrefs = new Prefs(this);
        mSubtitleOffsetMs = mPrefs.subtitleOffset;
        subtitleOffsetUs.set(mSubtitleOffsetMs * 1000L);
        Utils.setOrientation(this, mPrefs.orientation);

        orientationEventListener = new OrientationEventListener(this) {
            @Override
            public void onOrientationChanged(int orientation) {
                if (orientation == ORIENTATION_UNKNOWN || player == null)
                    return;
                if (manualOrientation || mPrefs.orientation != Utils.Orientation.VIDEO)
                    return;
                if (Utils.isAutoRotateOn(PlayerActivity.this))
                    return;

                final Format format = player.getVideoFormat();
                if (format == null)
                    return;

                boolean isPortrait = Utils.isPortrait(format);
                if (!isPortrait) {
                    if (orientation >= 225 && orientation <= 315) {
                        if (getRequestedOrientation() != ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
                            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                            if (playerViewModel != null) playerViewModel.setOrientationMode(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                        }
                    } else if (orientation >= 45 && orientation <= 135) {
                        if (getRequestedOrientation() != ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE) {
                            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE);
                            if (playerViewModel != null) playerViewModel.setOrientationMode(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE);
                        }
                    }
                } else {
                    if ((orientation >= 315 && orientation <= 360) || (orientation >= 0 && orientation <= 45)) {
                        if (getRequestedOrientation() != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                            if (playerViewModel != null) playerViewModel.setOrientationMode(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                        }
                    } else if (orientation >= 135 && orientation <= 225) {
                        if (getRequestedOrientation() != ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT) {
                            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT);
                            if (playerViewModel != null) playerViewModel.setOrientationMode(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT);
                        }
                    }
                }
            }
        };

        super.onCreate(savedInstanceState);
        activeAccent = DinoTheme.apply(this);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (playerView != null && playerView.isLocked) {
                    if (playerView.onLockedTouchCallback != null) {
                        playerView.onLockedTouchCallback.run();
                    }
                } else if (controllerVisible) {
                    playerView.hideController();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });
        if (Build.VERSION.SDK_INT == 28 && Build.MANUFACTURER.toLowerCase().equals("xiaomi") && Build.DEVICE.toLowerCase().equals("oneday")) {
            setContentView(R.layout.activity_player_textureview);
        } else {
            setContentView(R.layout.activity_player);
        }

        if (getIntent().getData() != null) {
            mVideoPath = getIntent().getStringExtra("video_path");
            if (mVideoPath == null) {
                mVideoPath = SubtitleGenerator.resolveRealPath(this, getIntent().getData());
            }
            mPrefs.updateMedia(this, getIntent().getData(), getIntent().getType());
            searchSubtitles();
			focusPlay = true;
        }

        coordinatorLayout = findViewById(R.id.coordinatorLayout);
        mAudioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        playerView = findViewById(R.id.video_view);
        playerView.setControllerBridge(this);
        hudOverlay = findViewById(R.id.player_hud_overlay);
        emptyStateView = findViewById(R.id.player_empty_state);
        View btnEmptyLibrary = findViewById(R.id.button_empty_library);
        if (btnEmptyLibrary != null) {
            btnEmptyLibrary.setOnClickListener(v -> returnToLibrary());
        }
        View btnEmptyOpenFile = findViewById(R.id.button_empty_open_file);
        if (btnEmptyOpenFile != null) {
            btnEmptyOpenFile.setOnClickListener(v -> openFile(mPrefs != null ? mPrefs.mediaUri : null));
        }

        liveSubtitles = new LiveSubtitleController(this, playerView, () -> player);
        liveSubtitles.setSubtitleOffsetMs(mSubtitleOffsetMs);
        exoPlayPause = findViewById(R.id.exo_play_pause);
        buttonMinimalPlay = findViewById(R.id.button_minimal_play);
        loadingProgressBar = findViewById(R.id.loading);
        playerTopBar = findViewById(R.id.player_top_bar);
        playerTopBarContent = findViewById(R.id.player_top_bar_content);
        playerBottomBar = findViewById(R.id.exo_bottom_bar);
        playerBottomScrim = findViewById(R.id.player_bottom_scrim);
        exoCenterControls = findViewById(R.id.exo_center_controls);
        exoControlsBackground = findViewById(R.id.exo_controls_background);
        exoMinimalControls = findViewById(R.id.exo_minimal_controls);

        playerViewModel = new ViewModelProvider(this).get(PlayerViewModel.class);
        playerViewModel.getPlaybackSpeed().observe(this, this::updateSpeedButtonText);
        playerViewModel.getResizeMode().observe(this, mode -> {
            playerView.setResizeMode(mode);
            updateAspectRatioPill(mode);
        });
        playerViewModel.isLocked().observe(this, locked -> {
            boolean isLocked = Boolean.TRUE.equals(locked);
            playerView.isLocked = isLocked;
            if (isLocked) {
                playerView.hideController();
                showUnlockButton();
            } else {
                if (buttonUnlock != null) {
                    buttonUnlock.removeCallbacks(mHideUnlockRunnable);
                    buttonUnlock.animate().alpha(0f).setDuration(200)
                            .withEndAction(() -> buttonUnlock.setVisibility(View.GONE)).start();
                }
            }
        });
        playerViewModel.getShowRemainingTime().observe(this, remaining -> {
            mShowRemainingTime = Boolean.TRUE.equals(remaining);
            updateDurationText();
        });
        playerViewModel.isOrientationLocked().observe(this, locked -> {
            manualOrientation = Boolean.TRUE.equals(locked);
        });
        playerViewModel.getOrientationMode().observe(this, mode -> {
            if (mode != null && mode != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED && getRequestedOrientation() != mode) {
                setRequestedOrientation(mode);
            }
        });

        playerView.setShowFastForwardButton(false);
        playerView.setShowRewindButton(false);

        playerView.setControllerHideOnTouch(false);
        playerView.setControllerAutoShow(true);

        ((DoubleTapPlayerView)playerView).setDoubleTapEnabled(false);

        // https://github.com/google/ExoPlayer/issues/5765
        CustomDefaultTimeBar timeBar = playerView.findViewById(R.id.exo_progress);
        applyControlStyle();
        timeBar.setBufferedColor(0x33FFFFFF);

        timeBar.addListener(new TimeBar.OnScrubListener() {
            @Override
            public void onScrubStart(TimeBar timeBar, long position) {
                if (player == null) {
                    return;
                }
                if (!player.isCurrentMediaItemSeekable()) return;
                isScrubbing = true;
                resumeAfterScrub = player.getPlayWhenReady();
                if (resumeAfterScrub) player.pause();
                scrubbingNoticeable = false;
                playerView.setControllerShowTimeoutMs(-1);
                scrubbingStart = player.getCurrentPosition();
                player.setSeekParameters(SeekPolicy.scrub(position, player.getDuration()));
                reportScrubbing(position);
            }

            @Override
            public void onScrubMove(TimeBar timeBar, long position) {
                if (isScrubbing && player != null) {
                    player.setSeekParameters(SeekPolicy.scrub(position, player.getDuration()));
                }
                reportScrubbing(position);
            }

            @Override
            public void onScrubStop(TimeBar timeBar, long position, boolean canceled) {
                if (hudOverlay != null) {
                    hudOverlay.hideImmediately();
                }
                if (!isScrubbing) return;
                isScrubbing = false;
                // Media3 registered its listener first and commits before this callback.
                // Restore exact seeking for resume and subtitle offset changes.
                if (player != null) player.setSeekParameters(SeekParameters.DEFAULT);
                playerView.setControllerShowTimeoutMs(resumeAfterScrub ? CONTROLLER_TIMEOUT : 0);
                if (player != null && resumeAfterScrub) player.play();
                resumeAfterScrub = false;
            }
        });

        buttonPiP = findViewById(R.id.button_pip);
        if (isPiPSupported()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                mPictureInPictureParamsBuilder = new PictureInPictureParams.Builder();
                updatePiPParams();
                updatePictureInPictureActions(R.drawable.ic_play_arrow_24dp, "Play", CONTROL_TYPE_PLAY, REQUEST_PLAY);
            }

            if (buttonPiP != null) {
                buttonPiP.setVisibility(View.VISIBLE);
                buttonPiP.setOnClickListener(view -> enterPiP());
                buttonPiP.setOnLongClickListener(v -> {
                    boolean enabled = mPrefs.toggleAutoPiP();
                    buttonPiP.performHapticFeedback(enabled ?
                            HapticFeedbackConstants.VIRTUAL_KEY : HapticFeedbackConstants.LONG_PRESS);
                    if (hudOverlay != null) {
                        hudOverlay.showMessage(
                                getString(enabled ? R.string.auto_pip_enabled : R.string.auto_pip_disabled),
                                R.drawable.ic_picture_in_picture_alt_24dp, 1200);
                    }
                    resetHideCallbacks();
                    return true;
                });
                Utils.setButtonEnabled(this, buttonPiP, false);
            }
        } else if (buttonPiP != null) {
            buttonPiP.setVisibility(View.GONE);
        }

        buttonAspectRatio = findViewById(R.id.button_aspect_ratio);
        pillAspectBg = findViewById(R.id.pill_aspect_bg);
        iconAspect = findViewById(R.id.icon_aspect);
        textAspectRatio = findViewById(R.id.text_aspect_ratio);
        View.OnClickListener aspectClickListener = view -> {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            playerView.setScale(1.f);
            int nextMode = playerViewModel != null
                    ? playerViewModel.cycleResizeMode()
                    : cycleResizeModeFallback(playerView.getResizeMode());
            playerView.setResizeMode(nextMode);
            mPrefs.resizeMode = nextMode;
            updateAspectRatioPill(nextMode);
            if (hudOverlay != null) {
                hudOverlay.showMessage(getResizeModeLabel(nextMode), R.drawable.ic_aspect_ratio_24dp, 1000);
            }
            resetHideCallbacks();
        };
        if (buttonAspectRatio != null) {
            buttonAspectRatio.setOnClickListener(aspectClickListener);
            Utils.setButtonEnabled(this, buttonAspectRatio, false);
        }

        buttonSpeed = findViewById(R.id.button_speed);
        pillSpeedBg = findViewById(R.id.pill_speed_bg);
        textSpeed = findViewById(R.id.text_speed);
        if (buttonSpeed != null) {
            buttonSpeed.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (player != null && playerViewModel != null) {
                    float nextSpeed = playerViewModel.cyclePlaybackSpeed();
                    player.setPlaybackParameters(player.getPlaybackParameters().withSpeed(nextSpeed));
                    updateSpeedButtonText(nextSpeed);
                    if (hudOverlay != null) {
                        hudOverlay.showMessage(formatSpeedLabel(nextSpeed), R.drawable.ic_speed_24dp, 1000);
                    }
                    resetHideCallbacks();
                }
            });
            buttonSpeed.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                if (player != null && playerViewModel != null) {
                    playerViewModel.setPlaybackSpeed(1.0f);
                    player.setPlaybackParameters(player.getPlaybackParameters().withSpeed(1.0f));
                    updateSpeedButtonText(1.0f);
                    if (hudOverlay != null) {
                        hudOverlay.showMessage("1.0x", R.drawable.ic_speed_24dp, 1000);
                    }
                    resetHideCallbacks();
                }
                return true;
            });
        }

        buttonCancelCaptions = findViewById(R.id.button_cancel_captions);
        textCancelCaptions = findViewById(R.id.text_cancel_captions);
        if (buttonCancelCaptions != null) {
            buttonCancelCaptions.setOnClickListener(v -> {
                liveSubtitles.stopGeneration();
                updateCaptionCancel();
            });
        }
        buttonSubtitle = findViewById(R.id.button_subtitle);
        indicatorSubtitleActive = findViewById(R.id.indicator_subtitle_active);
        if (buttonSubtitle != null) {
            buttonSubtitle.setOnClickListener(view -> openOptions(Page.SUBTITLE));
            buttonSubtitle.setOnLongClickListener(view -> {
                if (getTrackCountSubtitle() > 0) {
                    showSubtitleTracksDialog();
                } else {
                    forceGenerateSubtitles();
                }
                return true;
            });
            updateSubtitleButtonState(mPrefs.subtitleTrack >= 0 || mPrefs.subtitleUri != null);
        }

        buttonCast = findViewById(R.id.button_cast);
        if (buttonCast != null) {
            buttonCast.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                pauseControllerTimeoutForSheet();
                String videoTitle = (titleView != null && titleView.getText() != null)
                        ? titleView.getText().toString()
                        : (mPrefs != null && mPrefs.mediaUri != null ? Utils.getFileName(this, mPrefs.mediaUri) : "Current Video");
                Uri videoUri = mPrefs != null ? mPrefs.mediaUri : null;
                CastBottomSheetDialogFragment castSheet = CastBottomSheetDialogFragment.newInstance(videoUri, videoTitle);
                castSheet.setOnDismissCallback(this::resumeControllerTimeoutAfterSheet);
                castSheet.show(getSupportFragmentManager(), "CastBottomSheet");
            });
        }

        buttonPlaybackSettings = findViewById(R.id.button_playback_settings);
        if (buttonPlaybackSettings != null) {
            buttonPlaybackSettings.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                openOptions(Page.GRID);
            });
        }
        findViewById(R.id.button_audio_tracks).setOnClickListener(v -> openOptions(Page.AUDIO));

        buttonLock = findViewById(R.id.button_lock);
        buttonUnlock = buildUnlockPill();
        FrameLayout.LayoutParams unlockParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        unlockParams.leftMargin = Utils.dpToPx(20);
        unlockParams.bottomMargin = Utils.dpToPx(28);
        playerView.getOverlayFrameLayout().addView(buttonUnlock, unlockParams);
        buttonUnlock.setVisibility(View.GONE);
        buttonUnlock.setAlpha(0f);
        if (buttonLock != null && buttonUnlock != null) {
            buttonLock.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                playerView.isLocked = true;
                if (playerViewModel != null) playerViewModel.setIsLocked(true);
                playerView.hideController();
                showUnlockButton();
                if (hudOverlay != null) {
                    hudOverlay.showMessage(getString(R.string.screen_locked_msg), R.drawable.ic_lock_24dp, 1200);
                }
            });

            buttonUnlock.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                playerView.isLocked = false;
                if (playerViewModel != null) playerViewModel.setIsLocked(false);
                buttonUnlock.removeCallbacks(mHideUnlockRunnable);
                buttonUnlock.animate().alpha(0f).setDuration(200)
                        .withEndAction(() -> buttonUnlock.setVisibility(View.GONE)).start();
                playerView.showController();
                if (hudOverlay != null) {
                    hudOverlay.showMessage(getString(R.string.screen_unlocked_msg), R.drawable.ic_lock_open_24dp, 1200);
                }
            });

            playerView.onLockedTouchCallback = () -> {
                if (buttonUnlock.getVisibility() == View.VISIBLE && buttonUnlock.getAlpha() > 0.5f) {
                    buttonUnlock.removeCallbacks(mHideUnlockRunnable);
                    buttonUnlock.animate().alpha(0f).setDuration(200)
                            .withEndAction(() -> buttonUnlock.setVisibility(View.GONE)).start();
                } else {
                    showUnlockButton();
                }
            };
        }

        exoPrev = findViewById(R.id.queue_prev);
        if (exoPrev != null) {
            exoPrev.setOnClickListener(view -> skipToPrevious());
        }

        exoNext = findViewById(R.id.queue_next);
        if (exoNext != null) {
            exoNext.setOnClickListener(view -> skipToNext());
        }

        buttonQueue = findViewById(R.id.button_queue);
        if (buttonQueue != null) {
            buttonQueue.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                showQueueSheet();
            });
        }

        View btnBack = findViewById(R.id.button_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> returnToLibrary());
        }
        if (buttonMinimalPlay != null) {
            buttonMinimalPlay.setOnClickListener(v -> dispatchPlayPause());
        }

        buttonRotate = findViewById(R.id.button_rotate);
        pillRotateBg = findViewById(R.id.pill_rotate_bg);
        iconRotate = findViewById(R.id.icon_rotate);
        textRotate = findViewById(R.id.text_rotate);
        if (buttonRotate != null) {
            buttonRotate.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                boolean isCurrentlyPortrait = getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
                int nextOrientState = isCurrentlyPortrait
                        ? PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_LANDSCAPE
                        : PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_PORTRAIT;
                applyManualOrientationState(nextOrientState, true);
                resetHideCallbacks();
            });
            buttonRotate.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                applyManualOrientationState(PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_AUTO, true);
                resetHideCallbacks();
                return true;
            });
            updateRotateButtonState();
        }

        durationView = findViewById(R.id.exo_duration);
        TextView positionView = findViewById(R.id.exo_position);
        if (durationView != null) {
            durationView.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                boolean showRemaining = (playerViewModel != null)
                        ? playerViewModel.toggleShowRemainingTime()
                        : !mShowRemainingTime;
                mShowRemainingTime = showRemaining;
                updateDurationText();
            });

            durationView.addTextChangedListener(new TextWatcher() {
                private boolean mUpdating = false;

                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    if (mUpdating || !mShowRemainingTime || player == null) return;
                    long duration = player.getDuration();
                    if (duration <= 0) return;
                    long remaining = Math.max(0, duration - player.getCurrentPosition());
                    String remainingStr = "-" + Utils.formatMilis(remaining);
                    if (!remainingStr.equals(s.toString())) {
                        mUpdating = true;
                        durationView.setText(remainingStr);
                        mUpdating = false;
                    }
                }
            });
        }
        if (positionView != null) {
            positionView.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    if (mShowRemainingTime) {
                        updateDurationText();
                    }
                }
            });
        }

        titleView = findViewById(R.id.player_title);
        titleView.setVisibility(View.GONE);

        titleView.setOnLongClickListener(view -> {
            final Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.putExtra(Intent.EXTRA_STREAM, mPrefs.mediaUri);
            if (mPrefs.mediaType == null)
                shareIntent.setType("video/*");
            else
                shareIntent.setType(mPrefs.mediaType);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(shareIntent);
            return true;
        });

        controlView = playerView.findViewById(R.id.exo_controller);
        if (controlView != null) {
            controlView.setAnimationEnabled(false);

            final int topBarBaseBottom = playerTopBar != null ? playerTopBar.getPaddingBottom() : Utils.dpToPx(12);
            final int bottomBarBaseBottom = playerBottomBar != null ? playerBottomBar.getPaddingBottom() : Utils.dpToPx(6);
            final int minControlsBaseMargin = Utils.dpToPx(16);

            ViewCompat.setOnApplyWindowInsetsListener(coordinatorLayout, (v, windowInsets) -> {
                Insets sysBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout());

                safeLeftInset = Math.max(sysBars.left, cutout.left);
                safeTopInset = Math.max(sysBars.top, cutout.top);
                safeRightInset = Math.max(sysBars.right, cutout.right);
                safeBottomInset = Math.max(sysBars.bottom, cutout.bottom);

                if (playerTopBar != null) {
                    playerTopBar.setPadding(safeLeftInset, safeTopInset, safeRightInset, topBarBaseBottom);
                }
                if (playerBottomBar != null) {
                    playerBottomBar.setPadding(safeLeftInset, 0, safeRightInset, safeBottomInset + bottomBarBaseBottom);
                }
                if (exoMinimalControls != null && exoMinimalControls.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams mlp = (FrameLayout.LayoutParams) exoMinimalControls.getLayoutParams();
                    mlp.setMarginEnd(safeRightInset + minControlsBaseMargin);
                    mlp.bottomMargin = safeBottomInset + minControlsBaseMargin;
                    exoMinimalControls.setLayoutParams(mlp);
                }
                if (buttonUnlock != null && buttonUnlock.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams ulp = (FrameLayout.LayoutParams) buttonUnlock.getLayoutParams();
                    ulp.leftMargin = safeLeftInset + Utils.dpToPx(20);
                    ulp.bottomMargin = safeBottomInset + Utils.dpToPx(28);
                    buttonUnlock.setLayoutParams(ulp);
                }
                applySubtitleBottomClearance();
                return windowInsets;
            });

            if (playerBottomBar != null) {
                playerBottomBar.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if ((bottom - top) != (oldBottom - oldTop)) {
                        applySubtitleBottomClearance();
                    }
                });
            }
            ViewCompat.requestApplyInsets(coordinatorLayout);

            try {
                CustomDefaultTrackNameProvider customDefaultTrackNameProvider = new CustomDefaultTrackNameProvider(getResources());
                final Field field = PlayerControlView.class.getDeclaredField("trackNameProvider");
                field.setAccessible(true);
                field.set(controlView, customDefaultTrackNameProvider);
            } catch (NoSuchFieldException | IllegalAccessException e) {
                e.printStackTrace();
            }
        }

        if (exoPlayPause != null) {
            exoPlayPause.setOnClickListener(view -> dispatchPlayPause());
        }

        // Prevent double tap actions in bottom controller bar
        if (playerBottomBar != null) {
            playerBottomBar.setOnTouchListener((v, event) -> true);
        }

        playbackStateListener = new PlaybackStateListener();

        mBrightnessControl = new BrightnessControl(this);
        if (mPrefs.brightness >= 0) {
            mBrightnessControl.currentBrightnessLevel = mPrefs.brightness;
            mBrightnessControl.setScreenBrightness(mBrightnessControl.levelToBrightness(mBrightnessControl.currentBrightnessLevel));
        }

        playerView.setControllerVisibilityListener(new PlayerView.ControllerVisibilityListener() {
            @Override
            public void onVisibilityChanged(int visibility) {
                if (playerView.isLocked && visibility == View.VISIBLE) {
                    playerView.hideController();
                    return;
                }
                controllerVisible = visibility == View.VISIBLE;
                controllerVisibleFully = playerView.isControllerFullyVisible();
                if (playerViewModel != null) {
                    playerViewModel.setControllerVisible(controllerVisible);
                }
                if (controllerVisible) {
                    updatePlaylistButtons();
                    updateRotateButtonState();
                    if (!lastAnimatedControlsVisible) {
                        animateControlsIn();
                    }
                }
                lastAnimatedControlsVisible = controllerVisible;
                applySubtitleBottomClearance();

                if (restoreControllerTimeout) {
                    restoreControllerTimeout = false;
                    if (player == null || !player.isPlaying()) {
                        playerView.setControllerShowTimeoutMs(-1);
                    } else {
                        playerView.setControllerShowTimeoutMs(PlayerActivity.CONTROLLER_TIMEOUT);
                    }
                }

                // https://developer.android.com/training/system-ui/immersive
                if (visibility == View.VISIBLE) {
                    Utils.showSystemUi(playerView);
                    if ((!getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) || Utils.isTvBox(PlayerActivity.this))
                            && exoPlayPause != null) {
                        exoPlayPause.requestFocus();
                    }
                } else {
                    Utils.hideSystemUi(playerView);
                }

                if (controllerVisible && playerView.isControllerFullyVisible()) {
                    if (mPrefs.firstRun && !haveMedia) {
                        mPrefs.markFirstRun();
                    }
                    if (errorToShow != null) {
                        showError(errorToShow);
                        errorToShow = null;
                    }
                }
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        CaptionAutoJobs.playerActive(this,true);
        mPrefs = new Prefs(this);
        alive = true;
        if (orientationEventListener != null && orientationEventListener.canDetectOrientation()) {
            orientationEventListener.enable();
        }
        updateSubtitleStyle();
        if (player == null) initializePlayer();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (activeAccent != DinoTheme.color(this)) { recreate(); return; }
        applyControlStyle();
    }

    @Override
    public void onPause() {
        saveWatchHistory();
        super.onPause();
    }

    @Override
    public void onStop() {
        super.onStop();
        closeOptions();
        if (snackbar != null) {
            if (snackbar.isShown()) {
                snackbar.dismiss();
            }
            snackbar = null;
        }
        if(!isInPip())CaptionAutoJobs.playerActive(this,false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) {
            return;
        }
        pausedMedia = player != null && !player.getPlayWhenReady() && !resumeAfterScrub
                ? mPrefs.mediaUri : null;
        alive = false;
        if (orientationEventListener != null) {
            orientationEventListener.disable();
        }
        releasePlayer();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        if (intent != null && intent.getData() != null) {
            releasePlayer();
            pausedMedia = null;
            setIntent(intent);
            mVideoPath = intent.getStringExtra("video_path");
            mPrefs.updateMedia(this, intent.getData(), intent.getType());
            searchSubtitles();
			focusPlay = true;
            initializePlayer();
        }
    }

    @Override
    protected void onDestroy() {
        if (playerView != null) {
            playerView.setControllerBridge(null);
        }
        CaptionAutoJobs.playerActive(this,false);
        if (liveSubtitles != null) { liveSubtitles.clear();updateCaptionCancel(); }
        if (buttonUnlock != null) buttonUnlock.removeCallbacks(mHideUnlockRunnable);
        if (mReceiver != null) {
            unregisterReceiver(mReceiver);
            mReceiver = null;
        }
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        if (isFinishing() && player != null && playerView.getPlayer() == player) releasePlayer();
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (playerView != null && playerView.isLocked
                && keyCode != KeyEvent.KEYCODE_VOLUME_UP
                && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN
                && keyCode != KeyEvent.KEYCODE_BACK) {
            if (playerView.onLockedTouchCallback != null) {
                playerView.onLockedTouchCallback.run();
            }
            return true;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                break;
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
                playerView.removeCallbacks(playerView.textClearRunnable);
                Utils.adjustVolume(mAudioManager, playerView, keyCode == KeyEvent.KEYCODE_VOLUME_UP, event.getRepeatCount() == 0);
                return true;
            case KeyEvent.KEYCODE_BUTTON_SELECT:
            case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_SPACE:
                if (!controllerVisibleFully) {
                    if (player != null) {
                        if (player.isPlaying()) {
                            player.pause();
                        } else {
                            player.play();
                        }
                    }
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_BUTTON_L2:
                if (!controllerVisibleFully) {
                    if (player != null) {
                        playerView.removeCallbacks(playerView.textClearRunnable);
                        long cur = player.getCurrentPosition();
                        long seekTo = Math.max(0, cur - 10_000);
                        player.setSeekParameters(SeekParameters.PREVIOUS_SYNC);
                        player.seekTo(seekTo);
                        player.setSeekParameters(SeekParameters.DEFAULT);
                        if (hudOverlay != null) {
                            hudOverlay.showSeek(seekTo, seekTo - cur, false);
                        }
                    }
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_BUTTON_R2:
                if (!controllerVisibleFully) {
                    if (player != null) {
                        playerView.removeCallbacks(playerView.textClearRunnable);
                        long cur = player.getCurrentPosition();
                        long seekTo = cur + 10_000;
                        long seekMax = player.getDuration();
                        if (seekMax != C.TIME_UNSET && seekTo > seekMax)
                            seekTo = seekMax;
                        player.setSeekParameters(SeekParameters.NEXT_SYNC);
                        player.seekTo(seekTo);
                        player.setSeekParameters(SeekParameters.DEFAULT);
                        if (hudOverlay != null) {
                            hudOverlay.showSeek(seekTo, seekTo - cur, false);
                        }
                    }
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_BACK:
                if (Utils.isTvBox(this)) {
                    if (controllerVisible && player != null && player.isPlaying()) {
                        playerView.hideController();
                        return true;
                    }
                }
                break;
            default:
                if (!controllerVisibleFully) {
                    playerView.showController();
                    return true;
                }
                break;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
                playerView.postDelayed(playerView.textClearRunnable, CustomStyledPlayerView.MESSAGE_TIMEOUT_KEY);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_BUTTON_L2:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_BUTTON_R2:
                playerView.postDelayed(playerView.textClearRunnable, CustomStyledPlayerView.MESSAGE_TIMEOUT_KEY);
                break;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);

        if (isInPictureInPictureMode) {
            liveSubtitles.resize(true);
            setSubtitleTextSizePiP();
            playerView.setScale(1.f);
            mReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent == null || !ACTION_MEDIA_CONTROL.equals(intent.getAction()) || player == null) {
                        return;
                    }

                    switch (intent.getIntExtra(EXTRA_CONTROL_TYPE, 0)) {
                        case CONTROL_TYPE_PLAY:
                            player.play();
                            break;
                        case CONTROL_TYPE_PAUSE:
                            player.pause();
                            break;
                    }
                }
            };
            ContextCompat.registerReceiver(this, mReceiver, new IntentFilter(ACTION_MEDIA_CONTROL), ContextCompat.RECEIVER_NOT_EXPORTED);
        } else {
            liveSubtitles.resize(false);
            setSubtitleTextSize();
            if (mPrefs.resizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
                playerView.setScale(mPrefs.scale);
            }
            if (mReceiver != null) {
                unregisterReceiver(mReceiver);
                mReceiver = null;
            }

        }
    }

    private void handleChooserVideoResult(int resultCode, Intent data) {
        if (resultCode == RESULT_OK && alive) {
            releasePlayer();
        }

        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            boolean uriAlreadyTaken = false;

            // https://commonsware.com/blog/2020/06/13/count-your-saf-uri-permission-grants.html
            final ContentResolver contentResolver = getContentResolver();
            for (UriPermission persistedUri : contentResolver.getPersistedUriPermissions()) {
                if (persistedUri.getUri().equals(mPrefs.scopeUri)
                        || persistedUri.getUri().getPathSegments().contains("tree")) {
                    continue;
                } else if (persistedUri.getUri().equals(uri)) {
                    uriAlreadyTaken = true;
                } else {
                    try {
                        contentResolver.releasePersistableUriPermission(persistedUri.getUri(), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (SecurityException e) {
                        e.printStackTrace();
                    }
                }
            }

            if (!uriAlreadyTaken) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (SecurityException e) {
                    e.printStackTrace();
                }
            }

            mPrefs.updateMedia(this, uri, data.getType());
            searchSubtitles();
        }

        if (resultCode == RESULT_OK && alive) {
            initializePlayer();
        }
    }

    private void handleChooserSubtitleResult(int resultCode, Intent data) {
        if (resultCode == RESULT_OK && alive) {
            releasePlayer();
        }

        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();

            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException e) {
                e.printStackTrace();
            }

            // Convert subtitles to UTF-8 if necessary
            SubtitleUtils.clearCache(this);
            uri = SubtitleUtils.convertToUTF(this, uri);

            mPrefs.updateSubtitle(uri);
        }

        if (resultCode == RESULT_OK && alive) {
            initializePlayer();
        }
    }

    private void handleChooserScopeResult(int resultCode, Intent data) {
        if (resultCode == RESULT_OK && alive) {
            releasePlayer();
        }

        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                mPrefs.updateScope(uri);
                mPrefs.markScopeAsked();
                searchSubtitles();
            } catch (SecurityException e) {
                e.printStackTrace();
            }
        }

        if (resultCode == RESULT_OK && alive) {
            initializePlayer();
        }
    }

    private void handleSubtitleEditorResult(int resultCode, Intent data) {
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            liveSubtitles.clear();
            mPrefs.updateSubtitle(data.getData());
            if (player != null) applySubtitle(data.getData());
        }
    }


    public void initializePlayer() {
        if (SubtitleGenerator.isObsoleteCache(mPrefs.subtitleUri)) mPrefs.updateSubtitle(null);
        haveMedia = mPrefs.mediaUri != null && (Utils.fileExists(this, mPrefs.mediaUri) || Utils.isSupportedNetworkUri(mPrefs.mediaUri));
        if (emptyStateView != null) {
            emptyStateView.setVisibility(haveMedia ? View.GONE : View.VISIBLE);
        }
        if (exoCenterControls != null) {
            exoCenterControls.setAlpha(haveMedia ? 1f : 0f);
        }
        if (haveMedia && mPrefs.mediaUri != null) {
            String path = SubtitleGenerator.resolveRealPath(this, mPrefs.mediaUri);
            mVideoPath = path;
            if (SubtitleGenerator.isGeneratedCache(mPrefs.subtitleUri)
                    && (!new File(mPrefs.subtitleUri.getPath()).isFile()
                    || !Uri.fromFile(SubtitleGenerator.getCachedSubtitleFile(this, mPrefs.mediaUri, path)).equals(mPrefs.subtitleUri))) {
                mPrefs.updateSubtitle(null);
            }
            if(CaptionLibrary.isSaved(this,mPrefs.subtitleUri)
                    && (!new File(mPrefs.subtitleUri.getPath()).isFile()
                    || !Uri.fromFile(CaptionLibrary.saved(this,mPrefs.mediaUri,CaptionPackages.get(this).selected())).equals(mPrefs.subtitleUri)))mPrefs.updateSubtitle(null);
            if (mPrefs.subtitleUri == null) {
                File cached = CaptionLibrary.find(this, mPrefs.mediaUri, mVideoPath);
                if (cached != null && cached.isFile() && cached.length() > 0) mPrefs.updateSubtitle(Uri.fromFile(cached));
            }
        }

        if (player == null) {
            trackSelector = new DefaultTrackSelector(this);
            if (Build.VERSION.SDK_INT >= 24) {
                final LocaleList localeList = Resources.getSystem().getConfiguration().getLocales();
                final List<String> locales = new ArrayList<>();
                for (int i = 0; i < localeList.size(); i++) {
                    locales.add(localeList.get(i).getISO3Language());
                }
                trackSelector.setParameters(trackSelector.buildUponParameters()
                        .setPreferredAudioLanguages(locales.toArray(new String[0]))
                );
            } else {
                final Locale locale = Resources.getSystem().getConfiguration().locale;
                trackSelector.setParameters(trackSelector.buildUponParameters()
                        .setPreferredAudioLanguage(locale.getISO3Language())
                );
            }
            RenderersFactory renderersFactory = new DefaultRenderersFactory(this) {
                @Override
                protected void buildTextRenderers(
                        @NonNull Context context,
                        @NonNull TextOutput output,
                        @NonNull Looper outputLooper,
                        @ExtensionRendererMode int extensionRendererMode,
                        @NonNull ArrayList<Renderer> out) {
                    ArrayList<Renderer> base = new ArrayList<>();
                    super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, base);
                    for (Renderer r : base) {
                        if (r instanceof TextRenderer) {
                            out.add(new OffsetTextRenderer((TextRenderer) r, subtitleOffsetUs));
                        } else {
                            out.add(r);
                        }
                    }
                }
            }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON);
            // https://github.com/google/ExoPlayer/issues/8571
            final DefaultExtractorsFactory extractorsFactory = new DefaultExtractorsFactory()
                    .setTsExtractorTimestampSearchBytes(1500 * TsExtractor.TS_PACKET_SIZE);
            ExoPlayer.Builder builder = new ExoPlayer.Builder(this, renderersFactory)
                    .setTrackSelector(trackSelector)
                    .setMediaSourceFactory(new DefaultMediaSourceFactory(this, extractorsFactory));
            if (LocalPlayback.supportsFastStart(mPrefs.mediaUri)) {
                builder.setLoadControl(LocalPlayback.loadControl());
            }
            player = builder.build();
            final AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build();
            player.setAudioAttributes(audioAttributes, true);

            final YouTubeOverlay youTubeOverlay = findViewById(R.id.youtube_overlay);

            youTubeOverlay.performListener(new YouTubeOverlay.PerformListener() {
                @Override
                public void onAnimationStart() {
                    youTubeOverlay.setAlpha(1.0f);
                    youTubeOverlay.setVisibility(View.VISIBLE);
                }

                @Override
                public void onAnimationEnd() {
                    youTubeOverlay.animate()
                            .alpha(0.0f)
                            .setDuration(300)
                            .setListener(new AnimatorListenerAdapter() {
                                @Override
                                public void onAnimationEnd(Animator animation) {
                                    youTubeOverlay.setVisibility(View.GONE);
                                    youTubeOverlay.setAlpha(1.0f);
                                }
                            });
                }
            });

            youTubeOverlay.player(player);
        }

        player.removeListener(consistentSubtitleOutput);
        playerView.setPlayer(player);
        // PlayerView's output is registered first; normalize the same frame before drawing.
        player.addListener(consistentSubtitleOutput);
        if (playerView.getSubtitleView() != null) playerView.getSubtitleView().setCues(SubtitleAppearance.normalize(player.getCurrentCues().cues));

        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        final Intent sessionIntent = new Intent(this, PlayerActivity.class);
        final PendingIntent sessionActivity = PendingIntent.getActivity(this, 0, sessionIntent,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        mediaSession = new MediaSession.Builder(this, player)
                .setSessionActivity(sessionActivity)
                .build();

        playerView.setControllerShowTimeoutMs(-1);

        if (haveMedia) {
            mSubtitleOffsetMs = mPrefs.subtitleOffset;
            subtitleOffsetUs.set(mSubtitleOffsetMs * 1000L);
            if (liveSubtitles != null) {
                liveSubtitles.setSubtitleOffsetMs(mSubtitleOffsetMs);
            }

            playerView.setResizeMode(mPrefs.resizeMode);
            if (playerViewModel != null) {
                playerViewModel.setResizeMode(mPrefs.resizeMode);
                Float desiredSpeed = playerViewModel.getPlaybackSpeed().getValue();
                if (desiredSpeed != null && Math.abs(desiredSpeed - 1.0f) >= 0.01f) {
                    player.setPlaybackParameters(player.getPlaybackParameters().withSpeed(desiredSpeed));
                }
            }
            updateAspectRatioPill(mPrefs.resizeMode);

            if (mPrefs.resizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
                playerView.setScale(mPrefs.scale);
            } else {
                playerView.setScale(1.f);
            }

            final String mediaTitle = Utils.getFileName(this, mPrefs.mediaUri);
            MediaMetadata mediaMetadata = new MediaMetadata.Builder()
                    .setTitle(mediaTitle)
                    .setDisplayTitle(mediaTitle)
                    .build();

            if (playerViewModel != null) {
                playerViewModel.setMediaItem(mPrefs.mediaUri, mediaTitle, mPrefs.mediaType);
                if (mPrefs.subtitleUri != null) {
                    playerViewModel.setSubtitleUri(mPrefs.subtitleUri);
                }
                playerViewModel.setSubtitleTrack(mPrefs.subtitleTrack);
            }

            MediaItem.Builder mediaItemBuilder = new MediaItem.Builder()
                    .setUri(mPrefs.mediaUri)
                    .setMimeType(mPrefs.mediaType)
                    .setMediaMetadata(mediaMetadata);
            if (mPrefs.subtitleUri != null && Utils.fileExists(this, mPrefs.subtitleUri)) {
                final String subtitleMime = SubtitleUtils.getSubtitleMime(mPrefs.subtitleUri);
                final String subtitleLanguage = SubtitleUtils.getSubtitleLanguage(mPrefs.subtitleUri);
                String subtitleName = null;
                if (subtitleLanguage == null)
                    subtitleName = Utils.getFileName(this, mPrefs.subtitleUri);

                MediaItem.SubtitleConfiguration subtitle = new MediaItem.SubtitleConfiguration.Builder(mPrefs.subtitleUri)
                        .setMimeType(subtitleMime)
                        .setLanguage(subtitleLanguage)
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .setRoleFlags(C.ROLE_FLAG_SUBTITLE)
                        .setLabel(subtitleName)
                        .build();
                mediaItemBuilder.setSubtitleConfigurations(Collections.singletonList(subtitle));
            }
            player.setMediaItem(mediaItemBuilder.build());

            if (loudnessEnhancer != null) {
                loudnessEnhancer.release();
            }
            try {
                int audioSessionId = mAudioManager != null ? mAudioManager.generateAudioSessionId() : C.AUDIO_SESSION_ID_UNSET;
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    loudnessEnhancer = new LoudnessEnhancer(audioSessionId);
                    applyBoostToEnhancer();
                    player.setAudioSessionId(audioSessionId);
                }
            } catch (RuntimeException e) {
                e.printStackTrace();
            }

            player.addListener(new Player.Listener() {
                @Override
                public void onAudioSessionIdChanged(int audioSessionId) {
                    if (loudnessEnhancer != null) {
                        loudnessEnhancer.release();
                    }
                    try {
                        loudnessEnhancer = new LoudnessEnhancer(audioSessionId);
                        applyBoostToEnhancer();
                    } catch (RuntimeException e) {
                        e.printStackTrace();
                    }
                }

                @Override
                public void onVideoSizeChanged(@NonNull VideoSize videoSize) {
                    if (!manualOrientation && mPrefs.orientation == Utils.Orientation.VIDEO) {
                        Utils.applyOrientation(PlayerActivity.this, Utils.isPortrait(videoSize.width, videoSize.height, videoSize.unappliedRotationDegrees));
                    }
                }
            });

            videoLoading = true;

            updateLoading(true);

            play = !mPrefs.mediaUri.equals(pausedMedia);
            pausedMedia = null;
            player.seekTo(mPrefs.getPosition());

            titleView.setText(Utils.getFileName(this, mPrefs.mediaUri));
            titleView.setVisibility(View.VISIBLE);

            if (buttonPiP != null)
                Utils.setButtonEnabled(this, buttonPiP, true);

            Utils.setButtonEnabled(this, buttonAspectRatio, true);

            ((DoubleTapPlayerView)playerView).setDoubleTapEnabled(true);

            nextUri = findNext();
            updatePlaylistButtons();

            player.setHandleAudioBecomingNoisy(true);
        } else {
            playerView.showController();
        }

        player.addListener(playbackStateListener);
        player.prepare();

        if (restorePlayState || play) {
            restorePlayState = false;
            player.play();
        }
    }

    public void releasePlayer() {
        closeOptions();
        playerView.removeCallbacks(watchCheckpoint);
        isScrubbing = resumeAfterScrub = false;
        playerView.removeCallbacks(deferredPauseUi);
        playbackUiPlaying = null;
        playerView.cancelPendingGestures();
        int selectedSubtitle = liveSubtitles != null && liveSubtitles.isActive()
                ? (liveSubtitles.isEnabled() ? 0 : Integer.MIN_VALUE) : getSelectedTrackSubtitle();
        if (liveSubtitles != null) { liveSubtitles.clear();updateCaptionCancel(); }
        playerView.removeCallbacks(mHideUnlockRunnable);
        if (buttonUnlock != null) buttonUnlock.removeCallbacks(mHideUnlockRunnable);
        playerView.isLocked = false;
        if (buttonUnlock != null) buttonUnlock.setVisibility(View.GONE);
        if (player != null) {
            if (mediaSession != null) {
                mediaSession.release();
                mediaSession = null;
            }

            mPrefs.updateBrightness(mBrightnessControl.currentBrightnessLevel);
            mPrefs.updateOrientation();

            if (haveMedia) {
                saveWatchHistory();
                // Prevent overwriting temporarily inaccessible media position
                if (player.isCurrentMediaItemSeekable()) {
                    mPrefs.updatePosition(player.getPlaybackState() == Player.STATE_ENDED ? 0L : player.getCurrentPosition());
                }
                mPrefs.updateMeta(getSelectedTrackAudio(false), getSelectedTrackAudio(true), selectedSubtitle, playerView.getResizeMode(), playerView.getVideoSurfaceView().getScaleX());
            }

            if (player.isPlaying()) {
                restorePlayState = true;
            }
            player.removeListener(consistentSubtitleOutput);
            player.removeListener(playbackStateListener);
            playerView.setPlayer(null);
            player.clearMediaItems();
            player.release();
            player = null;
            if (loudnessEnhancer != null) {
                loudnessEnhancer.release();
                loudnessEnhancer = null;
            }
        }
        titleView.setVisibility(View.GONE);
        if (buttonPiP != null)
            Utils.setButtonEnabled(this, buttonPiP, false);
        Utils.setButtonEnabled(this, buttonAspectRatio, false);
    }

    private void saveWatchHistory() {
        if (player != null && haveMedia && mPrefs.mediaUri != null) {
            new WatchHistory(this).record(mPrefs.mediaUri, player.getCurrentPosition(),
                    player.getDuration(), player.getPlaybackState() == Player.STATE_ENDED);
        }
    }

    private Boolean playbackUiPlaying;
    private final Runnable deferredPauseUi = () -> {
        if (player != null && !player.isPlaying()) playbackStateListener.renderPlaybackState(false);
    };

    private class PlaybackStateListener implements Player.Listener {
        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            playerView.removeCallbacks(watchCheckpoint);
            playerView.removeCallbacks(deferredPauseUi);
            if (isPlaying) playerView.postDelayed(watchCheckpoint, 15000);
            boolean dragging = isScrubbing || playerView.isSwipeSeeking();
            boolean buffering = player != null && player.getPlayWhenReady()
                    && player.getPlaybackState() == Player.STATE_BUFFERING;
            if (!isPlaying && (dragging || buffering)) {
                // A short seek should not look like a pause to PiP or write to Room.
                playerView.postDelayed(deferredPauseUi, 250);
                return;
            }
            if (!isPlaying && player != null && player.getPlaybackState() != Player.STATE_ENDED)
                saveWatchHistory();
            renderPlaybackState(isPlaying);
        }

        private void renderPlaybackState(boolean isPlaying) {
            if (playbackUiPlaying != null && playbackUiPlaying == isPlaying) return;
            playbackUiPlaying = isPlaying;
            playerView.setKeepScreenOn(isPlaying);
            if (playerViewModel != null) {
                playerViewModel.setIsPlaying(isPlaying);
            }
            if (buttonMinimalPlay != null) {
                buttonMinimalPlay.setImageResource(
                        isPlaying ? R.drawable.ic_pause_24dp : R.drawable.ic_play_arrow_24dp);
            }

            if (isPiPSupported()) {
                if (isPlaying) {
                    updatePictureInPictureActions(R.drawable.ic_pause_24dp, "Pause", CONTROL_TYPE_PAUSE, REQUEST_PAUSE);
                } else {
                    updatePictureInPictureActions(R.drawable.ic_play_arrow_24dp, "Play", CONTROL_TYPE_PLAY, REQUEST_PLAY);
                }
            }

            if (!isScrubbing) {
                if (isPlaying) {
                    shortControllerTimeout = false;
                    restoreControllerTimeout = false;
                    playerView.setControllerShowTimeoutMs(CONTROLLER_TIMEOUT);
                } else {
                    playerView.setControllerShowTimeoutMs(-1);
                }
            }
        }

        @Override
        public void onPlaybackStateChanged(int state) {
            if (state == Player.STATE_ENDED) {
                saveWatchHistory();
                final ExoPlayer ended = player;
                if (ended != null && mPrefs.autoPlayNext && currentNext() != null) {
                    playerView.post(() -> {
                        if (player != ended || !alive || isFinishing() || !mPrefs.autoPlayNext
                                || ended.getPlaybackState() != Player.STATE_ENDED
                                || !ended.getPlayWhenReady() || isScrubbing) return;
                        Uri target = currentNext();
                        if (target != null) playQueueItem(target);
                    });
                }
            }

            if (state == Player.STATE_READY) {

                if (videoLoading) {
                    videoLoading = false;

                    final Format format = player.getVideoFormat();
                    float frameRateExo = Format.NO_VALUE;

                    if (format != null) {
                        if (!manualOrientation && mPrefs.orientation == Utils.Orientation.VIDEO) {
                            Utils.applyOrientation(PlayerActivity.this, Utils.isPortrait(format));
                        }
                        frameRateExo = format.frameRate;
                    }
                    updatePiPParams();

                    boolean switched = Utils.switchFrameRate(PlayerActivity.this, frameRateExo, mPrefs.mediaUri);
                    if (play) {
                        play = false;
                        if (!switched) {
                            playerView.showController();
                        }
                    }

                    updateLoading(false);

                    if (mPrefs.audioTrack != -1 && mPrefs.audioTrackFfmpeg != -1) {
                        setSelectedTrackAudio(mPrefs.audioTrack, false);
                        setSelectedTrackAudio(mPrefs.audioTrackFfmpeg, true);
                    }
                    if (mPrefs.subtitleTrack != -1 && (mPrefs.subtitleTrack < getTrackCountSubtitle() || mPrefs.subtitleTrack == Integer.MIN_VALUE)) {
                        setSelectedTrackSubtitle(mPrefs.subtitleTrack);
                    } else if (mPrefs.subtitleTrack == -1 && getTrackCountSubtitle() > 0) {
                        setSelectedTrackSubtitle(0);
                    } else if (getTrackCountSubtitle() == 0 && mPrefs.subtitleUri == null) {
                        triggerAutoSubtitleGeneration();
                    }
                    updateSubtitleButtonState(getSelectedTrackSubtitle() >= 0 || mPrefs.subtitleUri != null);
                    updatePlaylistButtons();
                }
            }
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            updateLoading(false);
            if (liveSubtitles != null) { liveSubtitles.clear();updateCaptionCancel(); }
            errorToShow = null;
            playerView.setControllerShowTimeoutMs(0);
            playerView.showController();
            showError(error);
        }
    }

    private void enableRotation() {
        try {
            if (Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION) == 0) {
                Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1);
                restoreOrientationLock = true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void openFile(Uri pickerInitialUri) {
        if (Utils.isTvBox(this)) {
            Utils.alternativeChooser(this, pickerInitialUri, true);
        } else {
            enableRotation();

            final Intent intent = createBaseFileIntent(Intent.ACTION_OPEN_DOCUMENT, pickerInitialUri);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("video/*");

            safelyStartActivityForResult(intent, REQUEST_CHOOSER_VIDEO);
        }
    }

    private void loadSubtitleFile(Uri pickerInitialUri) {
        Toast.makeText(PlayerActivity.this, R.string.open_subtitles, Toast.LENGTH_SHORT).show();

        if (Utils.isTvBox(this)) {
            Utils.alternativeChooser(this, pickerInitialUri, false);
        } else {
            enableRotation();

            final Intent intent = createBaseFileIntent(Intent.ACTION_OPEN_DOCUMENT, pickerInitialUri);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");

            final String[] supportedMimeTypes = {
                    MimeTypes.APPLICATION_SUBRIP,
                    MimeTypes.TEXT_SSA,
                    MimeTypes.TEXT_VTT,
                    MimeTypes.APPLICATION_TTML,
                    "text/*",
                    "application/octet-stream"
            };
            intent.putExtra(Intent.EXTRA_MIME_TYPES, supportedMimeTypes);

            safelyStartActivityForResult(intent, REQUEST_CHOOSER_SUBTITLE);
        }
    }

    private void requestDirectoryAccess() {
        enableRotation();

        Uri initialUri = null;

        if (Build.VERSION.SDK_INT >= 26) {
            final String authority = "com.android.externalstorage.documents";
            final String documentId = "primary:" + Environment.DIRECTORY_MOVIES;
            initialUri = DocumentsContract.buildDocumentUri(authority, documentId);
        }

        final Intent intent = createBaseFileIntent(Intent.ACTION_OPEN_DOCUMENT_TREE, initialUri);

        safelyStartActivityForResult(intent, REQUEST_CHOOSER_SCOPE_DIR);
    }

    private Intent createBaseFileIntent(final String action, final Uri initialUri) {
        final Intent intent = new Intent(action);

        // http://stackoverflow.com/a/31334967/1615876
        intent.putExtra("android.content.extra.SHOW_ADVANCED", true);

        if (Build.VERSION.SDK_INT >= 26 && initialUri != null) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri);
        }

        return intent;
    }

    void safelyStartActivityForResult(final Intent intent, final int code) {
        if (intent.resolveActivity(getPackageManager()) == null) {
            showSnack(getText(R.string.error_files_missing).toString(), intent.toString());
            return;
        }
        switch (code) {
            case REQUEST_CHOOSER_VIDEO:
                videoChooserLauncher.launch(intent);
                break;
            case REQUEST_CHOOSER_SUBTITLE:
                subtitleChooserLauncher.launch(intent);
                break;
            case REQUEST_CHOOSER_SCOPE_DIR:
                scopeChooserLauncher.launch(intent);
                break;
            default:
                Log.w("PlayerActivity", "Unhandled request code in safelyStartActivityForResult: " + code);
                break;
        }
    }

    public void setSelectedTrackSubtitle(final int trackIndex) {
        final MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
        if (mappedTrackInfo != null) {
            final DefaultTrackSelector.Parameters.Builder parametersBuilder = trackSelector.buildUponParameters();
            for (int rendererIndex = 0; rendererIndex < mappedTrackInfo.getRendererCount(); rendererIndex++) {
                if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_TEXT) {
                    if (trackIndex == Integer.MIN_VALUE) {
                        parametersBuilder.setRendererDisabled(rendererIndex, true);
                    } else {
                        parametersBuilder.setRendererDisabled(rendererIndex, false);
                        if (trackIndex == -1) {
                            parametersBuilder.clearSelectionOverrides(rendererIndex);
                        } else {
                            final int [] tracks = {0};
                            final DefaultTrackSelector.SelectionOverride selectionOverride = new DefaultTrackSelector.SelectionOverride(trackIndex, tracks);
                            parametersBuilder.setSelectionOverride(rendererIndex, mappedTrackInfo.getTrackGroups(rendererIndex), selectionOverride);
                        }
                    }
                }
            }
            trackSelector.setParameters(parametersBuilder);
        }
        if (playerViewModel != null) {
            playerViewModel.setSubtitleTrack(trackIndex);
        }
    }

    public int getSelectedTrackSubtitle() {
        if (trackSelector != null) {
            final MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
            if (mappedTrackInfo != null) {
                for (int rendererIndex = 0; rendererIndex < mappedTrackInfo.getRendererCount(); rendererIndex++) {
                    if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_TEXT) {
                        final TrackGroupArray trackGroups = mappedTrackInfo.getTrackGroups(rendererIndex);
                        final DefaultTrackSelector.SelectionOverride selectionOverride = trackSelector.getParameters().getSelectionOverride(rendererIndex, trackGroups);
                        DefaultTrackSelector.Parameters parameters = trackSelector.getParameters();
                        if (parameters.getRendererDisabled(rendererIndex)) {
                            return Integer.MIN_VALUE;
                        }
                        if (selectionOverride == null) {
                            return -1;
                        }
                        return selectionOverride.groupIndex;
                    }
                }
            }
        }
        return -1;
    }

    public int getSelectedTrackAudio(final boolean ffmpeg) {
        if (trackSelector != null) {
            final MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
            if (mappedTrackInfo != null) {
                for (int rendererIndex = 0; rendererIndex < mappedTrackInfo.getRendererCount(); rendererIndex++) {
                    if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_AUDIO) {
                        final String rendererName = mappedTrackInfo.getRendererName(rendererIndex);
                        if ((rendererName.toLowerCase().contains("ffmpeg") && !ffmpeg) ||
                                (!rendererName.toLowerCase().contains("ffmpeg") && ffmpeg))
                            continue;
                        final TrackGroupArray trackGroups = mappedTrackInfo.getTrackGroups(rendererIndex);
                        final DefaultTrackSelector.SelectionOverride selectionOverride = trackSelector.getParameters().getSelectionOverride(rendererIndex, trackGroups);
                        DefaultTrackSelector.Parameters parameters = trackSelector.getParameters();
                        if (parameters.getRendererDisabled(rendererIndex)) {
                            return Integer.MIN_VALUE;
                        }
                        if (selectionOverride == null) {
                            return -1;
                        }
                        return selectionOverride.groupIndex;
                    }
                }
            }
        }
        return -1;
    }

    public void setSelectedTrackAudio(final int trackIndex, final boolean ffmpeg) {
        final MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
        if (mappedTrackInfo != null) {
            final DefaultTrackSelector.Parameters.Builder parametersBuilder = trackSelector.buildUponParameters();
            for (int rendererIndex = 0; rendererIndex < mappedTrackInfo.getRendererCount(); rendererIndex++) {
                if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_AUDIO) {
                    final String rendererName = mappedTrackInfo.getRendererName(rendererIndex);
                    if ((rendererName.toLowerCase().contains("ffmpeg") && !ffmpeg) ||
                            (!rendererName.toLowerCase().contains("ffmpeg") && ffmpeg))
                        continue;
                    if (trackIndex == Integer.MIN_VALUE) {
                        parametersBuilder.setRendererDisabled(rendererIndex, true);
                    } else {
                        parametersBuilder.setRendererDisabled(rendererIndex, false);
                        if (trackIndex == -1) {
                            parametersBuilder.clearSelectionOverrides(rendererIndex);
                        } else {
                            final int [] tracks = {0};
                            final DefaultTrackSelector.SelectionOverride selectionOverride = new DefaultTrackSelector.SelectionOverride(trackIndex, tracks);
                            parametersBuilder.setSelectionOverride(rendererIndex, mappedTrackInfo.getTrackGroups(rendererIndex), selectionOverride);
                        }
                    }
                }
            }
            trackSelector.setParameters(parametersBuilder);
        }
    }

    public int getTrackCountSubtitle() {
        if (trackSelector != null) {
            final MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
            if (mappedTrackInfo != null) {
                for (int rendererIndex = 0; rendererIndex < mappedTrackInfo.getRendererCount(); rendererIndex++) {
                    if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_TEXT) {
                        final TrackGroupArray trackGroups = mappedTrackInfo.getTrackGroups(rendererIndex);
                        return trackGroups.length;
                    }
                }
            }
        }
        return 0;
    }

    void setSubtitleTextSize() {
        setSubtitleTextSize(getResources().getConfiguration().orientation);
    }

    void setSubtitleTextSize(final int orientation) {
        applySubtitleBottomClearance();
    }

    void setSubtitleTextSizePiP() {
        SubtitleAppearance.apply(this, playerView.getSubtitleView(), true, controllerVisible, 0);
    }

    boolean isPiPSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
    }

    @TargetApi(26)
    void updatePictureInPictureActions(final int iconId, final String title, final int controlType, final int requestCode) {
        final ArrayList<RemoteAction> actions = new ArrayList<>();
        final Intent controlIntent = new Intent(ACTION_MEDIA_CONTROL)
                .setPackage(getPackageName())
                .putExtra(EXTRA_CONTROL_TYPE, controlType);
        final PendingIntent intent = PendingIntent.getBroadcast(PlayerActivity.this, requestCode,
                controlIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        final Icon icon = Icon.createWithResource(PlayerActivity.this, iconId);
        actions.add(new RemoteAction(icon, title, title, intent));
        ((PictureInPictureParams.Builder)mPictureInPictureParamsBuilder).setActions(actions);
        updatePiPParams();
    }

    private boolean isInPip() {
        if (!isPiPSupported())
            return false;
        return isInPictureInPictureMode();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        closeOptions();

        applySubtitleBottomClearance();
        liveSubtitles.resize(isInPip());
        updateRotateButtonState();
        ViewCompat.requestApplyInsets(coordinatorLayout);
        if (controllerVisible && !isInPip() && !playerView.isLocked) playerView.showController();
    }

    void showError(PlaybackException error) {
        final String errorGeneral = error.getLocalizedMessage();
        String errorDetailed = errorGeneral;

        if (error instanceof ExoPlaybackException) {
            ExoPlaybackException exoError = (ExoPlaybackException) error;
            switch (exoError.type) {
                case ExoPlaybackException.TYPE_SOURCE:
                    if (exoError.getSourceException() != null)
                        errorDetailed = exoError.getSourceException().getLocalizedMessage();
                    break;
                case ExoPlaybackException.TYPE_RENDERER:
                    if (exoError.getRendererException() != null)
                        errorDetailed = exoError.getRendererException().getLocalizedMessage();
                    break;
                case ExoPlaybackException.TYPE_UNEXPECTED:
                    if (exoError.getUnexpectedException() != null)
                        errorDetailed = exoError.getUnexpectedException().getLocalizedMessage();
                    break;
                case ExoPlaybackException.TYPE_REMOTE:
                default:
                    errorDetailed = errorGeneral;
                    break;
            }
        }

        showSnack(errorGeneral, errorDetailed);
    }

    void showSnack(final String textPrimary, final String textSecondary) {
        snackbar = Snackbar.make(coordinatorLayout, textPrimary, Snackbar.LENGTH_LONG);
        if (textSecondary != null) {
            snackbar.setAction(R.string.error_details, v -> {
                final AlertDialog.Builder builder = DinoAlert.action(this, R.drawable.ic_info_24dp);
                builder.setTitle("Playback details").setMessage(textSecondary);
                builder.setPositiveButton(android.R.string.ok, (dialogInterface, i) -> dialogInterface.dismiss());
                final AlertDialog dialog = builder.create();
                dialog.show();
            });
        }
        snackbar.setAnchorView(R.id.exo_bottom_bar);
        snackbar.show();
    }

    void reportScrubbing(long position) {
        if (!isScrubbing) return;
        final long diff = position - scrubbingStart;
        if (Math.abs(diff) > 1000) {
            scrubbingNoticeable = true;
        }
        if (scrubbingNoticeable && hudOverlay != null) {
            hudOverlay.showSeek(position, diff, true);
        }
    }

    void updateSubtitleStyle() {
        applySubtitleBottomClearance();
        liveSubtitles.resize(isInPip());
    }

    void searchSubtitles() {
        if (mPrefs.mediaUri == null)
            return;
        mVideoPath = SubtitleGenerator.resolveRealPath(this, mPrefs.mediaUri);

        // 1. Check if cached generated/extracted subtitle already exists for this video
        File cachedSrt = CaptionLibrary.find(this, mPrefs.mediaUri, mVideoPath);
        if (cachedSrt != null && cachedSrt.exists() && cachedSrt.length() > 30) {
            mPrefs.updateSubtitle(Uri.fromFile(cachedSrt));
            return;
        }

        // 2. Check if a local subtitle exists right next to the video on disk
        if (mVideoPath == null && "file".equals(mPrefs.mediaUri.getScheme())) {
            mVideoPath = mPrefs.mediaUri.getPath();
        }
        if (mVideoPath != null) {
            File localSub = SubtitleGenerator.findLocalSubtitle(mVideoPath);
            if (localSub != null) {
                Uri subUri = SubtitleUtils.convertToUTF(this, Uri.fromFile(localSub));
                mPrefs.updateSubtitle(subUri);
                return;
            }
        }

        // 3. Fall back to SAF scope / TV box search
        if (mPrefs.scopeUri != null || Utils.isTvBox(this)) {
            DocumentFile video = null;
            File videoRaw = null;

            if (!Utils.isTvBox(this) && mPrefs.scopeUri != null) {
                if ("com.android.externalstorage.documents".equals(mPrefs.mediaUri.getHost())) {
                    // Fast search based on path in uri
                    video = SubtitleUtils.findUriInScope(this, mPrefs.scopeUri, mPrefs.mediaUri);
                } else {
                    // Slow search based on matching metadata, no path in uri
                    // Provider "com.android.providers.media.documents" when using "Videos" tab in file picker
                    DocumentFile fileScope = DocumentFile.fromTreeUri(this, mPrefs.scopeUri);
                    DocumentFile fileMedia = DocumentFile.fromSingleUri(this, mPrefs.mediaUri);
                    video = SubtitleUtils.findDocInScope(fileScope, fileMedia);
                }
            } else if (Utils.isTvBox(this)) {
                videoRaw = new File(mPrefs.mediaUri.getSchemeSpecificPart());
                video = DocumentFile.fromFile(videoRaw);
            }

            if (video != null) {
                DocumentFile subtitle;
                if (!Utils.isTvBox(this)) {
                    subtitle = SubtitleUtils.findSubtitle(video);
                } else {
                    File parentRaw = videoRaw.getParentFile();
                    DocumentFile dir = DocumentFile.fromFile(parentRaw);
                    subtitle = SubtitleUtils.findSubtitle(video, dir);
                }

                if (subtitle != null) {
                    Uri subtitleUri = subtitle.getUri();
                    SubtitleUtils.clearCache(this);
                    subtitleUri = SubtitleUtils.convertToUTF(this, subtitleUri);
                    mPrefs.updateSubtitle(subtitleUri);
                }
            }
        }
    }

    private void updateDurationText() {
        if (durationView == null || player == null) return;
        long duration = player.getDuration();
        if (duration <= 0) return;
        if (mShowRemainingTime) {
            long remaining = Math.max(0, duration - player.getCurrentPosition());
            durationView.setText("-" + Utils.formatMilis(remaining));
        } else {
            durationView.setText(Utils.formatMilis(duration));
        }
    }

    private void updateSubtitleButtonState(boolean enabled) {
        if (buttonSubtitle != null) {
            int accent = DinoTheme.color(this);
            buttonSubtitle.setColorFilter(enabled ? accent : Color.WHITE);
            buttonSubtitle.setAlpha(enabled ? 1.0f : 0.85f);
        }
        if (indicatorSubtitleActive != null) {
            indicatorSubtitleActive.setVisibility(enabled ? View.VISIBLE : View.GONE);
        }
        if (playerViewModel != null) {
            playerViewModel.setSubtitlesEnabled(enabled);
        }
    }

    private void updateAspectRatioPill(int mode) {
        boolean active = mode != AspectRatioFrameLayout.RESIZE_MODE_FIT;
        if (textAspectRatio != null) {
            textAspectRatio.setText(getResizeModeLabel(mode));
            textAspectRatio.setTextColor(active ? DinoTheme.color(this) : ContextCompat.getColor(this, R.color.app_text));
        }
        if (iconAspect != null) {
            ImageViewCompat.setImageTintList(iconAspect, ColorStateList.valueOf(
                    active ? DinoTheme.color(this) : ContextCompat.getColor(this, R.color.app_text)));
        }
        if (pillAspectBg != null) {
            pillAspectBg.setBackgroundResource(active ? R.drawable.player_pill_active_bg : R.drawable.player_pill_bg);
        }
    }

    private void updateAspectRatioPill(Integer mode) {
        if (mode != null) {
            updateAspectRatioPill((int) mode);
        }
    }

    private void updateSpeedButtonText(float speed) {
        boolean active = Math.abs(speed - 1.0f) >= 0.02f;
        if (textSpeed != null) {
            textSpeed.setText(formatSpeedLabel(speed));
            textSpeed.setTextColor(active ? DinoTheme.color(this) : ContextCompat.getColor(this, R.color.app_text));
        }
        if (pillSpeedBg != null) {
            pillSpeedBg.setBackgroundResource(active ? R.drawable.player_pill_active_bg : R.drawable.player_pill_bg);
        }
    }

    private void updateSpeedButtonText(Float speed) {
        if (speed != null) {
            updateSpeedButtonText((float) speed);
        }
    }

    private void toggleSubtitles() {
        if (liveSubtitles.isEnabled()) {
            liveSubtitles.toggle();
            updateSubtitleButtonState(liveSubtitles.isEnabled());
            String mode = mPrefs.captionTranslate ? "AI Captions (Translate to EN)" : "AI Captions (Original)";
            Utils.showText(playerView, liveSubtitles.isEnabled() ? mode + " on" : "AI Captions off");
            return;
        }
        int current = getSelectedTrackSubtitle();
        if (current >= 0) {
            setSelectedTrackSubtitle(Integer.MIN_VALUE);
            mPrefs.updateSubtitleTrack(Integer.MIN_VALUE);
            updateSubtitleButtonState(false);
            Utils.showText(playerView, "Subtitles off");
        } else {
            int targetTrack = (mPrefs.subtitleTrack >= 0 && mPrefs.subtitleTrack < getTrackCountSubtitle()) ? mPrefs.subtitleTrack : 0;
            setSelectedTrackSubtitle(targetTrack);
            mPrefs.updateSubtitleTrack(targetTrack);
            updateSubtitleButtonState(true);
            Utils.showText(playerView, "Subtitles on");
        }
    }

    private void showSubtitleTracksDialog() {
        if (trackSelector == null) return;
        final MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
        if (mappedTrackInfo == null) return;

        List<String> trackNames = new ArrayList<>();
        List<Integer> trackIndices = new ArrayList<>();

        trackNames.add(getString(R.string.exo_track_selection_none));
        trackIndices.add(Integer.MIN_VALUE);

        int currentSelected = getSelectedTrackSubtitle();
        int selectedDialogIndex = (currentSelected < 0) ? 0 : -1;

        for (int r = 0; r < mappedTrackInfo.getRendererCount(); r++) {
            if (mappedTrackInfo.getRendererType(r) == C.TRACK_TYPE_TEXT) {
                TrackGroupArray trackGroups = mappedTrackInfo.getTrackGroups(r);
                for (int i = 0; i < trackGroups.length; i++) {
                    Format format = trackGroups.get(i).getFormat(0);
                    String label = format.label != null ? format.label : (format.language != null ? format.language : ("Track " + (i + 1)));
                    trackNames.add(label);
                    trackIndices.add(i);
                    if (currentSelected == i) {
                        selectedDialogIndex = trackNames.size() - 1;
                    }
                }
            }
        }

        if (trackNames.size() <= 1) {
            forceGenerateSubtitles();
            return;
        }

        CharSequence[] items = trackNames.toArray(new CharSequence[0]);
        AlertDialog.Builder builder = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this);
        builder.setTitle(R.string.exo_track_selection_title_text);
        builder.setSingleChoiceItems(items, selectedDialogIndex, (dialog, which) -> {
            int chosenTrack = trackIndices.get(which);
            setSelectedTrackSubtitle(chosenTrack);
            mPrefs.updateSubtitleTrack(chosenTrack);
            updateSubtitleButtonState(chosenTrack >= 0);
            dialog.dismiss();
        });
        builder.setNegativeButton(android.R.string.cancel, null);
        builder.show();
    }

    private void showSubtitleOptions() {
        showSubtitleBottomSheet();
    }

    private void showSubtitleBottomSheet() {
        pauseControllerTimeoutForSheet();
        SubtitleBottomSheetDialogFragment sheet = SubtitleBottomSheetDialogFragment.newInstance();
        sheet.setOnDismissCallback(this::resumeControllerTimeoutAfterSheet);
        sheet.setListener(new SubtitleBottomSheetDialogFragment.SubtitleDialogListener() {
            @Override
            public void onSelectTrack(int trackIndex) {
                liveSubtitles.clear();
                setSelectedTrackSubtitle(trackIndex);
                mPrefs.updateSubtitleTrack(trackIndex);
                if (trackIndex < 0) {
                    mPrefs.updateSubtitle(null);
                }
                updateSubtitleButtonState(trackIndex >= 0);
                if (hudOverlay != null) {
                    hudOverlay.showMessage(
                            getString(trackIndex >= 0 ? R.string.captions_tracks : R.string.subtitles_off),
                            R.drawable.ic_subtitles_24dp, 1100);
                }
            }

            @Override
            public void onLoadExternalFile() {
                liveSubtitles.clear();
                loadSubtitleFile(mPrefs.mediaUri);
            }

            @Override
            public void onToggleAiCaptions() {
                if (liveSubtitles.isEnabled()) {
                    liveSubtitles.toggle();
                    updateSubtitleButtonState(liveSubtitles.isEnabled());
                } else if (liveSubtitles.isActive()) {
                    liveSubtitles.toggle();
                    setSelectedTrackSubtitle(Integer.MIN_VALUE);
                    mPrefs.updateSubtitleTrack(Integer.MIN_VALUE);
                    updateSubtitleButtonState(true);
                } else {
                    setSelectedTrackSubtitle(Integer.MIN_VALUE);
                    mPrefs.updateSubtitleTrack(Integer.MIN_VALUE);
                    generateCaptions(false);
                }
            }

            @Override
            public void onStopAiCaptions() {
                liveSubtitles.stopGeneration();
                updateCaptionCancel();
                updateSubtitleButtonState(liveSubtitles.isEnabled());
            }

            @Override
            public void onRegenerateAiCaptions() {
                DinoAlert.destructive(PlayerActivity.this)
                        .setTitle("Regenerate subtitles?")
                        .setMessage("New subtitles will replace the generated captions and saved edits once generation succeeds.")
                        .setPositiveButton("Regenerate", (d, w) -> {
                            setSelectedTrackSubtitle(Integer.MIN_VALUE);
                            mPrefs.updateSubtitleTrack(Integer.MIN_VALUE);
                            generateCaptions(true);
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }

            @Override
            public void onOffsetChanged(long newOffsetMs) {
                mSubtitleOffsetMs = newOffsetMs;
                subtitleOffsetUs.set(newOffsetMs * 1000L);
                mPrefs.updateSubtitleOffset(newOffsetMs);
                liveSubtitles.setSubtitleOffsetMs(newOffsetMs);
                if (player != null && !liveSubtitles.isEnabled()) {
                    player.setSeekParameters(SeekParameters.EXACT);
                    player.seekTo(player.getCurrentPosition());
                    player.setSeekParameters(SeekParameters.DEFAULT);
                }
                if (hudOverlay != null) {
                    String formatted = (newOffsetMs > 0 ? "+" : "") + newOffsetMs;
                    hudOverlay.showMessage(getString(R.string.subtitle_offset_label, formatted),
                            R.drawable.ic_subtitles_24dp, 1200);
                }
            }

            @Override
            public void onOpenAppearance() {
                pauseControllerTimeoutForSheet();
                SubtitleAppearanceSettings.show(PlayerActivity.this,
                        PlayerActivity.this::updateSubtitleStyle,
                        PlayerActivity.this::resumeControllerTimeoutAfterSheet);
            }

            @Override
            public void onEditExportSubtitles() {
                if (player != null) player.pause();
                subtitleEditorLauncher.launch(new Intent(PlayerActivity.this, SubtitleEditorActivity.class)
                        .setData(mPrefs.mediaUri)
                        .putExtra("path", mVideoPath)
                        .putExtra("subtitle", mPrefs.subtitleUri));
            }

            @Override
            public void onOpenLanguageSettings() {
                startActivity(new Intent(PlayerActivity.this, SettingsActivity.class));
            }

            @Override
            public long getCurrentOffsetMs() {
                return mSubtitleOffsetMs;
            }

            @Override
            public int getCurrentTrackIndex() {
                return getSelectedTrackSubtitle();
            }

            @Override
            public boolean isAiCaptionsActive() {
                return liveSubtitles != null && liveSubtitles.isEnabled();
            }

            @Override
            public boolean isAiCaptionsGenerating() {
                return liveSubtitles != null && liveSubtitles.isGenerating();
            }

            @Override
            public int getAiCaptionsPercent() {
                return liveSubtitles != null ? liveSubtitles.getPercent() : 0;
            }

            @Override
            public Uri getExternalUri() {
                return mPrefs.subtitleUri;
            }

            @Override
            public boolean hasSubtitleForEditing() {
                return haveMedia && mPrefs.mediaUri != null
                        && (mPrefs.subtitleUri != null || (liveSubtitles != null && liveSubtitles.hasCues()) || getTrackCountSubtitle() > 0);
            }

            @Override
            public List<SubtitleBottomSheetDialogFragment.SubtitleTrackItem> getAvailableTracks() {
                List<SubtitleBottomSheetDialogFragment.SubtitleTrackItem> items = new ArrayList<>();
                if (trackSelector == null) return items;
                MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
                if (mappedTrackInfo == null) return items;

                int currentSelected = getSelectedTrackSubtitle();
                for (int r = 0; r < mappedTrackInfo.getRendererCount(); r++) {
                    if (mappedTrackInfo.getRendererType(r) == C.TRACK_TYPE_TEXT) {
                        TrackGroupArray trackGroups = mappedTrackInfo.getTrackGroups(r);
                        for (int i = 0; i < trackGroups.length; i++) {
                            Format format = trackGroups.get(i).getFormat(0);
                            String label = format.label != null ? format.label : ("Track " + (i + 1));
                            String lang = format.language != null ? format.language.toUpperCase(Locale.ROOT) : null;
                            String codec = SubtitleUtils.getMimeTypeAbbreviation(format.sampleMimeType);
                            boolean isSelected = currentSelected == i;
                            items.add(new SubtitleBottomSheetDialogFragment.SubtitleTrackItem(i, label, lang, codec, isSelected));
                        }
                    }
                }
                return items;
            }
        });
        sheet.show(getSupportFragmentManager(), "SubtitleBottomSheet");
    }

    private void updateCaptionCancel() {
        if (buttonCancelCaptions == null) return;
        boolean generating = liveSubtitles != null && liveSubtitles.isGenerating();
        buttonCancelCaptions.setVisibility(generating ? View.VISIBLE : View.GONE);
        buttonCancelCaptions.setEnabled(liveSubtitles == null || !liveSubtitles.isCancelling());
        if (textCancelCaptions != null && generating) {
            int pct = liveSubtitles.getPercent();
            textCancelCaptions.setText(pct > 0
                    ? getString(R.string.captions_stop_short) + " · " + pct + "%"
                    : getString(R.string.captions_stop_short));
        }
    }

    private void forceGenerateSubtitles() { generateCaptions(false); }

    private void generateCaptions(boolean force) {
        if (mPrefs.mediaUri == null || player == null || liveSubtitles.isGenerating()) return;
        final Uri targetUri = mPrefs.mediaUri;
        liveSubtitles.start(targetUri, mVideoPath, subtitleUri -> {
            if (!targetUri.equals(mPrefs.mediaUri) || player == null) return;
            if (liveSubtitles.hasCues()) {
                mPrefs.updateSubtitle(subtitleUri);
            } else {
                applySubtitle(subtitleUri);
            }
        }, () -> { updateSubtitleButtonState(liveSubtitles.isEnabled());updateCaptionCancel(); },force);
        updateCaptionCancel();
        updateSubtitleButtonState(liveSubtitles.isEnabled());
    }

    private void triggerAutoSubtitleGeneration() {
        String request=getIntent().getStringExtra("caption_request");
        if(request!=null) { getIntent().removeExtra("caption_request");generateCaptions("regenerate".equals(request));return; }
        CaptionWorkStore.Entry previous=new CaptionWorkStore(this).read(mPrefs.mediaUri,CaptionPackages.get(this).selected());
        if(previous!=null && (previous.status==CaptionWorkStore.Status.CANCELLED || previous.status==CaptionWorkStore.Status.FAILED))return;
        if (!mPrefs.liveCaptions) {
            return;
        }
        if (getTrackCountSubtitle() > 0 || mPrefs.subtitleUri != null) {
            return;
        }
        forceGenerateSubtitles();
    }

    private void applySubtitle(Uri subtitleUri) {
        if (player == null || subtitleUri == null) return;
        mPrefs.updateSubtitle(subtitleUri);
        final String subtitleMime = SubtitleUtils.getSubtitleMime(subtitleUri);
        final String subtitleLanguage = SubtitleUtils.getSubtitleLanguage(subtitleUri);
        String subtitleName = Utils.getFileName(this, subtitleUri);
        if (subtitleName == null) subtitleName = "Auto Subtitles";

        MediaItem.SubtitleConfiguration subtitle = new MediaItem.SubtitleConfiguration.Builder(subtitleUri)
                .setMimeType(subtitleMime)
                .setLanguage(subtitleLanguage)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .setRoleFlags(C.ROLE_FLAG_SUBTITLE)
                .setLabel(subtitleName)
                .build();

        long currentPosition = player.getCurrentPosition();
        boolean wasPlaying = player.isPlaying();

        MediaItem currentItem = player.getCurrentMediaItem();
        MediaItem.Builder mediaItemBuilder;
        if (currentItem != null) {
            mediaItemBuilder = currentItem.buildUpon();
        } else {
            mediaItemBuilder = new MediaItem.Builder().setUri(mPrefs.mediaUri);
        }
        mediaItemBuilder.setSubtitleConfigurations(Collections.singletonList(subtitle));

        player.setMediaItem(mediaItemBuilder.build(), currentPosition);
        player.prepare();
        if (wasPlaying) {
            player.play();
        }
        setSelectedTrackSubtitle(0);
        updateSubtitleButtonState(true);
        if (playerViewModel != null) {
            playerViewModel.setSubtitleUri(subtitleUri);
        }
    }

    Uri findNext() {
        final Uri playlistNext = PlaylistManager.getNext(mPrefs.mediaUri);
        if (PlaylistManager.contains(mPrefs.mediaUri)) {
            return playlistNext;
        }

        // TODO: Unify with searchSubtitles()
        if (mPrefs.scopeUri != null || Utils.isTvBox(this)) {
            DocumentFile video = null;
            File videoRaw = null;

            if (!Utils.isTvBox(this) && mPrefs.scopeUri != null) {
                if ("com.android.externalstorage.documents".equals(mPrefs.mediaUri.getHost())) {
                    // Fast search based on path in uri
                    video = SubtitleUtils.findUriInScope(this, mPrefs.scopeUri, mPrefs.mediaUri);
                } else {
                    // Slow search based on matching metadata, no path in uri
                    // Provider "com.android.providers.media.documents" when using "Videos" tab in file picker
                    DocumentFile fileScope = DocumentFile.fromTreeUri(this, mPrefs.scopeUri);
                    DocumentFile fileMedia = DocumentFile.fromSingleUri(this, mPrefs.mediaUri);
                    video = SubtitleUtils.findDocInScope(fileScope, fileMedia);
                }
            } else if (Utils.isTvBox(this)) {
                videoRaw = new File(mPrefs.mediaUri.getSchemeSpecificPart());
                video = DocumentFile.fromFile(videoRaw);
            }

            if (video != null) {
                DocumentFile next;
                if (!Utils.isTvBox(this)) {
                    next = SubtitleUtils.findNext(video);
                } else {
                    File parentRaw = videoRaw.getParentFile();
                    DocumentFile dir = DocumentFile.fromFile(parentRaw);
                    next = SubtitleUtils.findNext(video, dir);
                }
                if (next != null) {
                    return next.getUri();
                }
            }
        }
        return null;
    }

    void askForScope(boolean loadSubtitlesOnCancel, boolean skipToNextOnCancel) {
        final AlertDialog.Builder builder = DinoAlert.action(this, R.drawable.ic_folder_open_24dp);
        builder.setTitle("Choose a video folder");
        builder.setMessage(String.format(getString(R.string.request_scope), getString(R.string.app_name)));
        builder.setPositiveButton("Choose folder", (dialogInterface, i) -> requestDirectoryAccess()
        );
        builder.setNegativeButton(android.R.string.cancel, (dialog, which) -> {
            mPrefs.markScopeAsked();
            if (loadSubtitlesOnCancel) {
                loadSubtitleFile(mPrefs.mediaUri);
            }
            if (skipToNextOnCancel) {
                nextUri = findNext();
                if (nextUri != null) {
                    skipToNext();
                }
            }
        });
        final AlertDialog dialog = builder.create();
        dialog.show();
    }

    void resetHideCallbacks() {
        playerView.setControllerShowTimeoutMs(player != null && player.isPlaying() ? CONTROLLER_TIMEOUT : 0);
    }

    private void updateLoading(final boolean enableLoading) {
        if (enableLoading) {
            exoPlayPause.setVisibility(View.GONE);
            loadingProgressBar.setVisibility(View.VISIBLE);
        } else {
            loadingProgressBar.setVisibility(View.GONE);
            exoPlayPause.setVisibility(View.VISIBLE);
            if (focusPlay) {
                focusPlay = false;
                exoPlayPause.requestFocus();
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    @Override
    protected void onUserLeaveHint() {
        if (mPrefs != null && mPrefs.autoPiP && player != null && player.isPlaying() && isPiPSupported())
            enterPiP();
        else
            super.onUserLeaveHint();
    }

    private void updatePiPParams() {
        if (!isPiPSupported() || player == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (mPictureInPictureParamsBuilder == null) {
                mPictureInPictureParamsBuilder = new PictureInPictureParams.Builder();
            }
            PictureInPictureParams.Builder builder = (PictureInPictureParams.Builder) mPictureInPictureParamsBuilder;
            final Format format = player.getVideoFormat();
            if (format != null && format.width > 0 && format.height > 0) {
                Rational rational;
                if (Utils.isRotated(format)) {
                    rational = new Rational(format.height, format.width);
                } else {
                    rational = new Rational(format.width, format.height);
                }
                if (rational.floatValue() > rationalLimitWide.floatValue()) {
                    rational = rationalLimitWide;
                } else if (rational.floatValue() < rationalLimitTall.floatValue()) {
                    rational = rationalLimitTall;
                }
                builder.setAspectRatio(rational);

                final View videoSurfaceView = (playerView != null) ? playerView.getVideoSurfaceView() : null;
                if (videoSurfaceView != null) {
                    Rect sourceRectHint = new Rect();
                    videoSurfaceView.getGlobalVisibleRect(sourceRectHint);
                    builder.setSourceRectHint(sourceRectHint);
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                boolean shouldAutoEnter = player.isPlaying() && (mPrefs == null || mPrefs.autoPiP);
                builder.setAutoEnterEnabled(shouldAutoEnter);
            }

            try {
                setPictureInPictureParams(builder.build());
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    private void enterPiP() {
        final AppOpsManager appOpsManager = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        if (appOpsManager != null) {
            int mode;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mode = appOpsManager.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, android.os.Process.myUid(), getPackageName());
            } else {
                mode = appOpsManager.checkOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, android.os.Process.myUid(), getPackageName());
            }
            if (AppOpsManager.MODE_ALLOWED != mode) {
                startActivity(new Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS", Uri.fromParts("package", getPackageName(), null)));
                return;
            }
        }

        playerView.setControllerAutoShow(false);
        playerView.setControllerShowTimeoutMs(0);
        playerView.hideController();

        updatePiPParams();

        try {
            if (mPictureInPictureParamsBuilder != null) {
                enterPictureInPictureMode(((PictureInPictureParams.Builder) mPictureInPictureParamsBuilder).build());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    void askDeleteMedia() {
        final AlertDialog.Builder builder = DinoAlert.destructive(PlayerActivity.this);
        builder.setTitle(R.string.delete_query);
        builder.setMessage("This will permanently remove the current video from your device.");
        builder.setPositiveButton(R.string.delete_confirmation, (dialogInterface, i) -> {
            releasePlayer();
            deleteMedia();
            if (nextUri == null) {
                haveMedia = false;
                if (emptyStateView != null) emptyStateView.setVisibility(View.VISIBLE);
                playerView.setControllerShowTimeoutMs(-1);
            } else {
                skipToNext();
            }
        });
        builder.setNegativeButton(android.R.string.cancel, (dialog, which) -> {});
        final AlertDialog dialog = builder.create();
        dialog.show();
    }

    void deleteMedia() {
        try {
            DocumentsContract.deleteDocument(getContentResolver(), mPrefs.mediaUri);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void dispatchPlayPause() {
        if (player == null) return;
        int state = player.getPlaybackState();
        if (state == Player.STATE_IDLE) player.prepare();
        if (state == Player.STATE_ENDED) player.seekToDefaultPosition();
        if (state == Player.STATE_ENDED || !player.getPlayWhenReady()) player.play();
        else player.pause();
        playerView.showController();
    }

    private void returnToLibrary() {
        Intent intent = new Intent(this, FolderBrowserActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private void updatePlaylistButtons() {
        if (exoPrev != null) {
            exoPrev.setEnabled(haveMedia);
            exoPrev.setAlpha(haveMedia ? 1f : 0.4f);
        }
        if (exoNext != null) {
            boolean available = haveMedia && currentNext() != null;
            exoNext.setEnabled(available);
            exoNext.setAlpha(available ? 1f : 0.4f);
        }
        if (buttonQueue != null) {
            buttonQueue.setVisibility(haveMedia && PlaylistManager.contains(mPrefs.mediaUri) && PlaylistManager.getPlaylistSize() > 1 ? View.VISIBLE : View.GONE);
        }
    }

    private Uri currentNext() {
        return PlaylistManager.contains(mPrefs.mediaUri)
                ? PlaylistManager.getNext(mPrefs.mediaUri) : nextUri;
    }

    void skipToNext() {
        Uri next = currentNext();
        if (next != null) playQueueItem(next);
        else Utils.showText(playerView, getString(R.string.no_next_video));
    }

    void skipToPrevious() {
        Uri previous = PlaylistManager.getPrevious(mPrefs.mediaUri);
        if (previous != null) playQueueItem(previous);
        else if (player != null && player.isCurrentMediaItemSeekable()) player.seekTo(0);
    }

    private void playQueueItem(Uri target) {
        if (target.equals(mPrefs.mediaUri)) return;
        androidx.fragment.app.Fragment queue = getSupportFragmentManager().findFragmentByTag("QueueBottomSheet");
        if (queue instanceof QueueBottomSheetDialogFragment)
            ((QueueBottomSheetDialogFragment) queue).dismissAllowingStateLoss();
        if (player != null) releasePlayer();
        pausedMedia = null;
        mVideoPath = SubtitleGenerator.resolveRealPath(this, target);
        mPrefs.updateMedia(this, target, null);
        mPrefs.updatePosition(0L);
        searchSubtitles();
        initializePlayer();
    }

    @Override
    public ExoPlayer getPlayer() {
        return player;
    }

    @Override
    public boolean hasMedia() {
        return haveMedia;
    }

    @Override
    public boolean isControllerVisible() {
        return controllerVisible;
    }

    @Override
    public boolean isRestoreControllerTimeout() {
        return restoreControllerTimeout;
    }

    @Override
    public void setRestoreControllerTimeout(boolean restore) {
        restoreControllerTimeout = restore;
    }

    @Override
    public boolean dismissSnackbar() {
        if (snackbar != null && snackbar.isShown()) {
            snackbar.dismiss();
            snackbar = null;
            return true;
        }
        return false;
    }

    @Override
    public BrightnessControl getBrightnessControl() {
        return mBrightnessControl;
    }

    @Override
    public LoudnessEnhancer getLoudnessEnhancer() {
        return loudnessEnhancer;
    }

    @Override
    public int getBoostLevel() {
        return boostLevel;
    }

    @Override
    public void setBoostLevel(int level) {
        boostLevel = level;
        if (playerViewModel != null) {
            playerViewModel.setBoostLevel(level);
        }
    }

    @Override
    public void setFocusPlay(boolean focus) {
        focusPlay = focus;
    }

    @Override
    @androidx.annotation.Nullable
    public PlayerHudOverlay getHudOverlay() {
        return hudOverlay;
    }

    @Override
    public void onResizeModeChangedByGesture(int resizeMode) {
        if (mPrefs != null) {
            mPrefs.resizeMode = resizeMode;
        }
        if (playerViewModel != null) {
            playerViewModel.setResizeMode(resizeMode);
        } else {
            updateAspectRatioPill(resizeMode);
        }
    }

    private View buildUnlockPill() {
        LinearLayout pill = new LinearLayout(this);
        pill.setBackgroundResource(R.drawable.player_hud_pill_bg);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setMinimumHeight(Utils.dpToPx(44));
        pill.setPadding(Utils.dpToPx(14), Utils.dpToPx(10), Utils.dpToPx(16), Utils.dpToPx(10));
        pill.setClickable(true);
        pill.setFocusable(true);
        pill.setContentDescription(getString(R.string.unlock_screen));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_lock_24dp);
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(DinoTheme.color(this)));
        pill.addView(icon, new LinearLayout.LayoutParams(Utils.dpToPx(18), Utils.dpToPx(18)));

        TextView label = new TextView(this);
        label.setText(R.string.action_unlock);
        label.setTextColor(ContextCompat.getColor(this, R.color.app_text));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(Utils.dpToPx(8));
        pill.addView(label, lp);
        return pill;
    }

    private void animateControlsIn() {
        DecelerateInterpolator interp = new DecelerateInterpolator();
        if (exoControlsBackground != null) {
            exoControlsBackground.animate().cancel();
            exoControlsBackground.setAlpha(0f);
            exoControlsBackground.animate().alpha(1f).setDuration(150).setInterpolator(interp).start();
        }
        if (playerTopBar != null) {
            playerTopBar.animate().cancel();
            playerTopBar.setAlpha(0f);
            playerTopBar.setTranslationY(-Utils.dpToPx(10));
            playerTopBar.animate().alpha(1f).translationY(0f).setDuration(160).setInterpolator(interp).start();
        }
        if (exoCenterControls != null) {
            exoCenterControls.animate().cancel();
            exoCenterControls.setAlpha(0f);
            exoCenterControls.setScaleX(0.95f);
            exoCenterControls.setScaleY(0.95f);
            exoCenterControls.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(interp).start();
        }
        if (playerBottomScrim != null) {
            playerBottomScrim.animate().cancel();
            playerBottomScrim.setAlpha(0f);
            playerBottomScrim.animate().alpha(1f).setDuration(160).setInterpolator(interp).start();
        }
        if (playerBottomBar != null) {
            playerBottomBar.animate().cancel();
            playerBottomBar.setAlpha(0f);
            playerBottomBar.setTranslationY(Utils.dpToPx(10));
            playerBottomBar.animate().alpha(1f).translationY(0f).setDuration(160).setInterpolator(interp).start();
        }
    }

    private void applySubtitleBottomClearance() {
        int topBarHeight = (playerTopBarContent != null && playerTopBarContent.getHeight() > 0)
                ? playerTopBarContent.getHeight()
                : getResources().getDimensionPixelSize(R.dimen.player_top_bar_height);
        int bottomClearance = (controllerVisible && playerBottomBar != null && playerBottomBar.getHeight() > 0)
                ? playerBottomBar.getHeight() + Utils.dpToPx(12)
                : Utils.dpToPx(96);

        if (liveSubtitles != null) {
            liveSubtitles.setOverlayInsets(safeTopInset, topBarHeight, controllerVisible ? bottomClearance : 0);
            liveSubtitles.setControlsVisible(controllerVisible);
        }
        if (playerView != null) {
            SubtitleView captions = playerView.getSubtitleView();
            SubtitleAppearance.apply(this, captions, isInPip(), controllerVisible, bottomClearance);
        }
        if (hudOverlay != null) {
            hudOverlay.setLayoutInsets(safeTopInset, topBarHeight, controllerVisible);
        }
    }

    private void pauseControllerTimeoutForSheet() {
        if (playerView != null) {
            playerView.setControllerShowTimeoutMs(-1);
        }
    }

    private void resumeControllerTimeoutAfterSheet() {
        if (playerView == null) return;
        if (player != null && player.isPlaying() && !isScrubbing) {
            playerView.setControllerShowTimeoutMs(CONTROLLER_TIMEOUT);
        } else {
            playerView.setControllerShowTimeoutMs(-1);
        }
    }

    private static int cycleResizeModeFallback(int current) {
        if (current == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
            return AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
        } else if (current == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            return AspectRatioFrameLayout.RESIZE_MODE_FILL;
        }
        return AspectRatioFrameLayout.RESIZE_MODE_FIT;
    }

    private String getResizeModeLabel(int mode) {
        if (mode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            return getString(R.string.video_resize_crop);
        } else if (mode == AspectRatioFrameLayout.RESIZE_MODE_FILL) {
            return getString(R.string.video_resize_fill);
        }
        return getString(R.string.video_resize_fit);
    }

    private static String formatSpeedLabel(float speed) {
        float rounded = Math.round(speed * 100f) / 100f;
        if (Math.abs(rounded * 10f - Math.round(rounded * 10f)) < 0.01f) {
            return String.format(Locale.US, "%.1fx", rounded);
        }
        return String.format(Locale.US, "%.2fx", rounded);
    }

    private void applyBoostToEnhancer() {
        if (loudnessEnhancer == null) return;
        try {
            loudnessEnhancer.setTargetGain(boostLevel * 200);
            loudnessEnhancer.setEnabled(boostLevel > 0);
        } catch (RuntimeException ignored) {
        }
    }

    private void applyManualOrientationState(int orientState, boolean showHud) {
        manualOrientationMode = orientState;
        if (orientState == PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_AUTO) {
            manualOrientation = false;
            if (playerViewModel != null) {
                playerViewModel.setOrientationLocked(false);
            }
            Utils.setOrientation(this, mPrefs != null ? mPrefs.orientation : Utils.Orientation.VIDEO);
            if (showHud && hudOverlay != null) {
                hudOverlay.showMessage(getString(R.string.video_orientation_auto), R.drawable.ic_auto_rotate_24dp, 1000);
            }
        } else if (orientState == PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_LANDSCAPE) {
            manualOrientation = true;
            int target = Utils.isAutoRotateOn(this)
                    ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
            if (playerViewModel != null) {
                playerViewModel.setOrientationLocked(true);
                playerViewModel.setOrientationMode(target);
            } else {
                setRequestedOrientation(target);
            }
            if (showHud && hudOverlay != null) {
                hudOverlay.showMessage(getString(R.string.video_orientation_landscape), R.drawable.ic_auto_rotate_24dp, 1000);
            }
        } else {
            manualOrientation = true;
            int target = Utils.isAutoRotateOn(this)
                    ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
            if (playerViewModel != null) {
                playerViewModel.setOrientationLocked(true);
                playerViewModel.setOrientationMode(target);
            } else {
                setRequestedOrientation(target);
            }
            if (showHud && hudOverlay != null) {
                hudOverlay.showMessage(getString(R.string.video_orientation_portrait), R.drawable.ic_auto_rotate_24dp, 1000);
            }
        }
        updateRotateButtonState();
    }

    private void updateRotateButtonState() {
        boolean active = manualOrientationMode != PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_AUTO;
        if (textRotate != null) {
            if (manualOrientationMode == PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_LANDSCAPE) {
                textRotate.setText(R.string.video_orientation_landscape);
            } else if (manualOrientationMode == PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_PORTRAIT) {
                textRotate.setText(R.string.video_orientation_portrait);
            } else {
                textRotate.setText(R.string.video_orientation_auto);
            }
            textRotate.setTextColor(active ? DinoTheme.color(this) : ContextCompat.getColor(this, R.color.app_text));
        }
        if (iconRotate != null) {
            ImageViewCompat.setImageTintList(iconRotate, ColorStateList.valueOf(
                    active ? DinoTheme.color(this) : ContextCompat.getColor(this, R.color.app_text)));
        }
        if (pillRotateBg != null) {
            pillRotateBg.setBackgroundResource(active ? R.drawable.player_pill_active_bg : R.drawable.player_pill_bg);
        }
    }

    private enum Page { GRID, AUDIO, SUBTITLE, DISPLAY, RATIO, SPEED }
    private PlayerOptionsView options;
    private androidx.activity.OnBackPressedCallback optionsBack;
    private boolean fromGrid;
    private int displayTab;

    private android.content.SharedPreferences controlPrefs() {
        return getSharedPreferences("player_controls", MODE_PRIVATE);
    }

    private void applyControlStyle() {
        android.content.SharedPreferences prefs = controlPrefs();
        CustomDefaultTimeBar bar = findViewById(R.id.exo_progress);
        bar.setPlayedColor(progressColors()[styleIndex("progressIndex")]);
        findViewById(R.id.exo_controls_background).setBackgroundColor(FRAMES[styleIndex("frame")]);
        for (int id : new int[]{R.id.queue_prev, R.id.exo_play_pause, R.id.queue_next}) {
            android.widget.ImageView icon = findViewById(id);
            icon.setImageTintList(ColorStateList.valueOf(CONTROLS[styleIndex("icons")]));
        }
        View shortcuts = findViewById(R.id.player_shortcuts);
        shortcuts.setVisibility(prefs.getBoolean("shortcuts", true) ? View.VISIBLE : View.GONE);
        View timeline = (View) bar.getParent();
        ViewGroup bottom = (ViewGroup) timeline.getParent();
        int position = prefs.getBoolean("below", false) ? bottom.getChildCount() - 1 : 0;
        if (bottom.indexOfChild(timeline) != position) {
            bottom.removeView(timeline);
            bottom.addView(timeline, position);
        }
    }

    private void closeOptions() {
        if (options == null) return;
        ((ViewGroup) options.getParent()).removeView(options);
        options = null;
        optionsBack.remove();
        optionsBack = null;
        resumeControllerTimeoutAfterSheet();
    }

    private void finishOptions(Runnable action) {
        closeOptions();
        action.run();
    }

    private void openOptions(Page page) {
        fromGrid = page == Page.GRID;
        displayTab = 0;
        renderOptions(page);
    }

    private void renderOptions(Page page) {
        closeOptions();
        if (mPrefs == null || isFinishing()) return;
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        PlayerOptionsView panel = new PlayerOptionsView(this, land, page == Page.DISPLAY);
        options = panel;
        Runnable back = () -> {
            if (fromGrid && page != Page.GRID) renderOptions(Page.GRID);
            else closeOptions();
        };
        optionsBack = new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { back.run(); }
        };
        getOnBackPressedDispatcher().addCallback(optionsBack);
        panel.setOnClickListener(v -> closeOptions());
        pauseControllerTimeoutForSheet();
        playerView.hideController();
        addContentView(panel, new ViewGroup.LayoutParams(-1, -1));
        ViewCompat.setOnApplyWindowInsetsListener(panel, (view, insets) -> {
            androidx.core.graphics.Insets safe = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars()
                    | androidx.core.view.WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(panel);
        if (page == Page.GRID) {
            if (haveMedia && PlaylistManager.contains(mPrefs.mediaUri))
                panel.tile(getString(R.string.opt_queue), R.drawable.ic_playlist_play_24dp, () -> finishOptions(this::showQueueSheet));
            panel.tile(getString(R.string.opt_ratio), R.drawable.ic_aspect_ratio_24dp, () -> renderOptions(Page.RATIO));
            panel.tile(getString(R.string.opt_display), R.drawable.library_views, () -> renderOptions(Page.DISPLAY));
            panel.tile(getString(R.string.opt_speed), R.drawable.ic_speed_24dp, () -> renderOptions(Page.SPEED));
            if (haveMedia) {
                panel.tile(getString(R.string.opt_audio), R.drawable.ic_audiotrack_24dp, () -> renderOptions(Page.AUDIO));
                panel.tile(getString(R.string.opt_sub), R.drawable.ic_subtitles_24dp, () -> renderOptions(Page.SUBTITLE));
                panel.tile(getString(R.string.opt_info), R.drawable.ic_info_24dp, () -> finishOptions(this::showVideoDetailsSheet));
            }
            panel.tile(getString(R.string.action_rotate), R.drawable.ic_auto_rotate_24dp, () -> finishOptions(() -> buttonRotate.performClick()));
            panel.tile(getString(R.string.opt_tutorial), R.drawable.ic_touch_app_24dp, () -> finishOptions(this::showGestureGuideSheet));
            panel.tile(getString(R.string.settings_title), R.drawable.ic_settings_24dp,
                    () -> finishOptions(() -> startActivity(new Intent(this, SettingsActivity.class))));
            if (player != null && haveMedia) {
                panel.toggle(getString(R.string.opt_video), !trackDisabled(C.TRACK_TYPE_VIDEO),
                        () -> toggleTrack(C.TRACK_TYPE_VIDEO));
            }
            shortcutsToggle(panel);
            navigationOptions(panel);
        } else if (page == Page.DISPLAY) {
            displayOptions(panel);
        } else if (page == Page.SPEED) {
            panel.heading(getString(R.string.player_speed_menu), land ? null : back);
            float current = player == null ? 1f : player.getPlaybackParameters().speed;
            for (float speed : new float[]{0.25f,0.5f,0.75f,1f,1.25f,1.5f,1.75f,2f,2.5f,3f,4f}) {
                panel.choice(formatSpeedLabel(speed), Math.abs(current-speed)<0.001f,
                        () -> finishOptions(() -> applySpeed(speed)));
            }
            panel.row(getString(R.string.playback_controls_title), R.drawable.ic_settings_24dp,
                    () -> finishOptions(this::showPlaybackSettingsSheet));
        } else if (page == Page.SUBTITLE) {
            panel.heading(getString(R.string.opt_sub), land ? null : back);
            panel.row(getString(R.string.opt_open), R.drawable.ic_folder_open_24dp, () -> finishOptions(() -> {
                liveSubtitles.clear();
                loadSubtitleFile(mPrefs.mediaUri);
            }));
            panel.row(getString(R.string.subtitle_options), R.drawable.ic_settings_24dp,
                    () -> finishOptions(this::showSubtitleOptions));
        } else if (page == Page.AUDIO) {
            panel.heading(getString(R.string.opt_audio), land ? null : back);
            boolean disabled = trackDisabled(C.TRACK_TYPE_AUDIO);
            for (PlaybackSettingsBottomSheetDialogFragment.AudioTrackItem item : collectAudioTracks()) {
                panel.choice(item.title + (item.badge == null ? "" : " · " + item.badge),
                        !disabled && item.isSelected, () -> finishOptions(() -> {
                            if (trackDisabled(C.TRACK_TYPE_AUDIO)) toggleTrack(C.TRACK_TYPE_AUDIO);
                            selectAudioTrackByBindingId(item.id);
                        }));
            }
            panel.choice(getString(R.string.opt_disable), disabled, () -> finishOptions(() -> {
                if (!disabled) toggleTrack(C.TRACK_TYPE_AUDIO);
            }));
            panel.row(getString(R.string.playback_controls_title), R.drawable.ic_settings_24dp,
                    () -> finishOptions(this::showPlaybackSettingsSheet));
        } else {
            panel.heading(getString(R.string.opt_ratio), land ? null : back);
            ratioOptions(panel);
        }
    }

    private boolean trackDisabled(int type) {
        return player != null && player.getTrackSelectionParameters().disabledTrackTypes.contains(type);
    }

    private void toggleTrack(int type) {
        if (player != null) player.setTrackSelectionParameters(player.getTrackSelectionParameters()
                .buildUpon().setTrackTypeDisabled(type, !trackDisabled(type)).build());
    }

    private void shortcutsToggle(PlayerOptionsView panel) {
        panel.toggle(getString(R.string.opt_shortcuts), controlPrefs().getBoolean("shortcuts", true),
                () -> toggleControl("shortcuts", true));
    }

    private void toggleControl(String key, boolean fallback) {
        controlPrefs().edit().putBoolean(key, !controlPrefs().getBoolean(key, fallback)).apply();
        applyControlStyle();
    }

    private void navigationOptions(PlayerOptionsView panel) {
        panel.toggle(getString(R.string.autoplay_next), mPrefs.autoPlayNext,
                () -> mPrefs.updateAutoPlayNext(!mPrefs.autoPlayNext));
        if (isPiPSupported()) panel.toggle(getString(R.string.automatic_pip_label), mPrefs.autoPiP, () -> {
            mPrefs.toggleAutoPiP();
            updatePiPParams();
        });
    }

    private void ratioOptions(PlayerOptionsView panel) {
        int[] modes = {AspectRatioFrameLayout.RESIZE_MODE_FIT, AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                AspectRatioFrameLayout.RESIZE_MODE_FILL};
        int[] names = {R.string.video_resize_fit, R.string.video_resize_crop, R.string.video_resize_fill};
        for (int i = 0; i < modes.length; i++) {
            int mode = modes[i];
            panel.choice(getString(names[i]), playerView.getResizeMode() == mode,
                    () -> finishOptions(() -> applyPlayerResize(mode)));
        }
    }

    private static final int[] FRAMES = {0x38000000, 0x00000000, 0x88000000};
    private static final int[] CONTROLS = {0xffffffff, PlayerOptionsView.BLUE, 0xffffcc65};

    private int[] progressColors() {
        return new int[]{DinoTheme.color(this), PlayerOptionsView.BLUE, Color.WHITE};
    }

    private int styleIndex(String key) {
        return controlPrefs().getInt(key, 0);
    }

    private void styleSelector(PlayerOptionsView panel, int title, String key, int[] palette, String[] names) {
        panel.selector(getString(title), names, palette, styleIndex(key), index -> {
            controlPrefs().edit().putInt(key, index).putInt("preset", 3).apply();
            applyControlStyle();
            displayOptions(panel);
        });
    }

    private void displayOptions(PlayerOptionsView panel) {
        panel.clearPage();
        panel.tabs(new String[]{getString(R.string.opt_style), getString(R.string.opt_screen),
                getString(R.string.opt_controls), getString(R.string.opt_navigation)}, displayTab, index -> {
            displayTab = index;
            displayOptions(panel);
        });
        if (displayTab == 0) {
            String blue = getString(R.string.opt_blue), white = getString(R.string.opt_white);
            String standard = getString(R.string.opt_default);
            panel.selector(getString(R.string.opt_preset),
                    new String[]{standard, blue, getString(R.string.opt_cinema), getString(R.string.opt_custom)},
                    null, styleIndex("preset"), index -> {
                android.content.SharedPreferences.Editor edit = controlPrefs().edit().putInt("preset", index);
                if (index != 3) edit.putInt("frame", index == 2 ? 2 : 0)
                        .putInt("icons", index == 1 ? 1 : 0).putInt("progressIndex", index);
                edit.apply();
                applyControlStyle();
                displayOptions(panel);
            });
            styleSelector(panel, R.string.opt_frame, "frame", FRAMES,
                    new String[]{standard, getString(R.string.opt_clear), getString(R.string.opt_dim)});
            styleSelector(panel, R.string.opt_controls, "icons", CONTROLS,
                    new String[]{white, blue, getString(R.string.opt_gold)});
            styleSelector(panel, R.string.opt_progress, "progressIndex", progressColors(),
                    new String[]{standard, blue, white});
            panel.check(getString(R.string.opt_below), controlPrefs().getBoolean("below", false),
                    () -> toggleControl("below", false));
        } else if (displayTab == 1) {
            panel.heading(getString(R.string.opt_ratio), null);
            ratioOptions(panel);
            panel.heading(getString(R.string.rotate_video), null);
            int[] orientations = {PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_AUTO,
                    PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_LANDSCAPE,
                    PlaybackSettingsBottomSheetDialogFragment.ORIENTATION_PORTRAIT};
            int[] titles = {R.string.video_orientation_auto, R.string.video_orientation_landscape,
                    R.string.video_orientation_portrait};
            for (int i = 0; i < orientations.length; i++) {
                int mode = orientations[i];
                panel.choice(getString(titles[i]), manualOrientationMode == mode,
                        () -> finishOptions(() -> applyManualOrientationState(mode, false)));
            }
        } else if (displayTab == 2) {
            shortcutsToggle(panel);
            panel.row(getString(R.string.gesture_guide_title), R.drawable.ic_touch_app_24dp,
                    () -> finishOptions(this::showGestureGuideSheet));
        } else navigationOptions(panel);
    }

    private void applyPlayerResize(int mode) {
        playerView.setScale(1f);
        playerView.setResizeMode(mode);
        onResizeModeChangedByGesture(mode);
    }

    private void applySpeed(float speed) {
        if (playerViewModel != null) playerViewModel.setPlaybackSpeed(speed);
        if (player != null) player.setPlaybackParameters(player.getPlaybackParameters().withSpeed(speed));
        updateSpeedButtonText(speed);
    }

    private void showPlaybackSettingsSheet() {
        showPlaybackSettingsSheet(false);
    }

    private void showPlaybackSettingsSheet(boolean audioOnly) {
        pauseControllerTimeoutForSheet();
        PlaybackSettingsBottomSheetDialogFragment sheet = PlaybackSettingsBottomSheetDialogFragment.newInstance(audioOnly);
        sheet.setOnDismissCallback(this::resumeControllerTimeoutAfterSheet);
        sheet.setListener(new PlaybackSettingsBottomSheetDialogFragment.Listener() {
            @Override
            public float getPlaybackSpeed() {
                if (player != null) {
                    return player.getPlaybackParameters().speed;
                }
                if (playerViewModel != null && playerViewModel.getPlaybackSpeed().getValue() != null) {
                    return playerViewModel.getPlaybackSpeed().getValue();
                }
                return 1.0f;
            }

            @Override
            public void onSpeedChanged(float speed) {
                applySpeed(speed);
            }

            @Override
            public int getBoostLevel() {
                return boostLevel;
            }

            @Override
            public boolean isBoostSupported() {
                return loudnessEnhancer != null;
            }

            @Override
            public void onBoostChanged(int level) {
                setBoostLevel(level);
                applyBoostToEnhancer();
            }

            @Override
            public List<PlaybackSettingsBottomSheetDialogFragment.AudioTrackItem> getAudioTracks() {
                return collectAudioTracks();
            }

            @Override
            public void onSelectAudioTrack(int trackId) {
                selectAudioTrackByBindingId(trackId);
            }

            @Override
            public int getResizeMode() {
                return playerView != null ? playerView.getResizeMode() : AspectRatioFrameLayout.RESIZE_MODE_FIT;
            }

            @Override
            public void onResizeModeSelected(int resizeMode) {
                applyPlayerResize(resizeMode);
            }

            @Override
            public int getOrientationState() {
                return manualOrientationMode;
            }

            @Override
            public void onOrientationSelected(int orientationState) {
                applyManualOrientationState(orientationState, false);
            }

            @Override
            public boolean isAutoplayNext() {
                return mPrefs != null && mPrefs.autoPlayNext;
            }

            @Override
            public void onAutoplayNextChanged(boolean enabled) {
                if (mPrefs != null) {
                    mPrefs.updateAutoPlayNext(enabled);
                }
            }

            @Override
            public boolean isAutoPiP() {
                return mPrefs != null && mPrefs.autoPiP;
            }

            @Override
            public void onAutoPiPChanged(boolean enabled) {
                if (mPrefs != null && mPrefs.autoPiP != enabled) {
                    mPrefs.toggleAutoPiP();
                }
                updatePiPParams();
            }

            @Override
            public boolean hasMedia() {
                return haveMedia && mPrefs != null && mPrefs.mediaUri != null;
            }

            @Override
            public void onOpenVideoDetails() {
                showVideoDetailsSheet();
            }

            @Override
            public void onOpenGestureGuide() {
                showGestureGuideSheet();
            }

            @Override
            public void onOpenAllSettings() {
                startActivity(new Intent(PlayerActivity.this, SettingsActivity.class));
            }
        });
        sheet.show(getSupportFragmentManager(), "PlaybackSettingsBottomSheet");
    }

    private List<PlaybackSettingsBottomSheetDialogFragment.AudioTrackItem> collectAudioTracks() {
        List<PlaybackSettingsBottomSheetDialogFragment.AudioTrackItem> items = new ArrayList<>();
        audioTrackBindings.clear();
        if (trackSelector == null) return items;
        MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
        if (mappedTrackInfo == null) return items;

        CustomDefaultTrackNameProvider nameProvider = new CustomDefaultTrackNameProvider(getResources());
        Tracks currentTracks = player != null ? player.getCurrentTracks() : null;

        for (int r = 0; r < mappedTrackInfo.getRendererCount(); r++) {
            if (mappedTrackInfo.getRendererType(r) != C.TRACK_TYPE_AUDIO) continue;
            String rendererName = mappedTrackInfo.getRendererName(r);
            boolean isFfmpeg = rendererName.toLowerCase(Locale.ROOT).contains("ffmpeg");
            TrackGroupArray trackGroups = mappedTrackInfo.getTrackGroups(r);
            boolean rendererDisabled = trackSelector.getParameters().getRendererDisabled(r);

            for (int g = 0; g < trackGroups.length; g++) {
                if (trackGroups.get(g).length <= 0) continue;
                int support = mappedTrackInfo.getTrackSupport(r, g, 0);
                if (support != C.FORMAT_HANDLED && support != C.FORMAT_EXCEEDS_CAPABILITIES) continue;

                Format format = trackGroups.get(g).getFormat(0);
                String title = nameProvider.getTrackName(format);
                if (title == null || title.isEmpty()) {
                    title = "Audio " + (items.size() + 1);
                }
                String lang = format.language != null && !"und".equals(format.language)
                        ? format.language.toUpperCase(Locale.ROOT)
                        : null;
                String badge = isFfmpeg ? "FFMPEG" : null;

                boolean selected = false;
                if (!rendererDisabled && currentTracks != null) {
                    for (Tracks.Group cg : currentTracks.getGroups()) {
                        if (cg.getMediaTrackGroup().equals(trackGroups.get(g)) && cg.isSelected()) {
                            selected = true;
                            break;
                        }
                    }
                }
                int id = audioTrackBindings.size();
                audioTrackBindings.add(new AudioTrackBinding(r, g, 0, isFfmpeg));
                items.add(new PlaybackSettingsBottomSheetDialogFragment.AudioTrackItem(id, title, lang, badge, selected));
            }
        }
        return items;
    }

    private void selectAudioTrackByBindingId(int id) {
        if (id < 0 || id >= audioTrackBindings.size() || trackSelector == null) return;
        MappingTrackSelector.MappedTrackInfo mappedTrackInfo = trackSelector.getCurrentMappedTrackInfo();
        if (mappedTrackInfo == null) return;

        AudioTrackBinding binding = audioTrackBindings.get(id);
        DefaultTrackSelector.Parameters.Builder builder = trackSelector.buildUponParameters();
        for (int r = 0; r < mappedTrackInfo.getRendererCount(); r++) {
            if (mappedTrackInfo.getRendererType(r) != C.TRACK_TYPE_AUDIO) continue;
            if (r == binding.rendererIndex) {
                builder.setRendererDisabled(r, false);
                DefaultTrackSelector.SelectionOverride override = new DefaultTrackSelector.SelectionOverride(
                        binding.groupIndex, binding.trackIndex);
                builder.setSelectionOverride(r, mappedTrackInfo.getTrackGroups(r), override);
            } else {
                builder.setRendererDisabled(r, true);
                builder.clearSelectionOverrides(r);
            }
        }
        trackSelector.setParameters(builder);
        if (mPrefs != null) {
            if (binding.isFfmpeg) {
                mPrefs.audioTrackFfmpeg = binding.groupIndex;
                mPrefs.audioTrack = Integer.MIN_VALUE;
            } else {
                mPrefs.audioTrack = binding.groupIndex;
                mPrefs.audioTrackFfmpeg = Integer.MIN_VALUE;
            }
        }
    }

    private void showQueueSheet() {
        pauseControllerTimeoutForSheet();
        QueueBottomSheetDialogFragment sheet = QueueBottomSheetDialogFragment.newInstance(mPrefs != null ? mPrefs.mediaUri : null);
        sheet.setOnDismissCallback(this::resumeControllerTimeoutAfterSheet);
        sheet.setListener(this::playQueueItem);
        sheet.show(getSupportFragmentManager(), "QueueBottomSheet");
    }

    private void showGestureGuideSheet() {
        pauseControllerTimeoutForSheet();
        GestureGuideBottomSheet sheet = GestureGuideBottomSheet.newInstance();
        sheet.setOnDismissCallback(this::resumeControllerTimeoutAfterSheet);
        sheet.show(getSupportFragmentManager(), "GestureGuideBottomSheet");
    }

    private void showVideoDetailsSheet() {
        if (mPrefs == null || mPrefs.mediaUri == null) return;
        pauseControllerTimeoutForSheet();

        BottomSheetDialog dialog = new BottomSheetDialog(this, R.style.ThemeOverlay_App_BottomSheetDialog);
        View sheetView = getLayoutInflater().inflate(R.layout.sheet_video_details, null);
        dialog.setContentView(sheetView);
        AppBottomSheetHelper.attach(dialog, sheetView, true);
        dialog.setOnDismissListener(d -> resumeControllerTimeoutAfterSheet());

        View btnClose = sheetView.findViewById(R.id.button_details_close);
        if (btnClose != null) btnClose.setOnClickListener(v -> dialog.dismiss());

        TextView textName = sheetView.findViewById(R.id.text_detail_name);
        TextView textPath = sheetView.findViewById(R.id.text_detail_path);
        TextView textSize = sheetView.findViewById(R.id.text_detail_size);
        TextView textDuration = sheetView.findViewById(R.id.text_detail_duration);
        TextView textResolution = sheetView.findViewById(R.id.text_detail_resolution);
        TextView textDate = sheetView.findViewById(R.id.text_detail_date);

        Uri uri = mPrefs.mediaUri;
        String fileName = Utils.getFileName(this, uri);
        if (textName != null) textName.setText(fileName != null ? fileName : uri.toString());
        if (textPath != null) textPath.setText(mVideoPath != null ? mVideoPath : uri.toString());

        long fileSize = -1L;
        long modifiedMs = -1L;
        if (mVideoPath != null) {
            File f = new File(mVideoPath);
            if (f.exists()) {
                fileSize = f.length();
                modifiedMs = f.lastModified();
            }
        }
        if (fileSize <= 0) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int sizeCol = cursor.getColumnIndex(OpenableColumns.SIZE);
                    if (sizeCol != -1 && !cursor.isNull(sizeCol)) {
                        fileSize = cursor.getLong(sizeCol);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (textSize != null) {
            textSize.setText(fileSize > 0 ? Formatter.formatShortFileSize(this, fileSize) : "Unknown");
        }
        if (textDuration != null) {
            long dur = player != null ? player.getDuration() : C.TIME_UNSET;
            textDuration.setText(dur > 0 ? Utils.formatMilis(dur) : "Unknown");
        }
        if (textResolution != null) {
            Format vFmt = player != null ? player.getVideoFormat() : null;
            if (vFmt != null && vFmt.width > 0 && vFmt.height > 0) {
                String res = vFmt.width + "x" + vFmt.height;
                if (vFmt.frameRate > 0) {
                    res += String.format(Locale.US, " · %.0ffps", vFmt.frameRate);
                }
                textResolution.setText(res);
            } else {
                textResolution.setText("Unknown");
            }
        }
        if (textDate != null) {
            textDate.setText(modifiedMs > 0
                    ? DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(modifiedMs))
                    : "Unknown");
        }
        dialog.show();
    }
    private int activeAccent;
}
