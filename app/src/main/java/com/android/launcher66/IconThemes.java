package com.android.launcher66;

import android.content.*;
import android.content.pm.*;
import android.content.res.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Build;
import org.xmlpull.v1.XmlPullParser;
import java.util.*;

public final class IconThemes {
    private static final String[] ACTIONS={"org.adw.launcher.THEMES","com.novalauncher.THEME",
            "com.anddoes.launcher.THEME","com.teslacoilsw.launcher.THEME"};
    private static final android.util.LruCache<String,Map<String,String>> cache = new android.util.LruCache<>(6);
    private IconThemes() {}
    public static Intent market() { return new Intent(Intent.ACTION_VIEW,Uri.parse("market://search?q=icon%20pack")); }
    public static List<ResolveInfo> packs(Context c) {
        Map<String,ResolveInfo> packs=new LinkedHashMap<>();
        PackageManager pm=c.getPackageManager();
        for(String action:ACTIONS) for(ResolveInfo info:pm.queryIntentActivities(new Intent(action),0))
            packs.put(info.activityInfo.packageName,info);
        List<ResolveInfo> result=new ArrayList<>(packs.values());
        result.sort(new ResolveInfo.DisplayNameComparator(pm));
        return result;
    }
    private static Map<String,String> mappings(Context c,String pkg,Resources r) throws Exception {
        String key=pkg+":"+c.getPackageManager().getPackageInfo(pkg,0).lastUpdateTime;
        Map<String,String> result=cache.get(key);
        if(result!=null) return result;
        result=new HashMap<>();
        int xml=r.getIdentifier("appfilter","xml",pkg);
        if(xml!=0) try(XmlResourceParser p=r.getXml(xml)) {
            parseFilter(p,result);
        } else try(java.io.InputStream in=r.getAssets().open("appfilter.xml")) {
            XmlPullParser p=android.util.Xml.newPullParser(); p.setInput(in,"UTF-8"); parseFilter(p,result);
        }
        cache.put(key,result); return result;
    }
    static void invalidate(String pkg) {
        for (String key : cache.snapshot().keySet()) if (key.startsWith(pkg+":")) cache.remove(key);
    }

    /** Preview pictures from the same mappings used by the app drawer. Run on a worker. */
    public static List<Drawable> samples(Context c,String pkg) {
        List<Drawable> pictures=new ArrayList<>(3);
        if (MarshmallowIcons.PACK.equals(pkg)) {
            for (int i=0;i<3;i++) pictures.add(c.getDrawable(MarshmallowIcons.ICONS[i]));
        } else if (pkg.isEmpty()) {
            PackageManager pm=c.getPackageManager();
            for (ResolveInfo app:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)) {
                if ((app.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM)!=0) pictures.add(app.loadIcon(pm));
                if (pictures.size()==3) break;
            }
        } else try {
            Resources resources=c.getPackageManager().getResourcesForApplication(pkg);
            for (String name:IconCatalogue.list(resources,pkg).keySet()) {
                int id=resources.getIdentifier(name,"drawable",pkg);
                if (id!=0) pictures.add(resources.getDrawable(id,null));
                if (pictures.size()==3) break;
            }
        } catch (Exception ignored) {}
        return pictures;
    }

    /** Use actual monochrome layers where available. Other apps retain their normal icon. */
    public static List<Drawable> themedSamples(Context context) {
        List<Drawable> result = new ArrayList<>();
        PackageManager pm = context.getPackageManager();
        for (ResolveInfo app : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            Drawable mono = monochrome(context, app.loadIcon(pm));
            if (mono != null) result.add(mono);
            if (result.size() == 3) break;
        }
        if (result.isEmpty()) return samples(context, "");
        return result;
    }

    static Drawable monochrome(Context c, Drawable source) {
        if (Build.VERSION.SDK_INT < 33 || !(source instanceof AdaptiveIconDrawable)) return null;
        Drawable mono=((AdaptiveIconDrawable)source).getMonochrome();
        if (mono==null) return null;
        boolean night=(c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        int ink=c.getColor(night ? android.R.color.system_accent1_100 : android.R.color.system_accent1_700);
        int fill=c.getColor(night ? android.R.color.system_accent1_700 : android.R.color.system_accent1_100);
        mono=mono.mutate();
        mono.setTint(ink);
        return new AdaptiveIconDrawable(new ColorDrawable(fill),mono);
    }

    private static void parseFilter(XmlPullParser p,Map<String,String> result) throws Exception {
        while(p.next()!=XmlPullParser.END_DOCUMENT) {
            if(p.getEventType()!=XmlPullParser.START_TAG) continue;
            String name=p.getName(); String component=p.getAttributeValue(null,"component");
            String icon=p.getAttributeValue(null,"calendar".equals(name) ? "prefix" : "drawable");
            if ("dynamic-clock".equals(name) && icon != null) {
                String[] attributes = {"hourLayerIndex","minuteLayerIndex","secondLayerIndex","defaultHour","defaultMinute","defaultSecond"};
                StringBuilder values = new StringBuilder();
                for(int i=0;i<attributes.length;i++) {
                    if(i>0)values.append(',');
                    String value=p.getAttributeValue(null,attributes[i]);
                    values.append(value==null?(i<3?"-1":"0"):value);
                }
                result.put("clock:"+icon,values.toString());
            }
            if(component!=null && icon!=null) result.put(component,"calendar".equals(name) ? "@day:"+icon : icon);
        }
    }
    static String name(Context c,String pkg,ComponentName component,Resources res) throws Exception {
        Map<String,String> map=mappings(c,pkg,res);
        String name=map.get(component.toString());
        if(name==null) name=map.get("ComponentInfo{"+component.flattenToShortString()+"}");
        if(name!=null && name.startsWith("@day:"))name=name.substring(5)+Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
        return name;
    }
    private static Drawable clock(Drawable picture,String definition) {
        if(definition==null)return picture;
        int[] values=new int[6];String[] parts=definition.split(",");
        if(parts.length!=6)return picture;
        try {for(int i=0;i<6;i++)values[i]=Integer.parseInt(parts[i]);}
        catch(NumberFormatException e){return picture;}
        if(picture instanceof LayerDrawable)return new ClockIcon((LayerDrawable)picture.mutate(),values);
        if(picture instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable adaptive=(AdaptiveIconDrawable)picture;
            if(adaptive.getForeground() instanceof LayerDrawable)return new AdaptiveIconDrawable(
                    adaptive.getBackground(),new ClockIcon((LayerDrawable)adaptive.getForeground().mutate(),values));
        }
        return picture;
    }
    /**
     * Whether the app's own icon is a legacy picture (LegacyIcons), from the icon cache's memory: its icons are
     * pictures, and only it saw whether the app's icon was adaptive. True when the cache does not know the activity.
     */
    public static boolean cachedLegacy(ComponentName component) {
        LauncherAppState app = LauncherAppState.getInstanceNoCreate();
        IconCache cache = app == null ? null : app.getIconCache();
        return cache == null || cache.isLegacy(component);
    }

    /** The shape a picture takes now: the chosen one, or none for a legacy one while "Reshape legacy icons" is off. */
    public static String shape(SharedPreferences p, boolean legacy) {
        return LegacyIcons.shape(p.getString("icon_shape", LegacyIcons.NONE), legacy,
                p.getBoolean(com.android.launcher66.settings.Keys.ICON_RESHAPE_LEGACY, LegacyIcons.RESHAPE_BY_DEFAULT));
    }

    /** {@code picture} in the shape it takes now ({@link #shape}), the size it had. */
    public static Drawable shaped(Context c, Drawable picture, boolean legacy) {
        if (picture == null) return null;
        android.graphics.Rect bounds = picture.copyBounds();
        Drawable out = IconStyle.mask(picture, shape(HomePrefs.of(c), legacy));
        if (out != picture) out.setBounds(bounds);
        return out;
    }

    public static Drawable resolve(Context c,ComponentName component,Drawable source) {
        SharedPreferences p=HomePrefs.of(c);
        String pkg=p.getString("icon_pack","");
        Drawable icon=null;
        if (MarshmallowIcons.PACK.equals(pkg) && component!=null) icon=MarshmallowIcons.mapped(c,component);
        else if(!pkg.isEmpty() && component!=null) try {
            Resources r=c.getPackageManager().getResourcesForApplication(pkg);
            String name=name(c,pkg,component,r);
            if(name!=null) {
                int id=r.getIdentifier(name,"drawable",pkg);
                if(id!=0) icon=clock(r.getDrawable(id,null),mappings(c,pkg,r).get("clock:"+name));
            }
        } catch(Exception ignored) { /* A missing mapping or removed package uses the app icon. */ }
        if(icon==null && Build.VERSION.SDK_INT>=33 && p.getBoolean("themed_icons",false) && component!=null) try {
            Drawable original=c.getPackageManager().getActivityIcon(component);
            icon=monochrome(c,original);
        } catch(PackageManager.NameNotFoundException ignored) {}
        android.graphics.Rect bounds = source == null ? null : source.copyBounds();
        boolean missing = source == null || (source instanceof FastBitmapDrawable bitmap
                && (bitmap.getBitmap() == null || bitmap.getBitmap().isRecycled()));
        if (icon == null && missing) {
            PackageManager pm = c.getPackageManager();
            if (component != null) try { icon = pm.getActivityIcon(component); }
            catch (PackageManager.NameNotFoundException ignored) {}
            if (icon == null) icon = pm.getDefaultActivityIcon();
        }
        // A picture found here shows what it is; the icon cache's picture of an adaptive icon does not (cachedLegacy)
        boolean legacy = icon != null ? !(icon instanceof AdaptiveIconDrawable) : cachedLegacy(component);
        Drawable out=IconStyle.mask(icon==null?source:icon,shape(p,legacy));
        if (bounds != null && !bounds.isEmpty() && !(missing && bounds.width() == 1)) {
            out.setBounds(bounds);
        } else {
            android.util.DisplayMetrics metrics = c.getResources().getDisplayMetrics();
            int nominal = IconTextureSize.or(Utilities.sIconTextureWidth,
                    IconTextureSize.fallbackPx(metrics.widthPixels, metrics.heightPixels));
            out.setBounds(0, 0, nominal, nominal);
        }
        return out;
    }
}
