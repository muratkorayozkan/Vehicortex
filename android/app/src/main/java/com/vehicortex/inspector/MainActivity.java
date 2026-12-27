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
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(24,24,24,24);
        TextView title = new TextView(this);
        title.setText("VEHICORTEX   |   Development laboratory");
        title.setTextSize(22); layout.addView(title);
        LinearLayout navigation = new LinearLayout(this);
        addButton(navigation,"Camera probe",v -> startActivity(new Intent(this,CameraProbe.class)));
        addButton(navigation,"Vehicle explorer",v -> startActivity(new Intent(this,VehicleExplorer.class)));
        addButton(navigation,"CAN log",v -> startActivity(new Intent(this,CanLab.class)));
        layout.addView(navigation);
        LinearLayout labs = new LinearLayout(this);
        addButton(labs,"Offline BEV",v -> startActivity(new Intent(this,VisionLab.class)));
        addButton(labs,"Dashboard demo",v -> startActivity(new Intent(this,DemoDashboard.class)));
        addButton(labs,"BLE discovery",v -> startActivity(new Intent(this,BleExplorer.class)));
        layout.addView(labs);
        LinearLayout reports = new LinearLayout(this);
        addButton(reports,"Refresh report",v -> refresh());
        addButton(reports,"Save JSON",v -> ReportFiles.choose(this,81,"Vehicortex-hardware.json","application/json"));
        addButton(reports,"Share JSON",v -> {
            if(report.length()>50000){Toast.makeText(this,"Report is large. Use Save JSON.",Toast.LENGTH_LONG).show();return;}
            Intent intent=new Intent(Intent.ACTION_SEND);intent.setType("text/plain");intent.putExtra(Intent.EXTRA_TEXT,report);
            try{startActivity(Intent.createChooser(intent,"Export hardware report"));}catch(Exception e){Toast.makeText(this,"Use Save JSON",Toast.LENGTH_LONG).show();}
        });
        layout.addView(reports);
        output = new TextView(this); output.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this); scroll.addView(output);
        layout.addView(scroll, new LinearLayout.LayoutParams(-1,0,1));
        setContentView(layout);
        refresh();
    }
    private void addButton(LinearLayout row,String label,android.view.View.OnClickListener action){
        Button b=new Button(this);b.setText(label);b.setOnClickListener(action);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==81&&result==RESULT_OK&&data!=null&&data.getData()!=null)ReportFiles.write(this,data.getData(),report);
    }
    private void refresh() {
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
            report = root.toString(2);
        } catch(Exception e) { report = "{\"error\":\"report_generation_failed\"}"; }
        output.setText(report);
    }
}

