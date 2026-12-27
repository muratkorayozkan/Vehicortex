package com.vehicortex.inspector;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.*;
import java.util.*;

@SuppressLint("MissingPermission")
public class BleExplorer extends Activity {
    private static final int REQUEST=41;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private Button start, stop;
    private TextView output, status;
    private boolean scanning, foreground;
    private final Map<String,String> results=new LinkedHashMap<>();
    private final Runnable timeout=()->stopScan("Scan finished");
    private final ScanCallback callback=new ScanCallback(){
        @Override public void onScanResult(int type,ScanResult result){
            runOnUiThread(()->{
                if(!scanning||!foreground)return;
                String address=result.getDevice().getAddress();
                if(!results.containsKey(address)&&results.size()>=100)return;
                ScanRecord record=result.getScanRecord();
                String name=record==null?null:record.getDeviceName();
                String services=record==null||record.getServiceUuids()==null?"none advertised":record.getServiceUuids().toString();
                results.put(address,(name==null?"Unnamed BLE device":name.replaceAll("[\\r\\n]"," "))+" | "+result.getRssi()+" dBm | "+services);
                output.setText(android.text.TextUtils.join("\n\n",results.values()));
            });
        }
        @Override public void onScanFailed(int error){runOnUiThread(()->stopScan("BLE scan failed ("+error+")"));}
    };
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(16,12,16,12);
        status=new TextView(this);status.setText("BLE discovery only • 10 seconds • no connection, pairing or commands");l.addView(status);
        LinearLayout row=new LinearLayout(this);l.addView(row);
        start=new Button(this);start.setText("Scan BLE");row.addView(start,new LinearLayout.LayoutParams(0,-2,1));start.setOnClickListener(v->requestScan());
        stop=new Button(this);stop.setText("Stop");row.addView(stop,new LinearLayout.LayoutParams(0,-2,1));stop.setEnabled(false);stop.setOnClickListener(v->stopScan("Stopped"));
        output=new TextView(this);output.setTextIsSelectable(true);ScrollView sc=new ScrollView(this);sc.addView(output);l.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
    }
    private String[] permissions(){
        return Build.VERSION.SDK_INT>=31?new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT}:new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION};
    }
    private boolean allowed(){for(String permission:permissions())if(checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED)return false;return true;}
    private void requestScan(){
        if(!allowed()){requestPermissions(permissions(),REQUEST);return;}
        startScan();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
        super.onRequestPermissionsResult(r,p,g);
        if(r==REQUEST)status.setText(allowed()?"Permission granted. Tap Scan BLE to begin.":"BLE discovery permission denied.");
    }
    private void startScan(){
        if(!foreground||scanning||!allowed())return;
        try{
            BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
            BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
            if(adapter==null||!adapter.isEnabled()){status.setText("Bluetooth unavailable or disabled. Enable it manually in Settings.");return;}
            scanner=adapter.getBluetoothLeScanner();
            if(scanner==null){status.setText("BLE scanner unavailable");return;}
            results.clear();output.setText("");scanning=true;start.setEnabled(false);stop.setEnabled(true);
            status.setText("Scanning advertisements (10 seconds); no device connections");
            scanner.startScan(callback);handler.postDelayed(timeout,10_000);
        }catch(Exception e){stopScan("BLE scan unavailable: "+e.getClass().getSimpleName());}
    }
    private void stopScan(String message){
        handler.removeCallbacks(timeout);
        boolean wasScanning=scanning;scanning=false;
        if(wasScanning&&scanner!=null)try{scanner.stopScan(callback);}catch(Exception ignored){}
        scanner=null;start.setEnabled(true);stop.setEnabled(false);
        status.setText(message+" • "+results.size()+" distinct advertisers • no vehicle link established");
    }
    @Override protected void onResume(){super.onResume();foreground=true;}
    @Override protected void onPause(){foreground=false;if(scanning)stopScan("Scan stopped when screen left");super.onPause();}
}
