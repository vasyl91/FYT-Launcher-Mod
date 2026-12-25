package com.android.launcher66;

import android.content.*;
import android.content.pm.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.*;
import androidx.recyclerview.widget.GridLayoutManager;
import com.android.launcher66.settings.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.xmlpull.v1.XmlPullParser;

/**
 * An edit session belongs to one workspace item, or to one app of the drawer. Only Done publishes its revision, and
 * "Default" once the user has confirmed it.
 *
 * <p>"Default" (the owner, 2026-12-19: at the bottom-left, not next to Done) takes back what was saved here: after a
 * dialog that says what it does, the item's name and picture keys and the file of its picture are removed, its views
 * show the app's own name and the launcher's icon theme again, and the editor closes. It leaves no key behind, so the
 * item is as if it had never been edited; with nothing saved the button is off.
 *
 * <p>A shortcut's style is stored under its id ({@code shortcut_style_<id>_}); an app of the drawer has no id, so its
 * style is stored under its component ({@code drawer_style_<package>/<class>_}, the owner, 2026-12-14: "Edit
 * shortcut" in the drawer's menu too). The drawer's style is the drawer's only: the app's shortcuts on the home
 * screen keep their own.
 *
 * <p>The rule (StrictMode, which stays silent in release builds too): nothing here touches a file or loads an icon
 * through the PackageManager on the main thread. The pictures are written, read and deleted on {@link #io}, the
 * icons of other apps are loaded there too (on Samsung, loadIcon() opens a class loader, a disk read: A55 log of
 * 2026-12-14), and the preferences are saved with apply(). The home screen binds an edited shortcut on the main
 * thread: its picture was read before by {@link #preload(Context)} on the model's loader thread.
 */
public final class ShortcutEditor extends AppCompatActivity {
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    /**
     * The pictures by file name. Sized by bytes, an eighth of the heap at most, so that the pictures of a whole home
     * screen stay: a picture that is not here is not read on the main thread (see {@link #image}).
     */
    private static final android.util.LruCache<String,Bitmap> images=new android.util.LruCache<String,Bitmap>(
            (int) Math.min(Integer.MAX_VALUE, Runtime.getRuntime().maxMemory() / 8)) {
        @Override protected int sizeOf(String name, Bitmap picture) { return picture.getByteCount(); }
    };
    private String item, mode, draftLabel, draftPath;
    private ComponentName component;
    private Uri pendingImport;
    static void removeStyle(Context c,long id) {
        removeStyle(c,key(id));
    }
    /** Removes the saved name and picture under {@code prefix}, and the picture's file (on {@link #io}). */
    private static void removeStyle(Context c,String prefix) {
        SharedPreferences p=HomePrefs.of(c);
        String old=p.getString(prefix+"mode","");
        p.edit().remove(prefix+"label").remove(prefix+"mode").apply();
        if (old.startsWith("icon-")) deleteLater(c, old);
    }
    static void open(Launcher c,ShortcutInfo info) {
        ComponentName target=info.intent==null?null:info.intent.getComponent();
        if(target==null){PopupOperations.unavailable(c);return;}
        c.startActivity(new Intent(c,ShortcutEditor.class).putExtra("id",info.id)
                .putExtra("component",target).putExtra("title",info.title));
    }
    /** "Edit shortcut" for an app of the drawer. */
    static void open(Launcher c,AppInfo info) {
        if(info.componentName==null){PopupOperations.unavailable(c);return;}
        c.startActivity(new Intent(c,ShortcutEditor.class).putExtra("app",true)
                .putExtra("component",info.componentName).putExtra("title",info.title));
    }
    /** Snapshot only explicit overrides. A normal app gets the current Home style. */
    static void copyToHome(SharedPreferences prefs, SharedPreferences.Editor edit, ComponentName app, long id) {
        String from = key(app), to = key(id);
        if (prefs.contains(from + "label")) edit.putString(to + "label", prefs.getString(from + "label", ""));
        if (prefs.contains(from + "mode")) edit.putString(to + "mode", prefs.getString(from + "mode", ""));
    }

    private static String key(long id){return "shortcut_style_"+id+"_";}
    static String key(ComponentName app){return "drawer_style_"+app.flattenToShortString()+"_";}
    /** The drawer's name of the app: the one saved in "Edit shortcut", else its own. */
    static CharSequence label(Context c,AppInfo info) {
        CharSequence own=info.title==null?"":info.title;
        if(info.componentName==null) return own;
        return HomePrefs.of(c).getString(key(info.componentName)+"label",own.toString());
    }
    /**
     * The drawer's picture of the app. "Original icon" is the picture the drawer has (the icon cache's, without the
     * icon theme), so the drawer asks the PackageManager for nothing on the main thread.
     */
    static Drawable drawable(Context c,AppInfo info,Drawable fallback) {
        String mode=info.componentName==null?"":HomePrefs.of(c).getString(key(info.componentName)+"mode","");
        Drawable result=null;
        boolean legacy=true;
        if ("original".equals(mode)) {
            chosen(c, IconTarget.DRAWER, "the drawer's " + info.componentName.flattenToShortString(), mode);
            if (IconThemes.missing(fallback)) return IconThemes.forView(c, info.componentName, fallback, IconTarget.DRAWER, true);
            result = fallback;
            legacy = IconThemes.cachedLegacy(info.componentName);
            if (SettingsIcon.is(info.componentName)) {
                result = IconThemes.settingsIcon(c, info.componentName, fallback, IconTarget.DRAWER);
                result.setBounds(IconThemes.iconBounds(c, fallback, false));
                return result;
            }
        }
        else if (mode.startsWith("icon-")) {
            chosen(c, IconTarget.DRAWER, "the drawer's " + info.componentName.flattenToShortString(), mode);
            return savedIcon(c, mode, info.componentName, fallback, IconTarget.DRAWER);
        }
        if(result==null) return IconThemes.forView(c,info.componentName,fallback,IconTarget.DRAWER,false,IconColors.ofMode(mode));
        return inShape(c,result,legacy,fallback,IconTarget.DRAWER);
    }
    /**
     * An edited picture in the chosen icon shape, as the other icons are (the owner, 2026-12-14: "the icon shape is not
     * applied after they are changed"), at the size of the icon it replaces.
     */
    private static Drawable inShape(Context c,Drawable picture,boolean legacy,Drawable fallback,IconTarget target) {
        Drawable shaped=IconThemes.shaped(c,picture,legacy,target);
        if (fallback == null || fallback.getBounds().isEmpty()) Utilities.resizeIconDrawable(shaped);
        else shaped.setBounds(fallback.getBounds());
        return shaped;
    }
    static CharSequence label(Context c,ShortcutInfo info) {
        return HomePrefs.of(c).getString(key(info.id)+"label",info.title==null?"":info.title.toString());
    }
    static Drawable drawable(Context c,ShortcutInfo info,Drawable fallback) {
        String mode=HomePrefs.of(c).getString(key(info.id)+"mode","");
        ComponentName component=info.intent==null?null:info.intent.getComponent();
        String item = "home item " + info.id + (component == null ? "" : " (" + component.flattenToShortString() + ")");
        if ("original".equals(mode) && component != null) {
            chosen(c, IconTarget.HOME, item, mode);
            return IconThemes.forView(c, component, fallback, IconTarget.HOME, true);
        }
        if (mode.startsWith("icon-")) {
            chosen(c, IconTarget.HOME, item, mode);
            return savedIcon(c, mode, component, fallback, IconTarget.HOME);
        }
        if (component == null) {
            // Only what kind of item it is: the intent's data can be private
            IconThemes.missForItem(c, IconTarget.HOME, item, IconPackMisses.Reason.NO_COMPONENT, info.intent == null
                    ? "no intent" : "action " + info.intent.getAction() + ", package " + info.intent.getPackage());
        }
        return IconThemes.forView(c, component, fallback, IconTarget.HOME, false, IconColors.ofMode(mode));
    }

    /** Logs once that the user chose this item's picture, so no pack picture is shown (IconPackMisses). */
    private static void chosen(Context c, IconTarget target, String item, String mode) {
        IconThemes.missForItem(c, target, item, IconPackMisses.Reason.CHOSEN_BY_USER,
                "original".equals(mode) ? "the original icon" : "a picture of the user's own");
    }

    private static Drawable savedIcon(Context c, String name, ComponentName component, Drawable fallback,
                                      IconTarget target) {
        Bitmap cached = images.get(name);
        boolean legacy = LegacyIcons.savedLegacy(name);
        if (cached != null) return inShape(c, new BitmapDrawable(c.getResources(), cached), legacy, fallback, target);
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Drawable saved = image(c, name);
            return saved != null ? inShape(c, saved, legacy, fallback, target)
                    : IconThemes.resolve(c, component, fallback, target);
        }
        Context app = c.getApplicationContext();
        DrawableWrapper pending = IconThemes.pending(IconThemes.iconBounds(c, fallback, IconThemes.missing(fallback)));
        io.execute(() -> {
            Drawable saved = image(app, name);
            new android.os.Handler(Looper.getMainLooper()).post(() -> pending.setDrawable(
                    saved != null ? IconThemes.shaped(app, saved, legacy, target)
                            : IconThemes.forView(app, component, fallback, target)));
        });
        return pending;
    }

    /** Worker only. Recheck the cache because another bind may have loaded the same file. */
    private static Drawable image(Context c,String name) {
        Bitmap b=images.get(name);
        if (b == null) b = decode(c, name);
        return b==null?null:new BitmapDrawable(c.getResources(),b);
    }
    /** Reads one picture into memory. Never on the main thread. */
    private static Bitmap decode(Context c,String name) {
        Bitmap b=BitmapFactory.decodeFile(new File(c.getFilesDir(),name).toString());
        if(b!=null) images.put(name,b);
        return b;
    }
    /**
     * Reads the pictures of all edited shortcuts that are not in memory yet. The model's loader thread calls it before
     * it binds the workspace, so that binding reads no file.
     */
    static void preload(Context c) {
        for (Map.Entry<String,?> entry : HomePrefs.of(c).getAll().entrySet()) {
            Object name = entry.getValue();
            if ((entry.getKey().startsWith("shortcut_style_") || entry.getKey().startsWith("drawer_style_"))
                    && entry.getKey().endsWith("_mode")
                    && name instanceof String && ((String) name).startsWith("icon-") && images.get((String) name) == null) {
                decode(c, (String) name);
            }
        }
    }
    /** The app's own icon. Never on the main thread: PackageManager loads it (a disk read on Samsung). */
    private static Drawable original(Context c,ComponentName component) {
        PackageManager pm=c.getPackageManager();
        try{return pm.getActivityIcon(component);}catch(Exception e){return pm.getDefaultActivityIcon();}
    }
    /**
     * The reference phone's proportions away from FYT units; a FYT unit keeps its own density, as its settings do
     * (ScreenScale: at the phone's proportions the editor came out twice as large on the 7862).
     */
    @Override protected void attachBaseContext(Context base) {
        Configuration config = ScreenScale.shortcutConfiguration(base.getResources());
        super.attachBaseContext(config == null ? base : base.createConfigurationContext(config));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        component=getIntent().getParcelableExtra("component");
        if(component==null){finish();return;}
        item=getIntent().getBooleanExtra("app",false)?key(component):key(getIntent().getLongExtra("id",-1));
        // The application's context: this activity's own one is new (attachBaseContext), and its first preference
        // read checks the data folder on disk (StrictMode, A55 log of 2026-12-14)
        SharedPreferences p=HomePrefs.of(getApplicationContext());
        draftLabel=state==null?p.getString(item+"label",String.valueOf(getIntent().getCharSequenceExtra("title"))):state.getString("label");
        mode=state==null?p.getString(item+"mode",""):state.getString("mode","");
        draftPath=state==null?null:state.getString("draft");
        if(state==null) navigate("edit",null);
        else if (state.getString("import")!=null) importImage(Uri.parse(state.getString("import")));
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);if(pendingImport!=null) state.putString("import",pendingImport.toString());
        state.putString("label",draftLabel);state.putString("mode",mode);state.putString("draft",draftPath);
    }
    private void navigate(String page,String pack) {
        Page f=new Page();Bundle args=new Bundle();args.putString("page",page);args.putString("pack",pack);f.setArguments(args);
        androidx.fragment.app.FragmentTransaction txn=getSupportFragmentManager().beginTransaction().replace(android.R.id.content,f);
        if(!"edit".equals(page)) txn.addToBackStack(page);
        txn.commit();
    }
    private void returnToEdit() {
        getSupportFragmentManager().popBackStackImmediate(null,androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE);
        Page page=(Page)getSupportFragmentManager().findFragmentById(android.R.id.content);
        if(page!=null) page.updateDraft();
    }
    /** Runs work for the home screen on {@link #io}, after the pictures written before it (ShortcutRestyle). */
    static void later(Runnable work){io.execute(work);}
    /** Deletes a picture's file on {@link #io}: getFilesDir() alone checks the disk. */
    private static void deleteLater(Context c,String name){
        Context app=c.getApplicationContext();
        // Saved PNGs are immutable, with a new UUID on every edit. A copied
        // shortcut owns its own settings and may still reference the old file.
        io.execute(() -> {
            if (!HomePrefs.of(app).getAll().containsValue(name)) {
                images.remove(name);
                new File(app.getFilesDir(), name).delete();
            }
        });
    }
    private void discardDraft(){
        if(draftPath!=null){images.remove(draftPath);deleteLater(this,draftPath);draftPath=null;}
    }
    private void select(String type){discardDraft();mode=type;returnToEdit();}
    /**
     * The picture is written on {@link #io}; once it is there it becomes the draft. Its name says whether it was made
     * from an adaptive icon: a legacy picture takes the icon shape only with "Reshape legacy icons" (LegacyIcons).
     */
    private void selectBitmap(Bitmap bitmap,boolean fromAdaptive) {
        if(bitmap==null){PopupOperations.unavailable(this);return;}
        String next=LegacyIcons.savedName(UUID.randomUUID().toString(),fromAdaptive);
        Context app=getApplicationContext();
        io.execute(()->{
            File file=new File(app.getFilesDir(),next);
            boolean written;
            try(FileOutputStream out=new FileOutputStream(file)) {
                written=bitmap.compress(Bitmap.CompressFormat.PNG,100,out);
            } catch(IOException e){written=false;}
            if(!written) file.delete();
            boolean ok=written;
            runOnUiThread(()->{
                // An editor that is gone (closed, or made again for a turn) keeps no draft: its file goes
                if(isFinishing()||isDestroyed()){if(ok) deleteLater(app,next);return;}
                if(!ok){PopupOperations.unavailable(this);return;}
                discardDraft();draftPath=next;mode=next;images.put(next,bitmap);returnToEdit();
            });
        });
    }
    private void selectDrawable(Drawable d) {
        if(d==null){PopupOperations.unavailable(this);return;}
        boolean adaptive=d instanceof AdaptiveIconDrawable;
        // A copy: the drawable may also be a row's icon on the screen, and its bounds are changed below
        Drawable.ConstantState shared=d.getConstantState();
        if(shared!=null) d=shared.newDrawable().mutate();
        int size=256,w=Math.max(1,d.getIntrinsicWidth()),h=Math.max(1,d.getIntrinsicHeight());
        float factor=size/(float)Math.max(w,h);
        Bitmap b=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        int x=Math.round((size-w*factor)/2),y=Math.round((size-h*factor)/2);
        d.setBounds(x,y,size-x,size-y);d.draw(new Canvas(b));selectBitmap(b,adaptive);
    }
    private void save() {
        // apply(), not commit(): commit() writes the file on the main thread (StrictMode, A55 log of 2026-12-14)
        SharedPreferences p=HomePrefs.of(getApplicationContext());String old=p.getString(item+"mode","");
        p.edit().putString(item+"mode",mode).putString(item+"label",draftLabel).apply();
        draftPath=null;
        if(old.startsWith("icon-")&&!old.equals(mode)) deleteLater(this,old);
        // Only this shortcut's views show the new name and picture (ShortcutRestyle). Reloading the model made every
        // icon of the home screen again, and the owner saw them all blink (2026-12-14); recreate() before it made a
        // whole new activity, which on the A55 went through a kept window and crashed.
        if(getIntent().getBooleanExtra("app",false)) ShortcutRestyle.applyToDrawer(Launcher.getLauncher(),component);
        else ShortcutRestyle.apply(Launcher.getLauncher(),getIntent().getLongExtra("id",-1));
        finish();
    }
    /** Whether this item has a name or a picture saved here, which "Default" would take back. */
    boolean hasSavedStyle() {
        SharedPreferences p=HomePrefs.of(getApplicationContext());
        return p.contains(item+"label")||p.contains(item+"mode");
    }
    private androidx.appcompat.app.AlertDialog defaultDialog;
    /** "Default": first a dialog that says what it does; nothing changes until the user confirms. */
    void confirmDefault() {
        if(!hasSavedStyle()||(defaultDialog!=null&&defaultDialog.isShowing())) return;
        defaultDialog=SettingsDialogs.builder(this)
                .setTitle(R.string.shortcut_default)
                .setMessage(R.string.shortcut_default_message)
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(R.string.bar_order_reset_confirm,(dialog,which)->resetToDefault())
                .show();
    }
    /** Takes back the saved name and picture (preferences with apply(), the file on {@link #io}), shows it, closes. */
    private void resetToDefault() {
        discardDraft();
        removeStyle(getApplicationContext(),item);
        if(getIntent().getBooleanExtra("app",false)) ShortcutRestyle.applyToDrawer(Launcher.getLauncher(),component);
        else ShortcutRestyle.apply(Launcher.getLauncher(),getIntent().getLongExtra("id",-1));
        finish();
    }
    @Override protected void onDestroy(){
        if(defaultDialog!=null&&defaultDialog.isShowing()) defaultDialog.dismiss();
        if(isFinishing()) discardDraft();
        super.onDestroy();
    }

    @Override public boolean onSupportNavigateUp(){getOnBackPressedDispatcher().onBackPressed();return true;}
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=88||result!=RESULT_OK||data==null||data.getData()==null)return;
        importImage(data.getData());
    }
    private void importImage(Uri uri) {
        pendingImport=uri;
        io.execute(()->{
            Bitmap bitmap=null;
            try {
                BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
                try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
                if (!Arrays.asList("image/png","image/jpeg","image/webp").contains(o.outMimeType) || o.outWidth<1 || o.outHeight<1)
                    throw new IOException("Unsupported image");
                o.inJustDecodeBounds=false;o.inSampleSize=1;
                while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>512) o.inSampleSize*=2;
                try(InputStream in=getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in,null,o);}
            } catch(Exception ignored) {}
            Bitmap resultBitmap=bitmap;
            runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()) {pendingImport=null;selectBitmap(resultBitmap,false);}});
        });
    }
    public static final class Page extends PreferenceFragmentCompat implements IconColorPicker.Page {
        private ShortcutEditor host;
        private String page,pack;
        private Preference icon;
        private String filter="";
        private int generation;
        private final List<Preference> entries=new ArrayList<>();
        private int screenId(){return ("shortcut:"+page+":"+pack).hashCode();}
        @Override public void onCreatePreferences(Bundle state,String key) {
            if (state!=null) filter=state.getString("filter","");
            host=(ShortcutEditor)requireActivity();page=requireArguments().getString("page");pack=requireArguments().getString("pack");
            setPreferenceScreen(getPreferenceManager().createPreferenceScreen(host));
            if(host.component==null) host.component=host.getIntent().getParcelableExtra("component");
            switch(page) {
                case "edit":
                    icon=row(R.string.select_theme,()->host.navigate("sources",null));
                    Preference name=new Preference(host) {
                        @Override public void onBindViewHolder(PreferenceViewHolder holder) {
                            super.onBindViewHolder(holder);
                            EditText label = (EditText) holder.findViewById(R.id.shortcut_name);
                            android.text.TextWatcher previous=(android.text.TextWatcher)label.getTag();
                            if(previous!=null) label.removeTextChangedListener(previous);
                            if (!android.text.TextUtils.equals(label.getText(), host.draftLabel)) {
                                label.setText(host.draftLabel);
                            }
                            android.text.TextWatcher watcher=new android.text.TextWatcher() {
                                public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
                                public void onTextChanged(CharSequence s,int start,int before,int count) {host.draftLabel=s.toString();}
                                public void afterTextChanged(android.text.Editable s) {}
                            };
                            label.addTextChangedListener(watcher);label.setTag(watcher);
                        }
                    };
                    name.setLayoutResource(R.layout.shortcut_name_field);name.setSelectable(false);
                    getPreferenceScreen().addPreference(name);
                    // The section starts where the name above does: no room kept for an icon (the owner, 2026-12-14)
                    PreferenceCategory badges=new PreferenceCategory(host);badges.setTitle(R.string.notification_badges);
                    badges.setIconSpaceReserved(false);getPreferenceScreen().addPreference(badges);
                    Preference link=new Preference(host);link.setTitle(R.string.app_notifications_link);
                    link.setIconSpaceReserved(false);badges.addPreference(link);
                    link.setOnPreferenceClickListener(p->{start(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE,host.component.getPackageName()));return true;});
                    getPreferenceScreen().addPreference(doneButton());updateDraft();break;
                case "sources":
                    heading(getText(R.string.common_icons));
                    Preference original=row(R.string.original_icon,()->host.select("original"));
                    int token=++generation;
                    Context c=host;ComponentName app=host.component;
                    io.execute(()->{
                        Drawable loaded=ShortcutEditor.original(c,app);
                        host.runOnUiThread(()->{if(live(token)) original.setIcon(loaded);});
                    });
                    row(R.string.inherit_icon,()->host.select(""));
                    ownColors();
                    row(R.string.builtin_icons,()->host.navigate("builtin",null));
                    row(R.string.gallery_apps,()->host.navigate("gallery",null));
                    row(R.string.installed_packs,()->host.navigate("packs",null));
                    row(R.string.themed_icons,()->host.navigate("mono",null));
                    row(R.string.more_packs,()->start(IconThemes.market()));break;
                case "gallery": gallery();break;
                case "builtin": case "packs": case "pack": break;
                case "mono": mono();break;
            }
        }
        private IconTarget target() {
            return host.getIntent().getBooleanExtra("app",false) ? IconTarget.DRAWER : IconTarget.HOME;
        }
        /**
         * "Custom colors" (the owner, 2026-12-25): this one icon in a pair of its own, whatever the icon theme is. The pair
         * is saved and not a picture, so the icon follows the icon shape and the pack as before. Off for an icon that
         * cannot be made in two colours, such as a clock that ticks.
         */
        private void ownColors() {
            Preference row=row(R.string.icon_style_custom_colors,()->{
                if (getChildFragmentManager().findFragmentByTag(IconColorPicker.TAG)==null)
                    IconColorPicker.create(host.component.flattenToShortString(),pair())
                            .show(getChildFragmentManager(),IconColorPicker.TAG);
            });
            row.setKey("own_colors");
            row.setEnabled(false);
            withColors(pair(),picture->{
                row.setEnabled(picture!=null);
                if(picture!=null) row.setIcon(IconStyle.liveSample(picture,target().shape(HomePrefs.of(host.getApplicationContext()))));
            });
        }
        /** The pair this icon has, or the one to begin with. */
        private IconColors pair() {
            IconColors own=IconColors.ofMode(host.mode);
            Context app=host.getApplicationContext();
            return own!=null ? own : target().missingColors(app,HomePrefs.of(app));
        }
        /** This icon in two colours, made on {@link #io}; null when it cannot be. */
        private void withColors(IconColors colors,java.util.function.Consumer<Drawable> then) {
            Context c=host;ComponentName app=host.component;IconTarget target=target();
            io.execute(()->{
                Drawable picture=IconThemes.colored(c,app,target,colors);
                host.runOnUiThread(()->{if(isAdded()) then.accept(picture);});
            });
        }
        @Override public void bindIconSamples(IconColorPicker picker) {
            withColors(pair(),picture->{
                if(picture!=null&&picker.getView()!=null)
                    picker.showSamples(List.of(picture),target().shape(HomePrefs.of(host.getApplicationContext())));
            });
        }
        @Override public void saveIconColors(String id,IconColors colors) {
            // After the picker has closed: the way back takes this page away, and the picker with it
            new android.os.Handler(Looper.getMainLooper()).post(()->{
                if(isAdded()&&!host.getSupportFragmentManager().isStateSaved()) host.select(colors.mode());
            });
        }
        /** The themed (monochrome) icon, made from the app's icon on {@link #io}. */
        private void mono(){
            int token=++generation;
            Context c=host;ComponentName app=host.component;
            io.execute(()->{
                Drawable mono=IconThemes.monochrome(c,ShortcutEditor.original(c,app));
                host.runOnUiThread(()->{
                    if(!live(token)) return;
                    if (mono!=null) row(R.string.themed_icons,()->host.selectDrawable(mono)).setIcon(mono);
                    else row(R.string.empty_icon_list,()->{}).setSelectable(false);
                });
            });
        }
        /** The draft's icon, read on {@link #io} (a picture's file, or the app's icon through PackageManager). */
        void updateDraft(){
            if(icon==null)return;
            int token=++generation;
            Context c=host;String mode=host.mode;ComponentName app=host.component;
            IconTarget target = target();
            IconColors own = IconColors.ofMode(mode);
            io.execute(()->{
                boolean saved=mode!=null && mode.startsWith("icon-");
                Drawable d=saved?image(c,mode):ShortcutEditor.original(c,app);
                // The draft as the home screen will show it: in the icon shape too
                if("".equals(mode)||own!=null)d=IconThemes.resolve(c,app,d,target,own);
                else if(SettingsIcon.is(app)&&!saved)d=IconThemes.settingsIcon(c,app,d,target);
                else if(d!=null)d=IconThemes.shaped(c,d,saved?LegacyIcons.savedLegacy(mode):!(d instanceof AdaptiveIconDrawable),target);
                Drawable shown=d;
                host.runOnUiThread(()->{if(live(token)&&icon!=null) icon.setIcon(shown);});
            });
        }
        private Preference row(int title,Runnable run){return row(getString(title),run);}
        private Preference row(CharSequence title,Runnable run){
            Preference p=new Preference(host);p.setTitle(title);getPreferenceScreen().addPreference(p);
            p.setOnPreferenceClickListener(v->{run.run();return true;});return p;
        }
        private void start(Intent intent){try{startActivity(intent);}catch(RuntimeException e){PopupOperations.unavailable(host);}}
        /** The apps that give a picture, found and their icons loaded on {@link #io}; the tiles are added after. */
        private void gallery(){
            int token=++generation;
            PackageManager pm=host.getPackageManager();
            io.execute(()->{
                List<CharSequence> names=new ArrayList<>();List<String> packages=new ArrayList<>();
                List<ResolveInfo> infos=new ArrayList<>();List<Intent> intents=new ArrayList<>();
                Intent pick=new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
                for(ResolveInfo info:pm.queryIntentActivities(pick,0)){
                    ComponentName id=new ComponentName(info.activityInfo.packageName,info.activityInfo.name);
                    names.add(info.loadLabel(pm));packages.add(info.activityInfo.packageName);infos.add(info);
                    intents.add(new Intent(pick).setComponent(id));
                }
                Intent files=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
                ResolveInfo handler=pm.resolveActivity(files,0);
                if(handler!=null&&handler.activityInfo!=null){
                    names.add(handler.loadLabel(pm));packages.add(handler.activityInfo.packageName);infos.add(handler);
                    intents.add(files);
                }
                // One tile for each app: Files answers both intents (PictureSources)
                List<Integer> kept=PictureSources.distinct(packages,names);
                List<Drawable> logos=new ArrayList<>();
                for(int i:kept) logos.add(infos.get(i).loadIcon(pm));
                host.runOnUiThread(()->{
                    if(!live(token)) return;
                    for(int k=0;k<kept.size();k++){int i=kept.get(k);galleryTile(names.get(i),logos.get(k),intents.get(i));}
                });
            });
        }
        private void galleryTile(CharSequence name,Drawable logo,Intent intent) {
            Preference tile=new Preference(host) {
                @Override public void onBindViewHolder(PreferenceViewHolder holder) {
                    super.onBindViewHolder(holder);
                    ImageView background=(ImageView)holder.findViewById(R.id.source_logo);
                    Drawable.ConstantState state=logo.getConstantState();
                    if(state!=null) background.setImageDrawable(state.newDrawable(host.getResources()));
                }
            };
            tile.setTitle(name);tile.setIcon(logo);tile.setLayoutResource(R.layout.shortcut_gallery_tile);
            tile.setOnPreferenceClickListener(p->{pick(intent);return true;});
            getPreferenceScreen().addPreference(tile);
        }
        private void pick(Intent intent){
            intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/png","image/jpeg","image/webp"});try{host.startActivityForResult(intent,88);}catch(RuntimeException e){PopupOperations.unavailable(host);}}
        private boolean current(int token) { return isAdded() && getView()!=null && generation==token; }
        /** Whether work started with this token still belongs to this screen (its list may not be made yet). */
        private boolean live(int token) { return isAdded() && generation==token; }

        /** The icons loaded for the rows of {@link IconRow}, by activity; the main thread only. */
        private final android.util.LruCache<String,Drawable> icons=new android.util.LruCache<>(96);
        private final Set<String> loading=new HashSet<>();

        /**
         * A row with an app's icon. The icon is loaded on {@link #io} when the row is shown, and set on its view if the
         * view still shows this row: loadIcon() on the main thread read the disk on the A55 (StrictMode, 2026-12-14).
         */
        private final class IconRow extends Preference {
            private final java.util.function.Supplier<Drawable> load;
            private final String id;
            private ImageView shown;
            IconRow(ResolveInfo info,PackageManager pm){
                this(info.activityInfo.packageName+"/"+info.activityInfo.name, () -> info.loadIcon(pm));
            }
            IconRow(String id, java.util.function.Supplier<Drawable> load) {
                super(host);
                this.id = id;
                this.load = load;
                setIcon(android.R.drawable.sym_def_app_icon);
            }
            private Drawable picture() {
                try { return load.get(); }
                catch (RuntimeException removedOrInvalid) { return null; }
            }
            @Override public void onBindViewHolder(PreferenceViewHolder holder) {
                super.onBindViewHolder(holder);
                shown=(ImageView)holder.findViewById(android.R.id.icon);
                if(shown==null) return;
                shown.setTag(this);
                Drawable known=icons.get(id);
                if(known!=null){shown.setImageDrawable(known);return;}
                if(!loading.add(id)) return;
                int token=generation;
                io.execute(()->{
                    Drawable loaded=picture();
                    host.runOnUiThread(()->{
                        loading.remove(id);
                        if(loaded==null||token!=generation) return;
                        icons.put(id,loaded);
                        if(shown!=null&&shown.getTag()==this) shown.setImageDrawable(loaded);
                    });
                });
            }
            /** The app's icon becomes the shortcut's picture; loaded on {@link #io} if it is not in memory. */
            void choose(){
                Drawable known=icons.get(id);
                if(known!=null){host.selectDrawable(known);return;}
                int token = generation;
                io.execute(()->{
                    Drawable loaded=picture();
                    host.runOnUiThread(()->{if(current(token) && !host.isFinishing() && !host.isDestroyed()) host.selectDrawable(loaded);});
                });
            }
        }

        private void collections() {
            Context c=host.getApplicationContext();
            PackageManager pm=c.getPackageManager();
            boolean apps="builtin".equals(page);
            int token=++generation;
            io.execute(()->{
                List<ResolveInfo> infos=apps ? pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER),0) : IconThemes.packs(c);
                infos.sort(new ResolveInfo.DisplayNameComparator(pm));
                List<CharSequence> labels=new ArrayList<>(infos.size());
                for (ResolveInfo info:infos) labels.add(info.loadLabel(pm));
                host.runOnUiThread(()->{
                    if (!current(token)) return;
                    getPreferenceScreen().removeAll();
                    if (apps) {
                        heading("Marshmallow");
                        for(int i=0;i<MarshmallowIcons.ICONS.length;i++) {
                            int id=MarshmallowIcons.ICONS[i];
                            Preference tile=row(MarshmallowIcons.NAMES[i],()->host.selectDrawable(host.getDrawable(id)));
                            tile.setLayoutResource(R.layout.shortcut_icon_tile);tile.setIcon(id);
                        }
                        heading(getText(R.string.app_icons_collection));
                    }
                    int at=0;
                    for (ResolveInfo info:infos) {
                        String pkg=info.activityInfo.packageName;
                        IconRow p=new IconRow(info,pm);
                        p.setTitle(labels.get(at++));
                        if (apps) p.setLayoutResource(R.layout.shortcut_icon_tile);
                        p.setOnPreferenceClickListener(v->{if(apps) p.choose();else host.navigate("pack",pkg);return true;});
                        getPreferenceScreen().addPreference(p);
                    }
                    if (!apps) {
                        if (infos.isEmpty()) row(R.string.empty_icon_list,()->{}).setSelectable(false);
                        row(R.string.more_packs,()->start(IconThemes.market()));
                    }
                    SettingsScroll.restore(this,screenId());
                });
            });
        }
        private void browsePack(){
            Context c=host.getApplicationContext();
            int token=++generation;
            io.execute(()->{
                try {
                    Resources r=c.getPackageManager().getResourcesForApplication(pack);
                    Map<String,String> catalogue=IconCatalogue.list(r,pack);
                    String mapped=IconCatalogue.mapped(c,pack,host.component);
                    Map<String,Integer> ids = new HashMap<>();
                    for (String name : catalogue.keySet()) {
                        int id = r.getIdentifier(name, "drawable", pack);
                        if (id != 0) ids.put(name, id);
                    }
                    if (mapped != null && !ids.containsKey(mapped)) {
                        int id = r.getIdentifier(mapped, "drawable", pack);
                        if (id != 0) ids.put(mapped, id);
                    }
                    host.runOnUiThread(()->{
                        if (!current(token)) return;
                        getPreferenceScreen().removeAll();entries.clear();
                        displayPack(r,catalogue,mapped,ids);
                        SettingsScroll.restore(this,screenId());
                    });
                } catch(Exception e) {host.runOnUiThread(()->{if(current(token)){getPreferenceScreen().removeAll();row(R.string.empty_icon_list,()->{}).setSelectable(false);}});}
            });
        }
        private Preference packRow(Resources resources, int id, String title) {
            IconRow row = new IconRow(pack + "/" + id + "/" + title, () -> resources.getDrawable(id, null));
            row.setTitle(title);
            row.setOnPreferenceClickListener(p -> { row.choose(); return true; });
            return row;
        }

        private void displayPack(Resources r,Map<String,String> catalogue,String mapped,Map<String,Integer> ids){
            EditTextPreference search=new EditTextPreference(host);search.setKey("pack_filter");search.setPersistent(false);
            search.setText(filter);search.setTitle(R.string.icon_search);getPreferenceScreen().addPreference(search);
            search.setOnPreferenceChangeListener((p,v)->{filter=v.toString().toLowerCase(Locale.ROOT);
                for(Preference entry:entries)entry.setVisible((entry.getTitle()+" "+entry.getSummary()).toLowerCase(Locale.ROOT).contains(filter));return true;});
            if (mapped != null && ids.containsKey(mapped)) {
                getPreferenceScreen().addPreference(packRow(r, ids.get(mapped), getString(R.string.suggested_icons) + " · " + mapped));
            }
            PreferenceCategory all = new PreferenceCategory(host);
            all.setTitle(R.string.all_icons);
            getPreferenceScreen().addPreference(all);
            for (Map.Entry<String,String> entry : catalogue.entrySet()) {
                String name = entry.getKey(), category = entry.getValue();
                Integer id = ids.get(name);
                if (id == null) continue;
                Preference row = packRow(r, id, name);
                row.setSummary(category);
                all.addPreference(row);
                entries.add(row);
                row.setVisible((name+" "+category).toLowerCase(Locale.ROOT).contains(filter));
            }
            if (entries.isEmpty()) row(R.string.empty_icon_list,()->{}).setSelectable(false);
        }
        /**
         * "Done" as a button at the end, filled with the accent of "Set global theme color" when it is bound, and
         * "Default" at the start in the accent's colour, on only while something is saved here.
         */
        private Preference doneButton() {
            Preference done=new Preference(host) {
                @Override public void onBindViewHolder(PreferenceViewHolder holder) {
                    super.onBindViewHolder(holder);
                    View button=holder.findViewById(R.id.shortcut_done);
                    button.setOnClickListener(v->host.save());
                    GradientDrawable fill=new GradientDrawable();
                    fill.setCornerRadius(20*getResources().getDisplayMetrics().density);
                    int accent = ThemeAccent.color(host);
                    fill.setColor(accent);
                    ((TextView) button).setTextColor(ThemeAccent.onButton(accent));
                    button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),fill,null));
                    TextView reset=(TextView)holder.findViewById(R.id.shortcut_default);
                    boolean saved=host.hasSavedStyle();
                    reset.setTextColor(accent);
                    reset.setEnabled(saved);
                    reset.setAlpha(saved?1f:0.38f);
                    reset.setOnClickListener(v->host.confirmDefault());
                }
            };
            done.setLayoutResource(R.layout.shortcut_done_button);done.setSelectable(false);
            return done;
        }
        private void heading(CharSequence name) {
            PreferenceCategory heading=new PreferenceCategory(host);heading.setTitle(name);
            getPreferenceScreen().addPreference(heading);
        }

        @Override public void onViewCreated(View v,Bundle state){
            super.onViewCreated(v,state);
            // The headings and the active field in the colour of "Set global theme color" (ShortcutEditorTheme)
            AccentPainter.attach(getListView());
            if("gallery".equals(page)||"builtin".equals(page)) {
                GridLayoutManager grid=new GridLayoutManager(host,"gallery".equals(page)?2:5);
                grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                    public int getSpanSize(int pos) {
                        if(pos<getPreferenceScreen().getPreferenceCount() && getPreferenceScreen().getPreference(pos) instanceof PreferenceCategory)
                            return grid.getSpanCount();
                        return 1;
                    }
                });
                getListView().setLayoutManager(grid);
            }
            if (!Arrays.asList("builtin","pack","packs").contains(page)) SettingsScroll.restore(this,screenId());
        }
        @Override public void onResume(){
            super.onResume();
            int title;
            switch(page){case "edit":title=R.string.action_edit;break;case "builtin":title=R.string.builtin_icons;break;
            case "gallery":title=R.string.gallery_apps;break;case "packs":case "pack":title=R.string.installed_packs;break;
            case "mono":title=R.string.themed_icons;break;default:title=R.string.select_theme;}
            if ("edit".equals(page)) {
                android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
                host.getWindow().setLayout(Math.min(Math.round(dm.widthPixels*.94f),Math.round(520*dm.density)),
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            } else host.getWindow().setLayout(-1,-1);
            host.setTitle(title);if(host.getSupportActionBar()!=null)host.getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            if("edit".equals(page))updateDraft();
            if("builtin".equals(page)||"packs".equals(page))collections();
            if("pack".equals(page))browsePack();
        }
        @Override public void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("filter",filter);}
        @Override public void onPause(){SettingsScroll.keep(this,screenId());super.onPause();}
    }
}
