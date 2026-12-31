package com.vehicortex.inspector;
import android.app.Activity;
import com.vehicortex.vehicle.OemDiscovery;
import android.os.Bundle;
import android.os.Build;
import android.content.*;
import android.content.pm.*;
import android.view.KeyEvent;
import android.widget.*;
import java.util.Locale;
import java.io.*;
import java.util.zip.*;
import org.json.*;
import android.net.Uri;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class VehicleExplorer extends Activity {
    private TextView output;
    private String inventory="",inventoryPreview="",oemSummary="",pendingSummary="";
    private final StringBuilder events=new StringBuilder();
    private boolean registered;
    private final ArrayList<ApplicationInfo> vendors=new ArrayList<>();
    private JSONArray packages=new JSONArray();
    private CheckBox all;
    private Button scanButton;
    private boolean exporting,scanning;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c, Intent i){
            record("broadcast "+i.getAction());
        }
    };
    private void record(String s){
        if(events.length()>16000) events.delete(0,8000);
        events.append(System.currentTimeMillis()).append(" ").append(s).append('\n');
        output.setText(events+"\n"+inventoryPreview);
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        TextView title=new TextView(this); title.setText("Vehicle Data Explorer — read-only; raw CAN unavailable");
        l.addView(title);
        all=new CheckBox(this); all.setText("Include all visible system packages"); l.addView(all); all.setOnCheckedChangeListener((v,c)->scan());
        LinearLayout discoveryActions=new LinearLayout(this);l.addView(discoveryActions);
        scanButton=new Button(this);scanButton.setText("Scan vendor packages");scanButton.setAllCaps(false);discoveryActions.addView(scanButton,new LinearLayout.LayoutParams(0,-2,1));
        Button share=new Button(this);share.setText("Share discovery report");share.setAllCaps(false);discoveryActions.addView(share,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout buttons=new LinearLayout(this); l.addView(buttons);
        for(int mode=1;mode<=3;mode++){final int m=mode; Button bsave=new Button(this);bsave.setAllCaps(false); bsave.setText(mode==1?"Save TXT":mode==2?"Save JSON":"Export APK ZIP"); buttons.addView(bsave,new LinearLayout.LayoutParams(0,-2,1)); bsave.setOnClickListener(v->choose(m));}
        if(Build.VERSION.SDK_INT>=29){
            LinearLayout local=new LinearLayout(this);l.addView(local);
            Button jsonLocal=new Button(this);jsonLocal.setText("JSON → Downloads");jsonLocal.setAllCaps(false);local.addView(jsonLocal,new LinearLayout.LayoutParams(0,-2,1));jsonLocal.setOnClickListener(v->export(102,null));
            Button zipLocal=new Button(this);zipLocal.setText("APK ZIP → Downloads");zipLocal.setAllCaps(false);local.addView(zipLocal,new LinearLayout.LayoutParams(0,-2,1));zipLocal.setOnClickListener(v->export(103,null));
        }
        Button summaryButton=new Button(this);summaryButton.setText("Save compact OEM summary");summaryButton.setAllCaps(false);l.addView(summaryButton);
        summaryButton.setOnClickListener(v->{
            if(scanning||oemSummary.isEmpty()){record("Wait for a completed package scan");return;}
            if(Build.VERSION.SDK_INT>=29)ReportFiles.downloads(this,"Vehicortex-oem",".json","application/json",oemSummary);
            else {pendingSummary=oemSummary;ReportFiles.choose(this,104,"Vehicortex-oem.json","application/json");}
        });
        output=new TextView(this); output.setTextIsSelectable(true);
        ScrollView scroll=new ScrollView(this); scroll.addView(output); l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(l);
        scanButton.setOnClickListener(v->scan());
        share.setOnClickListener(v->{if(scanning){record("Wait for package scan");return;}if(events.length()+inventory.length()>50000){record("Large report: use Save TXT or Save JSON");return;}Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,events+"\n"+inventory);try{startActivity(Intent.createChooser(i,"Share vehicle discovery"));}catch(Exception e){record("Share unavailable; use Save TXT or Save JSON");}});
        scan();
    }
    private void scan(){
        if(scanning)return;
        scanning=true;all.setEnabled(false);scanButton.setEnabled(false);record("Scanning visible packages in background");
        final boolean includeAll=all.isChecked();
        new Thread(()->{
        StringBuilder s=new StringBuilder("Visible vendor/system package metadata; no service calls\n");
        ArrayList<ApplicationInfo> found=new ArrayList<>();JSONArray metadata=new JSONArray();
        OemDiscovery.Summary hints=new OemDiscovery.Summary();
        JSONArray candidates=new JSONArray();int candidateCount=0;
        String error=null;
        try{
        PackageManager pm=getPackageManager();
        int flags=PackageManager.GET_SERVICES|PackageManager.GET_RECEIVERS|PackageManager.GET_ACTIVITIES|PackageManager.GET_PERMISSIONS;
        for(PackageInfo p:pm.getInstalledPackages(flags)){
            String n=p.packageName.toLowerCase(Locale.ROOT);
            boolean system=p.applicationInfo!=null&&(p.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
            hints.observe(p.packageName);
            OemDiscovery.Family family=OemDiscovery.family(p.packageName);
            if(family!=OemDiscovery.Family.OTHER){
                candidateCount++;
                if(candidates.length()<100){JSONObject hint=new JSONObject();
                    hint.put("package",p.packageName);hint.put("version",p.versionName==null?JSONObject.NULL:p.versionName);
                    hint.put("system",system);hint.put("family",family.name());
                    JSONArray roles=new JSONArray();for(OemDiscovery.Role role:OemDiscovery.roles(p.packageName))roles.put(role.name());
                    hint.put("candidate_roles",roles);candidates.put(hint);
                }
            }
            boolean vendor=family!=OemDiscovery.Family.OTHER||n.contains("nwd")||n.contains("softwinner")||n.contains("allwinner")||n.contains("canbus")||n.contains("hiworld")||n.contains("canbox")||n.equals("com.android.launcher");
            if(!vendor&&!(includeAll&&system))continue;
            if(vendor&&p.applicationInfo!=null)found.add(p.applicationInfo);
            int offset=s.length();
            s.append("\n").append(p.packageName).append(" ").append(p.versionName).append('\n');
            if(p.applicationInfo!=null){s.append(" apk ").append(p.applicationInfo.sourceDir).append("\n native ").append(p.applicationInfo.nativeLibraryDir).append("\n"); if(p.applicationInfo.splitSourceDirs!=null)for(String split:p.applicationInfo.splitSourceDirs)s.append(" split ").append(split).append("\n");}
            if(p.services!=null)for(ServiceInfo x:p.services)s.append(" service ").append(x.name).append(" exported=").append(x.exported).append(" permission=").append(x.permission).append('\n');
            if(p.receivers!=null)for(ActivityInfo x:p.receivers)s.append(" receiver ").append(x.name).append(" exported=").append(x.exported).append(" permission=").append(x.permission).append('\n');
            if(p.activities!=null)for(ActivityInfo x:p.activities)if(x.exported)s.append(" activity ").append(x.name).append(" permission=").append(x.permission).append('\n');
            if(p.requestedPermissions!=null)for(String x:p.requestedPermissions)if(!x.startsWith("android.permission."))s.append(" requested ").append(x).append('\n');
            try{
                JSONObject j=new JSONObject();j.put("package",p.packageName);j.put("version",p.versionName);j.put("vendor_match",vendor);j.put("system",system);
                if(p.applicationInfo!=null){
                    j.put("base_apk",p.applicationInfo.sourceDir);j.put("native_library_dir",p.applicationInfo.nativeLibraryDir);
                    j.put("split_apks",p.applicationInfo.splitSourceDirs==null?new JSONArray():new JSONArray(java.util.Arrays.asList(p.applicationInfo.splitSourceDirs)));
                }
                JSONArray services=new JSONArray(),receivers=new JSONArray(),activities=new JSONArray();
                if(p.services!=null)for(ServiceInfo c:p.services)services.put(component(c.name,c.exported,c.permission));
                if(p.receivers!=null)for(ActivityInfo c:p.receivers)receivers.put(component(c.name,c.exported,c.permission));
                if(p.activities!=null)for(ActivityInfo c:p.activities)activities.put(component(c.name,c.exported,c.permission));
                j.put("services",services);j.put("receivers",receivers);j.put("activities",activities);j.put("metadata",s.substring(offset));metadata.put(j);
            }catch(JSONException ignored){}
        }
        }catch(Exception e){error=e.getClass().getSimpleName();}
        String compact="",header="";
        if(error==null)try{
            JSONObject j=new JSONObject();j.put("schema_version",1);j.put("profile",hints.profile());
            j.put("sdk",Build.VERSION.SDK_INT);j.put("hardware",Build.HARDWARE);j.put("model",Build.MODEL);
            j.put("candidate_count",candidateCount);j.put("truncated",candidateCount>candidates.length());j.put("candidates",candidates);
            j.put("verified_vehicle_transport",false);j.put("note","Package-name hints only; visibility may be restricted. No service calls or verified live vehicle signals.");
            compact=j.toString(2);
            header="OEM PROFILE: "+hints.profile()+"\nCandidate roles: "+hints.roles()+"\nVisible OEM packages: "+candidateCount+"\nNo verified vehicle data path; raw CAN unavailable.\n\n";
        }catch(JSONException e){error="OEM summary generation failed";}
        final String failure=error;final String report=header+s;final String summary=compact;
        runOnUiThread(()->{
            if(isDestroyed()||isFinishing())return;scanning=false;all.setEnabled(true);scanButton.setEnabled(true);
            if(failure!=null){inventory="";inventoryPreview="";oemSummary="";packages=new JSONArray();vendors.clear();record("Package scan failed: "+failure);return;}
            vendors.clear();vendors.addAll(found);packages=metadata;inventory=report;oemSummary=summary;
            inventoryPreview=inventory.length()>30000?inventory.substring(0,30000)+"\n[Display truncated; saved TXT / JSON / ZIP retains the full inventory]":inventory;
            record("Package scan complete; visibility may be restricted");
        });
        },"vendor-inventory").start();
    }
    private static JSONObject component(String name,boolean exported,String permission)throws JSONException{
        JSONObject j=new JSONObject();j.put("name",name);j.put("exported",exported);j.put("permission",permission==null?JSONObject.NULL:permission);return j;
    }
    private void choose(int mode){
        if(scanning||inventory.isEmpty()){record("Wait for a completed package scan");return;}
        if(exporting){record("Export already running");return;}
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mode==1?"text/plain":mode==2?"application/json":"application/zip");
        i.putExtra(Intent.EXTRA_TITLE,"Vehicortex-"+System.currentTimeMillis()+(mode==1?".txt":mode==2?".json":".zip"));
        try{startActivityForResult(i,100+mode);}catch(ActivityNotFoundException e){record("Document picker unavailable; try Downloads export on Android 10+");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==104){if(result==RESULT_OK&&data!=null&&data.getData()!=null&&!pendingSummary.isEmpty())ReportFiles.write(this,data.getData(),pendingSummary);pendingSummary="";return;}
        if(request<101||request>103||result!=RESULT_OK||data==null||data.getData()==null)return;
        export(request,data.getData());
    }
    private void export(int request,Uri destination){
        if(scanning||inventory.isEmpty()){record("Wait for a completed package scan");return;}
        if(exporting){record("Export already running");return;}
        if(destination==null&&Build.VERSION.SDK_INT<29){record("Downloads fallback requires Android 10+");return;}
        final String report=events+"\n"+inventory;
        final ArrayList<ApplicationInfo> apps=new ArrayList<>(vendors);
        String json;
        try{JSONObject j=new JSONObject();j.put("schema_version",4);j.put("oem_summary",new JSONObject(oemSummary));j.put("events",events.toString());j.put("packages",packages);json=j.toString(2);}catch(JSONException e){record("JSON error");return;}
        final String jsonPayload=json; final String payload=request==102?json:report;
        exporting=true;record("Export started");
        new Thread(()->{
            String status;Uri uri=destination;boolean local=destination==null;
            try{
                if(local&&Build.VERSION.SDK_INT>=29)uri=createDownload(request);
                if(uri==null)throw new IOException("No destination");
                try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){
                if(out==null)throw new IOException("No output stream");
                if(request!=103)out.write(payload.getBytes(StandardCharsets.UTF_8));
                else{
                    try(ZipOutputStream zip=new ZipOutputStream(out)){
                        StringBuilder log=new StringBuilder();
                        for(ApplicationInfo a:apps){
                            ArrayList<String> paths=new ArrayList<>();paths.add(a.sourceDir);
                            if(a.splitSourceDirs!=null)for(String p:a.splitSourceDirs)paths.add(p);
                            int index=0;
                            for(String p:paths){
                                String name=a.packageName+"/"+(index==0?"base.apk":"split-"+index+".apk");index++;
                                InputStream stream;
                                try{stream=new FileInputStream(p);}catch(IOException|SecurityException e){log.append("SKIPPED ").append(name).append(" ").append(e.getClass().getSimpleName()).append("\n");continue;}
                                try(InputStream in=stream){
                                    zip.putNextEntry(new ZipEntry(name));
                                    byte[] buf=new byte[65536];int n;long size=0;
                                    while((n=in.read(buf))!=-1){zip.write(buf,0,n);size+=n;}
                                    zip.closeEntry();log.append("OK ").append(name).append(" bytes=").append(size).append("\n");
                                }
                            }
                        }
                        zip.putNextEntry(new ZipEntry("export-log.txt"));zip.write(log.toString().getBytes(StandardCharsets.UTF_8));zip.closeEntry();
                        zip.putNextEntry(new ZipEntry("discovery.txt"));zip.write(report.getBytes(StandardCharsets.UTF_8));zip.closeEntry();
                        zip.putNextEntry(new ZipEntry("discovery.json"));zip.write(jsonPayload.getBytes(StandardCharsets.UTF_8));zip.closeEntry();
                    }
                }
                }
                if(local&&Build.VERSION.SDK_INT>=29)publishDownload(uri);
                status=(local?"Downloads: ":"")+ (request==103?"ZIP saved; check export-log.txt for inaccessible APKs":"Report saved");
            }catch(Exception e){if(local&&uri!=null)try{getContentResolver().delete(uri,null,null);}catch(Exception ignored){}status="Export failed: "+e.getClass().getSimpleName()+"; discard any partial file and retry";}
            final String message=status;runOnUiThread(()->{exporting=false;if(!isFinishing()&&!isDestroyed())record(message);});
        }).start();
    }
    @android.annotation.TargetApi(29)
    private Uri createDownload(int request){
        ContentValues values=new ContentValues();
        values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME,"Vehicortex-"+System.currentTimeMillis()+(request==103?".zip":".json"));
        values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE,request==103?"application/zip":"application/json");
        values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,android.os.Environment.DIRECTORY_DOWNLOADS+"/Vehicortex");
        values.put(android.provider.MediaStore.MediaColumns.IS_PENDING,1);
        return getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
    }
    @android.annotation.TargetApi(29)
    private void publishDownload(Uri uri) throws IOException{
        ContentValues values=new ContentValues();values.put(android.provider.MediaStore.MediaColumns.IS_PENDING,0);
        if(getContentResolver().update(uri,values,null,null)<1)throw new IOException("Unable to publish download");
    }
    @Override protected void onResume(){
        super.onResume();
        IntentFilter f=new IntentFilter();
        f.addAction(Intent.ACTION_POWER_CONNECTED); f.addAction(Intent.ACTION_POWER_DISCONNECTED);
        f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_SCREEN_OFF);
        try {
            if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(receiver,f);
            registered=true;
        }catch(Exception e){record("Receiver: "+e.getClass().getSimpleName());}
        record("Foreground monitoring; no verified vendor broadcast actions yet");
    }
    @Override protected void onPause(){if(registered){unregisterReceiver(receiver);registered=false;}record("Monitoring paused");super.onPause();}
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        record("key "+KeyEvent.keyCodeToString(e.getKeyCode())+" action="+e.getAction()+" repeat="+e.getRepeatCount());
        return super.dispatchKeyEvent(e);
    }
}

