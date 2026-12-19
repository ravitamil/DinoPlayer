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
            android.graphics.Rect visible = new android.graphics.Rect();
            assertTrue(b.getText()+" at "+b.getTop()+" parent "+((View)b.getParent()).getTop()+" in "+root.getWidth()+"x"+root.getHeight(),b.getGlobalVisibleRect(visible));
            assertEquals(b.getHeight(),visible.height());
            assertEquals(b.getWidth(),visible.width());
            assertTrue(b.getLayout().getLineCount() > 0);
            for (int line=0; line<b.getLayout().getLineCount(); line++) {
                assertEquals(0,b.getLayout().getEllipsisCount(line));
            }
            b.getLocationInWindow(xy);
            assertTrue(b.getText()+" at "+xy[0]+","+xy[1]+" size "+b.getWidth()+"x"+b.getHeight(),
                    b.getHeight() >= 48 && xy[0] >= 0 && xy[1] >= 0 &&
                    xy[0]+b.getWidth() <= width && xy[1]+b.getHeight() <= height);
        }
    }

    @Test public void longActionsStackBeforeTheFirstFrame() {
        Activity activity = host();
        AlertDialog dialog = DinoAlert.destructive(activity).setTitle("Cancel download?")
                .setMessage("The partial download will be removed.")
                .setPositiveButton("Cancel download",null).setNegativeButton("Keep downloading",null).create();
        assertEquals(R.style.DinoConfirmationMotion,dialog.getWindow().getAttributes().windowAnimations);
        // Robolectric's legacy Paint measures one pixel per character. Supply the
        // minimum widths explicitly so these actions cannot fit on one row.
        dialog.getButton(-1).setMinWidth(152);
        dialog.getButton(-2).setMinWidth(156);
        dialog.show();
        layout(dialog,288,520);
        assertTrue(dialog.getButton(-1).getTop() >= dialog.getButton(-2).getBottom());
        dialog.dismiss();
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

    @Config(sdk=33, qualifiers="w640dp-h320dp-land-mdpi")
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
