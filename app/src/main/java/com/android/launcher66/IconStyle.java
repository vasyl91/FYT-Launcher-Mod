package com.android.launcher66;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;

public final class IconStyle {
    public static final String[] BASIC = {"Default","Round","Squircle","Rounded square","Flower"};
    public static final String[] MORE = {"Square","Crop","Pentagon","Hexagon (flat)","Hexagon (point)",
            "Heptagon","Octagon","Teardrop","Pebble","Vessel"};
    private IconStyle() {}

    public static Drawable sample(Context c,String shape) {
        return sample(c,shape,c.getColor(R.color.gray_medium));
    }

    public static Drawable sample(Context c, String shape, int color) {
        if ("Default".equals(shape)) {
            AdaptiveIconDrawable system = new AdaptiveIconDrawable(new ColorDrawable(color), null);
            system.setBounds(0, 0, 100, 100);
            Path outline = new Path(system.getIconMask());
            if (outline.isEmpty()) return sample(c, "Squircle", color);
            ShapeDrawable sample = new ShapeDrawable(new android.graphics.drawable.shapes.PathShape(outline, 100, 100));
            sample.setIntrinsicWidth(100);
            sample.setIntrinsicHeight(100);
            sample.getPaint().setColor(color);
            return sample;
        }
        return mask(new ColorDrawable(color),shape);
    }

    public static Drawable mask(Drawable source,String shape) {
        if (source == null || "Default".equals(shape)) return source;
        return new DrawableWrapper(source) {
            private final Path path = new Path();
            @Override protected void onBoundsChange(Rect bounds) {
                super.onBoundsChange(bounds);
                path.reset();
                float radius = Math.min(bounds.width(),bounds.height()) / 2f;
                float cx = bounds.exactCenterX(), cy = bounds.exactCenterY();
                if ("Round".equals(shape)) path.addCircle(cx,cy,radius,Path.Direction.CW);
                else if ("Rounded square".equals(shape) || "Square".equals(shape) || "Teardrop".equals(shape)) {
                    float r = "Square".equals(shape) ? 0 : radius * 0.44f;
                    float[] corners = {r,r,r,r,r,r,r,r};
                    if ("Teardrop".equals(shape)) corners = new float[]{radius,radius,radius,radius,0,0,radius,radius};
                    path.addRoundRect(new RectF(cx-radius,cy-radius,cx+radius,cy+radius),corners,Path.Direction.CW);
                } else {
                    int n = "Pentagon".equals(shape) ? 5 : shape.startsWith("Hexagon") ? 6 :
                            "Heptagon".equals(shape) ? 7 : "Octagon".equals(shape) || "Crop".equals(shape) ? 8 : 96;
                    for (int i=0;i<n;i++) {
                        double a = 2*Math.PI*i/n - ("Hexagon (flat)".equals(shape) ? 0 : Math.PI/2);
                        if ("Crop".equals(shape)) a += Math.PI/8;
                        double x = Math.cos(a), y = Math.sin(a);
                        if ("Squircle".equals(shape) || "Crop".equals(shape)) {
                            x = Math.copySign(Math.sqrt(Math.abs(x)),x);
                            y = Math.copySign(Math.sqrt(Math.abs(y)),y);
                        } else if ("Flower".equals(shape)) {
                            // Four broad lobes with shallow valleys, measured from the shape picker reference.
                            double radiusFactor = .943 + .067 * Math.cos(4 * a) - .010 * Math.cos(8 * a);
                            x *= radiusFactor;
                            y *= radiusFactor;
                        } else if ("Pebble".equals(shape)) {
                            x *= 0.90 + 0.10*Math.sin(3*a); y *= 0.92 + 0.08*Math.cos(3*a);
                        } else if ("Vessel".equals(shape)) x *= 0.83 + 0.17*y;
                        float px = cx+(float)x*radius, py=cy+(float)y*radius;
                        if(i==0) path.moveTo(px,py); else path.lineTo(px,py);
                    }
                    path.close();
                }
            }
            @Override public void draw(Canvas canvas) {
                int save=canvas.save(); canvas.clipPath(path); super.draw(canvas); canvas.restoreToCount(save);
            }
            @Override public int getIntrinsicWidth() { return Math.max(24,super.getIntrinsicWidth()); }
            @Override public int getIntrinsicHeight() { return Math.max(24,super.getIntrinsicHeight()); }
        };
    }
}
