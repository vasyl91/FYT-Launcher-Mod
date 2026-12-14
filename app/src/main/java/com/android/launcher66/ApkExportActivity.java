package com.android.launcher66;

import android.app.Activity;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.io.*;
import java.util.zip.*;

public final class ApkExportActivity extends Activity {
    private static final int DESTINATION=1;
    private String[] sources;

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putStringArray("sources",sources);
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(state!=null) { sources=state.getStringArray("sources"); return; }
        try {
            String pkg=getIntent().getStringExtra("package");
            ApplicationInfo info=getPackageManager().getApplicationInfo(pkg,0);
            boolean split=info.splitSourceDirs!=null && info.splitSourceDirs.length>0;
            Intent target=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(split?"application/zip":"application/vnd.android.package-archive")
                    .putExtra(Intent.EXTRA_TITLE,pkg+(split?".apks":".apk"));
            sources=paths(info);
            startActivityForResult(target,DESTINATION);
        } catch(Exception e) { PopupOperations.unavailable(this);finish(); }
    }
    private static String[] paths(ApplicationInfo app) {
        int count=app.splitSourceDirs==null?0:app.splitSourceDirs.length;
        String[] result=new String[count+1];result[0]=app.sourceDir;
        if(count>0) System.arraycopy(app.splitSourceDirs,0,result,1,count);
        return result;
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=DESTINATION) return;
        if(result!=RESULT_OK || data==null || data.getData()==null){
            Toast.makeText(this,R.string.apk_cancelled,Toast.LENGTH_SHORT).show();finish();return;
        }
        Context context=getApplicationContext();
        Uri target=data.getData();
        new Thread(()->{
            int completed=0;
            boolean[] wrote={false};
            try(OutputStream out=context.getContentResolver().openOutputStream(target,"wt")) {
                if(out==null || sources==null) throw new IOException();
                if(sources.length==1) { copy(sources[0],out,wrote); completed++; }
                else try(ZipOutputStream zip=new ZipOutputStream(out)) {
                    for(String path:sources) {
                        zip.putNextEntry(new ZipEntry(new File(path).getName()));
                        copy(path,zip,wrote);zip.closeEntry();completed++;
                    }
                }
            } catch(Exception e) {
                String message=wrote[0] && sources!=null ? context.getString(R.string.apk_partial,completed,sources.length) : context.getString(R.string.apk_failed);
                runOnUiThread(()->Toast.makeText(context,message,Toast.LENGTH_LONG).show());
                return;
            }
            runOnUiThread(()->Toast.makeText(context,R.string.apk_saved,Toast.LENGTH_LONG).show());
        },"APK export").start();
        finish();
    }
    private static void copy(String path,OutputStream out,boolean[] wrote) throws IOException {
        try(InputStream in=new FileInputStream(path)) {
            byte[] buf=new byte[65536];int n;
            while((n=in.read(buf))!=-1) { out.write(buf,0,n); wrote[0]=true; }
        }
    }
}
