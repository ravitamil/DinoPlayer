package com.brouken.player;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;

/**
 * Configures BottomSheetDialog windows for edge-to-edge rendering, display cutout clearance,
 * centered landscape max-width, and bounded vertical height so sheets never clip behind cutouts,
 * status bars, or navigation gesture bars.
 */
public final class AppBottomSheetHelper {

    private AppBottomSheetHelper() {
    }

    public static void prepareWindow(@Nullable Dialog dialog) {
        if (dialog == null) return;
        Window window = dialog.getWindow();
        if (window == null) return;

        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(lp);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }
    }

    public static void attach(@NonNull BottomSheetDialog dialog, @Nullable View sheetRoot) {
        attach(dialog, sheetRoot, false);
    }

    public static void attach(@NonNull BottomSheetDialog dialog, @Nullable View sheetRoot, boolean playerPanel) {
        prepareWindow(dialog);
        dialog.setOnShowListener(d -> applyOnShow(dialog, sheetRoot, playerPanel));
    }

    public static void applyOnShow(@NonNull BottomSheetDialog dialog, @Nullable View explicitRoot) {
        applyOnShow(dialog, explicitRoot, false);
    }

    static void applyOnShow(@NonNull BottomSheetDialog dialog, @Nullable View explicitRoot, boolean playerPanel) {
        prepareWindow(dialog);

        View container = dialog.findViewById(com.google.android.material.R.id.container);
        View coordinator = dialog.findViewById(com.google.android.material.R.id.coordinator);
        FrameLayout bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (bottomSheet == null) return;

        bottomSheet.setBackgroundColor(Color.TRANSPARENT);
        if (container != null) {
            container.setFitsSystemWindows(false);
            container.setBackgroundColor(Color.TRANSPARENT);
        }
        if (coordinator != null) {
            coordinator.setFitsSystemWindows(false);
        }

        boolean sidePanel = playerPanel && bottomSheet.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        View sheetContent = explicitRoot != null ? explicitRoot : (bottomSheet.getChildCount() > 0 ? bottomSheet.getChildAt(0) : null);
        if (sheetContent == null) return;
        if (sidePanel) {
            showLandscapePanel(dialog, bottomSheet, sheetContent);
            return;
        }

        BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
        // Material already offsets the host by parentHeight - sheetHeight.
        // Gravity.BOTTOM would apply that distance twice and hide short sheets.
        if (sheetContent.getId() == R.id.settings_list_sheet) {
            ViewGroup.LayoutParams params = sheetContent.getLayoutParams();
            params.height = ViewGroup.LayoutParams.MATCH_PARENT;
            sheetContent.setLayoutParams(params);
            bottomSheet.setBackgroundResource(R.drawable.bottom_sheet_background);
        }
        behavior.setFitToContents(true);
        behavior.setSkipCollapsed(true);
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        final int basePadLeft = sheetContent.getPaddingLeft();
        final int basePadTop = sheetContent.getPaddingTop();
        final int basePadRight = sheetContent.getPaddingRight();
        final int basePadBottom = sheetContent.getPaddingBottom();

        updateSheetBounds(bottomSheet, sheetContent, 0, 0, 0, 0);
        View target = container != null ? container : bottomSheet;
        ViewCompat.setOnApplyWindowInsetsListener(target, (v, windowInsets) -> {
            Insets sysBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout());

            int safeLeft = Math.max(sysBars.left, cutout.left);
            int safeRight = Math.max(sysBars.right, cutout.right);
            int safeTop = Math.max(sysBars.top, cutout.top);
            int safeBottom = sysBars.bottom;

            if (container != null) {
                container.setPadding(safeLeft, 0, safeRight, 0);
            }
            sheetContent.setPadding(basePadLeft, basePadTop, basePadRight, basePadBottom + safeBottom);

            updateSheetBounds(bottomSheet, sheetContent, safeLeft, safeRight, safeTop, safeBottom);
            return windowInsets;
        });

        ViewCompat.requestApplyInsets(target);
        target.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if ((right - left) != (oldRight - oldLeft) || (bottom - top) != (oldBottom - oldTop)) {
                WindowInsetsCompat rootInsets = ViewCompat.getRootWindowInsets(target);
                if (rootInsets != null) {
                    Insets sysBars = rootInsets.getInsets(WindowInsetsCompat.Type.systemBars());
                    Insets cutout = rootInsets.getInsets(WindowInsetsCompat.Type.displayCutout());
                    updateSheetBounds(
                            bottomSheet,
                            sheetContent,
                            Math.max(sysBars.left, cutout.left),
                            Math.max(sysBars.right, cutout.right),
                            Math.max(sysBars.top, cutout.top),
                            sysBars.bottom
                    );
                }
            }
        });
    }

    private static void showLandscapePanel(BottomSheetDialog dialog, FrameLayout host, View content) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setDimAmount(0.12f);
        }
        CoordinatorLayout.LayoutParams panel = (CoordinatorLayout.LayoutParams) host.getLayoutParams();
        // Let gravity position the overlay. BottomSheetBehavior applies its own vertical offset.
        panel.setBehavior(null);
        panel.gravity = Gravity.RIGHT | Gravity.TOP;
        panel.height = ViewGroup.LayoutParams.MATCH_PARENT;
        View parent = (View) host.getParent();
        int availableWidth = parent.getWidth();
        if (availableWidth <= 0) {
            availableWidth = content.getResources().getDisplayMetrics().widthPixels;
        }
        panel.width = Math.min(dp(content, 360), availableWidth / 2);
        host.setLayoutParams(panel);
        if (content.findViewById(R.id.recycler_queue) != null) content.setBackgroundColor(0x66000000);
        else content.setBackgroundResource(R.drawable.player_side_panel_background);
        content.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (content instanceof LinearLayout) {
            LinearLayout column = (LinearLayout) content;
            View handle = column.findViewById(R.id.sheet_drag_handle);
            if (handle != null) handle.setVisibility(View.GONE);
            for (int i = 0; i < column.getChildCount(); i++) {
                View child = column.getChildAt(i);
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) child.getLayoutParams();
                if (params.weight > 0f) {
                    params.height = 0;
                    child.setLayoutParams(params);
                }
            }
        }

        parent.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int width = Math.min(dp(content, 360), (right - left) / 2);
            if (width > 0 && width != panel.width) {
                panel.width = width;
                host.setLayoutParams(panel);
            }
        });
        ViewCompat.setOnApplyWindowInsetsListener(host, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            content.setPadding(dp(content, 16), safe.top + dp(content, 4),
                    safe.right + dp(content, 16), safe.bottom + dp(content, 4));
            return insets;
        });
        ViewCompat.requestApplyInsets(host);
    }

    private static int dp(View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    static void styleLandscapeTrackRow(MaterialCardView row, boolean selected) {
        if (row.getResources().getConfiguration().orientation != Configuration.ORIENTATION_LANDSCAPE) return;
        row.setStrokeWidth(0);
        row.setRadius(dp(row, 6));
        row.setCardBackgroundColor(selected
                ? DinoTheme.soft(row.getContext())
                : Color.TRANSPARENT);
        row.setSelected(selected);
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) row.getLayoutParams();
        params.topMargin = 0;
        params.bottomMargin = 0;
        row.setLayoutParams(params);
    }

    static void updateSheetBounds(
            @NonNull FrameLayout bottomSheet,
            @NonNull View sheetContent,
            int safeLeft,
            int safeRight,
            int safeTop,
            int safeBottom
    ) {
        Context context = bottomSheet.getContext();
        int screenW = context.getResources().getDisplayMetrics().widthPixels;
        int screenH = context.getResources().getDisplayMetrics().heightPixels;

        View parent = (View) bottomSheet.getParent();
        int parentW = parent != null && parent.getWidth() > 0 ? parent.getWidth() : Math.max(0, screenW - safeLeft - safeRight);
        int parentH = parent != null && parent.getHeight() > 0 ? parent.getHeight() : screenH;

        int maxWidth = context.getResources().getDimensionPixelSize(R.dimen.player_sheet_max_width);
        int targetWidth = parentW > maxWidth ? maxWidth : ViewGroup.LayoutParams.MATCH_PARENT;
        int measureWidth = Math.min(parentW, maxWidth);

        int topClearance = safeTop + Utils.dpToPx(8);
        int maxAllowedHeight = Math.max(1, parentH - topClearance);

        // The three settings lists need a stable viewport even as their adapters change.
        // A wrap-content measurement here can leave transparent host space below the list.
        if (sheetContent.getId() == R.id.settings_list_sheet) {
            CoordinatorLayout.LayoutParams lp = (CoordinatorLayout.LayoutParams) bottomSheet.getLayoutParams();
            int height = parentW > parentH ? maxAllowedHeight : Math.round(maxAllowedHeight * 0.86f);
            int gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            if (lp.height != height || lp.width != targetWidth || lp.gravity != gravity) {
                lp.height = height;
                lp.width = targetWidth;
                lp.gravity = gravity;
                bottomSheet.setLayoutParams(lp);
            }
            return;
        }

        int widthSpec = View.MeasureSpec.makeMeasureSpec(Math.max(1, measureWidth), View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(maxAllowedHeight, View.MeasureSpec.AT_MOST);
        sheetContent.measure(widthSpec, heightSpec);
        int desiredHeight = sheetContent.getMeasuredHeight();

        ViewGroup.LayoutParams rawLp = bottomSheet.getLayoutParams();
        if (rawLp instanceof CoordinatorLayout.LayoutParams) {
            CoordinatorLayout.LayoutParams lp = (CoordinatorLayout.LayoutParams) rawLp;
            int targetHeight = desiredHeight >= maxAllowedHeight ? maxAllowedHeight : ViewGroup.LayoutParams.WRAP_CONTENT;
            boolean changed = lp.width != targetWidth || lp.height != targetHeight || lp.gravity != (Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            if (changed) {
                lp.width = targetWidth;
                lp.height = targetHeight;
                lp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
                bottomSheet.setLayoutParams(lp);
            }
        }
    }
}
