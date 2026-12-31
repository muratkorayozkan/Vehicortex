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
    private boolean viewer;
    private boolean permissionAsked;
    private boolean suspended;
    private boolean requested;
    private android.view.View cover;
    private android.widget.FrameLayout previewFrame;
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
            if(!viewer && camera!=null && now-openedAt>=20000){requested=false;error="20-second diagnostic session ended";release();}
            if(viewer && camera!=null && CameraDiagnostics.viewerSignalTimeout(now,openedAt,lastFrame,lastChange)){
                suspended=true;requested=false;error="Image unverified. Reopen Camera to retry.";release();
            }
            fps=CameraDiagnostics.rate(camera!=null,frames,sampleFrames,now,lastSample);
            sampleFrames=frames;lastSample=now;
            refreshStatus();
            if(active) handler.postDelayed(this,viewer?250:1000);
        }
    };
    private String statusText(){
        return CameraDiagnostics.summary(camera!=null,SystemClock.elapsedRealtime(),lastFrame,lastChange,
                width,height,format,bytes,fps,frames,changed)+"\n"+error+"\nParked diagnostics only; image may be stale.";
    }
    private String diagnosticReport(){return statusText()+"\n"+params+"\n"+log;}
    private void refreshStatus(){
        if(status!=null){if(viewer){boolean live=CameraDiagnostics.recentChanging(camera!=null,SystemClock.elapsedRealtime(),lastFrame,lastChange);status.setText(live?"":(error.isEmpty()?"Camera image unavailable":error));status.setVisibility(live?android.view.View.GONE:android.view.View.VISIBLE);}else status.setText(statusText());}
        if(cover!=null)cover.setVisibility(CameraDiagnostics.recentChanging(camera!=null,
                SystemClock.elapsedRealtime(),lastFrame,lastChange)?android.view.View.GONE:android.view.View.VISIBLE);
    }
    private Button action(LinearLayout row,String title,android.view.View.OnClickListener click){
        Button button=new Button(this);button.setText(title);button.setAllCaps(false);
        button.setOnClickListener(click);row.addView(button,new LinearLayout.LayoutParams(0,-2,1));return button;
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        viewer=getIntent().getBooleanExtra("viewer",false);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
        status=new TextView(this);layout.addView(status);
        if(viewer){
            if(b!=null){suspended=b.getBoolean("suspended");permissionAsked=b.getBoolean("permissionAsked");if(suspended)error="Camera released. Reopen Camera to view again.";}
            LinearLayout controls=new LinearLayout(this);layout.addView(controls);
            TextView warning=new TextView(this);warning.setText("Experimental camera • not a driving aid");warning.setGravity(android.view.Gravity.CENTER_VERTICAL);
            controls.addView(warning,new LinearLayout.LayoutParams(0,-2,3));action(controls,"Back",v->finish());
        }else{
        LinearLayout session=new LinearLayout(this);layout.addView(session);
        action(session,"Start camera (parked only)",v->{requested=true;if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},1);else startPreview();});
        action(session,"Release camera",v->{requested=false;release();});
        LinearLayout reports=new LinearLayout(this);layout.addView(reports);
        action(reports,"Close preview",v->finish());
        action(reports,"Share report",v->{
            requested=false;release();
            Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,diagnosticReport());
            try{startActivity(Intent.createChooser(i,"Share camera diagnostics"));}
            catch(Exception e){error="Share unavailable. Use Save TXT.";refreshStatus();}
        });
        action(reports,"Save TXT",v->{requested=false;release();ReportFiles.choose(this,82,"Vehicortex-camera.txt","text/plain");});
        if(android.os.Build.VERSION.SDK_INT>=29)action(reports,"Downloads",v->{requested=false;release();ReportFiles.downloads(this,"Vehicortex-camera",".txt","text/plain",diagnosticReport());});
        }
        texture=new TextureView(this);texture.setSurfaceTextureListener(this);
        previewFrame=new android.widget.FrameLayout(this);
        previewFrame.setBackgroundColor(android.graphics.Color.BLACK);
        previewFrame.addView(texture,new android.widget.FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER));
        cover=new android.view.View(this);cover.setBackgroundColor(android.graphics.Color.BLACK);
        previewFrame.addView(cover,new android.widget.FrameLayout.LayoutParams(-1,-1));
        previewFrame.addOnLayoutChangeListener((v,l,t,r,bot,ol,ot,or,ob)->fitPreview());
        layout.addView(previewFrame,new LinearLayout.LayoutParams(-1,0,1));setContentView(layout);refreshStatus();
    }
    private void fitPreview(){
        if(previewFrame==null||width<=0||height<=0)return;
        int w=previewFrame.getWidth(),h=previewFrame.getHeight();
        if(w<=0||h<=0)return;
        double scale=Math.min(w/(double)width,h/(double)height);
        int fitW=Math.max(1,(int)Math.round(width*scale)),fitH=Math.max(1,(int)Math.round(height*scale));
        android.widget.FrameLayout.LayoutParams current=(android.widget.FrameLayout.LayoutParams)texture.getLayoutParams();
        if(current.width!=fitW||current.height!=fitH)
            texture.setLayoutParams(new android.widget.FrameLayout.LayoutParams(fitW,fitH,android.view.Gravity.CENTER));
    }
    @Override protected void onResume() {
        super.onResume(); active=true; event("onResume"); lastSample=0; handler.post(tick);
        requested=viewer&&!suspended;
        if(requested&&checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED&&!permissionAsked){permissionAsked=true;requestPermissions(new String[]{Manifest.permission.CAMERA},1);}else startPreview();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g) {
        super.onRequestPermissionsResult(r,p,g);
        if(r==1 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED){if(viewer){requested=!suspended;error="";startPreview();}else error="Permission granted. Tap Start camera again.";}
        else {error="Camera permission denied";if(viewer){suspended=true;requested=false;}}
        refreshStatus();
    }
    private void startPreview() {
        if(!requested || !active || !hasWindowFocus() || camera!=null || !texture.isAvailable() || checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) return;
        try {
            error=""; long begin=SystemClock.elapsedRealtime(); camera=Camera.open(0); openedAt=SystemClock.elapsedRealtime(); frames=changed=sampleFrames=0;lastSample=0;fps=0;bytes=0; event("open ms="+(SystemClock.elapsedRealtime()-begin));
            Camera.Parameters p=camera.getParameters();
            Camera.Size size=p.getPreviewSize(); width=size.width; height=size.height; format=p.getPreviewFormat();
            params=p.flatten();fitPreview();lastFrame=0; lastChange=SystemClock.elapsedRealtime(); previousCrc=-1;
            camera.setPreviewTexture(texture.getSurfaceTexture());
            camera.setErrorCallback((code,c)->{if(c!=camera)return;error="Camera error "+code; event(error); requested=false;if(viewer)suspended=true;release();});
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
            long beginPreview=SystemClock.elapsedRealtime(); camera.startPreview(); event("start ms="+(SystemClock.elapsedRealtime()-beginPreview)); event("preview started "+width+"x"+height+" format="+format);refreshStatus();
        } catch(Exception e){error=e.toString();event(error);requested=false;if(viewer)suspended=true;release();}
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
        fps=0;lastSample=0;sampleFrames=frames;refreshStatus();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("suspended",suspended||camera!=null);b.putBoolean("permissionAsked",permissionAsked);}
    @Override protected void onPause(){if(viewer&&camera!=null){suspended=true;error="Camera released. Reopen Camera to view again.";}requested=false;active=false;handler.removeCallbacks(tick);event("onPause frames="+frames+" changes="+changed);release();super.onPause();}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){startPreview();}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s){if(viewer&&camera!=null){suspended=true;error="Camera released. Reopen Camera to view again.";}requested=false;release();return true;}
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!focused){if(viewer&&camera!=null){suspended=true;error="Camera released. Reopen Camera to view again.";}requested=false;release();}
        else if(viewer&&!suspended&&active){requested=true;startPreview();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==82&&result==RESULT_OK&&data!=null&&data.getData()!=null)
            ReportFiles.write(this,data.getData(),diagnosticReport());
    }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s){}
}

