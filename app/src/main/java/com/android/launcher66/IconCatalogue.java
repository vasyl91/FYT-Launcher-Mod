package com.android.launcher66;

import android.content.Context;
import android.content.res.*;
import android.graphics.drawable.Drawable;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.InputStream;
import java.util.*;

final class IconCatalogue {
    interface Visitor { void visit(XmlPullParser xml); }

    static void visit(Resources res,String pkg,String name,Visitor visitor) throws Exception {
        int id=res.getIdentifier(name,"xml",pkg);
        if(id!=0) try(XmlResourceParser xml=res.getXml(id)) { visit(xml,visitor); }
        else try(InputStream in=res.getAssets().open(name+".xml")) {
            XmlPullParser xml=Xml.newPullParser();xml.setInput(in,"UTF-8");visit(xml,visitor);
        }
    }
    private static void visit(XmlPullParser xml,Visitor visitor) throws Exception {
        while(xml.next()!=XmlPullParser.END_DOCUMENT)
            if(xml.getEventType()==XmlPullParser.START_TAG) visitor.visit(xml);
    }
    static Map<String,String> list(Resources res,String pkg) throws Exception {
        Map<String,String> names=new LinkedHashMap<>();
        String[] category={""};
        Visitor collect=xml->{
            if("category".equals(xml.getName())) {
                String value=xml.getAttributeValue(null,"title");category[0]=value==null?"":value;
            }
            String name=xml.getAttributeValue(null,"drawable");
            if(name!=null)names.putIfAbsent(name,category[0]);
        };
        try {visit(res,pkg,"drawable",collect);}catch(Exception missing) { /* appfilter is the alternate catalogue. */ }
        if(names.isEmpty())visit(res,pkg,"appfilter",collect);
        return names;
    }
    static String mapped(Context c,String pkg,android.content.ComponentName component) {
        try {
            Resources r=c.getPackageManager().getResourcesForApplication(pkg);
            return IconThemes.name(c,pkg,component,r);
        } catch(Exception e){return null;}
    }
}
