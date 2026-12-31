package com.vehicortex.inspector;
import com.vehicortex.vehicle.VehicleState;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class DemoDashboard extends Activity {
    private enum Mode { MANUAL, DEMO, REPLAY }
    private Mode mode=Mode.MANUAL;
    private TextView speedValue,rpmValue,steerValue,gearValue,status,sessionLabel,profileLabel;
    private SeekBar speed,rpm,steer,wheelbase,width,overhang,timeline;
    private Spinner gear;
    private Guidance view;
    private Button play,record,replay,open,save,savePicker,profileSave,profileLoad,profileDelete,clear;
    private VehicleSession.Profile profile=VehicleSession.DEFAULT,shownProfile=profile,capturedProfile;
    private VehicleSession.Sample shown=VehicleSession.demo(0);
    private VehicleSession last;
    private ArrayList<VehicleSession.Sample> capture;
    private boolean playing,loading,changingProfile;
    private long anchor,demoPosition,recordStart,cursor;
    private String pendingExport;
    private SharedPreferences prefs;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){
        long now=SystemClock.elapsedRealtime();
        if(playing&&mode==Mode.DEMO)demoPosition=now-anchor;
        if(playing&&mode==Mode.REPLAY&&last!=null){
            cursor=Math.min(last.duration(),now-anchor);
            if(cursor==last.duration())playing=false;
        }
        if(capture!=null){
            long time=Math.min(VehicleSession.MAX_MS,now-recordStart);
            if(time>capture.get(capture.size()-1).timeMs)capture.add(current().at(time));
            if(time>=VehicleSession.MAX_MS||capture.size()>=VehicleSession.MAX_SAMPLES)finishRecord();
        }
        render();
        schedule();
    }};
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("offline_dashboard_v1",MODE_PRIVATE);
        try{profile=VehicleSession.Profile.parse(prefs.getString("active",VehicleSession.DEFAULT.csv()));}catch(Exception ignored){}
        try{String stored=prefs.getString("last_session","");if(!stored.isEmpty())last=VehicleSession.read(new StringReader(stored));}catch(Exception ignored){}
        LinearLayout root=vertical();root.setPadding(dp(8),dp(4),dp(8),dp(4));
        TextView title=new TextView(this);title.setText("OFFLINE • Simulation / replay • Not for driving");title.setTextSize(15);title.setTextColor(0xffffbf64);root.addView(title);
        LinearLayout stats=new LinearLayout(this);root.addView(stats);
        speedValue=stat(stats,"SPEED");rpmValue=stat(stats,"ENGINE");steerValue=stat(stats,"WHEEL ANGLE");gearValue=stat(stats,"GEAR");
        boolean wide=getResources().getConfiguration().screenWidthDp>=getResources().getConfiguration().screenHeightDp;
        LinearLayout body=new LinearLayout(this);body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(wide)root.addView(body,new LinearLayout.LayoutParams(-1,0,1));else{
            ScrollView all=new ScrollView(this);root.addView(all,new LinearLayout.LayoutParams(-1,0,1));all.addView(body);
        }
        LinearLayout settings=vertical();
        if(wide){ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(settings);body.addView(scroll,new LinearLayout.LayoutParams(0,-1,3));}
        else body.addView(settings);
        LinearLayout visual=vertical();
        status=new TextView(this);status.setTextColor(0xff8dd8d0);status.setTextSize(12);visual.addView(status);
        view=new Guidance();visual.addView(view,wide?new LinearLayout.LayoutParams(-1,0,1):new LinearLayout.LayoutParams(-1,dp(280)));
        if(wide)body.addView(visual,new LinearLayout.LayoutParams(0,-1,4));else body.addView(visual,0);
        LinearLayout actions=row(settings);
        play=button(actions,"Run demo",v->toggleDemo());
        button(actions,"Manual",v->{stopPlayback();mode=Mode.MANUAL;render();});
        record=button(actions,"Record",v->{if(capture==null)confirmRecord();else finishRecord();render();schedule();});
        LinearLayout sessions=row(settings);
        open=button(sessions,"Open CSV",v->openSession());
        replay=button(sessions,"Replay",v->toggleReplay());
        clear=button(sessions,"Clear last",v->confirmClear());
        sessionLabel=new TextView(this);settings.addView(sessionLabel);
        timeline=new SeekBar(this);timeline.setMax(1);timeline.setContentDescription("Offline session playback position");settings.addView(timeline);
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
            public void onProgressChanged(SeekBar b,int p,boolean u){if(u&&last!=null&&capture==null){stopPlayback();mode=Mode.REPLAY;cursor=Math.min(p,last.duration());render();}}
        });
        LinearLayout exports=row(settings);
        savePicker=button(exports,"Save CSV",v->{if(last!=null){pendingExport=last.csv();ReportFiles.choose(this,91,"Vehicortex-session.csv","text/csv");}});
        if(Build.VERSION.SDK_INT>=29)save=button(exports,"Downloads",v->{if(last!=null)ReportFiles.downloads(this,"Vehicortex-session",".csv","text/csv",last.csv());});
        gear=new Spinner(this);gear.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Reverse (R)","Forward (D)","Neutral (N)","Unknown"}));gear.setContentDescription("Simulated gear");settings.addView(gear);
        gear.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> p){}
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){if(mode==Mode.MANUAL)render();}
        });
        speed=slider(settings,"Manual speed (km/h)",120,0,false);rpm=slider(settings,"Manual engine RPM",5000,800,false);steer=slider(settings,"Manual front-wheel angle (±35°)",70,35,false);
        button(row(settings),"Reset manual signals",v->{stopPlayback();mode=Mode.MANUAL;speed.setProgress(0);rpm.setProgress(800);steer.setProgress(35);gear.setSelection(0);render();});
        profileLabel=new TextView(this);profileLabel.setTextColor(0xff8dd8d0);settings.addView(profileLabel);
        LinearLayout profiles=row(settings);
        profileSave=button(profiles,"Save profile",v->saveProfile());
        profileLoad=button(profiles,"Load profile",v->chooseProfile(false));
        profileDelete=button(profiles,"Delete",v->chooseProfile(true));
        wheelbase=slider(settings,"Illustrative wheelbase (1–4 m)",300,165,true);
        width=slider(settings,"Illustrative body width (1–3 m)",200,80,true);
        overhang=slider(settings,"Illustrative rear overhang (0–2 m)",200,80,true);
        applyProfile(profile);
        setContentView(root);render();
    }
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(LinearLayout parent){LinearLayout l=new LinearLayout(this);parent.addView(l);return l;}
    private Button button(LinearLayout parent,String label,View.OnClickListener listener){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(12);b.setPadding(dp(3),0,dp(3),0);
        parent.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(listener);return b;
    }
    private TextView stat(LinearLayout parent,String label){
        LinearLayout box=vertical();box.setPadding(dp(7),dp(5),dp(7),dp(5));box.setBackgroundColor(0xff142433);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(2),dp(3),dp(2),dp(3));parent.addView(box,lp);
        TextView t=new TextView(this);t.setText(label);t.setTextSize(10);t.setTextColor(0xff91a8ba);box.addView(t);
        TextView value=new TextView(this);value.setTextSize(22);value.setTextColor(0xffe5f5f6);value.setContentDescription(label);box.addView(value);return value;
    }
    private SeekBar slider(LinearLayout l,String caption,int max,int progress,boolean geometry){
        TextView t=new TextView(this);t.setText(caption);l.addView(t);SeekBar bar=new SeekBar(this);bar.setContentDescription(caption);bar.setMax(max);bar.setProgress(progress);l.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
            public void onProgressChanged(SeekBar b,int p,boolean u){
                if(u&&geometry&&!changingProfile&&capture==null&&mode!=Mode.REPLAY&&wheelbase!=null&&width!=null&&overhang!=null){
                    profile=new VehicleSession.Profile("Custom",1+wheelbase.getProgress()/100.0,1+width.getProgress()/100.0,overhang.getProgress()/100.0);
                    prefs.edit().putString("active",profile.csv()).apply();
                }
                render();
            }
        });return bar;
    }
    private void schedule(){handler.removeCallbacks(tick);if(playing||capture!=null)handler.postDelayed(tick,200);}
    private void stopPlayback(){playing=false;schedule();}
    private void toggleDemo(){
        if(mode==Mode.DEMO&&playing){stopPlayback();}else{
            if(mode!=Mode.DEMO)demoPosition=0;
            mode=Mode.DEMO;anchor=SystemClock.elapsedRealtime()-demoPosition;playing=true;
        }
        render();schedule();
    }
    private void toggleReplay(){
        if(last==null||capture!=null||loading)return;
        if(mode==Mode.REPLAY&&playing)stopPlayback();else{
            if(mode!=Mode.REPLAY||cursor>=last.duration())cursor=0;
            mode=Mode.REPLAY;anchor=SystemClock.elapsedRealtime()-cursor;playing=last.duration()>cursor;
        }
        render();schedule();
    }
    private VehicleSession.Sample current(){
        if(mode==Mode.REPLAY&&last!=null)return last.fresh(cursor);
        if(mode==Mode.DEMO)return VehicleSession.demo(demoPosition);
        VehicleSession.Gear[] gears={VehicleSession.Gear.REVERSE,VehicleSession.Gear.FORWARD,VehicleSession.Gear.NEUTRAL,VehicleSession.Gear.UNKNOWN};
        return new VehicleSession.Sample(0,(double)speed.getProgress(),(double)rpm.getProgress(),(double)(steer.getProgress()-35),gears[Math.max(0,gear.getSelectedItemPosition())]);
    }
    private void confirmRecord(){
        if(last==null){startRecord();return;}
        new AlertDialog.Builder(this).setTitle("Record a new session?").setMessage("Stopping the recording replaces the last local session. Export it first if needed.").setNegativeButton("Cancel",null).setPositiveButton("Record",(d,w)->{startRecord();render();schedule();}).show();
    }
    private void startRecord(){
        if(mode==Mode.REPLAY||loading)return;
        capturedProfile=profile;capture=new ArrayList<>();recordStart=SystemClock.elapsedRealtime();
        capture.add(current().at(0));
    }
    private void finishRecord(){
        if(capture==null)return;
        last=new VehicleSession(capturedProfile,capture);capture=null;cursor=0;persistLast();schedule();
    }
    private void persistLast(){prefs.edit().putString("last_session",last.csv()).apply();}
    private void confirmClear(){
        if(last==null||capture!=null||loading)return;
        new AlertDialog.Builder(this).setTitle("Clear the last local session?").setMessage("Exported CSV files are not deleted.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{
            stopPlayback();mode=Mode.MANUAL;last=null;cursor=0;prefs.edit().remove("last_session").apply();render();
        }).show();
    }
    private void openSession(){
        if(capture!=null||loading)return;
        if(last!=null){new AlertDialog.Builder(this).setTitle("Open another session?").setMessage("A successful import replaces the last local session. Export it first if needed.").setNegativeButton("Cancel",null).setPositiveButton("Open",(d,w)->pickSession()).show();return;}
        pickSession();
    }
    private void pickSession(){
        stopPlayback();Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
        try{startActivityForResult(i,90);}catch(Exception e){message("Document picker unavailable");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null){if(request==91)pendingExport=null;return;}
        if(request==91){String payload=pendingExport!=null?pendingExport:last==null?null:last.csv();if(payload!=null)ReportFiles.write(this,data.getData(),payload);pendingExport=null;return;}
        if(request!=90)return;
        loading=true;render();android.net.Uri uri=data.getData();
        new Thread(()->{
            VehicleSession loaded=null;String error=null;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("No input stream");
                loaded=VehicleSession.read(new InputStreamReader(in,StandardCharsets.UTF_8));
            }catch(Exception e){error="Invalid or incompatible offline session";}
            final VehicleSession session=loaded;final String failure=error;
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;loading=false;stopPlayback();
                if(session!=null){last=session;cursor=0;mode=Mode.REPLAY;persistLast();}else message(failure);
                render();
            });
        },"offline-session-import").start();
    }
    private void applyProfile(VehicleSession.Profile p){
        changingProfile=true;profile=p;
        wheelbase.setProgress((int)Math.round((p.wheelbase-1)*100));width.setProgress((int)Math.round((p.width-1)*100));overhang.setProgress((int)Math.round(p.rear*100));
        changingProfile=false;prefs.edit().putString("active",profile.csv()).apply();render();
    }
    private List<String> profileNames(){
        List<String> names=new ArrayList<>();
        for(String key:prefs.getAll().keySet())if(key.startsWith("profile."))names.add(key.substring(8));
        Collections.sort(names);return names;
    }
    private void saveProfile(){
        if(capture!=null||mode==Mode.REPLAY)return;
        EditText name=new EditText(this);name.setSingleLine(true);name.setText(profile.name);
        new AlertDialog.Builder(this).setTitle("Save local geometry profile").setView(name).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            try{
                VehicleSession.Profile p=new VehicleSession.Profile(name.getText().toString().trim(),profile.wheelbase,profile.width,profile.rear);
                if(!prefs.contains("profile."+p.name)&&profileNames().size()>=20){message("Maximum 20 saved profiles");return;}
                if(prefs.contains("profile."+p.name)){
                    new AlertDialog.Builder(this).setTitle("Replace profile "+p.name+"?").setNegativeButton("Cancel",null).setPositiveButton("Replace",(dialog,which)->storeProfile(p)).show();
                }else storeProfile(p);
            }catch(IllegalArgumentException e){message(e.getMessage());}
        }).show();
    }
    private void storeProfile(VehicleSession.Profile p){prefs.edit().putString("profile."+p.name,p.csv()).apply();applyProfile(p);message("Profile saved");}
    private void chooseProfile(boolean delete){
        if(capture!=null||mode==Mode.REPLAY)return;
        List<String> names=profileNames();if(!delete)names.add(0,"Default illustrative geometry");
        if(names.isEmpty()){message("No saved profiles");return;}
        new AlertDialog.Builder(this).setTitle(delete?"Delete saved profile":"Load geometry profile").setItems(names.toArray(new String[0]),(d,which)->{
            String name=names.get(which);
            if(delete){new AlertDialog.Builder(this).setTitle("Delete "+name+"?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(a,b)->{prefs.edit().remove("profile."+name).apply();message("Saved profile deleted");}).show();}
            else try{applyProfile(which==0?VehicleSession.DEFAULT:VehicleSession.Profile.parse(prefs.getString("profile."+name,"")));}catch(Exception e){message("Invalid saved profile");}
        }).show();
    }
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onPause(){stopPlayback();if(capture!=null)finishRecord();handler.removeCallbacks(tick);super.onPause();}
    @Override protected void onResume(){super.onResume();render();}
    private String number(Double v,String unit){return v==null?"—":String.format(Locale.US,"%.0f%s",v,unit);}
    private final VehicleState displayState=VehicleState.demo();
    private void render(){
        if(speed==null||rpm==null||steer==null||gear==null||wheelbase==null||width==null||overhang==null||view==null||changingProfile)return;
        shown=current();shownProfile=mode==Mode.REPLAY&&last!=null?last.profile:profile;
        displayState.clear();
        long displayTime=android.os.SystemClock.elapsedRealtime();
        if(shown.speed!=null)displayState.put(VehicleState.Signal.SPEED,shown.speed,VehicleState.Source.DEMO,displayTime);
        if(shown.rpm!=null)displayState.put(VehicleState.Signal.RPM,shown.rpm,VehicleState.Source.DEMO,displayTime);
        if(shown.angle!=null)displayState.put(VehicleState.Signal.STEERING,shown.angle,VehicleState.Source.DEMO,displayTime);
        speedValue.setText(displayState.display(VehicleState.Signal.SPEED,displayTime));rpmValue.setText(displayState.display(VehicleState.Signal.RPM,displayTime));steerValue.setText(displayState.display(VehicleState.Signal.STEERING,displayTime));
        gearValue.setText(shown.gear==VehicleSession.Gear.REVERSE?"R":shown.gear==VehicleSession.Gear.FORWARD?"D":shown.gear==VehicleSession.Gear.NEUTRAL?"N":"—");
        String age="";
        if(mode==Mode.REPLAY&&last!=null){VehicleSession.Sample sample=last.latest(cursor);age=sample==null?" • no sample":" • age "+(cursor-sample.timeMs)+" ms"+(cursor-sample.timeMs>VehicleSession.FRESH_MS?" (stale)":"");}
        status.setText((mode==Mode.REPLAY?"OFFLINE REPLAY":mode==Mode.DEMO?"SYNTHETIC DEMO":"MANUAL SIMULATION")+age+"\n"+shownProfile.name+" • WB "+String.format(Locale.US,"%.2f m",shownProfile.wheelbase));
        profileLabel.setText(String.format(Locale.US,"Geometry: %s | %.2f / %.2f / %.2f m",profile.name,profile.wheelbase,profile.width,profile.rear));
        boolean rec=capture!=null,manual=mode==Mode.MANUAL,geometry=!rec&&mode!=Mode.REPLAY;
        play.setText(mode==Mode.DEMO&&playing?"Pause demo":"Run demo");play.setEnabled(!loading);
        record.setText(rec?"Stop rec":"Record");record.setEnabled(!loading&&(rec||mode!=Mode.REPLAY));
        replay.setText(mode==Mode.REPLAY&&playing?"Pause replay":"Replay");replay.setEnabled(!rec&&!loading&&last!=null);
        open.setEnabled(!rec&&!loading);clear.setEnabled(!rec&&!loading&&last!=null);
        savePicker.setEnabled(!rec&&!loading&&last!=null);if(save!=null)save.setEnabled(!rec&&!loading&&last!=null);
        timeline.setEnabled(!rec&&!loading&&last!=null);timeline.setMax(last==null?1:Math.max(1,last.duration()));timeline.setProgress((int)cursor);
        sessionLabel.setText(rec?"REC • "+capture.size()+" samples":loading?"Loading offline CSV…":last==null?"No local session":String.format(Locale.US,"Last session: %d samples • %.1f / %.1f s",last.samples.size(),cursor/1000.0,last.duration()/1000.0));
        speed.setEnabled(manual);rpm.setEnabled(manual);steer.setEnabled(manual);gear.setEnabled(manual);
        wheelbase.setEnabled(geometry);width.setEnabled(geometry);overhang.setEnabled(geometry);profileSave.setEnabled(geometry);profileLoad.setEnabled(geometry);profileDelete.setEnabled(geometry);
        view.invalidate();
    }
    private class Guidance extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Path path=new Path();final RectF body=new RectF();
        Guidance(){super(DemoDashboard.this);}
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();c.drawColor(0xff101c26);float scale=Math.min(w/10f,h/10f);
            if(scale<=0)return;boolean r=shown.gear==VehicleSession.Gear.REVERSE;float ox=w/2f,oy=r?h*0.34f:h*0.78f;
            p.setColor(0xff25384a);p.setStrokeWidth(1);
            for(float xx=ox%scale;xx<w;xx+=scale)c.drawLine(xx,0,xx,h,p);
            for(float yy=oy%scale;yy<h;yy+=scale)c.drawLine(0,yy,w,yy,p);
            double half=shownProfile.width/2;
            if(shown.guidance()){
                double wheel=shown.angle;
                // The rear axle is the origin. Reverse paths follow negative travel distance.
                double rear=r?shownProfile.rear:0;
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));
                for(double offset:new double[]{-half,half}){
                    path.reset();
                    for(int i=0;i<=60;i++){
                        ParkingGeometry.Point pt=ParkingGeometry.path(shownProfile.wheelbase,wheel,(r?-1:1)*i/10.0,offset,rear);
                        float px=(float)(ox+pt.x*scale),py=(float)(oy-pt.y*scale);
                        if(i==0)path.moveTo(px,py);else path.lineTo(px,py);
                    }
                    p.setColor(0xff00dbb6);c.drawPath(path,p);
                }
                p.setStyle(Paint.Style.FILL);
                for(int distance=1;distance<=3;distance++){
                    ParkingGeometry.Point left=ParkingGeometry.path(shownProfile.wheelbase,wheel,(r?-distance:distance),-half,rear);
                    ParkingGeometry.Point right=ParkingGeometry.path(shownProfile.wheelbase,wheel,(r?-distance:distance),half,rear);
                    p.setColor(distance==1?0xffef7a59:distance==2?0xffffbe52:0xff61d7b2);
                    p.setStrokeWidth(dp(2));c.drawLine((float)(ox+left.x*scale),(float)(oy-left.y*scale),(float)(ox+right.x*scale),(float)(oy-right.y*scale),p);
                }
            }else{p.setColor(0xffffbf64);p.setTextSize(dp(13));c.drawText("Guidance unavailable",dp(8),dp(20),p);}
            // A simple original geometric vehicle symbol, not a real camera image.
            p.setColor(0xff5b7789);body.set((float)(ox-half*scale),(float)(oy-shownProfile.wheelbase*scale),(float)(ox+half*scale),(float)(oy+shownProfile.rear*scale));
            c.drawRoundRect(body,dp(6),dp(6),p);p.setColor(0xff213848);c.drawRect(body.left+5,body.top+6,body.right-5,Math.min(body.bottom,body.top+scale),p);
            p.setColor(0xffe4f2f3);p.setTextSize(dp(12));c.drawText("Not calibrated",dp(8),h-dp(8),p);
        }
    }
}
