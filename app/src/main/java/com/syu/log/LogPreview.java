package com.syu.log;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.File;

public class LogPreview {
    static LogPreview instance;
    String debugSwith;
    TextView logPreview;
    Context mContext;
    volatile boolean mDebug;
    private volatile boolean destroyed;
    Handler mHandler;
    WindowManager.LayoutParams mParams;
    FrameLayout rootView;
    WindowManager wm;
    StringBuffer logs = new StringBuffer();
    HandlerThread checkWork = new HandlerThread("check work");

    public static LogPreview getInstance(Context mContext, String swith) {
        if (instance == null) {
            instance = new LogPreview(mContext, swith);
        }
        return instance;
    }

    LogPreview(Context mContext, String swith) {
        this.mContext = mContext.getApplicationContext();
        this.wm = (WindowManager) this.mContext.getSystemService(Context.WINDOW_SERVICE);
        this.mHandler = new Handler(Looper.getMainLooper());
        this.debugSwith = swith;
        this.checkWork.start();
        final Handler handler = new Handler(this.checkWork.getLooper());
        Runnable check = new Runnable() { 
            @Override
            public void run() {
                LogPreview.this.checkDebug();
                mHandler.post(LogPreview.this::updateWindow);
                handler.removeCallbacks(this);
                handler.postDelayed(this, 25000L);
            }
        };
        handler.post(check);
    }

    private void updateWindow() {
        if (destroyed || !mDebug) {
            FrameLayout old = rootView;
            rootView = null;
            logPreview = null;
            if (old != null && old.getParent() != null) {
                try {
                    wm.removeView(old);
                } catch (IllegalArgumentException alreadyGone) {
                    android.util.Log.d("LogPreview", "Window already removed");
                }
            }
        } else if (rootView == null) {
            init();
            try {
                wm.addView(rootView, mParams);
            } catch (RuntimeException unavailable) {
                rootView = null;
                logPreview = null;
                android.util.Log.w("LogPreview", "Cannot show log preview", unavailable);
            }
        }
    }

    private void init() {
        this.mParams = new WindowManager.LayoutParams(-1, -1, 0, 0, 2003, 56, 1);
        this.rootView = new FrameLayout(this.mContext) {
            @Override protected void onDetachedFromWindow() {
                super.onDetachedFromWindow();
                if (rootView == this) {
                    rootView = null;
                    logPreview = null;
                }
            }
        };
        this.logPreview = new TextView(this.mContext);
        this.logPreview.setGravity(83);
        this.logPreview.setTextColor(-16711936);
        this.rootView.addView(this.logPreview, new FrameLayout.LayoutParams(-1, -2));
    }

    public void checkDebug() {
        if (this.debugSwith != null && !this.debugSwith.isEmpty()) {
            File file = new File(this.debugSwith);
            this.mDebug = file.exists();
        }
    }

    public void setDebugSwith(String debugSwith) {
        this.debugSwith = debugSwith;
    }

    public void showLogLine(String log) {
        if (this.mDebug) {
            if (this.logs.length() >= 20480) {
                this.logs.replace(0, 4096, "");
            }
            this.logs.append(log + "\n");
            this.mHandler.post(new Runnable() { 
                @Override
                public void run() {
                    if (logPreview != null) logPreview.setText(logs.toString());
                }
            });
        }
    }

    public void destroy() {
        destroyed = true;
        if (instance == this) instance = null;
        checkWork.quit();
        mHandler.removeCallbacksAndMessages(null);
        if (Looper.myLooper() == Looper.getMainLooper()) updateWindow();
        else mHandler.post(this::updateWindow);
    }

    public static void show(String msg) {
        if (instance != null) {
            instance.showLogLine(msg);
        }
    }
}
