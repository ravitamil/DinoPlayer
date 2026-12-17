package com.brouken.player;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.widget.SwitchCompat;
import static android.view.ViewGroup.LayoutParams.*;

final class PlayerOptionsView extends FrameLayout {
    static final int BLUE = 0xff64baff;
    private final LinearLayout body;
    private final ScrollView scroll;
    private final boolean wide;
    private final int percent;
    private LinearLayout grid;
    interface Select { void accept(int index); }

    PlayerOptionsView(Context context, boolean landscape, boolean display) {
        super(context);
        wide = landscape;
        percent = display ? 58 : 44;
        setBackgroundColor(0x99000000);
        scroll = new ScrollView(context);
        scroll.setClickable(true);
        scroll.setFillViewport(true);
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(display ? 8 : 16), dp(12), dp(16), dp(24));
        scroll.addView(body, MATCH_PARENT, WRAP_CONTENT);
        addView(scroll, new LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.RIGHT | Gravity.BOTTOM));
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight();
        int height = MeasureSpec.getSize(h) - getPaddingTop() - getPaddingBottom();
        LayoutParams lp = (LayoutParams) scroll.getLayoutParams();
        lp.width = wide ? Math.min(width, Math.max(dp(320), Math.min(dp(540), width * percent / 100))) : width;
        lp.height = wide ? height : Math.min(height, Math.max(dp(320), height * 44 / 100));
        super.onMeasure(w, h);
    }

    void clearPage() {
        body.removeAllViews();
        grid = null;
        scroll.scrollTo(0, 0);
    }

    private void action(View v, Runnable run) {
        v.setFocusable(true);
        android.util.TypedValue value = new android.util.TypedValue();
        getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        v.setBackgroundResource(value.resourceId);
        v.setOnClickListener(ignored -> run.run());
    }

    private TextView label(String title, int size) {
        TextView text = new TextView(getContext());
        text.setText(title);
        text.setTextColor(0xffffffff);
        text.setTextSize(size);
        text.setGravity(Gravity.CENTER_VERTICAL);
        text.setMinHeight(dp(48));
        text.setPadding(dp(8), dp(4), dp(8), dp(4));
        return text;
    }

    void heading(String title, Runnable back) {
        TextView text = label(title, 20);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        if (back != null) {
            text.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_arrow_back_white_24dp,0,0,0);
            text.setCompoundDrawablePadding(dp(12));
            action(text, back);
        }
        body.addView(text, MATCH_PARENT, WRAP_CONTENT);
    }

    void row(String title, int icon, Runnable run) {
        TextView text = label(title, 16);
        text.setCompoundDrawablesWithIntrinsicBounds(icon,0,0,0);
        text.setCompoundDrawablePadding(dp(14));
        action(text, run);
        body.addView(text, MATCH_PARENT, WRAP_CONTENT);
    }

    void tile(String title, int icon, Runnable run) {
        if (grid == null || grid.getChildCount() == 4) {
            grid = new LinearLayout(getContext());
            grid.setWeightSum(4);
            body.addView(grid, MATCH_PARENT, WRAP_CONTENT);
        }
        LinearLayout cell = new LinearLayout(getContext());
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(0, dp(6), 0, dp(4));
        action(cell, run);
        ImageView image = new ImageView(getContext());
        image.setImageResource(icon);
        image.setColorFilter(0xffffffff);
        image.setPadding(dp(12),dp(12),dp(12),dp(12));
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setStroke(dp(1), 0x55ffffff);
        circle.setColor(0x22000000);
        image.setBackground(circle);
        cell.addView(image, dp(48), dp(48));
        TextView caption = label(title, 12);
        caption.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        caption.setPadding(dp(1), dp(4), dp(1), 0);
        caption.setMinHeight(dp(34));
        cell.addView(caption, MATCH_PARENT, WRAP_CONTENT);
        grid.addView(cell, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
    }

    private ColorStateList tint(int active, int idle) {
        return new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{active,idle});
    }

    private void control(CompoundButton button, String title, boolean checked, Runnable run) {
        button.setText(title);
        button.setTextColor(0xffffffff);
        button.setTextSize(16);
        button.setMinHeight(dp(button instanceof SwitchCompat ? 60 : 50));
        button.setPadding(dp(8),0,dp(8),0);
        button.setChecked(checked);
        button.setButtonTintList(tint(DinoTheme.color(getContext()),0xffaaaaaa));
        action(button, run);
        body.addView(button, MATCH_PARENT, WRAP_CONTENT);
    }

    void choice(String title, boolean selected, Runnable run) {
        control(new RadioButton(getContext()),title,selected,run);
    }

    void check(String title, boolean checked, Runnable run) {
        control(new CheckBox(getContext()),title,checked,run);
    }

    void toggle(String title, boolean checked, Runnable run) {
        SwitchCompat button = new SwitchCompat(getContext());
        button.setThumbTintList(tint(DinoTheme.color(getContext()),0xffcccccc));
        button.setTrackTintList(tint((DinoTheme.color(getContext()) & 0xffffff) | 0x88000000,0x66ffffff));
        control(button,title,checked,() -> {});
        button.setOnCheckedChangeListener((v,on) -> run.run());
    }

    void selector(String title, String[] names, int[] colors, int selected, Select select) {
        LinearLayout line = new LinearLayout(getContext());
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(label(title, 15), new LinearLayout.LayoutParams(0, WRAP_CONTENT, 4));
        TextView value = label(names[selected], 15);
        if (colors != null) {
            GradientDrawable chip = new GradientDrawable();
            chip.setColor(colors[selected]);
            chip.setStroke(dp(1), 0x77ffffff);
            chip.setBounds(0, 0, dp(36), dp(20));
            value.setCompoundDrawables(chip,null,null,null);
            value.setCompoundDrawablePadding(dp(8));
        }
        line.addView(value, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 5));
        line.addView(label("\u25be", 16));
        action(line, () -> {
            androidx.appcompat.widget.PopupMenu choices = new androidx.appcompat.widget.PopupMenu(
                    new androidx.appcompat.view.ContextThemeWrapper(getContext(),
                            androidx.appcompat.R.style.ThemeOverlay_AppCompat_Dark), value);
            for (int i = 0; i < names.length; i++)
                choices.getMenu().add(1,i+1,i,names[i]).setCheckable(true).setChecked(i == selected);
            choices.setOnMenuItemClickListener(item -> {
                select.accept(item.getItemId()-1);
                return true;
            });
            choices.show();
        });
        body.addView(line, MATCH_PARENT, WRAP_CONTENT);
    }

    void tabs(String[] titles, int current, Select select) {
        HorizontalScrollView strip = new HorizontalScrollView(getContext());
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout bar = new LinearLayout(getContext());
        strip.addView(bar);
        for (int i = 0; i < titles.length; i++) {
            int index = i;
            TextView tab = label(titles[i], 16);
            tab.setGravity(Gravity.CENTER);
            action(tab, () -> select.accept(index));
            if (i == current) {
                tab.setTypeface(Typeface.DEFAULT_BOLD);
                tab.setSelected(true);
                android.graphics.drawable.ColorDrawable line = new android.graphics.drawable.ColorDrawable(DinoTheme.color(getContext()));
                line.setBounds(0,0,dp(108),dp(2));
                tab.setCompoundDrawables(null,null,null,line);
                tab.setCompoundDrawablePadding(dp(8));
                strip.post(() -> strip.scrollTo(Math.max(0,tab.getRight()-strip.getWidth()),0));
            } else tab.setTextColor(0xffbdbdbd);
            bar.addView(tab, dp(124), WRAP_CONTENT);
        }
        body.addView(strip, MATCH_PARENT, WRAP_CONTENT);
    }
}
