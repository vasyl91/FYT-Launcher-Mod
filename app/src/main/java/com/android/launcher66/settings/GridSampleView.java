package com.android.launcher66.settings;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import androidx.preference.PreferenceManager;
import com.android.launcher66.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class GridSampleView extends View {
    private static final ExecutorService loader=Executors.newSingleThreadExecutor();
    /** The most icons the preview loads; see {@link #load()}. */
    private static final int MOST=64;
    /** Counts the requests of {@link #refresh()}; main thread only. */
    private int refreshes;
    private final SharedPreferences prefs;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final android.text.TextPaint caption = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final List<Drawable> icons=new ArrayList<>();
    private final List<String> names=new ArrayList<>();
    private final List<ComponentName> components=new ArrayList<>();
    private final List<Drawable> styled=new ArrayList<>();
    private boolean drawer,samples,loaded;
    /** Draws "Folders" in place of three icons; null on the other pages. */
    private FolderSample folder;
    private java.util.function.Consumer<List<Drawable>> iconsListener;

    /** A page "Folders": folders of the icons of the home screen or of the drawer, which {@code listener} gets as well. */
    void configureFolder(boolean drawer, java.util.function.Consumer<List<Drawable>> listener) {
        iconsListener = listener;
        if (folder == null) folder = new FolderSample(getContext(), prefs, drawer);
        else folder.refresh();
        configure(drawer, true);
    }

    private GridPreviewGeometry geometry;
    private AppSearchBar searchBar;
    private DrawerTabStrip tabStrip;
    private String tabKey;

    void setGeometry(GridPreviewGeometry geometry) {
        this.geometry = geometry;
        if (geometry != null && geometry.tabs != null) prepareDrawerHeader(geometry);
        invalidate();
    }

    void changed(String key) {
        if (folder != null) folder.refresh();
        if ((drawer ? IconTarget.DRAWER : IconTarget.HOME).owns(key)) refresh();
        else invalidate();
    }
    private Drawable horizontalBar, verticalBar;
    private Bitmap wallpaper;
    private int fallback=0xff263238;
    private final Point screen;

    public GridSampleView(Context c,AttributeSet attrs) {
        super(c,attrs);
        caption.setTypeface(Typeface.create("sans-serif-condensed", Typeface.NORMAL));
        caption.setTextAlign(Paint.Align.CENTER);
        prefs=PreferenceManager.getDefaultSharedPreferences(c);
        screen=HomeWallpaperSource.screenSize(c);
    }
    void configure(boolean drawer,boolean samples) {
        this.drawer=drawer;
        this.samples=samples;
        requestLayout();
        if (!loaded) {
            loaded=true;
            Launcher launcher = Launcher.getLauncher();
            if (!drawer && geometry != null && launcher != null && launcher.getWorkspace() != null) {
                int[] bars = geometry.bars;
                if (bars[1] + bars[3] > 0) horizontalBar = launcher.getWorkspace().previewBar(true);
                if (bars[0] + bars[2] > 0) verticalBar = launcher.getWorkspace().previewBar(false);
            }
            loader.execute(this::load);
        }
        refresh();
    }
    /**
     * The icons of the preview: every app of the drawer, in the drawer's alphabetical order, so a cell repeats an
     * icon only after all of them were shown (the owner, 2026-12-14: three icons repeated too often). The loaded
     * app list is a copy in memory; only without it (the launcher has not loaded yet) the package manager is asked.
     * At most {@link #MOST} icons, so a large drawer does not make the preview slow; a bigger grid repeats them.
     */
    private void load() {
        Context c=getContext().getApplicationContext();
        List<Drawable> pictures=new ArrayList<>(); List<String> labels=new ArrayList<>();
        List<ComponentName> ids=new ArrayList<>();
        List<AppInfo> apps=AllAppsList.snapshot();
        apps.sort((a,b)->String.valueOf(a.title).compareToIgnoreCase(String.valueOf(b.title)));
        for(AppInfo app:apps) {
            if(app.iconBitmap==null || app.iconBitmap.isRecycled()) continue;
            pictures.add(new android.graphics.drawable.BitmapDrawable(c.getResources(),app.iconBitmap));
            labels.add(String.valueOf(app.title));ids.add(app.componentName);
            if(pictures.size()==MOST) break;
        }
        PackageManager pm=c.getPackageManager();
        if(pictures.isEmpty()) {
            List<ResolveInfo> infos=pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);
            infos.sort(new ResolveInfo.DisplayNameComparator(pm));
            for(ResolveInfo info:infos) {
                Drawable picture=info.loadIcon(pm);
                if(picture==null) continue;
                pictures.add(picture);labels.add(info.loadLabel(pm).toString());ids.add(new ComponentName(info.activityInfo.packageName,info.activityInfo.name));
                if(pictures.size()==MOST) break;
            }
        }
        int[] fallbackIcons={android.R.drawable.ic_menu_preferences,android.R.drawable.ic_menu_camera,
                android.R.drawable.ic_menu_my_calendar};
        int[] labelsRes={R.string.device_settings,android.R.string.search_go,R.string.drawer_tab_main};
        while(pictures.size()<3) {
            int n=pictures.size();pictures.add(c.getDrawable(fallbackIcons[n]));labels.add(c.getString(labelsRes[n]));ids.add(null);
        }
        // The preview runs on its own thread, where an uncaught exception ends the whole launcher (CrashLogger);
        // a wallpaper the system cannot hand over is drawn as the plain background instead
        Bitmap wall;
        int bg;
        try {
            wall=HomeWallpaperSource.read(c,Math.min(800,screen.x),Math.min(600,screen.y));
            bg=wall == null ? HomeWallpaperSource.primaryColor(c) : 0xff263238;
        } catch (RuntimeException e) {
            android.util.Log.w("GridSampleView", "The wallpaper for the preview cannot be read: " + e);
            wall=null;
            bg=0xff263238;
        }
        final Bitmap shownWall=wall;
        final int shownBg=bg;
        post(()->{icons.addAll(pictures);names.addAll(labels);components.addAll(ids);wallpaper=shownWall;fallback=shownBg;refresh();});
    }
    /**
     * Applies the icon pack, the themed icons and the shape on the loader thread: with an icon pack every icon is a
     * resource lookup in another package, too much for the main thread with a whole drawer. Only the newest request
     * is shown; one that finishes after a newer one started is dropped.
     */
    void refresh() {
        final int generation=++refreshes;
        final Context c=getContext();
        int count = samples ? Math.min(folder != null ? FolderSample.ICONS : 3, icons.size()) : icons.size();
        final List<Drawable> sources=new ArrayList<>(icons.subList(0, count));
        final List<ComponentName> ids=new ArrayList<>(components.subList(0, count));
        invalidate();
        if(sources.isEmpty()) return;
        IconTarget target = drawer ? IconTarget.DRAWER : IconTarget.HOME;
        loader.execute(()->{
            List<Drawable> out=new ArrayList<>(sources.size());
            for(int i=0;i<sources.size();i++) out.add(IconThemes.resolve(c,ids.get(i),sources.get(i),target));
            post(()->{
                if(generation!=refreshes) return;
                styled.clear();styled.addAll(out);invalidate();
                if (iconsListener != null) iconsListener.accept(new ArrayList<>(out));
            });
        });
    }
    @Override protected void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        Point actual = HomeWallpaperSource.screenSize(getContext());
        screen.set(actual.x,actual.y);
        searchBar = null;
        tabKey = null;
        if (geometry != null && geometry.tabs != null) prepareDrawerHeader(geometry);
        if (folder != null) folder.refresh();
        requestLayout();
    }

    @Override protected void onMeasure(int ws,int hs) {
        int w=MeasureSpec.getSize(ws);
        float density=getResources().getDisplayMetrics().density;
        int h=samples ? Math.round(234*density) : Math.min(Math.round(780*density),Math.round(w*screen.y/(float)screen.x));
        setMeasuredDimension(w,resolveSize(h,hs));
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int width=screen.x,height=screen.y;
        if(samples) {
            int gap = getResources().getDimensionPixelSize(R.dimen.popup_gap);
            int save = c.save();
            c.translate(gap, gap);
            int stripWidth = Math.max(1, getWidth() - 2 * gap);
            int stripHeight = Math.max(1, getHeight() - 2 * gap);
            c.clipRect(0, 0, stripWidth, stripHeight);
            backdrop(c, stripWidth, stripHeight);
            if (folder != null) {
                folder.draw(c, stripWidth, stripHeight, styled, names);
                c.restoreToCount(save);
                return;
            }
            float slot = stripWidth / 3f;
            float density = getResources().getDisplayMetrics().density;
            float label = GridPreviewGeometry.labelSize(getContext().getApplicationContext().getResources(),
                    prefs, drawer);
            float size = 1.3f * Math.min(slot * .78f, 75 * density)
                    * prefs.getInt(drawer ? "drawer_icon_scale" : "home_icon_scale",100) / 100f;
            size = Math.min(size, Math.min(slot, Math.max(1, stripHeight - 2*label)));
            for (int i=0; i<3; i++) icon(c,i,(i+.5f)*slot,(stripHeight-label)*.5f,size,label,slot);
            c.restoreToCount(save);
            return;
        }
        if (geometry == null) return;
        float scale = Math.min(getWidth() / (float) width, getHeight() / (float) height);
        int save = c.save();
        c.translate((getWidth() - width * scale) / 2, (getHeight() - height * scale) / 2);
        c.scale(scale, scale);
        c.clipRect(0, 0, width, height);
        backdrop(c, width, height);
        GridPreviewGeometry grid = geometry;
        int[] bars = grid.bars;
        if (drawer) {
            drawDrawerHeader(c, grid, height);
        } else {
            if (bars[0] + bars[2] > 0) {
                int left = bars[0] > 0 ? 0 : width - bars[2];
                drawBar(c, verticalBar, left, bars[1], left + bars[0] + bars[2], height - bars[3], false);
            }
            if (bars[1] + bars[3] > 0) {
                int y = bars[1] > 0 ? 0 : height - bars[3];
                drawBar(c, horizontalBar, 0, y, width, y + bars[1] + bars[3], true);
            }
        }
        int left = grid.edges[0], right = width - grid.edges[2];
        int top = grid.top + grid.edges[1], bottom = height - grid.bottom - grid.edges[3];
        int start = bars[0] + grid.side, end = width - bars[2] - grid.side;
        paint.setColor(0x99000000);
        c.drawRect(start, grid.top + bars[1], end, top, paint);
        c.drawRect(start, bottom, end, height - grid.bottom - bars[3], paint);
        c.drawRect(start, top, left, bottom, paint);
        c.drawRect(right, top, end, bottom, paint);
        c.clipRect(left, top, right, bottom);
        float w = grid.cellWidth, h = grid.cellHeight;
        float[] middle = IconPlace.preview(prefs, drawer, w, h, grid.iconSize,
                drawer ? grid.header.labelGap() : 0, grid.label);
        for (int row = 0; row < grid.rows; row++) {
            for (int col = 0; col < grid.columns; col++) {
                float x = left + col * w, y = top + row * h;
                if (!drawer && grid.columns >= 2 && row == 0 && col < 2) {
                    if (col == 0) {
                        panel(c, x + 3, y + 3, x + w * 2 - 3, y + h - 3);
                        text(c, "10:24", x + w, y + h * .68f, Math.min(h * .48f, w * .65f), Color.WHITE);
                    }
                } else {
                    icon(c, styled.isEmpty() ? 0 : (row * grid.columns + col) % styled.size(), x + middle[0], y + middle[1],
                            grid.iconSize, grid.label, middle[2]);
                }
            }
        }
        c.restoreToCount(save);
    }

    // Draw the same views as the drawer at screen size. Detached views cannot take
    // focus or consume a touch in the settings list. Slider changes reuse their layout.
    private void prepareDrawerHeader(GridPreviewGeometry grid) {
        if (grid.search && searchBar == null) {
            searchBar = new AppSearchBar(SettingsActivity.withoutTextScale(getContext()));
            searchBar.setPadding(searchBar.getPaddingLeft(), searchBar.getPaddingTop(), searchBar.getPaddingRight(), 0);
            layoutHeader(searchBar, grid.header.gap() + grid.header.box());
        }
        if (!grid.tabs.hasStrip()) return;
        int accent = ThemeAccent.color(getContext());
        boolean main = prefs.getBoolean(Keys.DRAWER_OPEN_ON_MAIN, false);
        String key = grid.tabs.serialize() + "|" + grid.tabsAbove + "|" + main + "|" + accent;
        if (key.equals(tabKey)) return;
        tabKey = key;
        tabStrip = new DrawerTabStrip(SettingsActivity.withoutTextScale(getContext()));
        tabStrip.setBarOnTop(grid.tabsAbove);
        tabStrip.setAccent(accent);
        List<Integer> ids = grid.tabs.ids();
        List<String> labels = new ArrayList<>(ids.size());
        for (int id : ids) {
            labels.add(grid.tabs.nameOf(id, getContext().getString(R.string.drawer_tab_main),
                    getContext().getString(R.string.drawer_tab_default)));
        }
        tabStrip.setTabs(ids, labels, ids.indexOf(DrawerTabs.openingTab(ids, main)), false);
        layoutHeader(tabStrip, grid.stripHeight);
        tabStrip.showSelectionImmediately();
    }

    private void layoutHeader(View view, int height) {
        view.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        view.measure(MeasureSpec.makeMeasureSpec(screen.x, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        view.layout(0, 0, screen.x, height);
    }

    private void drawDrawerHeader(Canvas c, GridPreviewGeometry grid, int height) {
        c.drawColor(0x88000000);
        if (grid.search) searchBar.draw(c);
        if (!grid.tabs.hasStrip()) return;
        int save = c.save();
        int y = grid.tabsAbove ? grid.top - grid.header.gap() - grid.stripHeight
                : height - grid.stripHeight - grid.header.gap();
        c.translate(0, y);
        tabStrip.draw(c);
        c.restoreToCount(save);
    }

    private void drawBar(Canvas canvas, Drawable image, int l, int t, int r, int b, boolean horizontal) {
        if (image != null) {
            image.setBounds(l,t,r,b);
            image.draw(canvas);
            return;
        }
        panel(canvas,l,t,r,b);
        int size = Math.round(Math.min(r-l,b-t)*.65f);
        // A bar without its own picture shows the first few apps, as many as a short bar holds
        List<Drawable> barIcons = prefs.getBoolean(horizontal ? Keys.ICON_SHAPE_HORIZONTAL_BAR
                : Keys.ICON_SHAPE_VERTICAL_BAR, false) ? styled : icons;
        int count = Math.min(barIcons.size(), 5);
        for (int i=0;i<count;i++) {
            float frac = (i+.5f)/count;
            int x = Math.round(l+(r-l)*(horizontal ? frac : .5f))-size/2;
            int y = Math.round(t+(b-t)*(horizontal ? .5f : frac))-size/2;
            Drawable icon = barIcons.get(i);
            icon.setBounds(x,y,x+size,y+size);
            icon.draw(canvas);
        }
    }

    private void backdrop(Canvas c, int width, int height) {
        c.drawColor(fallback);
        if(wallpaper!=null) {
            float fit=Math.max(width/(float)wallpaper.getWidth(),height/(float)wallpaper.getHeight());
            float x=(width-wallpaper.getWidth()*fit)/2,y=(height-wallpaper.getHeight()*fit)/2;
            paint.setColor(Color.WHITE);c.drawBitmap(wallpaper,null,new RectF(x,y,width-x,height-y),paint);
        }
    }

    private void panel(Canvas c,float l,float t,float r,float b) {
        paint.setColor(0xbb282828); c.drawRoundRect(l,t,r,b,8,8,paint);
    }
    private void icon(Canvas c,int i,float x,float y,float size,float label,float slot) {
        if(i>=styled.size()) return;
        Drawable d=styled.get(i);
        d.setBounds(Math.round(x-size/2),Math.round(y-size/2),Math.round(x+size/2),Math.round(y+size/2));d.draw(c);
        if (label <= 0) return;
        caption.setTextSize(label);
        caption.setColor(prefs.getInt(drawer ? Keys.ALL_APPS_TEXT_COLOR : Keys.WORKSPACE_TEXT_COLOR, Color.WHITE));
        String name = android.text.TextUtils.ellipsize(names.get(i), caption, slot, android.text.TextUtils.TruncateAt.END).toString();
        c.drawText(name, x, y + size / 2 - caption.ascent(), caption);
    }
    private void text(Canvas c,String label,float x,float baseline,float size,int color) {
        paint.setColor(color);paint.setTextSize(size);paint.setTextAlign(Paint.Align.CENTER);c.drawText(label,x,baseline,paint);
    }
}
