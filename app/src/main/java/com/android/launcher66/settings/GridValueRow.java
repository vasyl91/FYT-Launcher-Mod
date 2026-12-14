package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.*;
import androidx.preference.*;
import com.android.launcher66.R;

final class GridValueRow extends Preference {
    interface Change { void show(String key,int value); }
    private final int low,high,initial;
    private final Change change;
    private int limit;
    private SharedPreferences prefs;
    private GridValueBar bar;
    private final Preference caption, note;
    GridValueRow(Context c,String key,int title,int min,int max,int value,Change change, Preference caption, Preference note) {
        super(c);
        setKey(key);setPersistent(false);setTitle(title);setSelectable(false);
        setLayoutResource(R.layout.grid_value_slider);
        low=min;high=max;limit=max;initial=value;this.change=change;
        this.caption = caption;
        this.note = note;
        prefs=PreferenceManager.getDefaultSharedPreferences(c);
    }
    void initializeCaption() { render(prefs.getInt(getKey(),initial)); }

    void limit(int available) {
        limit=Math.max(0,Math.min(high,available));
        boolean bound = bar != null && bar.getTag() == this;
        render(bound ? low + bar.getProgress() : prefs.getInt(getKey(),initial));
    }
    private void render(int requested) {
        caption.setTitle(valueTitle(requested));
        if (note != null) note.setVisible(getKey().startsWith("home_margin") || requested>limit);
        updateBar(requested);
    }

    private String valueTitle(int value) {
        return getTitle()+": "+value+"%"+(value>limit ? " ("+limit+"%)" : "");
    }

    private void updateBar(int value) {
        if (bar == null || bar.getTag() != this) return;
        bar.limit((limit-low)/(float)(high-low));
        bar.setProgress(Math.max(0,value-low));
        bar.setContentDescription(valueTitle(value));
    }
    @Override public void onBindViewHolder(PreferenceViewHolder h) {
        super.onBindViewHolder(h);
        bar=(GridValueBar)h.findViewById(R.id.grid_value_bar);
        bar.setTag(this);
        bar.setOnSeekBarChangeListener(null);
        bar.setMax(high-low);
        updateBar(prefs.getInt(getKey(),initial));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            boolean tracking;
            int value;
            public void onStartTrackingTouch(SeekBar s){tracking=true;value=low+s.getProgress();}
            public void onProgressChanged(SeekBar s,int progress,boolean user){
                if(!user)return;
                value=low+progress;render(value);change.show(getKey(),value);
                if(!tracking)save();
            }
            public void onStopTrackingTouch(SeekBar s){tracking=false;save();}
            private void save(){prefs.edit().putInt(getKey(),value).apply();}
        });
    }
}
