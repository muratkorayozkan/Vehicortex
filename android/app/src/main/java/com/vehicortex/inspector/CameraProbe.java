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
    private boolean requested;
    private android.view.View cover;
    private final Handler handler = new Handler();
    private final StringBuilder log = new StringBuilder();
    private long openedAt;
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
            if(camera!=null && now-openedAt>=20000){requested=false;error="20-second diagnostic session ended";release();}
            if(lastSample>0 && now>lastSample) fps=(frames-sampleFrames)*1000.0/(now-lastSample);
            sampleFrames=frames; lastSample=now;
            String state=camera==null?"CLOSED":lastFrame==0 || now-lastFrame>1500?"NO RECENT CALLBACK":now-lastChange>2000?"UNCHANGED SAMPLES - signal unverified":"CHANGING SAMPLES - signal unverified";
            String report=width+"x"+height+" format="+format+" bytes="+bytes+" | FPS "+String.format(java.util.Locale.US,"%.1f",fps)+" | frames "+frames+" changes "+changed+" | "+state;
            status.setText(report+"\n"+error+"\nParked diagnostics only; image may be stale.");
            if(cover!=null) cover.setVisibility(camera!=null && lastFrame>0 && now-lastFrame<=1500 && now-lastChange<=2000 ? android.view.View.GONE : android.view.View.VISIBLE);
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
            requested=false;release();
            Intent i=new Intent(Intent.ACTION_SEND); i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT,status.getText()+"\n"+params+"\n"+log);
            startActivity(Intent.createChooser(i,"Share camera diagnostics"));
        });
        texture=new TextureView(this); texture.setSurfaceTextureListener(this);
        layout.addView(status);
        LinearLayout row=new LinearLayout(this);
        row.addView(close,new LinearLayout.LayoutParams(0,-2,1));
        row.addView(share,new LinearLayout.LayoutParams(0,-2,1));
        Button save=new Button(this);save.setText("Save TXT");row.addView(save,new LinearLayout.LayoutParams(0,-2,1));
        save.setOnClickListener(v->{requested=false;release();ReportFiles.choose(this,82,"Vehicortex-camera.txt","text/plain");});
        layout.addView(row);
        Button start=new Button(this); start.setText("Start camera (parked only)"); start.setOnClickListener(v->{requested=true; if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.CAMERA},1); else startPreview();}); layout.addView(start);
        Button stop=new Button(this); stop.setText("Release camera"); stop.setOnClickListener(v->{requested=false;release();}); layout.addView(stop);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this); frame.addView(texture,new android.widget.FrameLayout.LayoutParams(-1,-1)); cover=new android.view.View(this); cover.setBackgroundColor(android.graphics.Color.BLACK); frame.addView(cover,new android.widget.FrameLayout.LayoutParams(-1,-1)); layout.addView(frame,new LinearLayout.LayoutParams(-1,0,1)); setContentView(layout);
    }
    @Override protected void onResume() {
        super.onResume(); active=true; event("onResume"); lastSample=0; handler.post(tick);
        requested=false;
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g) {
        super.onRequestPermissionsResult(r,p,g);
        if(r==1 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED) error="Permission granted. Tap Start camera again." ;
        else error="Camera permission denied";
    }
    private void startPreview() {
        if(!requested || !active || !hasWindowFocus() || camera!=null || !texture.isAvailable() || checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) return;
        try {
            error=""; long begin=SystemClock.elapsedRealtime(); camera=Camera.open(0); openedAt=SystemClock.elapsedRealtime(); frames=changed=sampleFrames=0; lastSample=0; event("open ms="+(SystemClock.elapsedRealtime()-begin));
            Camera.Parameters p=camera.getParameters();
            Camera.Size size=p.getPreviewSize(); width=size.width; height=size.height; format=p.getPreviewFormat();
            params=p.flatten(); lastFrame=0; lastChange=SystemClock.elapsedRealtime(); previousCrc=-1;
            camera.setPreviewTexture(texture.getSurfaceTexture());
            camera.setErrorCallback((code,c)->{error="Camera error "+code; event(error); requested=false; release();});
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
            long beginPreview=SystemClock.elapsedRealtime(); camera.startPreview(); event("start ms="+(SystemClock.elapsedRealtime()-beginPreview)); event("preview started "+width+"x"+height+" format="+format);
        } catch(Exception e){error=e.toString();event(error);requested=false;release();}
    }
    private void release() {
        if(cover!=null) cover.setVisibility(android.view.View.VISIBLE);
        long begin=SystemClock.elapsedRealtime();
        if(camera!=null){
            try{camera.setPreviewCallbackWithBuffer(null);}catch(Exception ignored){}
            try{camera.stopPreview();}catch(Exception ignored){}
            try{camera.release();}catch(Exception ignored){}
            camera=null;event("camera released ms="+(SystemClock.elapsedRealtime()-begin));
        }
    }
    @Override protected void onPause(){requested=false;active=false;handler.removeCallbacks(tick);event("onPause frames="+frames+" changes="+changed);release();super.onPause();}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){startPreview();}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s){requested=false;release();return true;}
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!focused){requested=false;release();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==82&&result==RESULT_OK&&data!=null&&data.getData()!=null)
            ReportFiles.write(this,data.getData(),status.getText()+"\n"+params+"\n"+log);
    }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s){}
}

