package com.vehicortex.inspector;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class ReportFiles {
    private interface Payload {void write(OutputStream out)throws IOException;}
    static void choose(Activity a,int request,String name,String mime){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(mime);i.putExtra(Intent.EXTRA_TITLE,name);
        try{a.startActivityForResult(i,request);}catch(Exception e){Toast.makeText(a,"Document picker unavailable",Toast.LENGTH_LONG).show();}
    }
    static void write(Activity a,Uri uri,String payload){
        new Thread(()->{
            String status;
            try{writePayload(a,uri,payload);status="Report saved";}
            catch(Exception e){status="Save failed: "+e.getClass().getSimpleName();}
            notify(a,status);
        },"report-save").start();
    }
    private static void writePayload(Activity a,Uri uri,String payload)throws IOException{
        try(OutputStream out=a.getContentResolver().openOutputStream(uri,"w")){
            if(out==null)throw new IOException("No output stream");
            out.write(payload.getBytes(StandardCharsets.UTF_8));
        }
    }
    static void downloads(Activity a,String stem,String extension,String mime,String payload){
        if(Build.VERSION.SDK_INT<29){notify(a,"Use document picker on Android 9 or older");return;}
        new Thread(()->notify(a,saveDownload(a,stem,extension,mime,out->out.write(payload.getBytes(StandardCharsets.UTF_8)))),"downloads-save").start();
    }
    /** Called on a worker; caller owns and retains the bitmap until this returns. */
    static String bitmapDownload(Activity a,String stem,Bitmap bitmap){
        if(Build.VERSION.SDK_INT<29)return "Use document picker on Android 9 or older";
        return saveDownload(a,stem,".png","image/png",out->{if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG compression failed");});
    }
    @android.annotation.TargetApi(29)
    private static String saveDownload(Activity a,String stem,String extension,String mime,Payload payload){
        Uri uri=null;String result;
        String filename=stem+"-"+System.currentTimeMillis()+"-"+java.util.UUID.randomUUID().toString().substring(0,8)+extension;
        try{
            ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,filename);
            values.put(MediaStore.MediaColumns.MIME_TYPE,mime);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Vehicortex");
            values.put(MediaStore.MediaColumns.IS_PENDING,1);
            uri=a.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new IOException("No download URI");
            try(OutputStream out=a.getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("No output stream");payload.write(out);}
            ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);
            if(a.getContentResolver().update(uri,ready,null,null)<1)throw new IOException("Unable to publish download");
            result="Saved to Download/Vehicortex: "+filename;
        }catch(Exception e){
            if(uri!=null)try{a.getContentResolver().delete(uri,null,null);}catch(Exception ignored){}
            result="Downloads failed: "+e.getClass().getSimpleName();
        }
        return result;
    }
    private static void notify(Activity a,String message){
        a.runOnUiThread(()->{if(!a.isDestroyed())Toast.makeText(a,message,Toast.LENGTH_LONG).show();});
    }
}
