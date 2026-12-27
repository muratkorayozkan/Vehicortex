package com.vehicortex.inspector;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.TextureView;
import android.widget.*;
import java.util.zip.CRC32;

@SuppressWarnings("deprecation")
public class CameraProbe extends Activity implements TextureView.SurfaceTextureListener {
    private Camera camera;
    private TextureView texture;
    private TextView status;
    private boolean active;
    private final Handler handler = new Handler();
    private final StringBuilder log = new StringBuilder();
    private long frames, changed, lastFrame, lastChange, previousCrc, lastSample, sampleFrames;
    private int width, height, format, bytes;
    private String params = "", error = "";
    private double fps;
    private final CRC32 crc = new CRC32();
    private void event(String s) {
        if(log.length()>24000) log.delete(0,12000);
        log.append(System.currentTimeMillis()).append(" ").append(s).append('\n');
    }
    private final Runnable tick = new Runnable() {
        public void run() {
            long now=SystemClock.elapsedRealtime();
            if(lastSample>0 && now>lastSample) fps=(frames-sampleFrames)*1000.0/(now-lastSample);
            sampleFrames=frames; lastSample=now;
            String state=camera==null?"CLOSED":lastFrame==0 || now-lastFrame>1500?"NO RECENT CALLBACK":now-lastChange>2000?"UNCHANGED SAMPLES - signal unverified":"CHANGING SAMPLES - signal unverified";
            String report=width+"x"+height+" format="+format+" bytes="+bytes+" | FPS "+String.format(java.util.Locale.US,"%.1f",fps)+" | frames "+frames+" changes "+changed+" | "+state;
            status.setText(report+"\n"+error+"\nParked diagnostics only; image may be stale.");
            if(active) handler.postDelayed(this,1000);
        }
    };
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout layout=new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL);
        status=new TextView(this);
        Button close=new Button(this); close.setText("Close preview"); close.setOnClickListener(v->finish());
        Button share=new Button(this); share.setText("Share diagnostic report");
        share.setOnClickListener(v->{
            Intent i=new Intent(Intent.ACTION_SEND); i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT,status.getText()+"\n"+params+"\n"+log);
            startActivity(Intent.createChooser(i,"Share camera diagnostics"));
        });
        texture=new TextureView(this); texture.setSurfaceTextureListener(this);
        layout.addView(status); layout.addView(close); layout.addView(share);
        layout.addView(texture,new LinearLayout.LayoutParams(-1,0,1)); setContentView(layout);
    }
    @Override protected void onResume() {
        super.onResume(); active=true; event("onResume"); lastSample=0; handler.post(tick);
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA},1);
        else startPreview();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g) {
        super.onRequestPermissionsResult(r,p,g);
        if(r==1 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED) startPreview();
        else error="Camera permission denied";
    }
    private void startPreview() {
        if(!active || camera!=null || !texture.isAvailable() || checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) return;
        try {
            error=""; camera=Camera.open(0);
            Camera.Parameters p=camera.getParameters();
            Camera.Size size=p.getPreviewSize(); width=size.width; height=size.height; format=p.getPreviewFormat();
            params=p.flatten(); lastFrame=0; lastChange=SystemClock.elapsedRealtime(); previousCrc=-1;
            camera.setPreviewTexture(texture.getSurfaceTexture());
            camera.setErrorCallback((code,c)->{error="Camera error "+code; event(error);});
            int bits=ImageFormat.getBitsPerPixel(format);
            if(bits>0 && format!=ImageFormat.YV12) {
                int capacity=(int)(((long)width*height*bits+7)/8);
                camera.setPreviewCallbackWithBuffer((data,c)->{
                    if(c!=camera || data==null) return;
                    try {
                        long now=SystemClock.elapsedRealtime(); frames++; bytes=data.length; lastFrame=now;
                        crc.reset();
                        for(int j=0;j<data.length;j+=97) crc.update(data[j]&255);
                        long hash=crc.getValue();
                        if(hash!=previousCrc){changed++;lastChange=now;previousCrc=hash;}
                    } finally { if(c==camera) c.addCallbackBuffer(data); }
                });
                for(int j=0;j<3;j++) camera.addCallbackBuffer(new byte[capacity]);
            } else {error="Raw callback not configured for format "+format; event(error);}
            camera.startPreview(); event("preview started "+width+"x"+height+" format="+format);
        } catch(Exception e){error=e.toString();event(error);release();}
    }
    private void release() {
        if(camera!=null){
            try{camera.setPreviewCallbackWithBuffer(null);}catch(Exception ignored){}
            try{camera.stopPreview();}catch(Exception ignored){}
            try{camera.release();}catch(Exception ignored){}
            camera=null;event("camera released");
        }
    }
    @Override protected void onPause(){active=false;handler.removeCallbacks(tick);event("onPause frames="+frames+" changes="+changed);release();super.onPause();}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){startPreview();}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s){release();return true;}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s){}
}
