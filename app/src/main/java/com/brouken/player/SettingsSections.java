package com.brouken.player;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.widget.NestedScrollView;
import static android.view.ViewGroup.LayoutParams.*;

final class SettingsSections {
    private final Activity host;
    private final int accent;
    private final LinearLayout sections;
    private final LinearLayout tabs;
    private final NestedScrollView scroll;
    private final HorizontalScrollView strip;
    private final String[] titles = {"Appearance","Library","Playback","Subtitles","Offline & storage"};

    SettingsSections(Activity activity) {
        host = activity;
        accent = DinoTheme.color(host);
        sections = host.findViewById(R.id.settings_body);
        scroll = (NestedScrollView) sections.getParent();
        strip = host.findViewById(R.id.settings_strip);
        tabs = new LinearLayout(host);
        strip.addView(tabs);
        LinearLayout appearance = new LinearLayout(host);
        appearance.setOrientation(LinearLayout.VERTICAL);
        appearance.addView(label("Personalize DinoPlayer",21,true));
        appearance.addView(label("Change the player and library colors independently of your home screen icon.",14,false));
        palette(appearance, false);
        palette(appearance, true);
        appearance.addView(label("Changing the app icon restarts DinoPlayer. Your launcher may take a moment to refresh.",13,false));
        sections.addView(appearance,0);
        View autoplay=host.findViewById(R.id.row_autoplay_next);
        LinearLayout playback=(LinearLayout)autoplay.getParent();
        android.content.SharedPreferences controls=host.getSharedPreferences("player_controls",0);
        addSwitch(playback, "Show player shortcuts",controls.getBoolean("shortcuts",true),
                (v,on) -> controls.edit().putBoolean("shortcuts",on).apply());
        addSwitch(playback,"Place progress bar below buttons",controls.getBoolean("below",false),
                (v,on) -> controls.edit().putBoolean("below",on).apply());
        if (android.os.Build.VERSION.SDK_INT>=26 && host.getPackageManager().hasSystemFeature(
                android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            Prefs prefs=new Prefs(host);
            addSwitch(playback,"Automatic picture-in-picture",prefs.autoPiP,
                    (v,on) -> { if (prefs.autoPiP!=on) prefs.toggleAutoPiP(); });
        }
        View rescan=host.findViewById(R.id.button_rescan_library);
        ((ViewGroup)rescan.getParent()).removeView(rescan);
        LinearLayout.LayoutParams action = new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        action.setMargins(dp(16),dp(8),dp(16),dp(16));
        ((ViewGroup)host.findViewById(R.id.row_scan_mode).getParent()).addView(rescan,action);
        for (int i=0; i<titles.length; i++) {
            int page=i;
            TextView tab=label(titles[i],15,true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(16),0,dp(16),0);
            tab.setOnClickListener(v -> select(page));
            tabs.addView(tab, WRAP_CONTENT, dp(50));
        }
        for (int id : new int[]{R.id.switch_autoplay_next,R.id.switch_show_hidden,
                R.id.switch_live_captions,R.id.switch_caption_translate}) {
            SwitchCompat toggle=host.findViewById(id);
            int[][] states={{android.R.attr.state_checked},{}};
            toggle.setThumbTintList(new ColorStateList(states,new int[]{accent,0xffadadad}));
            toggle.setTrackTintList(new ColorStateList(states,new int[]{(accent & 0xffffff)|0x77000000,0x55ffffff}));
        }
        select(host.getIntent().getIntExtra("settingsPage",
                host.getIntent().getBooleanExtra("subtitle_appearance",false) ? 3 : 0));
    }

    private void addSwitch(LinearLayout parent, String title, boolean value, CompoundButton.OnCheckedChangeListener listener) {
        SwitchCompat toggle=new SwitchCompat(host);
        toggle.setText(title);
        toggle.setTextSize(15);
        toggle.setTextColor(0xffffffff);
        toggle.setMinHeight(dp(60));
        toggle.setSwitchPadding(dp(16));
        toggle.setPadding(dp(16),dp(6),dp(16),dp(6));
        toggle.setChecked(value);
        toggle.setOnCheckedChangeListener(listener);
        parent.addView(toggle,MATCH_PARENT,WRAP_CONTENT);
    }

    private int dp(int n) { return Math.round(n*host.getResources().getDisplayMetrics().density); }

    private TextView label(String text, int size, boolean bold) {
        TextView t=new TextView(host);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(bold ? 0xffffffff : 0xffbdbec4);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(6),dp(10),dp(6),dp(6));
        return t;
    }

    private void select(int page) {
        if (page<0 || page>=titles.length) page=0;
        host.getIntent().putExtra("settingsPage",page);
        for(int i=0;i<sections.getChildCount();i++) {
            sections.getChildAt(i).setVisibility((i+1)/2==page ? View.VISIBLE : View.GONE);
        }
        for(int i=0;i<tabs.getChildCount();i++) {
            TextView tab=(TextView)tabs.getChildAt(i);
            tab.setSelected(i==page);
            tab.setTextColor(i==page ? accent : 0xffbbbbbb);
            android.graphics.drawable.ColorDrawable line=new android.graphics.drawable.ColorDrawable(i==page ? accent : 0);
            line.setBounds(0,0,Math.round(tab.getPaint().measureText(titles[i])),dp(2));
            tab.setCompoundDrawables(null,null,null,line);
            tab.setCompoundDrawablePadding(dp(7));
        }
        View selected=tabs.getChildAt(page);
        strip.post(() -> strip.smoothScrollTo(selected.getLeft()-(strip.getWidth()-selected.getWidth())/2,0));
        scroll.scrollTo(0,0);
    }

    androidx.appcompat.app.AlertDialog confirmIcon(int index, Runnable reset) {
        return DinoAlert.action(host, R.drawable.ic_refresh_24dp)
                .setTitle("Restart DinoPlayer now?")
                .setMessage("Restart to use the " + DinoTheme.NAMES[index] + " icon, or restore the default green icon without restarting. Your accent color stays the same.")
                .setPositiveButton("Restart", (dialog, which) -> {
                    if (!applyIcon(index)) return;
                    host.startActivity(android.content.Intent.makeRestartActivityTask(
                            new android.content.ComponentName(host,FolderBrowserActivity.class)));
                })
                .setNegativeButton("Use green", (dialog, which) -> {
                    if (applyIcon(0)) reset.run();
                })
                .show();
    }

    private boolean applyIcon(int index) {
        if (DinoTheme.icon(host,index)) return true;
        Toast.makeText(host,"Could not change the icon. Please try again.",Toast.LENGTH_LONG).show();
        return false;
    }

    private void palette(LinearLayout parent, boolean icon) {
        String key=icon ? "icon" : "accent";
        int current=DinoTheme.prefs(host).getInt(key,0);
        TextView heading=label(icon ? "App icon" : "Accent color",16,true);
        heading.setPadding(dp(6),dp(24),0,dp(10));
        parent.addView(heading);
        LinearLayout row=new LinearLayout(host);
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(0xff242529);
        bg.setCornerRadius(dp(14));
        row.setBackground(bg);
        parent.addView(row,MATCH_PARENT,WRAP_CONTENT);
        for(int i=0;i<DinoTheme.COLORS.length;i++) {
            int index=i;
            TextView swatch=label(DinoTheme.NAMES[i],13,false);
            swatch.setGravity(Gravity.CENTER);
            swatch.setCompoundDrawablePadding(dp(8));
            swatch.setPadding(0,dp(14),0,dp(14));
            android.graphics.drawable.Drawable preview;
            if(icon) {
                preview=androidx.core.content.ContextCompat.getDrawable(host,R.drawable.dino_launcher_foreground).mutate();
                preview.setTint(DinoTheme.COLORS[i]);
            } else {
                GradientDrawable dot=new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(DinoTheme.COLORS[i]);
                preview=dot;
            }
            int size=dp(icon ? 54 : 30);
            preview.setBounds(0,0,size,size);
            swatch.setCompoundDrawables(null,preview,null,null);
            swatch.setOnClickListener(v -> {
                if(index==DinoTheme.prefs(host).getInt(key,0)) return;
                if (icon) {
                    confirmIcon(index, () -> markPalette(row,0));
                    return;
                }
                DinoTheme.prefs(host).edit().putInt(key,index).apply();
                host.setResult(Activity.RESULT_OK);
                host.recreate();
            });
            row.addView(swatch,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
        }
        markPalette(row,current);
    }

    private void markPalette(LinearLayout row, int current) {
        for(int i=0;i<row.getChildCount();i++) {
            TextView swatch=(TextView)row.getChildAt(i);
            swatch.setSelected(current==i);
            swatch.setTextColor(current==i ? accent : 0xffbdbec4);
            GradientDrawable border=new GradientDrawable();
            border.setStroke(dp(2),accent);
            border.setColor(DinoTheme.soft(host));
            border.setCornerRadius(dp(14));
            swatch.setBackground(current==i ? border : null);
        }
    }
}
