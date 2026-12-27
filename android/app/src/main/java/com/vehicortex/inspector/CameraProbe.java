package com.vehicortex.inspector;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.TextureView;
import android.widget.*;
import android.view.ViewGroup;

@SuppressWarnings("deprecation")
public class CameraProbe extends Activity implements TextureView.SurfaceTextureListener {
    private Camera camera;
    private TextureView texture;
    private TextView status;
    private boolean active;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        status = new TextView(this);
        status.setText("Parked testing only. Camera1 ID 0. Preview is not a driving aid.");
        Button close = new Button(this); close.setText("Close preview");
        close.setOnClickListener(v -> finish());
        texture = new TextureView(this);
        texture.setSurfaceTextureListener(this);
        layout.addView(status); layout.addView(close);
        layout.addView(texture,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(layout);
    }
    @Override protected void onResume() {
        super.onResume(); active=true;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA},1);
        else startPreview();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g) {
        super.onRequestPermissionsResult(r,p,g);
        if(r==1 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED) startPreview();
        else status.setText("Camera permission denied");
    }
    private void startPreview() {
        if(!active || camera!=null || !texture.isAvailable() || checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) return;
        try {
            camera=Camera.open(0);
            camera.setPreviewTexture(texture.getSurfaceTexture());
            camera.startPreview();
            Camera.Size size=camera.getParameters().getPreviewSize();
            status.setText("Camera1 ID 0 preview: "+size.width+" x "+size.height+" (verify actual image)");
        } catch(Exception e) { release(); status.setText("Camera1 error: "+e); }
    }
    private void release() {
        if(camera!=null) { try { camera.stopPreview(); } catch(Exception ignored) {} try { camera.release(); } catch(Exception ignored) {} camera=null; }
    }
    @Override protected void onPause() { active=false; release(); super.onPause(); }
    @Override public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){startPreview();}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s){release();return true;}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s){}
}
