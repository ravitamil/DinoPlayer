package com.brouken.player;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import com.brouken.player.FolderBrowserAdapter.BrowserItem;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
@Config(sdk=33)
public class LibraryAppearanceTest {
    @Test public void homeHasOneAppTitleAndNoSummaryRow() {
        Activity host=Robolectric.buildActivity(Activity.class).setup().get();
        host.setTheme(R.style.Theme_FolderBrowser);
        host.setContentView(R.layout.activity_folder_browser);
        ViewGroup appBar=host.findViewById(R.id.app_bar);
        androidx.appcompat.widget.Toolbar toolbar=host.findViewById(R.id.toolbar);
        assertEquals(host.getString(R.string.app_name), toolbar.getTitle());
        assertTrue(android.text.TextUtils.isEmpty(toolbar.getSubtitle()));
        for (int i=0;i<appBar.getChildCount();i++) {
            View child=appBar.getChildAt(i);
            if (child != toolbar) assertTrue(child.getLayoutParams().height <= Utils.dpToPx(1)
                    && child.getLayoutParams().height > 0);
        }
    }

    @Test public void savedFieldsLayoutAndFileOrdering() {
        Context c=ApplicationProvider.getApplicationContext();
        LibraryOptions opts=new LibraryOptions(c,Prefs.SortMode.NAME_ASC);
        MediaScanner.VideoFolder folder=new MediaScanner.VideoFolder("f","Folder","/f",false);
        MediaScanner.VideoItem a=new MediaScanner.VideoItem(Uri.parse("file:///a"),"A.mp4","/a",20,10,200,false);
        MediaScanner.VideoItem b=new MediaScanner.VideoItem(Uri.parse("file:///b"),"B.mp4","/b",10,20,100,false);
        folder.addVideo(a);
        folder.addVideo(b);
        BrowserItem root=new BrowserItem(1,a.uri,"Folder","/f",0,0,0,false,2,folder);
        List<BrowserItem> items=Collections.singletonList(root);
        opts.mode=1;
        opts.layout=1;
        opts.fields=LibraryOptions.PATH;
        opts.sort=1;
        opts.reverse=true;
        opts.save();
        LibraryOptions restored=new LibraryOptions(c,Prefs.SortMode.NAME_ASC);
        assertEquals(1,restored.layout);
        assertTrue(restored.has(LibraryOptions.PATH));
        assertFalse(restored.has(LibraryOptions.THUMB));
        assertEquals(b.uri,restored.project(items,true,Collections.emptyMap()).get(0).uri);
        restored.sort=4;
        assertEquals(a.uri,restored.project(items,true,Collections.emptyMap()).get(0).uri);
        restored.searching=true;
        assertTrue(restored.project(items,true,Collections.emptyMap()).isEmpty());
        assertEquals(1,restored.project(Arrays.asList(root,new BrowserItem(b)),true,Collections.emptyMap()).size());
        restored.mode=2;
        assertSame(root,restored.project(items,true,Collections.emptyMap()).get(0));
        restored.searching=false;
        assertEquals("/f",restored.project(items,true,Collections.emptyMap()).get(0).branch);
        restored.directory="/f";
        assertEquals(2,restored.project(items,true,Collections.emptyMap()).size());
        assertEquals(2,restored.project(Arrays.asList(new BrowserItem(a),new BrowserItem(b)),false,Collections.emptyMap()).size());
    }

    @Test public void settingsTabsKeepTheirControlsAndAccent() {
        Activity host=Robolectric.buildActivity(Activity.class).setup().get();
        host.setTheme(R.style.Theme_FolderBrowser);
        DinoTheme.prefs(host).edit().putInt("accent",2).apply();
        assertEquals(DinoTheme.COLORS[2],DinoTheme.apply(host));
        host.setContentView(R.layout.activity_settings);
        new SettingsSections(host);
        LibraryOptions draft=new LibraryOptions(host,Prefs.SortMode.NAME_ASC);
        int original=draft.layout;
        draft.layout=1-original;
        androidx.appcompat.app.AlertDialog dialog=draft.show(() -> fail("Cancel applied draft"));
        dialog.getButton(-2).performClick();
        assertEquals(original,new LibraryOptions(host,Prefs.SortMode.NAME_ASC).layout);
        ViewGroup strip=host.findViewById(R.id.settings_strip);
        LinearLayout tabs=(LinearLayout)strip.getChildAt(0);
        int[] controls={R.id.row_scan_mode,R.id.switch_autoplay_next,R.id.row_subtitle_appearance,R.id.button_clear_cache};
        for(int i=0;i<controls.length;i++) {
            tabs.getChildAt(i+1).performClick();
            ViewGroup body=host.findViewById(R.id.settings_body);
            assertEquals(View.VISIBLE,body.getChildAt(2*i+2).getVisibility());
            assertNotNull(body.getChildAt(2*i+2).findViewById(controls[i]));
        }
    }

    private SettingsSections options(Activity host) {
        host.setTheme(R.style.Theme_FolderBrowser);
        DinoTheme.apply(host);
        host.setContentView(R.layout.activity_settings);
        return new SettingsSections(host);
    }

    @Test public void iconConfirmationDoesNotCommitUntilOkAndRestartsLibrary() {
        Activity host=Robolectric.buildActivity(Activity.class).setup().get();
        SettingsSections settings=options(host);
        DinoTheme.prefs(host).edit().putInt("icon",0).putInt("accent",3).apply();
        androidx.appcompat.app.AlertDialog dialog=settings.confirmIcon(2,()->fail("Unexpected reset"));
        assertEquals(0,DinoTheme.prefs(host).getInt("icon",-1));
        assertNull(org.robolectric.Shadows.shadowOf(host).getNextStartedActivity());
        dialog.getButton(-1).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        android.content.Intent restart=org.robolectric.Shadows.shadowOf(host).getNextStartedActivity();
        assertNotNull(restart);
        assertEquals(FolderBrowserActivity.class.getName(),restart.getComponent().getClassName());
        assertTrue((restart.getFlags() & android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)!=0);
        assertEquals(2,DinoTheme.prefs(host).getInt("icon",-1));
        assertEquals(3,DinoTheme.prefs(host).getInt("accent",-1));
    }

    @Test public void noRestoresGreenWithoutRestartingOrChangingAccent() {
        Activity host=Robolectric.buildActivity(Activity.class).setup().get();
        DinoTheme.prefs(host).edit().putInt("icon",2).putInt("accent",1).apply();
        SettingsSections settings=options(host);
        boolean[] reset={false};
        androidx.appcompat.app.AlertDialog dialog=settings.confirmIcon(3,()->reset[0]=true);
        assertEquals(2,DinoTheme.prefs(host).getInt("icon",-1));
        dialog.getButton(-2).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue(reset[0]);
        assertEquals(0,DinoTheme.prefs(host).getInt("icon",-1));
        assertEquals(1,DinoTheme.prefs(host).getInt("accent",-1));
        assertFalse(host.isFinishing());
        assertNull(org.robolectric.Shadows.shadowOf(host).getNextStartedActivity());
    }

    @Test public void launcherForwardsToStableLibraryTask() {
        Activity entry=Robolectric.buildActivity(LauncherEntryActivity.class).create().get();
        android.content.Intent forward=org.robolectric.Shadows.shadowOf(entry).getNextStartedActivity();
        assertEquals(FolderBrowserActivity.class.getName(),forward.getComponent().getClassName());
        assertTrue((forward.getFlags() & android.content.Intent.FLAG_ACTIVITY_NEW_TASK)!=0);
        assertTrue(entry.isFinishing());
    }

    @Test public void directoryModeShowsSubfoldersAlongsideDirectVideos() {
        Context c=ApplicationProvider.getApplicationContext();
        LibraryOptions options=new LibraryOptions(c,Prefs.SortMode.NAME_ASC);
        options.mode=2;
        List<BrowserItem> root=new ArrayList<>();
        for (String path : new String[]{"/storage/emulated/0/Movies","/storage/emulated/0/Movies/Family"}) {
            MediaScanner.VideoFolder folder=new MediaScanner.VideoFolder(path,path,path,false);
            MediaScanner.VideoItem item=new MediaScanner.VideoItem(Uri.parse("file://"+path+"/one.mp4"),
                    "one.mp4",path+"/one.mp4",1,2,3,false);
            folder.addVideo(item);
            root.add(new BrowserItem(1,item.uri,path,path,0,0,0,false,1,folder));
        }
        List<BrowserItem> dirs=options.project(root,true,Collections.emptyMap());
        assertEquals(1,dirs.size());
        assertEquals(2,dirs.get(0).videoCount);
        options.directory=dirs.get(0).branch;
        List<BrowserItem> children=options.project(root,true,Collections.emptyMap());
        assertEquals(2,children.size());
        assertEquals("Family",children.get(0).name);
        assertEquals("one.mp4",children.get(1).name);
    }
}
