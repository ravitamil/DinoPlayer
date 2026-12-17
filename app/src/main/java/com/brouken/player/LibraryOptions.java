package com.brouken.player;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import com.brouken.player.FolderBrowserAdapter.BrowserItem;
import java.util.*;
import static android.view.ViewGroup.LayoutParams.*;

final class LibraryOptions {
    static final int THUMB=1, LENGTH=2, EXT=4, PLAYED=8, RES=16, FPS=32, PATH=64, SIZE=128, DATE=256;
    private static final String[] SORT={"Title","Date","Played time","Status","Length","Size","Resolution","Path","Frame rate","Type"};
    private static final String[] FIELDS={"Thumbnail","Length","File extension","Played time","Resolution","Frame rate","Path","Size","Date"};
    final Context context;
    int mode, layout, sort, fields;
    boolean searching;
    String directory = "";

    // Only navigate indexed paths. Do not rescan storage or include excluded files.
    private List<BrowserItem> directories(List<BrowserItem> source) {
        List<BrowserItem> rows = new ArrayList<>();
        Map<String,MediaScanner.VideoFolder> branches = new LinkedHashMap<>();
        for (BrowserItem item : source) {
            if (item.folder == null) continue;
            String path = item.path;
            if (path == null || !path.startsWith("/")) {
                if (directory.isEmpty()) rows.add(item);
                continue;
            }
            if (path.equals(directory)) {
                for (MediaScanner.VideoItem video : item.folder.videos) rows.add(new BrowserItem(video));
                continue;
            }
            if (!path.startsWith(directory + "/")) continue;
            String base = directory;
            if (base.isEmpty() && path.startsWith("/storage/emulated/0/")) base = "/storage/emulated/0";
            int split = path.indexOf('/',base.length()+1);
            String child = split < 0 ? path : path.substring(0,split);
            MediaScanner.VideoFolder branch = branches.get(child);
            if (branch == null) {
                branch = new MediaScanner.VideoFolder(child,new java.io.File(child).getName(),child,item.isHidden);
                branches.put(child,branch);
            }
            for (MediaScanner.VideoItem video : item.folder.videos) branch.addVideo(video);
        }
        for (MediaScanner.VideoFolder branch : branches.values()) {
            BrowserItem row = new BrowserItem(BrowserItem.TYPE_FOLDER,branch.posterUri,branch.name,
                    branch.path,0,0,0,branch.isHidden,branch.getVideoCount(),branch);
            row.branch = branch.path;
            rows.add(row);
        }
        return rows;
    }
    boolean reverse;

    LibraryOptions(Context c, Prefs.SortMode previous) {
        context=c;
        SharedPreferences p=store();
        mode=p.getInt("mode",0);
        layout=p.getInt("layout",0);
        fields=p.getInt("fields",THUMB|LENGTH|RES|SIZE|DATE);
        sort=p.getInt("sort",previous.name().startsWith("NAME") ? 0 : previous.name().startsWith("SIZE") ? 5 : 1);
        reverse=p.getBoolean("reverse",previous.name().endsWith("DESC"));
    }

    private SharedPreferences store() { return context.getSharedPreferences("library_view",0); }
    boolean has(int field) { return (fields & field)!=0; }
    void save() {
        store().edit().putInt("mode",mode).putInt("layout",layout).putInt("sort",sort)
                .putInt("fields",fields).putBoolean("reverse",reverse).apply();
    }

    static String extension(String name) {
        int dot=name.lastIndexOf('.');
        return dot>0 ? name.substring(dot) : "";
    }

    static final class Key {
        long date, duration, size, played, pixels, status;
        float fps;
        void add(MediaScanner.VideoItem video, Map<String,WatchHistory.Entry> history) {
            date=Math.max(date,video.dateAdded);
            size+=video.size;
            duration+=video.duration;
            pixels=Math.max(pixels,(long)video.width*video.height);
            fps=Math.max(fps,video.fps);
            WatchHistory.Entry e=history.get(video.uri.toString());
            if(e!=null) {
                played=Math.max(played,e.updated);
                status=Math.max(status,e.completed ? 2 : 1);
            }
        }
    }

    List<BrowserItem> project(List<BrowserItem> source, boolean root, Map<String,WatchHistory.Entry> history) {
        List<BrowserItem> result=new ArrayList<>();
        Map<BrowserItem,Key> keys=new IdentityHashMap<>();
        Set<android.net.Uri> seen=new HashSet<>();
        boolean tree = root && mode == 2 && !searching;
        if (tree) source=directories(source);
        boolean matchingFiles=root && mode==1 && searching;
        for(BrowserItem item:source) {
            if(item.folder!=null && root && mode==1) {
                if (matchingFiles) continue;
                for(MediaScanner.VideoItem v:item.folder.videos) {
                    if(seen.add(v.uri)) result.add(new BrowserItem(v));
                }
            } else if(item.type==BrowserItem.TYPE_VIDEO) {
                if((tree || !root || mode!=2) && seen.add(item.uri)) result.add(item);
            } else result.add(item);
        }
        for(BrowserItem item:result) {
            Key key=new Key();
            if(item.folder!=null) {
                for(MediaScanner.VideoItem v:item.folder.videos) key.add(v,history);
            } else if(item.video!=null) key.add(item.video,history);
            else { key.date=item.lastModified; key.duration=item.duration; key.size=item.size; }
            keys.put(item,key);
        }
        Collections.sort(result,(a,b)->{
            if(a.type!=b.type) return Integer.compare(a.type,b.type);
            Key x=keys.get(a),y=keys.get(b);
            int cmp;
            switch(sort) {
                case 1: cmp=Long.compare(x.date,y.date); break;
                case 2: cmp=Long.compare(x.played,y.played); break;
                case 3: cmp=Long.compare(x.status,y.status); break;
                case 4: cmp=Long.compare(x.duration,y.duration); break;
                case 5: cmp=Long.compare(x.size,y.size); break;
                case 6: cmp=Long.compare(x.pixels,y.pixels); break;
                case 7: cmp=String.valueOf(a.path).compareToIgnoreCase(String.valueOf(b.path)); break;
                case 8: cmp=Float.compare(x.fps,y.fps); break;
                case 9: cmp=extension(a.name).compareToIgnoreCase(extension(b.name)); break;
                default: cmp=a.name.compareToIgnoreCase(b.name);
            }
            return cmp==0 ? a.name.compareToIgnoreCase(b.name) : reverse ? -cmp : cmp;
        });
        return result;
    }

    private int dp(int n) { return Math.round(n*context.getResources().getDisplayMetrics().density); }
    private TextView label(String name,int size) {
        TextView t=new TextView(context);
        t.setText(name);
        t.setTextSize(size);
        t.setTextColor(0xffefefef);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(44));
        if(size>=15) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout row(LinearLayout body) {
        LinearLayout line=new LinearLayout(context);
        line.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(line,MATCH_PARENT,WRAP_CONTENT);
        return line;
    }

    private void divider(LinearLayout body) {
        View rule=new View(context);
        rule.setBackgroundColor(0xff444448);
        body.addView(rule,MATCH_PARENT,dp(1));
    }

    private final List<Runnable> renderers=new ArrayList<>();
    private void option(LinearLayout row,int group,int index,String title,int icon) {
        TextView text=label(title,icon==0 ? 13 : 11);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0,dp(7),0,dp(8));
        text.setMinHeight(dp(icon==0 ? 44 : 66));
        text.setFocusable(true);
        if(icon!=0) {
            android.graphics.drawable.Drawable image=androidx.core.content.ContextCompat.getDrawable(context,icon).mutate();
            image.setBounds(0,0,dp(23),dp(23));
            text.setCompoundDrawables(null,image,null,null);
            text.setCompoundDrawablePadding(dp(6));
        }
        renderers.add(()->{
            boolean selected=(group==0 ? mode : group==1 ? layout : group==2 ? sort : reverse ? 1 : 0)==index;
            int color=selected ? DinoTheme.color(context) : 0xffeeeeee;
            text.setSelected(selected);
            text.setTextColor(color);
            if(icon!=0) text.getCompoundDrawables()[1].setTint(color);
            else {
                String[][] directions={{"A to Z","Z to A"},{"Oldest","Newest"},{"Oldest","Newest"},
                        {"Unplayed first","Watched first"},{"Shortest","Longest"},{"Smallest","Largest"}};
                text.setText(sort<directions.length ? directions[sort][index] : index==0 ? "Ascending" : "Descending");
                GradientDrawable outline=new GradientDrawable();
                outline.setStroke(dp(1),selected ? color : 0xff49494d);
                outline.setCornerRadius(dp(4));
                outline.setColor(selected ? DinoTheme.soft(context) : 0);
                text.setBackground(outline);
            }
        });
        text.setOnClickListener(v->{
            if(group==0) mode=index;
            else if(group==1) layout=index;
            else if(group==2) sort=index;
            else reverse=index==1;
            for(Runnable render:renderers) render.run();
        });
        row.addView(text,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
    }

    AlertDialog show(Runnable done) {
        LinearLayout body=new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackgroundColor(0xff29292c);
        body.setPadding(dp(16),dp(10),dp(16),dp(8));
        LinearLayout header=row(body);
        header.addView(label("View Mode",16),new LinearLayout.LayoutParams(0,WRAP_CONTENT,3));
        header.addView(label("Layout",16),new LinearLayout.LayoutParams(0,WRAP_CONTENT,2));
        LinearLayout modes=row(body);
        option(modes,0,0,"All folders",R.drawable.ic_folder_open_24dp);
        option(modes,0,1,"Files",R.drawable.ic_movie_24dp);
        option(modes,0,2,"Folders",R.drawable.ic_folder_24dp);
        option(modes,1,0,"List",R.drawable.library_list);
        option(modes,1,1,"Grid",R.drawable.library_grid);
        divider(body);
        body.addView(label("Sort",16));
        int[] icons={R.drawable.library_title,R.drawable.library_date,R.drawable.ic_history_24dp,
                R.drawable.ic_check_circle_outline_24dp,R.drawable.ic_play_arrow_24dp,R.drawable.library_size,
                R.drawable.ic_aspect_ratio_24dp,R.drawable.ic_folder_open_24dp,R.drawable.ic_speed_24dp,R.drawable.ic_video_library_48dp};
        for(int i=0;i<2;i++) {
            LinearLayout line=row(body);
            for(int k=i*5;k<i*5+5;k++) option(line,2,k,SORT[k],icons[k]);
        }
        LinearLayout direction=row(body);
        direction.setPadding(dp(4),dp(6),dp(4),dp(12));
        option(direction,3,0,"",0);
        option(direction,3,1,"",0);
        divider(body);
        TextView toggle=label("Fields",16);
        body.addView(toggle);
        LinearLayout checks=new LinearLayout(context);
        checks.setOrientation(LinearLayout.VERTICAL);
        body.addView(checks);
        toggle.setText("Fields  \u25B4");
        toggle.setOnClickListener(v -> {
            boolean expand = checks.getVisibility() != View.VISIBLE;
            checks.setVisibility(expand ? View.VISIBLE : View.GONE);
            toggle.setText(expand ? "Fields  \u25B4" : "Fields  \u25BE");
        });
        for(int i=0;i<3;i++) {
            LinearLayout line=row(checks);
            for(int k=i*3;k<i*3+3;k++) {
                int field=1<<k;
                CheckBox box=new CheckBox(context);
                box.setText(FIELDS[k]);
                box.setTextSize(12);
                box.setTextColor(0xffefefef);
                box.setMinHeight(dp(44));
                box.setChecked(has(field));
                box.setOnCheckedChangeListener((v,on)->fields=on ? fields|field : fields&~field);
                line.addView(box,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
            }
        }
        for(Runnable render:renderers) render.run();
        ScrollView scroll=new ScrollView(context);
        scroll.addView(body);
        AlertDialog dialog=new AlertDialog.Builder(context).setView(scroll)
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton("Done",(d,w)->{save();done.run();}).create();
        dialog.show();
        dialog.getButton(-1).setTextColor(DinoTheme.color(context));
        dialog.getButton(-2).setTextColor(0xffeeeeee);
        return dialog;
    }
}
