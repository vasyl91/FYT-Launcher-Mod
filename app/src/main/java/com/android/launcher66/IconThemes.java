package com.android.launcher66;

import android.content.*;
import android.content.pm.*;
import android.content.res.*;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Build;
import com.android.launcher66.IconPackDiskCache.Mapping;
import org.xmlpull.v1.XmlPullParser;
import java.util.*;

public final class IconThemes {
    /** So many icons of a pack are asked for the colours of a style. */
    private static final int PAIR_ICONS = 12;
    private static final String[] ACTIONS={"org.adw.launcher.THEMES","com.novalauncher.THEME",
            "com.anddoes.launcher.THEME","com.teslacoilsw.launcher.THEME",
            "com.fede.launcher.THEME_ICONPACK","com.gau.go.launcherex.theme",
            "org.adw.launcher.icons.ACTION_PICK_ICON","com.dlto.atom.launcher.THEME",
            "org.adw.ActivityStarter.THEMES","app.lawnchair.icons.THEMED_ICON","ch.deletescape.lawnchair.ICONPACK"};
    // Keep resources and mappings together for Home, Drawer and the pack being previewed.
    // A package broadcast drops the whole entry, even if a worker is still parsing it.
    private record PackKey(String pkg, int configuration) {}
    private static final android.util.LruCache<PackKey, Pack> packCache = new android.util.LruCache<>(3) {
        @Override protected Pack create(PackKey key) { return new Pack(); }
    };

    private static final class Pack {
        Resources resources;
        Map<String, String> mappings;
        IconPackDiskCache disk;
        final Map<IconVariant, Resources> styles = new EnumMap<>(IconVariant.class);
        /** The pair the pack's icons have in a style, by the style; empty for a pack that has none. */
        private final Map<IconVariant, int[]> pairs = new EnumMap<>(IconVariant.class);

        // Worker only. The settings preview and the icon loader can request the same large XML.
        synchronized void load(Context app, String pkg) throws PackageManager.NameNotFoundException {
            if (resources != null) return;
            disk = IconPackDiskCache.open(app, pkg);
            resources = app.getPackageManager().getResourcesForApplication(pkg);
            if (disk == null || disk.isEmpty()) readMappings(pkg);
        }

        private void readMappings(String pkg) {
            mappings = new HashMap<>();
            for (String file : new String[]{"appfilter", "grayscale_icon_map", "greyscale_icon_map"}) {
                try {
                    IconCatalogue.read(resources, pkg, file, xml -> parseFilter(xml, mappings, resources));
                } catch (Exception ignored) {
                    // A partial filter can still serve this session. Do not persist incomplete results.
                    if (!mappings.isEmpty()) disk = null;
                }
                if (!mappings.isEmpty()) break;
            }
        }

        synchronized Mapping find(String pkg, ComponentName component) {
            String activity = component.flattenToString();
            Mapping saved = disk == null ? null : disk.get(activity);
            if (saved != null) return new Mapping(today(saved.name()), saved.clock());
            if (mappings == null) readMappings(pkg);
            String raw = rawName(mappings, component);
            String name = today(raw);
            Mapping mapping = new Mapping(name, name == null ? null : mappings.get("clock:" + name));
            // An unmapped component is useful too. Store the calendar prefix, never today's date.
            if (disk != null && !mappings.isEmpty()) disk.put(activity, new Mapping(raw, mapping.clock()));
            return mapping;
        }

        synchronized boolean daily(String pkg, ComponentName component) {
            // After this the index of the pack or its appfilter has the answer
            find(pkg, component);
            Mapping saved = disk == null ? null : disk.get(component.flattenToString());
            String name = saved != null ? saved.name() : mappings == null ? null : rawName(mappings, component);
            return name != null && name.startsWith("@day:");
        }

        private synchronized Resources resources(Context app, String pkg, IconVariant style) {
            return styles.computeIfAbsent(style, variant -> variant.resources(app, pkg, resources));
        }

        /**
         * The colours for the apps that the pack does not have: those of its own icons as they are shown in this style
         * (MissingIcons). The icons that are asked are first of all those of the user's own apps.
         *
         * @param other when the pack has no pair of its own
         */
        IconColors missingStyle(Context app, String pkg, IconVariant style, IconColors other) {
            int[] pair;
            synchronized (this) {
                pair = pairs.computeIfAbsent(style, variant -> {
                    // The pack may draw with the system's colours, which go with the wallpaper
                    String key = "pair:" + pkg + ":" + style + ":" + IconSet.night(app), install = IconSet.stamp(app, pkg);
                    String stamp = install == null ? null : install + "|" + IconColors.defaults(app).packed();
                    int[] kept = IconSet.HOME.get(app, key, stamp);
                    if (kept != null && kept.length <= 2) return kept;
                    int[] read = pair(app, pkg, variant);
                    IconSet.HOME.put(key, stamp, read);
                    return read;
                });
            }
            if (pair.length == 0) return other;
            if (pair.length == 2) return new IconColors(pair[0], pair[1]);
            // Lines without a ground: under them comes the one of Material You's two shades that they are seen on
            int dark = shade(app, false), light = shade(app, true);
            return new IconColors(pair[0], androidx.core.graphics.ColorUtils.calculateContrast(pair[0], dark)
                    > androidx.core.graphics.ColorUtils.calculateContrast(pair[0], light) ? dark : light);
        }

        private int[] pair(Context app, String pkg, IconVariant style) {
            Set<String> names = new LinkedHashSet<>();
            if (disk != null) names.addAll(disk.names());
            if (names.isEmpty() && mappings == null) readMappings(pkg);
            if (mappings != null) for (Map.Entry<String, String> entry : mappings.entrySet()) {
                if (names.size() >= 4 * PAIR_ICONS) break;
                if (!entry.getKey().startsWith("clock:") && !entry.getValue().startsWith("@day:")) names.add(entry.getValue());
            }
            Resources selected = resources(app, pkg, style);
            List<int[]> pairs = new ArrayList<>();
            for (String name : names) {
                if (pairs.size() == PAIR_ICONS) break;
                try {
                    int id = style.drawable(selected, pkg, name);
                    if (id != 0) pairs.add(MissingIcons.pairOf(live(app, selected.getDrawable(id, null), style, null).icon));
                } catch (RuntimeException unreadable) {
                    // Another icon will do
                }
            }
            int[] common = IconGlyph.common(pairs);
            return common == null ? new int[0] : common;
        }

        private static Replacement live(Context app, Drawable icon, IconVariant style, IconColors colors) {
            return switch (style) {
                case CUSTOM -> new Replacement(colors.apply(icon));
                case MATERIAL -> themedPackIcon(app, icon);
                default -> new Replacement(icon);
            };
        }

        Replacement loadIcon(Context app, PictureKey key, IconTarget target) {
            // Whether the answer comes from the launcher's saved index of the pack, not from its appfilter now
            boolean saved = disk != null && disk.get(key.component.flattenToString()) != null;
            Mapping mapping = find(key.pack, key.component);
            if (mapping.name() == null) {
                miss(key.pack, key.component, IconPackMisses.Reason.NOT_IN_FILTER,
                        saved ? "by the launcher's saved index of the pack" : null);
                return Replacement.NONE;
            }
            Resources selected = resources(app, key.pack, key.variant);
            IconVariant variant = mapping.clock() == null ? key.variant : IconVariant.STANDARD;
            int id = variant.drawable(selected, key.pack, mapping.name());
            if (id == 0) {
                miss(key.pack, key.component, IconPackMisses.Reason.NO_DRAWABLE, mapping.name());
                return Replacement.NONE;
            }
            Drawable icon;
            try {
                icon = clock(selected.getDrawable(id, null), mapping.clock());
            } catch (RuntimeException e) {
                miss(key.pack, key.component, IconPackMisses.Reason.FAILED, "\"" + mapping.name() + "\": " + e);
                throw e;
            }
            Replacement live = live(app, icon, key.variant, new IconColors(key.ink, key.paper));
            // Keep the original layers even on a hit. Another view may use a different size or mask.
            if (target == null || disk == null || mapping.clock() != null || icon.isStateful()
                    || icon instanceof Animatable || icon instanceof ColorDrawable
                    || (live.icon instanceof BitmapDrawable && live.filter == null)) return live;
            String shape = shape(HomePrefs.of(app), !(live.icon instanceof AdaptiveIconDrawable), target);
            if (LegacyIcons.NONE.equals(shape)) return live;
            return new Replacement(live.icon, live.filter, disk.frame(id, key.variant, key.ink, key.paper, shape));
        }
    }

    // The unshaped picture can be shared when both targets use the same pack and palette.
    // "missing" has the colours for an app that the pack does not have (MissingIcons), null while it keeps its icon.
    // "chosen" is one icon's own pair from "Edit shortcut": then the pack's picture has to take it as well.
    private record PictureKey(ComponentName component, String pack, IconVariant variant, boolean original,
                              boolean absent, int configuration, int ink, int paper, IconTarget.Missing missing,
                              boolean chosen) {
        boolean themed() { return variant == IconVariant.MATERIAL; }
    }

    // AdaptiveIconDrawable forwards setColorFilter to its layers but getColorFilter returns null.
    // Keep the filter we applied so copies look the same as the first bind.
    private record Replacement(Drawable icon, ColorFilter filter, IconFrame frame) {
        static final Replacement NONE = new Replacement(null);

        Replacement(Drawable icon) {
            this(icon, icon == null ? null : icon.getColorFilter(), null);
        }
    }

    private record Picture(Drawable.ConstantState state, ColorFilter filter, IconFrame frame, long expires) {
        Replacement copy() {
            if (state == null) return Replacement.NONE; // confirmed unmapped, use this bind's own source
            Drawable copy = state.newDrawable().mutate();
            if (filter != null) copy.setColorFilter(filter);
            return new Replacement(copy, filter, frame);
        }
    }
    private static final android.util.LruCache<PictureKey, Picture> pictures = new android.util.LruCache<>(128);
    private static volatile int pictureRevision;
    private static final android.util.LruCache<String, Integer> packRevisions = new android.util.LruCache<>(6);
    static int packRevision(String pkg) {
        Integer revision = packRevisions.get(pkg);
        return revision == null ? 0 : revision;
    }
    private IconThemes() {}
    public static Intent market() { return new Intent(Intent.ACTION_VIEW,Uri.parse("market://search?q=icon%20pack")); }
    public static List<ResolveInfo> packs(Context c) {
        Map<String,ResolveInfo> packs=new LinkedHashMap<>();
        PackageManager pm=c.getPackageManager();
        for(String action:ACTIONS) for(ResolveInfo info:pm.queryIntentActivities(new Intent(action),0))
            packs.put(info.activityInfo.packageName,info);
        for (String category : new String[]{"com.teslacoilsw.launcher.category.APP_ICON_THEME", "com.anddoes.launcher.THEME"}) {
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : pm.queryIntentActivities(intent, 0)) packs.put(info.activityInfo.packageName, info);
        }
        List<ResolveInfo> result=new ArrayList<>(packs.values());
        result.sort(new ResolveInfo.DisplayNameComparator(pm));
        return result;
    }
    private static Pack pack(Context c, String pkg) throws PackageManager.NameNotFoundException {
        Context app = c.getApplicationContext();
        Pack pack = packCache.get(new PackKey(pkg, app.getResources().getConfiguration().hashCode()));
        pack.load(app, pkg);
        return pack;
    }

    /** Overlap pack parsing with the corresponding model load, without delaying either bind. */
    static void preload(Context context, IconTarget target) {
        Context app = context.getApplicationContext();
        String pkg = target.pack(HomePrefs.of(app));
        if (!pkg.isEmpty() && !MarshmallowIcons.PACK.equals(pkg)) ShortcutEditor.later(() -> {
            try { pack(app, pkg); }
            catch (PackageManager.NameNotFoundException | RuntimeException ignored) {
                // A missing pack is retried when the first icon is bound.
            }
        });
        // The icons made for the apps it does not have, from the last time (IconSet). Behind the pack, as they need it
        if (target.makesMissing(HomePrefs.of(app))) ShortcutEditor.later(() -> IconSet.HOME.load(app));
    }

    static synchronized void invalidate(String pkg) {
        IconSet.packageChanged(pkg);
        boolean packChanged = false;
        for (PackKey key : packCache.snapshot().keySet()) {
            if (pkg.equals(key.pkg)) {
                packCache.remove(key);
                packChanged = true;
            }
        }
        pictureRevision++;
        for (PictureKey key : pictures.snapshot().keySet()) {
            if (pkg.equals(key.pack)) {
                packChanged = true;
                pictures.remove(key);
            } else if (key.component != null && pkg.equals(key.component.getPackageName())) {
                pictures.remove(key);
            }
        }
        if (packChanged) packRevisions.put(pkg, pictureRevision);
    }

    // A load that overlapped a package change must not put stale data back after invalidate().
    private static synchronized void remember(PictureKey key, Picture picture, int revision) {
        if (revision == pictureRevision) pictures.put(key, picture);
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
                if (id == 0) continue;
                try { pictures.add(resources.getDrawable(id, null)); }
                catch (Resources.NotFoundException invalid) { continue; }
                if (pictures.size()==3) break;
            }
        } catch (Exception ignored) {}
        return pictures;
    }

    public static List<Drawable> themedSamples(Context context, String pack) {
        List<Drawable> result = new ArrayList<>();
        if (!pack.isEmpty()) {
            for (Drawable icon : samples(context, pack)) result.add(material(context, icon));
            if (!result.isEmpty()) return result;
        }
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

    static int tone(Context c, boolean ink) {
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        return shade(c, night == ink);
    }

    /** Material You's light shade or its dark one. */
    static int shade(Context c, boolean light) {
        if (Build.VERSION.SDK_INT >= 31) {
            return c.getColor(light ? android.R.color.system_accent1_100 : android.R.color.system_accent1_700);
        }
        return androidx.core.graphics.ColorUtils.blendARGB(ThemeAccent.color(c),
                light ? android.graphics.Color.WHITE : android.graphics.Color.BLACK, light ? .8f : .45f);
    }

    static Drawable monochrome(Context c, Drawable source) {
        return applicationMonochrome(c, source, null).icon;
    }

    private static Replacement applicationMonochrome(Context c, Drawable source, ComponentName component) {
        if (Build.VERSION.SDK_INT < 33 || !(source instanceof AdaptiveIconDrawable adaptive)) {
            return Replacement.NONE;
        }
        Drawable mono = adaptive.getMonochrome();
        if (mono == null) return Replacement.NONE;
        // Some apps put a full-colour, opaque image (or an empty layer) in
        // monochrome. Tinting it as a mask would erase the whole logo.
        if (hasMaskDetail(mono)) return new Replacement(tintMask(c, mono));
        Drawable recovered = AdaptiveIconContrast.recover(c, adaptive, tone(c, true), tone(c, false));
        if (BuildConfig.DEBUG && component != null) {
            android.util.Log.d("Icons", "Flat monochrome mask, using "
                    + (recovered != null ? "logo contrast" : "artwork luminance")
                    + " for " + component.flattenToShortString());
        }
        return recovered != null ? new Replacement(recovered) : mapLuminance(c, adaptive);
    }

    static boolean hasMaskDetail(Drawable mask) {
        // Sample the visible centre at the same 1.5x scale as an adaptive icon.
        // Transparent padding outside the crop is not part of the logo.
        Rect old = mask.copyBounds();
        Bitmap probe = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        try {
            mask.setBounds(-8, -8, 40, 40);
            mask.draw(new Canvas(probe));
            int[] pixels = new int[32 * 32];
            probe.getPixels(pixels, 0, 32, 0, 0, 32, 32);
            int min = 255, max = 0;
            for (int i = 0; i < pixels.length; i++) {
                int x = (i % 32) * 2 - 31, y = (i / 32) * 2 - 31;
                if (x * x + y * y > 31 * 31) continue;
                int alpha = pixels[i] >>> 24;
                min = Math.min(min, alpha);
                max = Math.max(max, alpha);
                if (max - min >= 32) return true;
            }
            return false;
        } catch (RuntimeException invalidLayer) {
            return false;
        } finally {
            mask.setBounds(old);
            probe.recycle();
        }
    }

    private static Drawable tintMask(Context c, Drawable mono) {
        mono = mono.mutate();
        mono.setTint(tone(c, true));
        return new AdaptiveIconDrawable(new ColorDrawable(tone(c, false)), mono);
    }

    static Drawable material(Context c, Drawable picture) {
        return themedPackIcon(c, picture).icon;
    }

    private static Replacement themedPackIcon(Context c, Drawable picture) {
        // A selected pack supplies its own masks. No application-icon probe
        // is needed for each entry of the pack during startup.
        if (Build.VERSION.SDK_INT >= 33 && picture instanceof AdaptiveIconDrawable adaptive
                && adaptive.getMonochrome() != null) {
            return new Replacement(tintMask(c, adaptive.getMonochrome()));
        }
        // Packs such as Arcticons Material You supply their own day/night foreground and
        // background. A second luminance mapping can even invert their dark palette.
        if (picture instanceof AdaptiveIconDrawable adaptive && adaptive.getBackground() != null
                && adaptive.getForeground() != null
                && (picture.getChangingConfigurations() & ActivityInfo.CONFIG_UI_MODE) != 0) {
            return new Replacement(picture.mutate());
        }
        return mapLuminance(c, picture);
    }

    private static Replacement mapLuminance(Context c, Drawable picture) {
        // Keep the detail of a complete PNG/vector instead of tinting it as a mask.
        int ink = tone(c, true), paper = tone(c, false);
        float[] matrix = new float[20];
        for (int channel = 0; channel < 3; channel++) {
            int shift = 16 - 8 * channel;
            int start = (ink >> shift) & 255;
            float range = (((paper >> shift) & 255) - start) / 255f;
            int row = channel * 5;
            matrix[row] = .2126f * range;
            matrix[row + 1] = .7152f * range;
            matrix[row + 2] = .0722f * range;
            matrix[row + 4] = start;
        }
        matrix[18] = 1;
        picture = picture.mutate();
        ColorFilter filter = new android.graphics.ColorMatrixColorFilter(matrix);
        picture.setColorFilter(filter);
        return new Replacement(picture, filter, null);
    }

    static void parseFilter(XmlPullParser p,Map<String,String> result, Resources resources) throws Exception {
        while(p.next()!=XmlPullParser.END_DOCUMENT) {
            if(p.getEventType()!=XmlPullParser.START_TAG) continue;
            String name = p.getName();
            String component = p.getAttributeValue(null, "component");
            if (component == null && "icon".equals(name)) component = p.getAttributeValue(null, "package");
            String icon = "calendar".equals(name) ? p.getAttributeValue(null, "prefix")
                    : IconCatalogue.drawableName(p, resources);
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
            if (component == null || icon == null) continue;
            if (component.startsWith("ComponentInfo{") && component.endsWith("}")) {
                component = component.substring("ComponentInfo{".length(), component.length() - 1);
            }
            String value = "calendar".equals(name) ? "@day:" + icon : icon;
            result.put(component, value);
            // Aliases and manufacturer-specific activities can differ from the pack's launcher activity.
            int slash = component.indexOf('/');
            if (slash > 0) result.putIfAbsent(component.substring(0, slash), value);
        }
    }
    static String name(Context c,String pkg,ComponentName component) throws PackageManager.NameNotFoundException {
        return pack(c, pkg).find(pkg, component).name();
    }

    static String lookup(Map<String, String> map, ComponentName component) {
        return today(rawName(map, component));
    }

    private static String rawName(Map<String, String> map, ComponentName component) {
        String name = map.get(component.flattenToString());
        if (name == null) name = map.get(component.flattenToShortString());
        if (name == null) name = map.get(component.getPackageName());
        return name;
    }

    private static String today(String name) {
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
    public static String shape(SharedPreferences p, boolean legacy, IconTarget target) {
        return LegacyIcons.shape(target.shape(p), legacy, target.reshape(p));
    }

    public static Drawable shaped(Context c, Drawable picture, boolean legacy) {
        return shaped(c, picture, legacy, IconTarget.HOME);
    }

    public static Drawable shaped(Context c, Drawable picture, boolean legacy, IconTarget target) {
        return shaped(c, picture, legacy, target, null);
    }

    private static Drawable shaped(Context c, Drawable picture, boolean legacy, IconTarget target,
                                   IconFrame frame) {
        if (picture == null) return null;
        android.graphics.Rect bounds = picture.copyBounds();
        Drawable out = IconStyle.mask(picture, shape(HomePrefs.of(c.getApplicationContext()), legacy, target), frame);
        if (out != picture) out.setBounds(bounds);
        return out;
    }

    public static Drawable resolve(Context c, ComponentName component, Drawable source) {
        return resolve(c, component, source, IconTarget.HOME);
    }

    public static Drawable forView(Context c, ComponentName component, Drawable source, IconTarget target) {
        return forView(c, component, source, target, false);
    }

    /** PackageManager may open another app's files even for the original icon. Each bind owns its
     * wrapper so a delayed result cannot overwrite a recycled row or reset a size set by the grid. */
    static Drawable forView(Context c, ComponentName component, Drawable source, IconTarget target, boolean original) {
        return forView(c, component, source, target, original, null);
    }

    /** @param chosen the pair of colours this one icon has from "Edit shortcut", else null */
    static Drawable forView(Context c, ComponentName component, Drawable source, IconTarget target, boolean original,
                            IconColors chosen) {
        Context app = c.getApplicationContext();
        SharedPreferences prefs = HomePrefs.of(app);
        String pack = original ? "" : packFor(target.pack(prefs), chosen);
        IconVariant variant = original ? IconVariant.STANDARD : chosen != null ? IconVariant.CUSTOM : target.variant(prefs);
        boolean themed = variant == IconVariant.MATERIAL;
        boolean absent = missing(source);
        boolean external = !pack.isEmpty() && !MarshmallowIcons.PACK.equals(pack);
        boolean local = component == null || (!original && !themed && !external && chosen == null);
        if ((!absent && local) || android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            return resolve(c, component, source, target, pack, variant, original, prefs, chosen);
        }

        IconColors palette = chosen != null ? chosen : variant == IconVariant.CUSTOM ? target.colors(app, prefs, pack)
                : themed || (external && Build.VERSION.SDK_INT >= 31) ? IconColors.defaults(app) : null;
        PictureKey key = new PictureKey(component, pack, variant, original, absent,
                app.getResources().getConfiguration().hashCode(), palette == null ? 0 : palette.ink(),
                palette == null ? 0 : palette.paper(), missingColors(app, prefs, target, pack, variant, original, component,
                chosen), chosen != null);
        android.graphics.Rect bounds = iconBounds(c, source, absent);
        Picture ready = cached(key);
        if (ready != null) {
            Drawable result = styleReplacement(c, ready.copy(), source, component, target);
            result.setBounds(bounds);
            return result;
        }

        // Do not expose the original for a frame before the loader finds its replacement.
        DrawableWrapper pending = pending(bounds);
        ShortcutEditor.later(() -> {
            Picture loaded = cached(key);
            Replacement resolved;
            if (loaded != null) {
                resolved = loaded.copy();
            } else {
                int revision = pictureRevision;
                resolved = replacement(app, key, target);
                Drawable picture = resolved.icon;
                if (picture == null && !absent) {
                    // A temporarily unavailable pack or a missing calendar day must be retried.
                    remember(key, new Picture(null, null, null, System.currentTimeMillis() + 60_000L), revision);
                } else if (picture != null && !IconStyle.ticking(picture) && picture.getConstantState() != null) {
                    // Calendar mappings depend on local date. Compute the boundary on the worker.
                    Calendar tomorrow = Calendar.getInstance();
                    tomorrow.add(Calendar.DAY_OF_MONTH, 1);
                    tomorrow.set(Calendar.HOUR_OF_DAY, 0);
                    tomorrow.set(Calendar.MINUTE, 0);
                    tomorrow.set(Calendar.SECOND, 0);
                    tomorrow.set(Calendar.MILLISECOND, 0);
                    remember(key, new Picture(picture.getConstantState(), resolved.filter, resolved.frame,
                            tomorrow.getTimeInMillis()), revision);
                }
            }
            // Shaped here, on the worker: the main thread only draws the picture in its shape (IconStyle.prepare)
            Drawable styled = styleReplacement(app, resolved, source, component, target);
            IconStyle.prepare(styled, app);
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> pending.setDrawable(styled));
        });
        return pending;
    }

    /** The pack one icon's own pair is put on: the built-in one has its own colours, so the app's icon is taken. */
    private static String packFor(String pack, IconColors chosen) {
        return chosen != null && MarshmallowIcons.PACK.equals(pack) ? "" : pack;
    }

    /** The colours for an app that the pack does not have, or null: one look at a switch while that is off. */
    private static IconTarget.Missing missingColors(Context c, SharedPreferences prefs, IconTarget target, String pack,
                                                    IconVariant variant, boolean original, ComponentName component,
                                                    IconColors chosen) {
        if (chosen != null) return new IconTarget.Missing(chosen, false);
        boolean external = !pack.isEmpty() && !MarshmallowIcons.PACK.equals(pack);
        return original || component == null || !external && variant != IconVariant.MATERIAL ? null
                : target.missing(c, prefs, component);
    }

    /** The launcher's own "Settings" as it is now in "Original icon": in the shape, with its gear whole. */
    static Drawable settingsIcon(Context c, ComponentName component, Drawable source, IconTarget target) {
        return styleReplacement(c, new Replacement(new SettingsIcon(null)), source, component, target);
    }

    /** The launcher's own "Settings" in this shape for a bar without a pack; null for every other app. */
    public static Drawable ownSettings(String pkg, String activity, String shape) {
        return SettingsIcon.ACTIVITY.equals(activity) && pkg != null ? new SettingsIcon(null).in(shape) : null;
    }

    private static Picture cached(PictureKey key) {
        Picture entry = pictures.get(key);
        return entry != null && System.currentTimeMillis() < entry.expires ? entry : null;
    }

    static DrawableWrapper pending(android.graphics.Rect bounds) {
        DrawableWrapper wrapper = new DrawableWrapper(new ColorDrawable(android.graphics.Color.TRANSPARENT)) {};
        wrapper.setBounds(bounds);
        return wrapper;
    }

    private static Drawable styleReplacement(Context c, Replacement replacement, Drawable source,
                                             ComponentName component, IconTarget target) {
        Drawable picture = replacement.icon;
        if (picture instanceof SettingsIcon || picture == null && SettingsIcon.is(component)) {
            SettingsIcon own = picture == null ? new SettingsIcon(null) : (SettingsIcon) picture;
            String shape = shape(HomePrefs.of(c.getApplicationContext()), !own.themed(), target);
            // Without a shape the app's own picture is the icon
            if (own.themed() || !LegacyIcons.NONE.equals(shape) || missing(source)) return own.in(shape);
            picture = null;
        }
        boolean legacy = picture != null ? !(picture instanceof AdaptiveIconDrawable) : cachedLegacy(component);
        return shaped(c, picture == null ? source : picture, legacy, target, replacement.frame);
    }

    /**
     * One app's icon in a pair of its own, not in a shape yet: the picture the pack has for it, else its own made in two
     * colours (MissingIcons); null when it cannot take them. Not on the main thread.
     */
    static Drawable colored(Context c, ComponentName component, IconTarget target, IconColors colors) {
        String pack = packFor(target.pack(HomePrefs.of(c.getApplicationContext())), colors);
        Drawable icon = replacement(c, new PictureKey(component, pack, IconVariant.CUSTOM, false, false, 0, colors.ink(),
                colors.paper(), new IconTarget.Missing(colors, false), true), null).icon;
        return icon instanceof AdaptiveIconDrawable && !IconStyle.ticking(icon) || icon instanceof SettingsIcon ? icon : null;
    }

    static Drawable ownIcon(Context c, ComponentName component) {
        return SettingsIcon.is(component) ? new SettingsIcon(null) : appIcon(c, component, false);
    }

    /** The colours that the apps the pack does not have get in the chosen style, for the settings. Not on the main thread. */
    public static IconColors missingStyle(Context c, IconTarget target) {
        SharedPreferences prefs = HomePrefs.of(c.getApplicationContext());
        IconTarget.Missing missing = target.missingStyle(c, prefs);
        String pkg = target.pack(prefs);
        if (missing.asPack() && !pkg.isEmpty() && !MarshmallowIcons.PACK.equals(pkg)) try {
            return pack(c, pkg).missingStyle(c, pkg, target.variant(prefs), missing.colors());
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            // Without the pack there is no icon to go with
        }
        return missing.colors();
    }

    /**
     * The icon as it is made for an app that the pack does not have, in any two colours, for the list of these apps; null
     * when the pack has one, or when none can be made. Without a pack that is every app. Not on the main thread.
     */
    public static Drawable missingSample(Context c, ComponentName component, IconTarget target) {
        SharedPreferences prefs = HomePrefs.of(c.getApplicationContext());
        String pkg = target.pack(prefs);
        if (pkg.isEmpty() && !target.withoutPack(prefs) || MarshmallowIcons.PACK.equals(pkg)) return null;
        if (!pkg.isEmpty()) try {
            Pack pack = pack(c, pkg);
            String name = pack.find(pkg, component).name();
            if (name != null && pack.resources.getIdentifier(name, "drawable", pkg) != 0) return null;
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return null;
        }
        return MissingIcons.of(c, component, IconColors.defaults(c));
    }

    /** Whether the pack has another picture for this activity every day. Not on the main thread. */
    static boolean daily(Context c, ComponentName component, IconTarget target) {
        String pkg = target.pack(HomePrefs.of(c.getApplicationContext()));
        if (pkg.isEmpty() || MarshmallowIcons.PACK.equals(pkg)) return false;
        try {
            return pack(c, pkg).daily(pkg, component);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return true;
        }
    }

    /** Three apps of the system in Material You without an icon pack, for the settings. Not on the main thread. */
    public static List<Drawable> samplesWithoutPack(Context c) {
        List<Drawable> result = new ArrayList<>(3);
        for (Drawable icon : samples(c, "")) {
            Drawable made = MissingIcons.make(c, icon, IconColors.defaults(c));
            if (made != null) result.add(made);
        }
        return result;
    }

    private static Drawable appIcon(Context c, ComponentName component, boolean useDefault) {
        PackageManager pm = c.getPackageManager();
        if (component != null) try { return pm.getActivityIcon(component); }
        catch (PackageManager.NameNotFoundException ignored) {}
        return useDefault ? pm.getDefaultActivityIcon() : null;
    }

    private static Replacement replacement(Context c, PictureKey key, IconTarget target) {
        ComponentName component = key.component;
        IconTarget.Missing missing = key.missing;
        if (key.original) return new Replacement(SettingsIcon.is(component) ? new SettingsIcon(null)
                : appIcon(c, component, key.absent));
        if (MarshmallowIcons.PACK.equals(key.pack) && component != null) {
            Drawable icon = MarshmallowIcons.mapped(c, component);
            if (icon != null) return key.themed() ? themedPackIcon(c, icon) : new Replacement(icon);
        } else if (!key.pack.isEmpty() && component != null) try {
            Pack pack = pack(c, key.pack);
            Replacement packIcon = pack.loadIcon(c, key, target);
            // A pair for this one icon reaches a pack's finished picture too, which IconColors leaves as it is
            Drawable made = key.chosen && packIcon.icon != null && !(packIcon.icon instanceof AdaptiveIconDrawable)
                    ? MissingIcons.make(c, packIcon.icon, key.missing.colors()) : null;
            if (made != null) return new Replacement(made);
            if (packIcon.icon != null) return packIcon;
            if (missing != null && missing.asPack()) {
                missing = new IconTarget.Missing(pack.missingStyle(c, key.pack, key.variant, missing.colors()), false);
            }
        } catch (Exception e) {
            // A removed package or a picture that cannot be read uses the app icon; the log says which (once)
            miss(key.pack, component, IconPackMisses.Reason.FAILED, e.toString());
            // Without its pack this place shows the apps' own icons, so there is no style to follow
            if (e instanceof PackageManager.NameNotFoundException && !key.chosen) missing = null;
        }
        if (missing != null && component != null) {
            Drawable made = MissingIcons.of(c, component, missing.colors());
            if (made != null) return new Replacement(made, null, target == null ? null
                    : MissingIcons.frame(c, component, made, missing.colors(), shape(HomePrefs.of(c), false, target)));
        }
        if (key.themed() && Build.VERSION.SDK_INT >= 33 && component != null) {
            Drawable own = appIcon(c, component, key.absent);
            Replacement themed = applicationMonochrome(c, own, component);
            return themed.icon == null && key.absent ? new Replacement(own) : themed;
        }
        return key.absent ? new Replacement(appIcon(c, component, true)) : Replacement.NONE;
    }

    private static final IconPackMisses misses = new IconPackMisses();

    /** Logs once per pack and activity why the pack gives no picture (IconPackMisses). Any thread; never throws. */
    private static void miss(String pack, ComponentName component, IconPackMisses.Reason reason, String detail) {
        String what = component == null ? "an item without an activity" : component.flattenToShortString();
        if (misses.first(pack, what)) {
            android.util.Log.i("Icons", IconPackMisses.message(pack, what, reason, detail));
        }
    }

    /**
     * Logs once per pack and item why an item of the home screen or the drawer gets no pack picture although a pack is
     * chosen: it opens no activity, or the user chose its picture (IconPackMisses). Any thread; only reads
     * preferences, which are in memory.
     */
    static void missForItem(Context c, IconTarget target, String what, IconPackMisses.Reason reason, String detail) {
        String pack = target.pack(HomePrefs.of(c.getApplicationContext()));
        if (pack.isEmpty() || MarshmallowIcons.PACK.equals(pack)) return;
        if (misses.first(pack, what)) {
            android.util.Log.i("Icons", IconPackMisses.message(pack, what, reason, detail));
        }
    }

    static boolean missing(Drawable source) {
        return source == null || (source instanceof FastBitmapDrawable bitmap
                && (bitmap.getBitmap() == null || bitmap.getBitmap().isRecycled()));
    }

    /** Synchronous preview. Resolve external packs on a worker, use forView for a UI bind. */
    public static Drawable resolve(Context c, ComponentName component, Drawable source, IconTarget target) {
        return resolve(c, component, source, target, null);
    }

    static Drawable resolve(Context c, ComponentName component, Drawable source, IconTarget target, IconColors chosen) {
        SharedPreferences p = HomePrefs.of(c);
        return resolve(c, component, source, target, packFor(target.pack(p), chosen),
                chosen != null ? IconVariant.CUSTOM : target.variant(p), false, p, chosen);
    }

    private static Drawable resolve(Context c, ComponentName component, Drawable source, IconTarget target,
                                    String pack, IconVariant variant, boolean original, SharedPreferences prefs,
                                    IconColors chosen) {
        boolean absent = missing(source);
        android.graphics.Rect bounds = iconBounds(c, source, absent);
        // A synchronous preview needs the live drawable only. Its size may differ from the actual grid.
        IconColors custom = chosen != null ? chosen : variant == IconVariant.CUSTOM ? target.colors(c, prefs, pack) : null;
        PictureKey request = new PictureKey(component, pack, variant, original, absent, 0,
                custom == null ? 0 : custom.ink(), custom == null ? 0 : custom.paper(),
                missingColors(c, prefs, target, pack, variant, original, component, chosen), chosen != null);
        Drawable out = styleReplacement(c, replacement(c, request, null), source, component, target);
        out.setBounds(bounds);
        return out;
    }

    static android.graphics.Rect iconBounds(Context c, Drawable source, boolean absent) {
        if (source != null && !source.getBounds().isEmpty() && !(absent && source.getBounds().width() == 1)) {
            return source.copyBounds();
        }
        android.util.DisplayMetrics metrics = c.getResources().getDisplayMetrics();
        int nominal = IconTextureSize.or(Utilities.sIconTextureWidth,
                IconTextureSize.fallbackPx(metrics.widthPixels, metrics.heightPixels));
        return new android.graphics.Rect(0, 0, nominal, nominal);
    }
}
