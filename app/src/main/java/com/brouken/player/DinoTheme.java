package com.brouken.player;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

final class DinoTheme {
    static final int[] COLORS = {0xff8cd96b, 0xff64baff, 0xffffbc62, 0xffc7a0ff};
    static final String[] NAMES = {"Green", "Sky", "Amber", "Lilac"};
    private static final int[] STYLES = {R.style.DinoAccent0, R.style.DinoAccent1,
            R.style.DinoAccent2, R.style.DinoAccent3};

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("appearance", Context.MODE_PRIVATE);
    }

    static int color(Context c) {
        return COLORS[prefs(c).getInt("accent", 0)];
    }

    static int soft(Context c) {
        return (color(c) & 0xffffff) | 0x29000000;
    }

    static int apply(Activity activity) {
        int index = prefs(activity).getInt("accent", 0);
        activity.getTheme().applyStyle(STYLES[index], true);
        return COLORS[index];
    }

    private static ComponentName launcher(Context context, int index) {
        return new ComponentName(context, "com.brouken.player.Launcher" + index);
    }

    private static int state(boolean enabled) {
        return enabled ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
    }

    private static void switchAliases(Context context, int index) {
        PackageManager pm = context.getPackageManager();
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            java.util.List<PackageManager.ComponentEnabledSetting> changes = new java.util.ArrayList<>();
            for (int i = 0; i < COLORS.length; i++) {
                changes.add(new PackageManager.ComponentEnabledSetting(launcher(context,i),
                        state(i == index), PackageManager.DONT_KILL_APP));
            }
            pm.setComponentEnabledSettings(changes);
        } else {
            // Keep one entry available during the transition on pre-Android 13 devices.
            pm.setComponentEnabledSetting(launcher(context,index), state(true), PackageManager.DONT_KILL_APP);
            for (int i = 0; i < COLORS.length; i++) {
                if (i != index) pm.setComponentEnabledSetting(launcher(context,i),
                        state(false), PackageManager.DONT_KILL_APP);
            }
        }
    }

    static boolean icon(Context context, int index) {
        int prior = prefs(context).getInt("icon",0);
        if (index == prior) return true;
        try {
            switchAliases(context,index);
            prefs(context).edit().putInt("icon",index).apply();
            return true;
        } catch (RuntimeException failure) {
            android.util.Log.e("DinoTheme","Could not switch launcher icon",failure);
            if (android.os.Build.VERSION.SDK_INT < 33) {
                try { switchAliases(context,prior); }
                catch (RuntimeException rollback) { failure.addSuppressed(rollback); }
            }
            return false;
        }
    }
}
