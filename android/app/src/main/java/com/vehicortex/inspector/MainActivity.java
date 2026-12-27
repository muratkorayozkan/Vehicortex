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
        Button scan = new Button(this); scan.setText("Refresh hardware report");
        Button share = new Button(this); share.setText("Share JSON report");
        output = new TextView(this); output.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this); scroll.addView(output);
        layout.addView(scan); layout.addView(share);
        layout.addView(scroll, new LinearLayout.LayoutParams(-1,0,1));
        setContentView(layout);
        scan.setOnClickListener(v -> refresh());
        share.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain"); intent.putExtra(Intent.EXTRA_TEXT, report);
            startActivity(Intent.createChooser(intent,"Export hardware report"));
        });
        refresh();
    }
    private void refresh() {
        JSONObject root = new JSONObject();
        try {
            root.put("schema_version",1);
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
            report = root.toString(2);
        } catch(Exception e) { report = "{\"error\":\"report_generation_failed\"}"; }
        output.setText(report);
    }
}
