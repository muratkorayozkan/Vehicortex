package com.vehicortex.inspector;
import android.app.Activity;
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
    private String inventory="";
    private final StringBuilder events=new StringBuilder();
    private boolean registered;
    private final ArrayList<ApplicationInfo> vendors=new ArrayList<>();
    private JSONArray packages=new JSONArray();
    private CheckBox all;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c, Intent i){
            record("broadcast "+i.getAction());
        }
    };
    private void record(String s){
        if(events.length()>16000) events.delete(0,8000);
        events.append(System.currentTimeMillis()).append(" ").append(s).append('\n');
        output.setText(events+"\n"+inventory);
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        TextView title=new TextView(this); title.setText("Vehicle Data Explorer — read-only; raw CAN unavailable");
        l.addView(title);
        all=new CheckBox(this); all.setText("Include all visible system packages"); l.addView(all); all.setOnCheckedChangeListener((v,c)->scan());
        Button scan=new Button(this); scan.setText("Scan visible vendor packages"); l.addView(scan);
        Button share=new Button(this); share.setText("Share discovery report"); l.addView(share);
        LinearLayout buttons=new LinearLayout(this); l.addView(buttons);
        for(int mode=1;mode<=3;mode++){final int m=mode; Button bsave=new Button(this); bsave.setText(mode==1?"Save TXT":mode==2?"Save JSON":"Export APK ZIP"); buttons.addView(bsave,new LinearLayout.LayoutParams(0,-2,1)); bsave.setOnClickListener(v->choose(m));}
        output=new TextView(this); output.setTextIsSelectable(true);
        ScrollView scroll=new ScrollView(this); scroll.addView(output); l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(l);
        scan.setOnClickListener(v->scan());
        share.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,events+"\n"+inventory);startActivity(Intent.createChooser(i,"Share vehicle discovery"));});
        scan();
    }
    private void scan(){
        StringBuilder s=new StringBuilder("Visible vendor/system package metadata; no service calls\n");
        vendors.clear(); packages=new JSONArray();
        PackageManager pm=getPackageManager();
        int flags=PackageManager.GET_SERVICES|PackageManager.GET_RECEIVERS|PackageManager.GET_ACTIVITIES|PackageManager.GET_PERMISSIONS;
        for(PackageInfo p:pm.getInstalledPackages(flags)){
            String n=p.packageName.toLowerCase(Locale.ROOT);
            boolean system=p.applicationInfo!=null&&(p.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
            boolean vendor=n.contains("nwd")||n.contains("softwinner")||n.contains("allwinner")||n.contains("canbus")||n.contains("hiworld")||n.contains("canbox")||n.equals("com.android.launcher");
            if(!vendor&&!(all.isChecked()&&system))continue;
            if(vendor&&p.applicationInfo!=null)vendors.add(p.applicationInfo);
            int offset=s.length();
            s.append("\n").append(p.packageName).append(" ").append(p.versionName).append('\n');
            if(p.applicationInfo!=null){s.append(" apk ").append(p.applicationInfo.sourceDir).append("\n native ").append(p.applicationInfo.nativeLibraryDir).append("\n"); if(p.applicationInfo.splitSourceDirs!=null)for(String split:p.applicationInfo.splitSourceDirs)s.append(" split ").append(split).append("\n");}
            if(p.services!=null)for(ServiceInfo x:p.services)s.append(" service ").append(x.name).append(" exported=").append(x.exported).append(" permission=").append(x.permission).append('\n');
            if(p.receivers!=null)for(ActivityInfo x:p.receivers)s.append(" receiver ").append(x.name).append(" exported=").append(x.exported).append(" permission=").append(x.permission).append('\n');
            if(p.activities!=null)for(ActivityInfo x:p.activities)if(x.exported)s.append(" activity ").append(x.name).append(" permission=").append(x.permission).append('\n');
            if(p.requestedPermissions!=null)for(String x:p.requestedPermissions)if(!x.startsWith("android.permission."))s.append(" requested ").append(x).append('\n');
            try{JSONObject j=new JSONObject(); j.put("package",p.packageName); j.put("version",p.versionName); j.put("metadata",s.substring(offset)); packages.put(j);}catch(JSONException ignored){}
        }
        inventory=s.toString(); record("Package scan complete; visibility may be restricted");
    }
    private void choose(int mode){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mode==1?"text/plain":mode==2?"application/json":"application/zip");
        i.putExtra(Intent.EXTRA_TITLE,"Vehicortex-"+System.currentTimeMillis()+(mode==1?".txt":mode==2?".json":".zip"));
        try{startActivityForResult(i,100+mode);}catch(ActivityNotFoundException e){record("Document picker unavailable; USB export not supported by this firmware");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request<101||request>103||result!=RESULT_OK||data==null||data.getData()==null)return;
        final Uri uri=data.getData(); final String report=events+"\n"+inventory;
        final ArrayList<ApplicationInfo> apps=new ArrayList<>(vendors);
        String json;
        try{JSONObject j=new JSONObject();j.put("schema_version",2);j.put("events",events.toString());j.put("packages",packages);json=j.toString(2);}catch(JSONException e){record("JSON error");return;}
        final String payload=request==102?json:report;
        new Thread(()->{
            String status;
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
                                String name=a.packageName+"/"+(index++==0?"base.apk":"split-"+index+".apk");
                                try(InputStream in=new FileInputStream(p)){
                                    zip.putNextEntry(new ZipEntry(name));
                                    byte[] buf=new byte[65536];int n;
                                    while((n=in.read(buf))!=-1)zip.write(buf,0,n);
                                    zip.closeEntry();log.append("OK ").append(name).append("\n");
                                }catch(IOException|SecurityException e){log.append("FAILED ").append(name).append(" ").append(e.getClass().getSimpleName()).append("\n");}
                            }
                        }
                        zip.putNextEntry(new ZipEntry("export-log.txt"));zip.write(log.toString().getBytes(StandardCharsets.UTF_8));zip.closeEntry();
                        zip.putNextEntry(new ZipEntry("discovery.txt"));zip.write(report.getBytes(StandardCharsets.UTF_8));zip.closeEntry();
                    }
                }
                status="Export written; check export-log.txt for APK failures";
            }catch(Exception e){status="Export failed: "+e.getClass().getSimpleName();}
            final String message=status;runOnUiThread(()->{if(!isFinishing())record(message);});
        }).start();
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
