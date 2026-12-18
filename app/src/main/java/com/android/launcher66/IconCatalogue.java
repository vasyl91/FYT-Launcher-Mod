package com.android.launcher66;

import android.content.Context;
import android.content.res.*;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.InputStream;
import java.util.*;

final class IconCatalogue {
    interface Reader { void read(XmlPullParser xml) throws Exception; }

    /** Packs ship compiled XML, a plain asset, or a raw XML resource. */
    static void read(Resources res, String pkg, String name, Reader reader) throws Exception {
        int id = res.getIdentifier(name, "xml", pkg);
        if (id != 0) {
            try (XmlResourceParser xml = res.getXml(id)) { reader.read(xml); }
            return;
        }
        int raw = res.getIdentifier(name, "raw", pkg);
        try (InputStream in = raw != 0 ? res.openRawResource(raw) : res.getAssets().open(name + ".xml")) {
            XmlPullParser xml = Xml.newPullParser();
            xml.setInput(in, "UTF-8");
            reader.read(xml);
        }
    }

    static String drawableName(XmlPullParser xml, Resources res) {
        String name = xml.getAttributeValue(null, "drawable");
        if (name == null || !name.startsWith("@")) return name;
        if (name.startsWith("@drawable/")) return name.substring("@drawable/".length());
        if (xml instanceof XmlResourceParser compiled) {
            int id = compiled.getAttributeResourceValue(null, "drawable", 0);
            if (id != 0) return res.getResourceEntryName(id);
        }
        return null;
    }

    static Map<String,String> list(Resources res,String pkg) {
        Map<String,String> names=new LinkedHashMap<>();
        for (String file : new String[]{"drawable", "appfilter", "grayscale_icon_map", "greyscale_icon_map"}) {
            try {
                read(res, pkg, file, xml -> {
                    String category = "";
                    while (xml.next() != XmlPullParser.END_DOCUMENT) {
                        if (xml.getEventType() != XmlPullParser.START_TAG) continue;
                        if ("category".equals(xml.getName())) {
                            String title = xml.getAttributeValue(null, "title");
                            category = title == null ? "" : title;
                        }
                        String name = drawableName(xml, res);
                        if (name != null) names.putIfAbsent(name, category);
                    }
                });
            } catch (Exception ignored) { /* Try the alternate catalogue. */ }
            if (!names.isEmpty()) break;
        }
        return names;
    }
    static String mapped(Context c,String pkg,android.content.ComponentName component) {
        try {
            return IconThemes.name(c,pkg,component);
        } catch(Exception e){return null;}
    }
}
