package com.brouken.player;

import android.app.Activity;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import androidx.appcompat.app.AlertDialog;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
@Config(sdk=33, qualifiers="w320dp-h640dp-mdpi")
public class DinoAlertTest {
    private Activity host() {
        Activity host = Robolectric.buildActivity(Activity.class).setup().get();
        host.setTheme(R.style.Theme_FolderBrowser);
        return host;
    }

    private void layout(AlertDialog dialog, int width, int height) {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        View root = dialog.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.AT_MOST));
        root.layout(0,0,width,root.getMeasuredHeight());
        int[] xy = new int[2];
        View title = dialog.findViewById(R.id.confirmation_title);
        title.getLocationInWindow(xy);
        assertTrue(title.getHeight() > 0 && xy[1] >= 0 && xy[1] < height);
        for (int which : new int[]{-1,-2,-3}) {
            Button b = dialog.getButton(which);
            if (b.getVisibility()!=View.VISIBLE) continue;
            b.getLocationInWindow(xy);
            assertTrue(b.getText()+" at "+xy[0]+","+xy[1]+" size "+b.getWidth()+"x"+b.getHeight(),
                    b.getHeight() >= 48 && xy[0] >= 0 && xy[1] >= 0 &&
                    xy[0]+b.getWidth() <= width && xy[1]+b.getHeight() <= height);
        }
    }

    @Test public void compactDialogKeepsAllDecisionsReachable() {
        Activity activity = host();
        AlertDialog dialog = DinoAlert.action(activity,R.drawable.ic_folder_open_24dp)
                .setTitle("Find videos on this device")
                .setMessage("Allow the app to scan, or choose the folders to include.")
                .setNeutralButton("Choose folders",null)
                .setPositiveButton("Allow access",null).setNegativeButton("Cancel",null).show();
        layout(dialog,288,610);
        assertEquals(DinoTheme.color(activity),dialog.getButton(-1).getBackground() instanceof
                android.graphics.drawable.RippleDrawable ?
                ((android.graphics.drawable.GradientDrawable)((android.graphics.drawable.RippleDrawable)
                        dialog.getButton(-1).getBackground()).getDrawable(0)).getColor().getDefaultColor() : 0);
        dialog.dismiss();
    }

    @Test public void destructiveChoiceRequiresConfirmationAndRetainsCheckbox() {
        Activity activity = host();
        CheckBox option = new CheckBox(activity);
        option.setText("Also delete saved subtitles");
        boolean[] deleted = {false};
        AlertDialog dialog = DinoAlert.destructive(activity).setTitle("Delete video permanently?")
                .setMessage("A very long video title that could wrap across several lines.\n\n"
                        + "This removes the video from the device. Saved copies are kept.")
                .setView(option).setPositiveButton("Delete",(d,w)->deleted[0]=true)
                .setNegativeButton("Cancel",null).show();
        layout(dialog,420,290);
        assertFalse(option.isChecked());
        option.performClick();
        assertTrue(option.isChecked());
        dialog.getButton(-2).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse(deleted[0]);
        assertFalse(dialog.isShowing());
    }
}
