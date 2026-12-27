package com.vehicortex.inspector;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.content.Intent;
import android.content.Context;
import android.hardware.camera2.*;
import android.hardware.usb.*;
import android.app.ActivityManager;
import android.widget.*;
import org.json.*;

public class MainActivity extends Activity {
    private TextView output;
    private String report = "";
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(10),dp(16),dp(10));
        TextView title = new TextView(this);title.setText("Vehicortex");title.setTextSize(26);title.setTextColor(0xffe8f5f5);root.addView(title);
        TextView subtitle=new TextView(this);subtitle.setText("Development lab • offline and parked diagnostics");subtitle.setTextColor(0xff91a8ba);root.addView(subtitle);
        LinearLayout body=new LinearLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.VERTICAL);
        ScrollView navScroll=new ScrollView(this);navScroll.addView(nav);body.addView(navScroll,new LinearLayout.LayoutParams(0,-1,2));
        section(nav,"VISION AND PARKING");
        module(nav,"Offline vision","Ground-plane warp, pose matching and history",VisionLab.class);
        module(nav,"Dashboard simulation","Steering path and virtual vehicle signals",DemoDashboard.class);
        section(nav,"DIAGNOSTICS");
        module(nav,"Vehicle explorer","Vendor package and report export",VehicleExplorer.class);
        module(nav,"CAN log analyser","Recorded CAN frames and OBD data candidates",CanLab.class);
        module(nav,"Camera probe","Manual, parked-only diagnostic session",CameraProbe.class);
        // Existing BLE experiment retained, but deliberately de-prioritized until ESP32 is connected.
        section(nav,"DEFERRED");
        module(nav,"BLE discovery","Advertisements only — ESP32 integration deferred",BleExplorer.class);
        LinearLayout reportPanel=new LinearLayout(this);reportPanel.setOrientation(LinearLayout.VERTICAL);reportPanel.setPadding(dp(10),0,0,0);
        body.addView(reportPanel,new LinearLayout.LayoutParams(0,-1,3));
        section(reportPanel,"HARDWARE REPORT");
        LinearLayout reports = new LinearLayout(this);
        addButton(reports,"Refresh",v -> refresh());
        addButton(reports,"Save JSON",v -> {if(!report.isEmpty())ReportFiles.choose(this,81,"Vehicortex-hardware.json","application/json");});
        addButton(reports,"Share",v -> {
            if(report.isEmpty())return;
            if(report.length()>50000){Toast.makeText(this,"Report is large. Use Save JSON.",Toast.LENGTH_LONG).show();return;}
            Intent intent=new Intent(Intent.ACTION_SEND);intent.setType("text/plain");intent.putExtra(Intent.EXTRA_TEXT,report);
            try{startActivity(Intent.createChooser(intent,"Export hardware report"));}catch(Exception e){Toast.makeText(this,"Use Save JSON",Toast.LENGTH_LONG).show();}
        });
        reportPanel.addView(reports);
        output = new TextView(this);output.setTextIsSelectable(true);output.setTextSize(13);output.setPadding(dp(6),dp(6),dp(6),dp(6));
        ScrollView scroll = new ScrollView(this);scroll.setBackgroundColor(0xff132332);scroll.addView(output);
        reportPanel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);refresh();
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private void section(LinearLayout parent,String label){
        TextView t=new TextView(this);t.setText(label);t.setTextSize(12);t.setTextColor(0xff76d8d1);t.setPadding(dp(4),dp(8),0,dp(4));parent.addView(t);
    }
    private void module(LinearLayout parent,String title,String detail,Class<? extends Activity> screen){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12),dp(9),dp(12),dp(9));card.setBackgroundColor(0xff192c3c);card.setFocusable(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(3),0,dp(3));parent.addView(card,lp);
        TextView name=new TextView(this);name.setText(title);name.setTextSize(17);card.addView(name);
        TextView desc=new TextView(this);desc.setText(detail);desc.setTextSize(12);desc.setTextColor(0xffa9bcc9);card.addView(desc);
        card.setContentDescription(title+". "+detail);card.setOnClickListener(v->startActivity(new Intent(this,screen)));
    }
    private void addButton(LinearLayout row,String label,android.view.View.OnClickListener action){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setOnClickListener(action);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==81&&result==RESULT_OK&&data!=null&&data.getData()!=null&&!report.isEmpty())ReportFiles.write(this,data.getData(),report);
    }
    private boolean scanning;
    private void refresh(){
        if(scanning)return;
        scanning=true;report="";output.setText("Collecting read-only hardware metadata…");
        new Thread(()->{
            String result=generateReport();
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;report=result;output.setText(report.length()>40000?report.substring(0,40000)+"\n[Display truncated; Save JSON retains full report]":report);scanning=false;});
        },"hardware-inventory").start();
    }
    private String generateReport() {
        JSONObject root = new JSONObject();
        try {
            root.put("schema_version",2);
            root.put("manufacturer",Build.MANUFACTURER);
            root.put("model",Build.MODEL);
            root.put("device",Build.DEVICE);
            root.put("board",Build.BOARD);
            root.put("hardware",Build.HARDWARE);
            root.put("android",Build.VERSION.RELEASE);
            root.put("sdk",Build.VERSION.SDK_INT);
            root.put("build_display",Build.DISPLAY);
            root.put("abis",new JSONArray(java.util.Arrays.asList(Build.SUPPORTED_ABIS)));
            ActivityManager am = (ActivityManager)getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo(); am.getMemoryInfo(mem);
            root.put("ram_bytes",mem.totalMem);
            root.put("gles",am.getDeviceConfigurationInfo().getGlEsVersion());
            android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(dm);
            root.put("screen_width",dm.widthPixels); root.put("screen_height",dm.heightPixels);
            JSONArray cameras = new JSONArray();
            try {
                CameraManager cm = (CameraManager)getSystemService(CAMERA_SERVICE);
                for(String id : cm.getCameraIdList()) {
                    JSONObject c = new JSONObject(); c.put("id",id);
                    CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                    c.put("lens_facing",cc.get(CameraCharacteristics.LENS_FACING));
                    c.put("hardware_level",cc.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL));
                    android.hardware.camera2.params.StreamConfigurationMap map = cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                    if(map!=null) {
                        JSONArray sizes=new JSONArray();
                        android.util.Size[] supported=map.getOutputSizes(android.graphics.ImageFormat.YUV_420_888);
                        if(supported!=null) for(android.util.Size size:supported) sizes.put(size.toString());
                        c.put("yuv_sizes",sizes);
                        c.put("formats",new JSONArray(map.getOutputFormats()));
                    }
                    JSONArray fps=new JSONArray();
                    android.util.Range<Integer>[] ranges=cc.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
                    if(ranges!=null) for(android.util.Range<Integer> range:ranges) fps.put(range.toString());
                    c.put("fps_ranges",fps);
                    cameras.put(c);
                }
                root.put("camera2_status","enumerated_not_opened");
            } catch(Exception e) { root.put("camera2_status",e.getClass().getSimpleName()); }
            root.put("camera2",cameras);
            JSONArray usb = new JSONArray();
            try {
                UsbManager um = (UsbManager)getSystemService(USB_SERVICE);
                for(UsbDevice d : um.getDeviceList().values()) {
                    JSONObject u = new JSONObject();
                    u.put("vid",d.getVendorId()); u.put("pid",d.getProductId());
                    JSONArray interfaces = new JSONArray();
                    for(int i=0;i<d.getInterfaceCount();i++) interfaces.put(d.getInterface(i).getInterfaceClass());
                    u.put("interface_classes",interfaces); usb.put(u);
                }
                root.put("usb_status","enumerated_not_opened");
            } catch(Exception e) { root.put("usb_status",e.getClass().getSimpleName()); }
            root.put("usb",usb);
            root.put("kernel",System.getProperty("os.version"));
            JSONArray apps=new JSONArray();
            android.content.pm.PackageManager pm=getPackageManager();
            for(android.content.pm.PackageInfo info:pm.getInstalledPackages(android.content.pm.PackageManager.GET_SERVICES)) {
                if(info.applicationInfo==null || (info.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM)==0) continue;
                JSONObject app=new JSONObject();
                app.put("package",info.packageName);
                app.put("version",info.versionName);
                JSONArray services=new JSONArray();
                if(info.services!=null) for(android.content.pm.ServiceInfo service:info.services) {
                    JSONObject entry=new JSONObject();
                    entry.put("name",service.name); entry.put("exported",service.exported); entry.put("permission",service.permission);
                    services.put(entry);
                }
                app.put("services",services); apps.put(app);
            }
            root.put("visible_system_apps",apps);
            root.put("package_visibility","May be restricted by Android");
            root.put("camera1_count",android.hardware.Camera.getNumberOfCameras());
            return root.toString(2);
        } catch(Exception e) { return "{\"error\":\"report_generation_failed\"}"; }
    }
}

