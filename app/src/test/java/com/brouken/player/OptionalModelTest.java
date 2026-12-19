package com.brouken.player;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
@Config(sdk = 33)
public class OptionalModelTest {
    @Test public void liveCaptionsRequireOptInAndRememberTheChoice() {
        Context context = ApplicationProvider.getApplicationContext();
        Prefs prefs = new Prefs(context);
        assertFalse(prefs.liveCaptions);
        prefs.updateLiveCaptions(true);
        assertTrue(new Prefs(context).liveCaptions);
        prefs.updateLiveCaptions(false);
        assertFalse(new Prefs(context).liveCaptions);
    }

    @Test public void emptyCatalogDoesNotDownloadAndRemovalIsIsolated() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        CaptionPackages packs = CaptionPackages.get(context);
        for (CaptionPack pack : CaptionPack.ALL) {
            assertFalse(packs.state(pack).installed);
            assertFalse(packs.state(pack).downloading);
        }
        File root = new File(context.getNoBackupFilesDir(), "caption-packs");
        File legacy = new File(root, "hindi-base-translate-v1");
        assertTrue(legacy.mkdirs());
        File marker = new File(legacy, "ready");
        assertTrue(marker.createNewFile());
        packs.remove(CaptionPack.WHISTLE);
        assertTrue(marker.isFile());
        File whistle = new File(root, CaptionPack.WHISTLE.id);
        assertTrue(whistle.mkdirs());
        assertTrue(new File(whistle, "whistle.cact").createNewFile());
        packs.remove(CaptionPack.WHISTLE);
        assertFalse(whistle.exists());
        assertTrue(marker.isFile());
    }
}
