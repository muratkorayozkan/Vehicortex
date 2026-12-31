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
    private String technicalExport="";
    private ScrollView navScroll;
    private LinearLayout reportPanel;
    private Button homeButton;
    private ScrollView homePanel;
    private LinearLayout assistantPanel;
    private static final int HOME=0, REPORT=1, MODULES=2, ASSISTANT=3;
    private int currentScreen=HOME;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(state!=null)technicalExport=state.getString("technicalExport","");
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(12),dp(8),dp(12),dp(8));
        LinearLayout header=new LinearLayout(this);header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title=new TextView(this);title.setText("Vehicortex");title.setTextSize(24);title.setTextColor(0xffe8f5f5);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        homeButton=new Button(this);homeButton.setAllCaps(false);homeButton.setText("Home");
        homeButton.setOnClickListener(v->showScreen(HOME));
        header.addView(homeButton,new LinearLayout.LayoutParams(-2,-2));root.addView(header);
        TextView subtitle=new TextView(this);subtitle.setText("Development lab • offline and parked diagnostics");subtitle.setTextColor(0xff91a8ba);root.addView(subtitle);
        android.widget.FrameLayout body=new android.widget.FrameLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.VERTICAL);
        navScroll=new ScrollView(this);navScroll.setFillViewport(true);navScroll.addView(nav);
        body.addView(navScroll,new android.widget.FrameLayout.LayoutParams(-1,-1));
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int columns=wide && getResources().getConfiguration().screenWidthDp>=600?3:2;
        homePanel=new ScrollView(this);homePanel.setFillViewport(true);
        LinearLayout home=new LinearLayout(this);home.setOrientation(LinearLayout.VERTICAL);home.setGravity(android.view.Gravity.CENTER_VERTICAL);
        homePanel.addView(home);body.addView(homePanel,new android.widget.FrameLayout.LayoutParams(-1,-1));
        LinearLayout choices=new LinearLayout(this);choices.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);home.addView(choices,new LinearLayout.LayoutParams(-1,-2));
        homeChoice(choices,"Hardware Report",REPORT,wide);
        homeChoice(choices,"Modules",MODULES,wide);
        LinearLayout second=new LinearLayout(this);second.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);home.addView(second,new LinearLayout.LayoutParams(-1,-2));
        homeChoice(second,"Local Assistant",ASSISTANT,wide);
        Button cameraButton=new Button(this);cameraButton.setAllCaps(false);cameraButton.setText("Camera");cameraButton.setTextSize(18);cameraButton.setMinHeight(dp(88));
        LinearLayout.LayoutParams cameraLp=wide?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2);
        cameraLp.setMargins(dp(4),dp(4),dp(4),dp(4));second.addView(cameraButton,cameraLp);
        cameraButton.setOnClickListener(v->startActivity(new Intent(this,CameraProbe.class).putExtra("viewer",true)));
        assistantPanel=new LinearLayout(this);assistantPanel.setOrientation(LinearLayout.VERTICAL);
        section(assistantPanel,"LOCAL ASSISTANT");body.addView(assistantPanel,new android.widget.FrameLayout.LayoutParams(-1,-1));
        String[] titles={"Offline vision","Dashboard simulation","Vehicle explorer","CAN log analyser","Camera probe","BLE discovery"};
        String[] details={"Ground-plane warp and history","Virtual vehicle signals","Vendor discovery and export","Offline CAN / OBD logs","Manual parked-only diagnostics","Deferred • advertisements only"};
        Class<?>[] screens={VisionLab.class,DemoDashboard.class,VehicleExplorer.class,CanLab.class,CameraProbe.class,BleExplorer.class};
        LinearLayout row=null;
        for(int i=0;i<titles.length;i++){
            if(i%columns==0){row=new LinearLayout(this);nav.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            module(row,titles[i],details[i],screens[i]);
        }
        reportPanel=new LinearLayout(this);reportPanel.setOrientation(LinearLayout.VERTICAL);
        body.addView(reportPanel,new android.widget.FrameLayout.LayoutParams(-1,-1));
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
        if(android.os.Build.VERSION.SDK_INT>=29)addButton(reports,"Downloads",v->{if(!report.isEmpty())ReportFiles.downloads(this,"Vehicortex-hardware",".json","application/json",report);});
        reportPanel.addView(reports);
        LinearLayout safeRow=new LinearLayout(this);
        addButton(safeRow,"Technical summary",v->exportTechnicalSummary(false));
        addButton(safeRow,"Diagnostic bundle",v->exportTechnicalSummary(true));
        reportPanel.addView(safeRow);
        output = new TextView(this);output.setTextIsSelectable(true);output.setTextSize(13);output.setPadding(dp(6),dp(6),dp(6),dp(6));
        ScrollView scroll = new ScrollView(this);scroll.setBackgroundColor(0xff132332);scroll.addView(output);
        reportPanel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);showScreen(state==null?HOME:state.getInt("screen",HOME));
    }
    private void homeChoice(LinearLayout parent,String label,int screen,boolean wide){
        Button button=new Button(this);button.setAllCaps(false);button.setText(label);button.setTextSize(18);
        button.setMinHeight(dp(88));button.setOnClickListener(v->showScreen(screen));
        LinearLayout.LayoutParams lp=wide?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));parent.addView(button,lp);
    }
    private void showScreen(int screen){
        currentScreen=screen>=HOME&&screen<=ASSISTANT?screen:HOME;
        homePanel.setVisibility(currentScreen==HOME?android.view.View.VISIBLE:android.view.View.GONE);
        navScroll.setVisibility(currentScreen==MODULES?android.view.View.VISIBLE:android.view.View.GONE);
        reportPanel.setVisibility(currentScreen==REPORT?android.view.View.VISIBLE:android.view.View.GONE);
        assistantPanel.setVisibility(currentScreen==ASSISTANT?android.view.View.VISIBLE:android.view.View.GONE);
        homeButton.setVisibility(currentScreen==HOME?android.view.View.GONE:android.view.View.VISIBLE);
        if(currentScreen==REPORT&&report.isEmpty())refresh();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putInt("screen",currentScreen);state.putString("technicalExport",technicalExport);
    }
    @Override public void onBackPressed(){if(currentScreen!=HOME)showScreen(HOME);else super.onBackPressed();}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private void section(LinearLayout parent,String label){
        TextView t=new TextView(this);t.setText(label);t.setTextSize(12);t.setTextColor(0xff76d8d1);t.setPadding(dp(4),dp(8),0,dp(4));parent.addView(t);
    }
    private void module(LinearLayout parent,String title,String detail,Class<?> screen){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10),dp(8),dp(10),dp(8));card.setBackgroundColor(0xff192c3c);card.setFocusable(true);card.setMinimumHeight(dp(82));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));parent.addView(card,lp);
        TextView name=new TextView(this);name.setText(title);name.setTextSize(16);card.addView(name);
        TextView desc=new TextView(this);desc.setText(detail);desc.setTextSize(12);desc.setTextColor(0xffa9bcc9);card.addView(desc);
        card.setContentDescription(title+". "+detail);card.setOnClickListener(v->startActivity(new Intent(this,screen)));
    }
    private void addButton(LinearLayout row,String label,android.view.View.OnClickListener action){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setOnClickListener(action);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==81&&result==RESULT_OK&&data!=null&&data.getData()!=null&&!report.isEmpty())ReportFiles.write(this,data.getData(),report);
        if(request==82&&result==RESULT_OK&&data!=null&&data.getData()!=null&&!technicalExport.isEmpty()){ReportFiles.write(this,data.getData(),technicalExport);technicalExport="";}
        else if(request==82)technicalExport="";
    }
    /** Deliberately allowlist technical fields. The original hardware report remains local and separate. */
    private void exportTechnicalSummary(boolean bundle){
        if(report.isEmpty()){Toast.makeText(this,"Refresh hardware report first",Toast.LENGTH_LONG).show();return;}
        try{JSONObject raw=new JSONObject(report),safe=new JSONObject();
            if(raw.has("error"))throw new JSONException("Report unavailable");
            safe.put("schema_version",1);safe.put("scope","technical_summary_no_device_model_or_packages");
            for(String name:new String[]{"android","sdk","screen_width","screen_height","density_dpi","ram_bytes","gles","camera1_count","camera2_status","usb_status"}){
                if(raw.has(name))safe.put(name,raw.get(name));
            }
            JSONArray camera=raw.optJSONArray("camera2"),usb=raw.optJSONArray("usb");
            safe.put("camera2_count",camera==null?0:camera.length());safe.put("usb_count",usb==null?0:usb.length());
            JSONObject result=safe;
            if(bundle){
                result=new JSONObject();result.put("schema_version",1);result.put("scope","local_privacy_reduced_diagnostic_bundle");
                result.put("hardware",safe);
                JSONObject appInfo=new JSONObject();
                appInfo.put("version",getPackageManager().getPackageInfo(getPackageName(),0).versionName);
                appInfo.put("live_can_verified",false);appInfo.put("vision_physical_calibration_verified",false);
                result.put("inspector",appInfo);
                android.content.SharedPreferences sessions=getSharedPreferences("offline_dashboard_v1",MODE_PRIVATE);
                JSONObject offline=new JSONObject();offline.put("kind","offline_only");
                int archives=0;for(String id:sessions.getString("session_archive_index","").split(",")){
                    if(id.matches("[0-9a-f-]{36}")&&sessions.contains("session_archive."+id))archives++;
                }
                offline.put("archived_count",Math.min(8,archives));
                try{
                    String last=sessions.getString("last_session","");
                    if(!last.isEmpty()){
                        VehicleSession session=VehicleSession.read(new java.io.StringReader(last));
                        offline.put("sample_count",session.samples.size());offline.put("duration_ms",session.duration());
                    }
                }catch(Exception ignored){offline.put("session_status","invalid_or_unavailable");}
                result.put("offline_sessions",offline);
            }
            String payload=result.toString(2);
            String stem=bundle?"Vehicortex-diagnostic-bundle":"Vehicortex-technical-summary";
            String[] options=Build.VERSION.SDK_INT>=29?new String[]{"Save JSON","Save to Downloads"}:new String[]{"Save JSON"};
            new android.app.AlertDialog.Builder(this).setTitle(bundle?"Diagnostic bundle (no raw signals/images)":"Technical summary (no device model)").setItems(options,(d,w)->{
                if(w==1)ReportFiles.downloads(this,stem,".json","application/json",payload);
                else{technicalExport=payload;ReportFiles.choose(this,82,stem+".json","application/json");}
            }).setNegativeButton("Cancel",null).show();
        }catch(Exception e){Toast.makeText(this,"Technical summary unavailable",Toast.LENGTH_LONG).show();}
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
            root.put("screen_width",dm.widthPixels); root.put("screen_height",dm.heightPixels);root.put("density_dpi",dm.densityDpi);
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

