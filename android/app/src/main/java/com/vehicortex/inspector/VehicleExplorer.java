package com.vehicortex.inspector;
import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.content.*;
import android.content.pm.*;
import android.view.KeyEvent;
import android.widget.*;
import java.util.Locale;

public class VehicleExplorer extends Activity {
    private TextView output;
    private String inventory="";
    private final StringBuilder events=new StringBuilder();
    private boolean registered;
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
        Button scan=new Button(this); scan.setText("Scan visible vendor packages"); l.addView(scan);
        Button share=new Button(this); share.setText("Share discovery report"); l.addView(share);
        output=new TextView(this); output.setTextIsSelectable(true);
        ScrollView scroll=new ScrollView(this); scroll.addView(output); l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(l);
        scan.setOnClickListener(v->scan());
        share.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,events+"\n"+inventory);startActivity(Intent.createChooser(i,"Share vehicle discovery"));});
        scan();
    }
    private void scan(){
        StringBuilder s=new StringBuilder("Visible vendor/system package metadata; no service calls\n");
        PackageManager pm=getPackageManager();
        int flags=PackageManager.GET_SERVICES|PackageManager.GET_RECEIVERS|PackageManager.GET_ACTIVITIES|PackageManager.GET_PERMISSIONS;
        for(PackageInfo p:pm.getInstalledPackages(flags)){
            String n=p.packageName.toLowerCase(Locale.ROOT);
            boolean system=p.applicationInfo!=null&&(p.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
            if(!system&&!n.contains("nwd")&&!n.contains("canbus")&&!n.contains("hiworld"))continue;
            s.append("\n").append(p.packageName).append(" ").append(p.versionName).append('\n');
            if(p.services!=null)for(ServiceInfo x:p.services)s.append(" service ").append(x.name).append(" exported=").append(x.exported).append(" permission=").append(x.permission).append('\n');
            if(p.receivers!=null)for(ActivityInfo x:p.receivers)s.append(" receiver ").append(x.name).append(" exported=").append(x.exported).append(" permission=").append(x.permission).append('\n');
            if(p.activities!=null)for(ActivityInfo x:p.activities)if(x.exported)s.append(" activity ").append(x.name).append(" permission=").append(x.permission).append('\n');
            if(p.requestedPermissions!=null)for(String x:p.requestedPermissions)if(!x.startsWith("android.permission."))s.append(" requested ").append(x).append('\n');
        }
        inventory=s.toString(); record("Package scan complete; visibility may be restricted");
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
