package com.android.launcher66;

import android.graphics.Canvas;
import android.graphics.drawable.*;
import java.util.Calendar;

/** ADW appfilter dynamic-clock layer conventions. Updates only while drawn. */
final class ClockIcon extends DrawableWrapper implements Runnable {
    private final LayerDrawable layers;
    private final int[] indexes,defaults;
    ClockIcon(LayerDrawable layers,int[] values) {
        super(layers);this.layers=layers;
        indexes=new int[]{values[0],values[1],values[2]};
        defaults=new int[]{values[3],values[4],values[5]};
    }
    @Override public void draw(Canvas canvas) {
        Calendar time=Calendar.getInstance();
        int minute=time.get(Calendar.MINUTE),second=time.get(Calendar.SECOND);
        set(0,Math.floorMod(time.get(Calendar.HOUR)-defaults[0],12)*60+minute);
        set(1,time.get(Calendar.HOUR)*60+Math.floorMod(minute-defaults[1],60));
        set(2,Math.floorMod(second-defaults[2],60)*10);
        super.draw(canvas);
        long step=indexes[2]>=0?1000L:60000L;
        unscheduleSelf(this);
        scheduleSelf(this,android.os.SystemClock.uptimeMillis()+step-System.currentTimeMillis()%step);
    }
    private void set(int i,int level) {
        if(indexes[i]>=0 && indexes[i]<layers.getNumberOfLayers())layers.getDrawable(indexes[i]).setLevel(level);
    }
    @Override public void run(){invalidateSelf();}
}
