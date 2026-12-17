package com.brouken.player;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.test.core.app.ApplicationProvider;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@Config(sdk = 33)
public class PlayerUiLayoutTest {

    @Test
    public void playerLayoutHasCleanThreeButtonClusterAndZeroProgressBottomMargin() {
        Context base = ApplicationProvider.getApplicationContext();
        Context themed = new ContextThemeWrapper(base, R.style.Theme_Player);
        View root = LayoutInflater.from(themed).inflate(R.layout.activity_player, null, false);

        root.measure(
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1920, 1080);

        View progress = root.findViewById(R.id.exo_progress);
        assertNotNull(progress);
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) progress.getLayoutParams();
        assertEquals("exo_progress bottomMargin must remain 0 so Media3 does not push seekbar out of bounds", 0, lp.bottomMargin);

        assertNotNull(root.findViewById(R.id.queue_prev));
        assertNotNull(root.findViewById(R.id.exo_play_pause));
        assertNotNull(root.findViewById(R.id.queue_next));
        assertNull(root.findViewById(R.id.exo_next));
        assertNull(root.findViewById(R.id.exo_prev));
        assertNull(root.findViewById(R.id.exo_rew));
        assertNull(root.findViewById(R.id.exo_ffwd));
        assertNull(root.findViewById(R.id.exo_settings));

        assertNotNull(root.findViewById(R.id.button_playback_settings));
        assertNotNull(root.findViewById(R.id.button_subtitle));
        assertNotNull(root.findViewById(R.id.button_audio_tracks));
        assertNotNull(root.findViewById(R.id.button_cast));
        assertNotNull(root.findViewById(R.id.button_lock));
        assertNotNull(root.findViewById(R.id.button_speed));
        assertNotNull(root.findViewById(R.id.button_aspect_ratio));
        assertNotNull(root.findViewById(R.id.button_rotate));
        assertNotNull(root.findViewById(R.id.button_queue));
        assertNotNull(root.findViewById(R.id.button_pip));
        assertNotNull(root.findViewById(R.id.player_hud_overlay));
        assertNotNull(root.findViewById(R.id.player_empty_state));
    }

    @Test
    public void playPauseDrawablesAreNotDoubleCircleLayerLists() {
        Context ctx = ApplicationProvider.getApplicationContext();
        Drawable play = ContextCompat.getDrawable(ctx, R.drawable.exo_styled_controls_play);
        Drawable pause = ContextCompat.getDrawable(ctx, R.drawable.exo_styled_controls_pause);

        assertNotNull(play);
        assertNotNull(pause);
        assertFalse("exo_styled_controls_play must be a clean glyph drawable, not a LayerDrawable circle stack", play instanceof LayerDrawable);
        assertFalse("exo_styled_controls_pause must be a clean glyph drawable, not a LayerDrawable circle stack", pause instanceof LayerDrawable);
    }

    @Test
    @Config(sdk = 33, qualifiers = "land")
    public void bottomSheetsInflateCleanlyInLandscape() {
        Context base = ApplicationProvider.getApplicationContext();
        Context themed = new ContextThemeWrapper(base, R.style.Theme_FolderBrowser);
        LayoutInflater inflater = LayoutInflater.from(themed);

        int[] layouts = new int[]{
                R.layout.sheet_subtitles,
                R.layout.sheet_audio_tracks,
                R.layout.sheet_playback_settings,
                R.layout.sheet_queue,
                R.layout.sheet_gesture_guide,
                R.layout.sheet_subtitle_appearance,
                R.layout.sheet_cast,
                R.layout.sheet_video_details
        };
        for (int layoutId : layouts) {
            View sheet = inflater.inflate(layoutId, null, false);
            assertNotNull("Expected sheet layout to inflate cleanly: " + layoutId, sheet);
        }
    }

    @Test
    @Config(qualifiers = "land")
    public void landscapeSubtitlePanelUsesFullHeightWithAScrollableBody() {
        Context base = ApplicationProvider.getApplicationContext();
        Context themed = new ContextThemeWrapper(base, R.style.Theme_FolderBrowser);
        View content = LayoutInflater.from(themed).inflate(R.layout.sheet_subtitles, null);
        BottomSheetDialog dialog = new BottomSheetDialog(themed, R.style.ThemeOverlay_App_BottomSheetDialog);
        dialog.setContentView(content);
        try {
            AppBottomSheetHelper.applyOnShow(dialog, content, true);
            View panel = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            CoordinatorLayout parent = (CoordinatorLayout) panel.getParent();
            int width = 800;
            int height = 320;
            for (int pass = 0; pass < 2; pass++) {
                parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                parent.layout(0, 0, width, height);
            }
            assertEquals(width, panel.getRight());
            assertEquals(0, panel.getTop());
            assertEquals(height, panel.getBottom());
            assertTrue(panel.getWidth() <= width / 2);
            assertEquals(View.GONE, content.findViewById(R.id.sheet_drag_handle).getVisibility());

            android.widget.LinearLayout column = (android.widget.LinearLayout) content;
            NestedScrollView body = (NestedScrollView) column.getChildAt(2);
            assertTrue(body.getHeight() > 0);
            assertTrue(body.canScrollVertically(1));
            body.fullScroll(View.FOCUS_DOWN);
            assertTrue(body.getScrollY() > 0);
        } finally {
            dialog.dismiss();
        }
    }

    @Test
    public void settingsSheetsEndAtBottomForShortAndTallContent() {
        Context themed = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.Theme_FolderBrowser);
        for (int id : new int[]{R.layout.sheet_scan_mode, R.layout.sheet_folder_manager, R.layout.sheet_subtitle_language}) {
            BottomSheetDialog dialog = new BottomSheetDialog(themed, R.style.ThemeOverlay_App_BottomSheetDialog);
            View content = LayoutInflater.from(themed).inflate(id, null);
            dialog.setContentView(content);
            try {
                AppBottomSheetHelper.applyOnShow(dialog, content);
                FrameLayout panel = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
                CoordinatorLayout parent = (CoordinatorLayout) panel.getParent();
                for (int pass = 0; pass < 2; pass++) {
                    AppBottomSheetHelper.updateSheetBounds(panel, content, 0, 0, 24, 32);
                    parent.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY));
                    parent.layout(0, 0, 400, 900);
                }
                assertTrue(panel.getTop() >= 24 && panel.getHeight() > 0);
                assertEquals(900, panel.getBottom());
            } finally { dialog.dismiss(); }
        }
    }

    @Test
    public void populatedListsFillTheSurfaceAndScrollAbovePinnedActions() {
        Context themed = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.Theme_FolderBrowser);
        for (int width : new int[]{400, 800}) {
            int height = width == 400 ? 900 : 380;
            for (int mode = 0; mode < 3; mode++) {
                boolean folders = mode != 2;
                BottomSheetDialog dialog = new BottomSheetDialog(themed, R.style.ThemeOverlay_App_BottomSheetDialog);
                View content = LayoutInflater.from(themed).inflate(folders ? R.layout.sheet_folder_manager :
                        R.layout.sheet_subtitle_language, null);
                if (mode == 1) content.findViewById(R.id.button_add_folder).setVisibility(View.GONE);
                RecyclerView list = content.findViewById(folders ? R.id.recycler_sheet_folders : R.id.recycler_sheet_languages);
                list.setLayoutManager(new LinearLayoutManager(themed));
                list.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup group, int type) {
                        View row = new View(themed);
                        row.setLayoutParams(new RecyclerView.LayoutParams(-1, 70));
                        return new RecyclerView.ViewHolder(row) {};
                    }
                    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {}
                    public int getItemCount() { return 50; }
                });
                dialog.setContentView(content);
                try {
                    AppBottomSheetHelper.applyOnShow(dialog, content);
                    FrameLayout host = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
                    CoordinatorLayout parent = (CoordinatorLayout)host.getParent();
                    content.setPadding(0, 0, 0, 32);
                    for (int pass = 0; pass < 3; pass++) {
                        AppBottomSheetHelper.updateSheetBounds(host, content, 0, 0, 24, 32);
                        parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                        parent.layout(0, 0, width, height);
                    }
                    assertEquals(height, host.getTop() + content.getBottom());
                    assertTrue(list.getHeight() > 0 && list.canScrollVertically(1));
                    View footer = folders ? content.findViewById(R.id.button_apply_folders) : list;
                    android.graphics.Rect bounds = new android.graphics.Rect();
                    footer.getDrawingRect(bounds);
                    host.offsetDescendantRectToMyCoords(footer, bounds);
                    assertEquals(host.getHeight() - 32, bounds.bottom);
                    list.scrollBy(0, 140);
                    assertEquals(height, host.getTop() + content.getBottom());
                } finally { dialog.dismiss(); }
            }
        }
    }

    @Test
    public void appBottomSheetHelperCapsLandscapeWidthAndHeightBounds() {
        Context base = ApplicationProvider.getApplicationContext();
        Context themed = new ContextThemeWrapper(base, R.style.Theme_FolderBrowser);

        CoordinatorLayout parent = new CoordinatorLayout(themed);
        parent.measure(
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        parent.layout(0, 0, 1920, 800);

        FrameLayout bottomSheet = new FrameLayout(themed);
        CoordinatorLayout.LayoutParams sheetLp = new CoordinatorLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sheetLp.setBehavior(new BottomSheetBehavior<>());
        parent.addView(bottomSheet, sheetLp);

        View tallContent = new View(themed);
        tallContent.setMinimumHeight(1800);
        bottomSheet.addView(tallContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1800));

        AppBottomSheetHelper.updateSheetBounds(bottomSheet, tallContent, 80, 0, 40, 24);

        CoordinatorLayout.LayoutParams updatedLp = (CoordinatorLayout.LayoutParams) bottomSheet.getLayoutParams();
        int maxWidth = themed.getResources().getDimensionPixelSize(R.dimen.player_sheet_max_width);
        int expectedMaxHeight = 800 - (40 + Utils.dpToPx(8));

        assertEquals("Landscape sheet width must be capped at player_sheet_max_width", maxWidth, updatedLp.width);
        assertTrue("Tall sheet must be clamped below top bar/cutout clearance", updatedLp.height <= expectedMaxHeight);
        assertEquals(Gravity.CENTER_HORIZONTAL | Gravity.TOP, updatedLp.gravity);
    }

    @Test
    public void playbackOptionsExposeFullRowSwitches() {
        Context themed = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.Theme_Player);
        View sheet = LayoutInflater.from(themed).inflate(R.layout.sheet_playback_settings, null);
        for (int id : new int[]{R.id.switch_autoplay_next, R.id.switch_auto_pip}) {
            android.widget.CompoundButton toggle = sheet.findViewById(id);
            assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, toggle.getLayoutParams().width);
            assertTrue(toggle.getText().length() > 0);
            boolean before = toggle.isChecked();
            toggle.performClick();
            assertTrue(before != toggle.isChecked());
        }
    }

    @Test
    public void queueNavigationIsStableAtBoundariesAndAfterRemoval() {
        Context context = ApplicationProvider.getApplicationContext();
        android.net.Uri first = android.net.Uri.parse("file:///a.mp4");
        android.net.Uri second = android.net.Uri.parse("file:///b.mp4");
        android.net.Uri last = android.net.Uri.parse("file:///c.mp4");
        java.util.List<android.net.Uri> saved = PlaylistManager.getItems();
        try {
            PlaylistManager.setPlaylist(context, java.util.Arrays.asList(first, second, second, last), second);
            assertNull(PlaylistManager.getPrevious(first));
            assertEquals(second, PlaylistManager.getNext(first));
            assertEquals(second, PlaylistManager.getNext(first));
            assertEquals(first, PlaylistManager.getPrevious(second));
            assertEquals(last, PlaylistManager.getNext(second));
            assertNull(PlaylistManager.getNext(last));
            PlaylistManager.remove(context, second);
            assertEquals(last, PlaylistManager.getNext(first));
            assertEquals(first, PlaylistManager.getPrevious(last));
            assertNull(PlaylistManager.getNext(second));
        } finally {
            PlaylistManager.setPlaylist(context, saved, null);
        }
    }

    @Test public void portraitOptions() { checkPlayerMenu(); }

    @Test @Config(qualifiers = "land", sdk = 33)
    public void landscapeOptions() { checkPlayerMenu(); }

    private void checkPlayerMenu() {
        Context themed = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.Theme_Player);
        View root = LayoutInflater.from(themed).inflate(R.layout.activity_player, null);
        View anchor = root.findViewById(R.id.button_playback_settings);
        assertEquals(themed.getString(R.string.player_more), anchor.getContentDescription());
        boolean land = themed.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        PlayerOptionsView panel = new PlayerOptionsView(themed, land, false);
        for (int i = 0; i < 10; i++) panel.tile("Option", R.drawable.ic_settings_24dp, () -> {});
        panel.toggle("Shortcuts", true, () -> {});
        int width = land ? 1280 : 576, height = land ? 576 : 1280;
        panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        panel.layout(0,0,width,height);
        ViewGroup scroll = (ViewGroup) panel.getChildAt(0);
        assertEquals(width, scroll.getRight());
        assertEquals(height, scroll.getBottom());
        assertTrue(land ? scroll.getLeft() > 0 : scroll.getTop() > 0);
        ViewGroup body = (ViewGroup) scroll.getChildAt(0);
        assertEquals(4, ((ViewGroup) body.getChildAt(0)).getChildCount());
        assertEquals(2, ((ViewGroup) body.getChildAt(2)).getChildCount());
        panel.clearPage();
        int[] clicks = {0};
        panel.tabs(new String[]{"Style","Screen","Controls","Navigation"}, 0, i -> clicks[0] = i);
        panel.selector("Controls", new String[]{"Blue"}, new int[]{PlayerOptionsView.BLUE}, 0, i -> {});
        panel.check("Below", false, () -> clicks[0]++);
        ((ViewGroup)((ViewGroup)body.getChildAt(0)).getChildAt(0)).getChildAt(2).performClick();
        body.getChildAt(2).performClick();
        assertEquals(3, clicks[0]);
    }
}
