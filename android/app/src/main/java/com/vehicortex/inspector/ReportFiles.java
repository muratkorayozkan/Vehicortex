package com.vehicortex.inspector;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class ReportFiles {
    static void choose(Activity a,int request,String name,String mime){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(mime);i.putExtra(Intent.EXTRA_TITLE,name);
        try{a.startActivityForResult(i,request);}catch(Exception e){Toast.makeText(a,"Document picker unavailable",Toast.LENGTH_LONG).show();}
    }
    static void write(Activity a,Uri uri,String payload){
        new Thread(()->{
            String status;
            try(OutputStream out=a.getContentResolver().openOutputStream(uri,"w")){
                if(out==null)throw new IOException("No output stream");
                out.write(payload.getBytes(StandardCharsets.UTF_8));status="Report saved";
            }catch(Exception e){status="Save failed: "+e.getClass().getSimpleName();}
            final String message=status;
            a.runOnUiThread(()->{if(!a.isDestroyed())Toast.makeText(a,message,Toast.LENGTH_LONG).show();});
        },"report-save").start();
    }
}
