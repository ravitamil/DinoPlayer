package com.brouken.player;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.view.ViewCompat;

/** Shared confirmation surface. AppCompat owns button dispatch, cancellation and stacking. */
final class DinoAlert extends AlertDialog.Builder {
    private static final int WARNING = 0xffff928d;
    private final int icon;
    private final int destructiveButton;
    private final int accent;
    private CharSequence heading, description;
    private View option;

    static DinoAlert action(Context context, int icon) {
        return new DinoAlert(context, icon, 0);
    }

    static DinoAlert destructive(Context context) {
        return new DinoAlert(context, R.drawable.ic_delete_24dp_, AlertDialog.BUTTON_POSITIVE);
    }

    DinoAlert(Context context, int icon, int destructiveButton) {
        super(context);
        this.icon = icon;
        this.destructiveButton = destructiveButton;
        accent = DinoTheme.color(context);
    }

    @Override public DinoAlert setTitle(CharSequence title) { heading = title; return this; }
    @Override public DinoAlert setTitle(int title) { return setTitle(getContext().getText(title)); }
    @Override public DinoAlert setMessage(CharSequence message) { description = message; return this; }
    @Override public DinoAlert setMessage(int message) { return setMessage(getContext().getText(message)); }
    @Override public DinoAlert setView(View view) { option = view; return this; }

    private int dp(int value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }

    private GradientDrawable surface(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    @Override public AlertDialog create() {
        View content = LayoutInflater.from(getContext()).inflate(R.layout.dialog_confirmation, null);
        ImageView image = content.findViewById(R.id.confirmation_icon);
        int tint = destructiveButton == AlertDialog.BUTTON_POSITIVE ? WARNING : accent;
        image.setImageResource(icon);
        image.setColorFilter(tint);
        image.setBackground(surface((tint & 0xffffff) | 0x22000000, 14));
        TextView title = content.findViewById(R.id.confirmation_title);
        title.setText(heading);
        ViewCompat.setAccessibilityHeading(title, true);
        TextView message = content.findViewById(R.id.confirmation_message);
        message.setText(description);
        if (description == null) message.setVisibility(View.GONE);
        if (option != null) {
            LinearLayout body = content.findViewById(R.id.confirmation_body);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = dp(10);
            if (option instanceof CompoundButton) {
                CompoundButton check = (CompoundButton) option;
                check.setMinHeight(dp(48));
                check.setTextSize(14);
                check.setTextColor(0xffeeeeef);
                check.setPaddingRelative(dp(8), dp(6), 0, dp(6));
                check.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},
                        new int[]{accent,0xffb7b7be}));
            }
            body.addView(option, params);
        }
        super.setView(content);
        AlertDialog dialog = super.create();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setTitle(heading);
            window.setDimAmount(0.64f);
            GradientDrawable panel = surface(0xff202124, 24);
            panel.setStroke(1, 0x33ffffff);
            window.setBackgroundDrawable(panel);
        }
        dialog.setOnShowListener(ignored -> {
            Window shown = dialog.getWindow();
            if (shown != null) {
                int available = getContext().getResources().getDisplayMetrics().widthPixels;
                shown.setLayout(Math.min(dp(420), available - dp(32)), ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            for (int which : new int[]{AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL, AlertDialog.BUTTON_POSITIVE}) {
                Button button = dialog.getButton(which);
                if (button == null || button.getVisibility() != View.VISIBLE) continue;
                boolean primary = which == AlertDialog.BUTTON_POSITIVE;
                int color = which == destructiveButton ? WARNING : accent;
                button.setAllCaps(false);
                button.setLetterSpacing(0);
                button.setTextSize(15);
                button.setTextColor(primary ? 0xff161719 : which == destructiveButton ? WARNING : 0xffe4e4e8);
                button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x36ffffff),
                        surface(primary ? color : 0xff303135, 14), null));
                button.setMinHeight(dp(48));
                button.setPaddingRelative(dp(16),dp(8),dp(16),dp(8));
                ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams)button.getLayoutParams();
                params.setMargins(dp(4),dp(4),dp(4),dp(4));
                button.setLayoutParams(params);
                ViewGroup bar = (ViewGroup)button.getParent();
                bar.setPadding(dp(12),dp(2),dp(12),dp(12));
            }
        });
        return dialog;
    }
}
