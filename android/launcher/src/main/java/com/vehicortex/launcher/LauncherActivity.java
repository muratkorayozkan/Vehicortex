package com.vehicortex.launcher;

import com.vehicortex.vehicle.VehicleState;
import com.vehicortex.assistant.CortexAudio;
import com.vehicortex.assistant.CortexPolicy;
import com.vehicortex.assistant.CortexModel;
import com.vehicortex.assistant.CortexWave;
import com.vehicortex.assistant.WakeWordEngine;
import com.vehicortex.assistant.VoiceKeyPress;
import com.vehicortex.vehicle.ProjectionState;
import com.vehicortex.projection.ZlinkObserver;
import com.vehicortex.vehicle.OemDiscovery;
import com.vehicortex.vehicle.VehicleReplay;

import android.app.Activity;
import android.Manifest;
import android.annotation.SuppressLint;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.EnumMap;
import java.util.Locale;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** Standalone, foreground-only Android home UI. No vehicle or camera services. */
@SuppressWarnings("deprecation")
public class LauncherActivity extends Activity {
    private int BG=0xff0b141e, PANEL=0xff142635, TILE=0xff1c3445,
            TEXT=0xffedf5f6, MUTED=0xffaac0ca, ACCENT=0xff69e0c7;
    private static final String[] SLOTS={"Navigation","Music","Phone","Favorite","Radio","Camera"};
    private static final String INSPECTOR="com.vehicortex.inspector";
    private static final int HOME=0, DRAWER=1, CONFIG=2, VEHICLE=3, TRIPS=4, PREVIEW=5, ASSISTANT=6, SAVER=7, SCENARIO=8, MEDIA=9, NAVIGATION=10, OEM_TRIPS=11;
    private static final int LOCATION_PERMISSION=12, BT_PERMISSION=13, WIDGET_PICK=14,WIDGET_CONFIG=15,TRIP_EXPORT=16,CORTEX_PERMISSION=17,CORTEX_MODEL=18,NAV_GPS_PERMISSION=19;
    private static final VehicleState.Signal[] DEFAULT_METRICS={VehicleState.Signal.FUEL,VehicleState.Signal.COOLANT,VehicleState.Signal.VOLTAGE,VehicleState.Signal.RANGE};
    private final VehicleState live=new VehicleState(), demo=VehicleState.demo();
    private NwdTelemetry oem;
    private CortexAudio cortex;
    private final WakeWordEngine wakeEngine=WakeWordEngine.unavailable();
    private CortexAudio.State cortexState=CortexAudio.State.IDLE;
    private boolean cortexArmed,cortexPermissionPending,modelImport;
    private final VoiceKeyPress voiceKey=new VoiceKeyPress();
    private CortexWave cortexWave;
    private TextView cortexTitle,cortexHint,homeCortex,cortexKeyCandidate,cortexTranscriptView,modelProgress;
    private String cortexTranscript="";
    private int modelPercent=-1;
    private boolean renderedModelBusy,renderedModelReady;
    private Button cortexStart;
    private ZlinkObserver projection;
    private TextView projectionStatus, homeProjection, homeSpeed, homeRpm, homeSpeedSource, homeRpmSource;
    private TextView oemStatus, oemDoorStatus, outsideValue;
    private final EnumMap<VehicleState.Signal,TextView> readings=new EnumMap<>(VehicleState.Signal.class);
    private final EnumMap<VehicleState.Signal,TextView> provenance=new EnumMap<>(VehicleState.Signal.class);
    private boolean scenarioPlaying;
    private long scenarioAnchor,scenarioPosition;
    private TextView scenarioStatus;
    private Button scenarioPlay;
    private final Runnable scenarioTick=new Runnable(){public void run(){
        if(!foreground||page!=SCENARIO||!scenarioPlaying)return;
        scenarioPosition=Math.min(VehicleReplay.DURATION_MS-1,SystemClock.elapsedRealtime()-scenarioAnchor);
        applyScenario();
        if(scenarioPosition<VehicleReplay.DURATION_MS-1)handler.postDelayed(this,100);
        else{scenarioPlaying=false;scenarioPlay.setText(tr("Replay scenario"));}
    }};
    private final List<CockpitGraphic> graphics=new ArrayList<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private StudioView studio;
    private TextView statusLine,liveCoverage,mediaTitle,mediaSubtitle,tripSummary,nowPlayingVolume;
    private ImageView albumArt;
    private android.graphics.Bitmap lastMediaArt;
    private ProgressBar mediaProgress;
    private Button mediaPlay,mediaPrevious,mediaNext;
    private boolean foreground,light,gpsListening,networkListening,turkish;
    private boolean gpsProviderEnabled,networkProviderEnabled;
    private long lastLocationCheck;
    private long lastInteraction;
    private TripAccumulator trip;
    private long tripStarted;
    private LauncherPolicy.NavigationPosition navSatellite,navNetwork;
    private NavigationPlaceResolver places;
    private TextView navHeading,navPosition,navSource;
    private MediaController controller;
    private AppWidgetHost widgetHost;
    private int pendingWidget=-1;
    private final LocationListener gpsListener=new LocationListener(){
        @Override public void onLocationChanged(Location l){acceptLocation(l);}
        @Override public void onProviderEnabled(String provider){gpsProviderEnabled=true;refreshNavigation();}
        @Override public void onProviderDisabled(String provider){gpsProviderEnabled=false;live.clear(VehicleState.Source.GPS);navSatellite=null;refreshNavigation();}
        @Override public void onStatusChanged(String provider,int status,Bundle extras){}
    };
    private final LocationListener networkListener=new LocationListener(){
        @Override public void onLocationChanged(Location l){if(foreground&&networkListening)acceptNavPosition(l,false,false);}
        @Override public void onProviderEnabled(String provider){networkProviderEnabled=true;refreshNavigation();}
        @Override public void onProviderDisabled(String provider){networkProviderEnabled=false;navNetwork=null;refreshNavigation();}
        @Override public void onStatusChanged(String provider,int status,Bundle extras){}
    };
    private final Runnable tick=new Runnable(){public void run(){
        if(!foreground)return;
        if(page==HOME&&prefs.getBoolean("idle_saver",false)&&SystemClock.elapsedRealtime()-lastInteraction>60000){page=SAVER;render();}
        else if(page!=SAVER&&light!=isLight()){render();}
        if(page==CONFIG&&(renderedModelBusy!=(modelImport||CortexModel.installing())||renderedModelReady!=CortexModel.ready(LauncherActivity.this)))render();
        if(SystemClock.elapsedRealtime()-lastLocationCheck>=5000)startGps();
        oem.poll();refreshLive();handler.postDelayed(this,1000);
    }};
    private final List<AppEntry> apps=new ArrayList<>();
    private SharedPreferences prefs;
    private LinearLayout root, results;
    private int page=HOME;
    private String query="";
    private boolean ready;

    private static final class AppEntry {
        final ComponentName component;
        final String label;
        final Drawable icon;
        AppEntry(ComponentName component,String label,Drawable icon){
            this.component=component;this.label=label;this.icon=icon;
        }
    }

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("launcher_favorites_v1",MODE_PRIVATE);
        if(state!=null){page=state.getInt("page",HOME);query=state.getString("query","");}
        if(page<HOME||page>OEM_TRIPS||page==PREVIEW||page==SAVER||page==SCENARIO||page==ASSISTANT)page=HOME;
        oem=new NwdTelemetry(this,live);
        places=new NavigationPlaceResolver(this,()->{if(foreground)refreshNavigation();});
        cortex=new CortexAudio(this,new CortexAudio.Listener(){
            @Override public void onCortexState(CortexAudio.State state){
                cortexState=state;
                if(state==CortexAudio.State.ERROR||state==CortexAudio.State.FINISHED){
                    if(page==ASSISTANT)cortexArmed=false;
                }
                updateCortexPanel();updateWakeStatus();
            }
            @Override public void onCortexLevel(float level){if(cortexWave!=null&&page==ASSISTANT)cortexWave.setLevel(level);}
            @Override public void onCortexReleased(){}
            @Override public void onCortexTranscript(String text){
                if(foreground&&page==ASSISTANT&&cortexArmed){cortexTranscript=text;updateCortexPanel();}
            }
        });
        projection=new ZlinkObserver(this);
        if(prefs.getBoolean("projection_read",true))projection.start();
        widgetHost=new AppWidgetHost(this,401);
        if(state!=null)pendingWidget=state.getInt("pendingWidget",-1);
        live.setChangeListener(()->{if(foreground){refreshVehicleReadings();if(cortexBlocked())reconcileCortex();}});
        ready=true;
    }
    @Override protected void onResume(){
        super.onResume();
        if(ready){foreground=true;lastInteraction=SystemClock.elapsedRealtime();
            try{widgetHost.startListening();}catch(RuntimeException ignored){}
            oem.resume(prefs.getBoolean("oem_read",true));if(prefs.getBoolean("projection_read",true))projection.start();reloadApps();render();startGps();handler.removeCallbacks(tick);handler.post(tick);}
    }
    @Override protected void onPause(){
        foreground=false;cortexTranscript="";voiceKey.clear();if(!cortexPermissionPending)cortexArmed=false;cortexState=CortexAudio.State.IDLE;cortex.request(null);oem.pause();stopScenario();handler.removeCallbacks(tick);stopGps();finishTrip();
        live.clear();demo.clear();if(page==PREVIEW||page==SAVER||page==SCENARIO)page=HOME;
        try{widgetHost.stopListening();}catch(RuntimeException ignored){}
        super.onPause();
    }
    @Override public void onUserInteraction(){super.onUserInteraction();lastInteraction=SystemClock.elapsedRealtime();}
    @Override protected void onDestroy(){cortex.request(null);wakeEngine.close();places.close();stopScenario();handler.removeCallbacks(tick);stopGps();oem.stop();projection.stop();super.onDestroy();
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);voiceKey.clear();cortexTranscript="";cortexArmed=false;cortex.request(null);stopScenario();demo.clear();page=HOME;query="";reloadApps();render();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putInt("page",page);state.putString("query",query);state.putInt("pendingWidget",pendingWidget);
    }
    @Override public void onBackPressed(){
        if(page!=HOME){navigate(HOME);return;}
        ResolveInfo handler=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
        if(handler==null||handler.activityInfo==null||!getPackageName().equals(handler.activityInfo.packageName))super.onBackPressed();
    }

    private boolean microphoneGranted(){return checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;}
    private boolean cortexBlocked(){
        long now=SystemClock.elapsedRealtime();
        if(live.active(VehicleState.Signal.REVERSE,now)||projection.state().call(now)==ProjectionState.Activity.ACTIVE)return true;
        try{AudioManager audio=(AudioManager)getSystemService(AUDIO_SERVICE);
            if(audio!=null&&(audio.getMode()==AudioManager.MODE_IN_CALL||audio.getMode()==AudioManager.MODE_IN_COMMUNICATION))return true;
        }catch(RuntimeException ignored){}
        return false;
    }
    private boolean wakeEnabled(){return prefs.getBoolean("cortex_wake",true);}
    private void reconcileCortex(){
        if(!ready||cortex==null)return;
        boolean blocked=cortexBlocked();
        if(blocked)voiceKey.clear();
        boolean allowed=CortexPolicy.canCapture(foreground,hasWindowFocus(),blocked,microphoneGranted());
        if(blocked&&page==ASSISTANT){cortexTranscript="";cortexArmed=false;cortexState=CortexAudio.State.IDLE;updateCortexPanel();}
        if(!allowed||modelImport||CortexModel.installing()){cortex.request(null);if(!microphoneGranted())updateCortexPanel();updateWakeStatus();return;}
        if(page==ASSISTANT&&cortexArmed)cortex.request(CortexAudio.Mode.PANEL);
        else cortex.request(null); // No continuous microphone capture without a trained wake model.
        updateWakeStatus();
    }
    private void activateCortex(){
        if(page==ASSISTANT)return;
        if(!foreground||cortexBlocked()){toast("Cortex paused for vehicle or call");return;}
        voiceKey.clear();cortexTranscript="";cortexArmed=microphoneGranted();cortexState=CortexAudio.State.IDLE;navigate(ASSISTANT);
    }
    private void startCortexPanel(){
        if(cortexBlocked()){updateCortexPanel();return;}
        if(!microphoneGranted()){cortexPermissionPending=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},CORTEX_PERMISSION);return;}
        cortexTranscript="";cortexArmed=true;cortexState=CortexAudio.State.IDLE;reconcileCortex();updateCortexPanel();
    }
    private void renderCortex(LinearLayout body){
        LinearLayout panel=column(6);panel.setGravity(Gravity.CENTER);panel.setBackground(shape(PANEL,16));
        cortexWave=new CortexWave(this,ACCENT);
        panel.addView(cortexWave,new LinearLayout.LayoutParams(-1,dp(split()?58:112)));
        cortexTitle=text("",24,TEXT,true);cortexTitle.setGravity(Gravity.CENTER);panel.addView(cortexTitle);
        cortexHint=text("",12,MUTED,false);cortexHint.setGravity(Gravity.CENTER);panel.addView(cortexHint);
        cortexTranscriptView=text("",16,TEXT,false);cortexTranscriptView.setGravity(Gravity.CENTER);
        cortexTranscriptView.setMaxLines(3);cortexTranscriptView.setEllipsize(android.text.TextUtils.TruncateAt.END);cortexTranscriptView.setVisibility(View.GONE);panel.addView(cortexTranscriptView);
        LinearLayout controls=row();
        cortexStart=button("Start listening",v->startCortexPanel());addWeighted(controls,cortexStart,-2);
        addWeighted(controls,button("Cancel",v->navigate(HOME)),-2);
        // Keep the listening controls outside the scroll viewport. They must stay
        // reachable on short landscape displays even when the transcript grows.
        root.addView(controls,new LinearLayout.LayoutParams(-1,-2));
        body.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        body.setGravity(Gravity.CENTER);
        updateCortexPanel();
    }
    private void updateCortexPanel(){
        if(cortexTitle==null||page!=ASSISTANT)return;
        String title="Ready to listen",hint=CortexModel.ready(this)?"Offline speech recognition · no commands executed":"Microphone test only · commands coming later";
        boolean available=true;
        if(cortexBlocked()){title="Cortex paused";hint="Cortex paused for vehicle or call";available=false;}
        else if(!microphoneGranted()){title="Ready to listen";hint="Microphone permission required · manual or steering activation";}
        else if(cortexState==CortexAudio.State.LISTENING&&cortexArmed){title="Listening…";available=false;}
        else if(cortexState==CortexAudio.State.STARTING&&cortexArmed){title="Starting microphone…";available=false;}
        else if(cortexState==CortexAudio.State.ERROR){title="Microphone unavailable";hint="Try again when the microphone is free";}
        else if(cortexState==CortexAudio.State.FINISHED){title="Listening ended";}
        updateText(cortexTitle,tr(title));updateText(cortexHint,tr(hint));
        if(cortexTranscriptView!=null){
            updateText(cortexTranscriptView,cortexTranscript);
            cortexTranscriptView.setVisibility(cortexTranscript.isEmpty()?View.GONE:View.VISIBLE);
        }
        cortexStart.setEnabled(available);updateText(cortexStart,tr(microphoneGranted()?"Start listening":"Enable microphone"));
        if(!cortexArmed&&cortexWave!=null)cortexWave.setLevel(0);
    }
    private void updateWakeStatus(){
        if(homeCortex==null)return;
        boolean enabled=wakeEnabled();
        homeCortex.setVisibility(enabled?View.VISIBLE:View.GONE);
        String status=wakeEngine.getReady()?"Hey Cortex unavailable":"Hey Cortex model pending";
        updateText(homeCortex,tr(status));homeCortex.setTextColor(MUTED);
    }
    private void renderCortexSettings(LinearLayout body){
        renderedModelBusy=modelImport||CortexModel.installing();renderedModelReady=CortexModel.ready(this);
        addFull(body,text("Cortex",15,TEXT,true),-2);
        addFull(body,button("Hey Cortex: "+tr(wakeEnabled()?"On":"Off"),v->{
            prefs.edit().putBoolean("cortex_wake",!wakeEnabled()).apply();render();reconcileCortex();
        }),-2);
        addFull(body,text("Wake model pending · use steering key or Assistant",12,MUTED,false),-2);
        addFull(body,button(tr("Voice steering key")+": "+tr(prefs.getBoolean("cortex_key",true)?"On":"Off"),v->{
            prefs.edit().putBoolean("cortex_key",!prefs.getBoolean("cortex_key",true)).apply();render();
        }),-2);
        addFull(body,text("Dedicated Android voice key only; OEM mapping pending",12,MUTED,false),-2);
        cortexKeyCandidate=text("",12,MUTED,false);addFull(body,cortexKeyCandidate,-2);
        addFull(body,text(tr("Turkish voice model")+" · "+tr(modelImport?"Importing":CortexModel.ready(this)?"Installed":"Not installed"),12,MUTED,false),-2);
        modelProgress=text("",12,ACCENT,false);addFull(body,modelProgress,-2);updateModelProgress();
        Button model=button(CortexModel.ready(this)?"Remove voice model":"Download Turkish voice model",v->{
            if(modelImport||CortexModel.installing()||cortex.busy()){toast("Microphone busy");return;}
            if(CortexModel.ready(this)){
                new AlertDialog.Builder(this).setTitle(tr("Remove voice model")).setPositiveButton(tr("Remove"),(d,w)->{
                    if(!cortex.busy()&&CortexModel.remove(this)){render();}
                }).setNegativeButton(tr("Cancel"),null).show();
            }else{
                new AlertDialog.Builder(this).setTitle(tr("Download Turkish voice model"))
                    .setMessage(tr("Download from the official Vosk server using your internet connection."))
                    .setPositiveButton(tr("Download"),(d,w)->importCortexModel(null))
                    .setNeutralButton(tr("Choose ZIP"),(d,w)->pickCortexModel())
                    .setNegativeButton(tr("Cancel"),null).show();
            }
        });model.setEnabled(!modelImport&&!CortexModel.installing());addFull(body,model,-2);
    }
    private void pickCortexModel(){
        try{
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(pick,CORTEX_MODEL);
        }catch(RuntimeException e){toast("File picker unavailable");}
    }
    private void updateModelProgress(){
        if(modelProgress==null)return;
        modelProgress.setVisibility(modelImport||CortexModel.installing()?View.VISIBLE:View.GONE);
        if(modelImport||CortexModel.installing())updateText(modelProgress,!modelImport?tr("Importing"):modelPercent==100?tr("Validating model"):modelPercent<0?tr("Downloading"):tr("Downloading")+" "+modelPercent+"%");
    }
    private void importCortexModel(android.net.Uri uri){
        if(modelImport||CortexModel.installing()||cortex.busy()||CortexModel.ready(this)){toast("Microphone busy");return;}
        modelImport=true;modelPercent=uri==null?0:100;cortex.request(null);render();
        android.content.Context app=getApplicationContext();
        new Thread(()->{
            boolean installed=false;
            try{
                if(uri==null)CortexModel.download(app,percent->handler.post(()->{modelPercent=percent;if(!isDestroyed())updateModelProgress();}));
                else CortexModel.install(app,uri);
                installed=true;
            }catch(Exception|LinkageError ignored){}
            final boolean ok=installed;
            handler.post(()->{modelImport=false;
                if(isDestroyed())return;
                toast(ok?"Voice model installed":"Voice model import failed");
                if(foreground){render();reconcileCortex();}
            });
        },"cortex-model-import").start();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!ready)return;
        if(!focused){voiceKey.clear();cortexTranscript="";
            if(!cortexPermissionPending){cortexArmed=false;if(page==ASSISTANT)cortexState=CortexAudio.State.IDLE;}
            cortex.request(null);updateCortexPanel();}
        else reconcileCortex();
    }
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event){
        int key=event.getKeyCode();
        if(key!=android.view.KeyEvent.KEYCODE_VOICE_ASSIST&&key!=android.view.KeyEvent.KEYCODE_ASSIST)
            return super.dispatchKeyEvent(event);
        if(!ready||!CortexPolicy.canActivateKey(prefs.getBoolean("cortex_key",true),foreground&&hasWindowFocus(),page==ASSISTANT,cortexBlocked())){
            voiceKey.clear();return super.dispatchKeyEvent(event);
        }
        if(event.getAction()==android.view.KeyEvent.ACTION_DOWN){
            return voiceKey.press(key,event.getRepeatCount())||super.dispatchKeyEvent(event);
        }
        if(event.getAction()==android.view.KeyEvent.ACTION_UP){
            boolean accepted=voiceKey.release(key,event.isCanceled());
            if(accepted){activateCortex();return true;}
        }
        return super.dispatchKeyEvent(event);
    }

    private String tr(String key){return LauncherStrings.get(key,turkish);}
    private Locale uiLocale(){return turkish?new Locale("tr","TR"):Locale.ENGLISH;}
    private float textScale(){String s=prefs.getString("display_scale","Standard");return "Compact".equals(s)?0.9f:"Large".equals(s)?1.12f:1f;}
    private int carColor(){String c=prefs.getString("car_color","Silver");return "Silver".equals(c)?0xff9daebd:"Graphite".equals(c)?0xff4c5564:0xff46617b;}
    private String displayed(VehicleState state,VehicleState.Signal signal,long now){VehicleState.Reading r=state.read(signal,now);
        if(r==null)return signal.unit.isEmpty()?"—":"— "+signal.unit;if(signal.binary())return tr(r.value==1?"ON":"OFF");
        if(signal.tripTime()){long minutes=(long)r.value;return String.format(uiLocale(),"%d:%02d",minutes/60,minutes%60);}
        int decimals=signal.oneDecimal()?1:0;
        return String.format(uiLocale(),"%."+decimals+"f %s",r.value,signal.unit);
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private int widthDp(){return getResources().getConfiguration().screenWidthDp;}
    private boolean split(){return LauncherPolicy.splitHome(widthDp(),getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE);}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private LinearLayout column(int spacing){
        LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(spacing),dp(spacing),dp(spacing),dp(spacing));return v;
    }
    private TextView text(String title,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(tr(title));t.setTextSize(size*textScale());t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private Button button(String label, View.OnClickListener click){
        Button b=new Button(this);b.setAllCaps(false);b.setText(tr(label));b.setTextSize((split()?12:15)*textScale());b.setTextColor(TEXT);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(TILE));b.setMinHeight(dp(48));b.setOnClickListener(click);return b;
    }
    private void addWeighted(LinearLayout row,View view,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,height,1);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(view,lp);
    }
    private void addFull(LinearLayout col,View v,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height);
        lp.setMargins(0,dp(4),0,dp(4));col.addView(v,lp);
    }
    private void navigate(int next){if(next!=ASSISTANT){cortexTranscript="";cortexArmed=false;cortexState=CortexAudio.State.IDLE;}if(page==PREVIEW||page==SCENARIO){stopScenario();demo.clear();}page=next;if(next==SCENARIO){scenarioPosition=0;applyScenario();}if(next!=DRAWER)query="";lastInteraction=SystemClock.elapsedRealtime();render();}
    private void render(){
        turkish=LauncherStrings.turkish(prefs.getString("language","system"),Locale.getDefault());light=isLight();BG=light?0xffedf0f2:0xff101215;PANEL=light?0xfffafbfc:0xff1a1d21;TILE=light?0xffe4e9eb:0xff252a30;TEXT=light?0xff20282e:0xfff1f3f5;MUTED=light?0xff52616c:0xffacb6bf;ACCENT=light?0xff176b70:0xff8cd6d1;
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR:0);
        cortexTitle=cortexHint=homeCortex=cortexKeyCandidate=cortexTranscriptView=modelProgress=null;navHeading=navPosition=navSource=null;cortexStart=null;cortexWave=null;studio=null;projectionStatus=homeProjection=homeSpeed=homeRpm=homeSpeedSource=homeRpmSource=null;readings.clear();provenance.clear();graphics.clear();scenarioStatus=null;scenarioPlay=null;oemStatus=oemDoorStatus=outsideValue=null;statusLine=liveCoverage=mediaTitle=mediaSubtitle=tripSummary=nowPlayingVolume=null;albumArt=null;lastMediaArt=null;mediaProgress=null;mediaPlay=mediaPrevious=mediaNext=null;
        int margin=split()?4:10;root=column(margin);root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(dp(margin)+insets.getSystemWindowInsetLeft(),dp(margin)+insets.getSystemWindowInsetTop(),
                    dp(margin)+insets.getSystemWindowInsetRight(),dp(margin)+insets.getSystemWindowInsetBottom());return insets;
        });
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        String[] titles={"","Applications","Launcher settings","Vehicle data","GPS journeys","PARKED DEMO — NOT LIVE","Cortex","Screen saver","PARKED SCENARIO — NOT LIVE","Media","Navigation","Vehicle Trip A / B"};
        if(page==HOME){
            // The dashboard is a workspace, not a splash screen. Branding belongs in Settings.
            bar.setMinimumHeight(dp(32));bar.setPadding(dp(9),0,dp(9),0);
            homeProjection=text("",13,TEXT,false);singleLine(homeProjection);
            bar.addView(homeProjection,new LinearLayout.LayoutParams(0,-2,1));
            if(projection.installed())homeProjection.setOnClickListener(v->{if(!projection.open())toast("App unavailable");});
            homeCortex=text("",11,MUTED,false);singleLine(homeCortex);homeCortex.setPadding(dp(4),0,dp(4),0);
            homeCortex.setOnClickListener(v->activateCortex());bar.addView(homeCortex);
            outsideValue=text("— °C",14,TEXT,false);outsideValue.setContentDescription(tr("Outside"));
            outsideValue.setPadding(dp(6),0,dp(14),0);bar.addView(outsideValue);
            statusLine=text("",12,MUTED,false);bar.addView(statusLine);
            TextClock time=new TextClock(this);time.setFormat24Hour("HH:mm");time.setFormat12Hour("h:mm a");
            time.setTextColor(TEXT);time.setTextSize(15);time.setPadding(dp(12),0,0,0);bar.addView(time);
        }else{
            TextView title=text(titles[page],split()?18:23,TEXT,true);
            bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            bar.addView(button("Home",v->navigate(HOME)));
        }
        root.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        if(page==HOME)root.addView(hairline(),new LinearLayout.LayoutParams(-1,1));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout body=column(0);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(page==HOME)renderHome(body,scroll);
        else if(page==DRAWER)renderDrawer(body);
        else if(page==CONFIG)renderConfig(body);
        else if(page==VEHICLE)renderVehicle(body);
        else if(page==TRIPS)renderTrips(body);
        else if(page==PREVIEW)renderPreview(body);
        else if(page==SAVER)renderSaver(body);
        else if(page==SCENARIO)renderScenario(body);
        else if(page==MEDIA)addFull(body,renderMedia(),-2);
        else if(page==NAVIGATION)addFull(body,renderNavigation(),-2);
        else if(page==OEM_TRIPS)renderOemTrips(body);
        else if(page==ASSISTANT)renderCortex(body);
        else addFull(body,text(" ",18,TEXT,false),-2);
        if(page==HOME){
            root.addView(hairline(),new LinearLayout.LayoutParams(-1,1));
            LinearLayout dock=new LinearLayout(this);
            addWeighted(dock,dockButton("Apps","apps",v->navigate(DRAWER)),-2);
            addWeighted(dock,dockButton("Navigation","navigation",v->navigate(NAVIGATION)),-2);
            addWeighted(dock,dockButton("Media","media",v->navigate(MEDIA)),-2);
            addWeighted(dock,dockButton("Radio","radio",v->openSlot(4)),-2);
            addWeighted(dock,dockButton("Camera","camera",v->openSlot(5)),-2);
            addWeighted(dock,dockButton("Assistant","assistant",v->{if(page==ASSISTANT)navigate(HOME);else activateCortex();}),-2);
            addWeighted(dock,dockButton("Inspector","inspector",v->openInspector()),-2);
            addWeighted(dock,dockButton("Settings","settings",v->navigate(CONFIG)),-2);
            if(widthDp()<560){HorizontalScrollView hs=new HorizontalScrollView(this);hs.setFillViewport(false);for(int i=0;i<dock.getChildCount();i++){View child=dock.getChildAt(i);child.setLayoutParams(new LinearLayout.LayoutParams(dp(92),-2));}hs.addView(dock);root.addView(hs,new LinearLayout.LayoutParams(-1,-2));}
            else root.addView(dock,new LinearLayout.LayoutParams(-1,-2));
        }
        setContentView(root);root.requestFocus();
        if(Build.VERSION.SDK_INT>=35)root.requestApplyInsets();startGps();refreshLive();
    }

    private boolean isLight(){
        String theme=prefs.getString("theme","Dark");
        int hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return "Light".equals(theme)||("Auto".equals(theme)&&hour>=7&&hour<19);
    }
    private LinearLayout row(){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);return row;}
    private void renderHome(LinearLayout body,ScrollView scroll){
        final boolean wide=split();
        LinearLayout primary=new LinearLayout(this);
        primary.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        primary.setBaselineAligned(false);
        LinearLayout vehicle=renderVehicleOverview();
        LinearLayout services=column(0);
        LinearLayout navigation=renderHomeNavigation();
        LinearLayout media=renderHomeMedia();
        if(wide){
            LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-1,57f);
            left.setMargins(dp(4),dp(4),dp(4),dp(4)); primary.addView(vehicle,left);
            LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-1,43f);
            right.setMargins(dp(2),dp(4),dp(4),dp(4));primary.addView(services,right);
            services.addView(navigation,new LinearLayout.LayoutParams(-1,0,1));
            LinearLayout.LayoutParams mediaLayout=new LinearLayout.LayoutParams(-1,dp(Math.round(105*textScale())));
            mediaLayout.topMargin=dp(6);services.addView(media,mediaLayout);
            body.addView(primary,new LinearLayout.LayoutParams(-1,dp(LauncherPolicy.minimalPanelHeightDp(0,textScale()))));
            Runnable fit=()->{
                int availablePx=scroll.getHeight();
                if(availablePx<=0)return;
                int height=dp(LauncherPolicy.minimalPanelHeightDp(
                    (int)(availablePx/getResources().getDisplayMetrics().density),textScale()));
                android.view.ViewGroup.LayoutParams lp=primary.getLayoutParams();
                if(lp.height!=height){lp.height=height;primary.setLayoutParams(lp);}
            };
            scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{if(b-t!=ob-ot||r-l!=orr-ol)scroll.post(fit);});
            scroll.post(fit);
        }else{
            // A narrow window remains scrollable and never compresses the touch controls.
            primary.addView(vehicle,new LinearLayout.LayoutParams(-1,dp(270)));
            addFull(services,navigation,-2);addFull(services,media,-2);
            primary.addView(services,new LinearLayout.LayoutParams(-1,-2));
            body.addView(primary,new LinearLayout.LayoutParams(-1,-2));
        }
        // Secondary, configurable telemetry stays available below the primary controls.
        LinearLayout metrics=row();
        for(int i=0;i<metricCount();i++){final int index=i;VehicleState.Signal signal=metric(i);View card=vehicleMetric(signal,live);
            card.setOnClickListener(v->navigate(VEHICLE));card.setOnLongClickListener(v->{chooseMetric(index);return true;});
            addWeighted(metrics,card,-2);
            if(!wide&&i==1&&metricCount()>2){body.addView(metrics);metrics=row();}
        }
        body.addView(metrics);
        int widget=prefs.getInt("widget_id",-1);
        if(widget>=0){try{AppWidgetProviderInfo info=AppWidgetManager.getInstance(this).getAppWidgetInfo(widget);
            if(info!=null)addFull(body,widgetHost.createView(this,widget,info),dp(110));
            else addFull(body,text("Widget unavailable — remove or replace in settings",12,MUTED,false),-2);
        }catch(RuntimeException e){addFull(body,text("Widget unavailable",12,MUTED,false),-2);}}
    }
    private void singleLine(TextView view){view.setSingleLine(true);view.setEllipsize(android.text.TextUtils.TruncateAt.END);}
    private View hairline(){
        View v=new View(this);v.setBackgroundColor(light?0x30203040:0x35ffffff);return v;
    }
    private LinearLayout renderVehicleOverview(){
        LinearLayout card=column(0);
        FrameLayout stage=new FrameLayout(this);
        studio=new StudioView(this,BG,turkish,prefs.getString("car_color","Silver"));studio.setImageResource(R.drawable.egea_studio);
        studio.setScaleType(ImageView.ScaleType.FIT_CENTER);studio.setContentDescription(tr("Vehicle status"));
        studio.setOnClickListener(v->navigate(VEHICLE));stage.addView(studio,new FrameLayout.LayoutParams(-1,-1));
        card.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout strip=row();
        strip.addView(homeInstrument(VehicleState.Signal.SPEED,"Speed"),new LinearLayout.LayoutParams(0,-2,1));
        strip.addView(hairline(),new LinearLayout.LayoutParams(1,dp(22)));
        strip.addView(homeInstrument(VehicleState.Signal.RPM,"Engine RPM"),new LinearLayout.LayoutParams(0,-2,1));
        strip.addView(hairline(),new LinearLayout.LayoutParams(1,dp(22)));
        TextView tripLink=text("Trip A / B",14,TEXT,false);tripLink.setGravity(Gravity.CENTER);
        tripLink.setOnClickListener(v->navigate(OEM_TRIPS));strip.addView(tripLink,new LinearLayout.LayoutParams(0,dp(48),1));
        card.addView(strip);return card;
    }
    private LinearLayout homeInstrument(VehicleState.Signal signal,String title){
        LinearLayout instrument=column(1);instrument.setGravity(Gravity.CENTER);instrument.setMinimumHeight(dp(48));
        TextView value=text("",16,TEXT,false);singleLine(value);instrument.addView(value);
        TextView source=text("",10,MUTED,false);singleLine(source);instrument.addView(source);
        instrument.setContentDescription(tr(title));
        if(signal==VehicleState.Signal.SPEED){homeSpeed=value;homeSpeedSource=source;}
        else{homeRpm=value;homeRpmSource=source;}
        instrument.setOnClickListener(v->navigate(VEHICLE));return instrument;
    }
    private Button quickButton(String label,View.OnClickListener click){
        Button b=button(label,click);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setPadding(dp(8),0,dp(8),0);b.setTextSize(12*textScale());singleLine(b);
        return b;
    }
    private LinearLayout renderHomeNavigation(){
        LinearLayout zone=column(8);zone.setGravity(Gravity.CENTER_VERTICAL);zone.setMinimumHeight(dp(72));
        GradientDrawable surface=shape(PANEL,12);surface.setStroke(1,light?0x33203040:0x44ffffff);zone.setBackground(surface);
        LinearLayout info=row();
        navHeading=text("—",19,ACCENT,true);navHeading.setGravity(Gravity.CENTER);
        GradientDrawable dial=shape(TILE,40);dial.setStroke(1,ACCENT);navHeading.setBackground(dial);
        info.addView(navHeading,new LinearLayout.LayoutParams(dp(54),dp(54)));
        LinearLayout labels=column(4);TextView title=text("Navigation status",15,TEXT,true);
        singleLine(title);labels.addView(title);
        navPosition=text("Waiting for location",12,MUTED,false);singleLine(navPosition);labels.addView(navPosition);
        navSource=text("Route data unavailable",11,MUTED,false);singleLine(navSource);labels.addView(navSource);
        info.addView(labels,new LinearLayout.LayoutParams(0,-2,1));zone.addView(info);
        zone.setOnClickListener(v->navigate(NAVIGATION));return zone;
    }
    private boolean navGpsActive(){return prefs.getBoolean("navigation_gps",true)&&(page==HOME||page==NAVIGATION);}
    private void refreshNavigation(){
        if(navHeading==null){places.clear();return;}
        long now=SystemClock.elapsedRealtime();
        LauncherPolicy.NavigationPosition fix=foreground&&navGpsActive()&&navLocationGranted()?
            LauncherPolicy.bestNavigationPosition(now,gpsGranted()?navSatellite:null,navNetwork):null;
        int direction=fix==null?-1:fix.direction(now);
        updateText(navHeading,direction>=0?tr(LauncherPolicy.cardinal(direction)):"—");
        updateDescription(navHeading,tr("GPS direction")+(direction>=0?" "+direction+"°":" —"));
        String status=!navGpsActive()?"Navigation location off":!navLocationGranted()?"Enable location":
                !(gpsProviderEnabled||networkProviderEnabled)?"Location provider unavailable":"Waiting for location";
        boolean namesEnabled=prefs.getBoolean("navigation_place_names",true);
        places.observe(namesEnabled?fix:null,turkish?Locale.forLanguageTag("tr-TR"):Locale.ENGLISH,now);
        if(fix==null){updateText(navPosition,tr(status));updateDescription(navPosition,tr(status));}
        else{
            String label=places.label(now);
            String position=!namesEnabled?tr("Location names off"):label!=null?label:
                    tr(places.resolving(now)?"Resolving location…":"Location name unavailable");
            if(label!=null&&!fix.satellite)position="≈ "+position;
            updateText(navPosition,position);
            updateDescription(navPosition,tr(fix.satellite?"GPS position":"Approximate network position")+" · "+position);
        }
        ProjectionState state=projection.state();
        boolean carplay=state.mode(now)==ProjectionState.Mode.CARPLAY_WIRED||state.mode(now)==ProjectionState.Mode.CARPLAY_WIRELESS;
        updateText(navSource,state.connection(now)==ProjectionState.Connection.CONNECTED?
            tr(carplay?"CarPlay connected · no route data":"Projection connected · no route data"):tr("Route data unavailable"));
    }
    private void toggleNavGps(){
        if(!navLocationGranted()){
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},NAV_GPS_PERMISSION);
        }else{
            prefs.edit().putBoolean("navigation_gps",!prefs.getBoolean("navigation_gps",true)).apply();
            navSatellite=navNetwork=null;places.clear();render();
        }
    }
    private LinearLayout renderHomeMedia(){
        LinearLayout card=row();card.setPadding(dp(8),dp(4),dp(8),dp(4));
        GradientDrawable surface=shape(PANEL,12);surface.setStroke(1,light?0x33203040:0x44ffffff);card.setBackground(surface);
        FrameLayout artwork=new FrameLayout(this);artwork.setBackground(shape(TILE,8));artwork.setClipToOutline(true);
        artwork.addView(new DockIcon(this,"media",MUTED),new FrameLayout.LayoutParams(dp(32),dp(32),Gravity.CENTER));
        albumArt=new ImageView(this);albumArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        albumArt.setContentDescription(tr("Album art"));albumArt.setVisibility(View.INVISIBLE);
        artwork.addView(albumArt,new FrameLayout.LayoutParams(-1,-1));
        int cover=dp(Math.max(50,Math.min(84,widthDp()/9)));
        card.addView(artwork,new LinearLayout.LayoutParams(cover,cover));artwork.setOnClickListener(v->navigate(MEDIA));
        LinearLayout details=column(0);details.setPadding(dp(8),0,0,0);details.setGravity(Gravity.CENTER_VERTICAL);
        mediaTitle=text("Now playing",15,TEXT,true);singleLine(mediaTitle);details.addView(mediaTitle);
        mediaSubtitle=text("No active source",11,MUTED,false);singleLine(mediaSubtitle);details.addView(mediaSubtitle);
        details.setOnClickListener(v->navigate(MEDIA));
        mediaProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);mediaProgress.setMax(1000);
        mediaProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        mediaProgress.setVisibility(View.GONE);details.addView(mediaProgress,new LinearLayout.LayoutParams(-1,dp(4)));
        LinearLayout controls=row();
        mediaPrevious=quickButton("⏮",v->mediaAction(0));mediaPrevious.setContentDescription(tr("Previous"));
        mediaPlay=quickButton("▶",v->mediaAction(1));mediaPlay.setContentDescription(tr("Play or pause"));
        mediaNext=quickButton("⏭",v->mediaAction(2));mediaNext.setContentDescription(tr("Next"));
        for(Button b:new Button[]{mediaPrevious,mediaPlay,mediaNext}){
            b.setBackgroundColor(0);b.setPadding(0,0,0,0);b.setTextSize(18);
            controls.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        details.addView(controls);card.addView(details,new LinearLayout.LayoutParams(0,-2,1));return card;
    }
    private LinearLayout renderNavigation(){
        LinearLayout nav=column(6);nav.setBackground(shape(PANEL,12));
        AppEntry assigned=findFavorite(0);nav.addView(text(assigned==null?"Select navigation app":assigned.label,12,MUTED,false));
        nav.addView(button("Open navigation",v->openSlot(0)));
        nav.addView(renderHomeNavigation());
        Button location=button(!navLocationGranted()?"Enable location":tr("Navigation location")+": "+tr(prefs.getBoolean("navigation_gps",true)?"On":"Off"),v->toggleNavGps());
        Button names=button(tr("Location names")+": "+tr(prefs.getBoolean("navigation_place_names",true)?"On":"Off"),v->{
            prefs.edit().putBoolean("navigation_place_names",!prefs.getBoolean("navigation_place_names",true)).apply();
            places.clear();render();
        });
        if(split()){
            LinearLayout locationControls=row();
            addWeighted(locationControls,location,-2);addWeighted(locationControls,names,-2);
            nav.addView(locationControls);
        }else{nav.addView(location);nav.addView(names);}
        if(projection.installed())addProjection(nav);
        LinearLayout destinations=row();
        String[] destinationLabels={"Home destination","Work destination","Other destination"};
        for(int i=0;i<3;i++){final int index=i;String address=prefs.getString("destination_"+i,"");
            if(!address.isEmpty()){Button shortcut=button(destinationLabels[i],v->openDestination(index));shortcut.setContentDescription(tr(destinationLabels[i]));addWeighted(destinations,shortcut,-2);}
        }
        if(destinations.getChildCount()>0)nav.addView(destinations);
        else nav.addView(button("Edit destinations",v->editDestinations()));
        nav.addView(text("Location names use the device geocoding service with rounded coordinates.",11,MUTED,false));
        nav.addView(text("Opens a map search; no embedded route or ETA.",11,MUTED,false));
        nav.addView(button("GPS journey",v->navigate(TRIPS)));
        return nav;
    }
    private View dockButton(String title,String icon,View.OnClickListener click){
        LinearLayout tile=column(3);tile.setGravity(Gravity.CENTER);tile.setBackgroundResource(android.R.drawable.list_selector_background);
        tile.setMinimumHeight(dp(60));tile.setFocusable(true);tile.setContentDescription(tr(title));tile.setOnClickListener(click);
        tile.addView(new DockIcon(this,icon,TEXT),new LinearLayout.LayoutParams(dp(25),dp(25)));
        TextView cap=text(title,10,TEXT,false);cap.setMaxLines(1);cap.setGravity(Gravity.CENTER);tile.addView(cap);
        return tile;
    }
    private View gauge(VehicleState data,VehicleState.Signal signal,String title){
        LinearLayout card=column(3);card.setGravity(Gravity.CENTER);card.setBackground(shape(PANEL,12));
        CockpitGraphic graphic=new CockpitGraphic(this,data,signal,light,turkish,carColor());graphics.add(graphic);
        card.addView(graphic,new LinearLayout.LayoutParams(-1,0,1));
        TextView label=text(title,11,MUTED,true);label.setGravity(Gravity.CENTER);card.addView(label);
        if(data==live)card.setOnClickListener(v->navigate(VEHICLE));return card;
    }
    private VehicleState.Signal metric(int i){
        try{return VehicleState.Signal.valueOf(prefs.getString("metric_"+i,DEFAULT_METRICS[i].name()));}catch(IllegalArgumentException e){return DEFAULT_METRICS[i];}
    }
    private void chooseMetric(int i){
        VehicleState.Signal[] all=VehicleState.Signal.values();String[] labels=new String[all.length];
        for(int j=0;j<all.length;j++)labels[j]=tr(all[j].label);
        new AlertDialog.Builder(this).setTitle(tr("Dashboard card")+" "+(i+1)).setItems(labels,(d,w)->{
            for(int k=0;k<4;k++)if(k!=i&&metric(k)==all[w]){
                prefs.edit().putString("metric_"+k,metric(i).name()).putString("metric_"+i,all[w].name()).apply();render();return;
            }
            prefs.edit().putString("metric_"+i,all[w].name()).apply();render();
        }).setNegativeButton(tr("Cancel"),null).show();
    }
    private int metricCount(){return prefs.getInt("metric_count",4)==2?2:4;}
    private View vehicleMetric(VehicleState.Signal signal,VehicleState data){
        LinearLayout card=column(5);card.setBackground(shape(PANEL,9));
        TextView name=text(signal.label,11,MUTED,false);name.setMaxLines(1);card.addView(name);
        TextView value=text(displayed(data,signal,SystemClock.elapsedRealtime()),split()?17:21,ACCENT,true);
        value.setMaxLines(1);card.addView(value);readings.put(signal,value);
        TextView origin=text("",10,MUTED,false);origin.setMaxLines(1);card.addView(origin);provenance.put(signal,origin);return card;
    }
    private void renderVehicle(LinearLayout body){
        addFull(body,text("OEM values are read-only; cached settings do not prove CAN connectivity.",13,MUTED,false),-2);
        oemStatus=text("",12,MUTED,false);addFull(body,oemStatus,-2);
        oemDoorStatus=text("",12,MUTED,false);addFull(body,oemDoorStatus,-2);
        liveCoverage=text("",12,ACCENT,true);addFull(body,liveCoverage,-2);
        addFull(body,button("Trip A / B",v->navigate(OEM_TRIPS)),-2);
        LinearLayout row=row();int n=0;
        for(VehicleState.Signal signal:VehicleState.Signal.values()){addWeighted(row,vehicleMetric(signal,live),-2);if(++n%(split()?4:2)==0){body.addView(row);row=row();}}
        if(n%(split()?4:2)!=0)body.addView(row);
        addFull(body,button("Parked vehicle graphic demo",v->navigate(PREVIEW)),-2);
        addFull(body,button("Replay scenario",v->navigate(SCENARIO)),-2);
    }
    private void renderOemTrips(LinearLayout body){
        addFull(body,text("Vehicle trip values are separate from GPS journeys. Direct OEM access is not verified.",13,MUTED,false),-2);
        LinearLayout trips=row();
        VehicleState.Signal[][] groups={{VehicleState.Signal.TRIP_A_DISTANCE,VehicleState.Signal.TRIP_A_CONSUMPTION,VehicleState.Signal.TRIP_A_SPEED,VehicleState.Signal.TRIP_A_TIME},
            {VehicleState.Signal.TRIP_B_DISTANCE,VehicleState.Signal.TRIP_B_CONSUMPTION,VehicleState.Signal.TRIP_B_SPEED,VehicleState.Signal.TRIP_B_TIME}};
        for(int i=0;i<groups.length;i++){
            LinearLayout card=column(6);card.setBackground(shape(PANEL,12));card.addView(text(i==0?"Trip A":"Trip B",19,TEXT,true));
            for(VehicleState.Signal signal:groups[i])addFull(card,vehicleMetric(signal,live),-2);
            if(split())addWeighted(trips,card,-2);else addFull(body,card,-2);
        }
        if(split())body.addView(trips);
        if(oem.supported())addFull(body,button("Open factory driving data",v->openFactoryTripApp()),-2);
    }
    private void openFactoryTripApp(){
        // User-initiated navigation only. Never press Reset, request CAN data or invoke private services.
        Intent intent=getPackageManager().getLaunchIntentForPackage("com.nwd.can.setting");
        if(intent==null)intent=new Intent().setComponent(new ComponentName("com.nwd.can.setting","com.nwd.can.setting.ui.MainActivity"));
        try{startActivity(intent);}catch(ActivityNotFoundException|SecurityException e){toast("App unavailable");}
    }
    private void renderPreview(LinearLayout body){
        addFull(body,text("DEMO only. Switches change this schematic, never the vehicle.",15,ACCENT,true),-2);
        body.addView(gauge(demo,null,"Simulated vehicle"),new LinearLayout.LayoutParams(-1,dp(180)));
        for(VehicleState.Signal s:new VehicleState.Signal[]{VehicleState.Signal.HEADLIGHTS,VehicleState.Signal.DOOR_FL,VehicleState.Signal.DOOR_FR,VehicleState.Signal.DOOR_RL,VehicleState.Signal.DOOR_RR,VehicleState.Signal.TRUNK,VehicleState.Signal.LEFT_INDICATOR,VehicleState.Signal.RIGHT_INDICATOR,VehicleState.Signal.BRAKE_LIGHT,VehicleState.Signal.REVERSE}){
            Switch sw=new Switch(this);sw.setText(tr(s.label));sw.setTextColor(TEXT);sw.setChecked(demo.active(s,SystemClock.elapsedRealtime()));sw.setOnCheckedChangeListener((v,on)->{demo.put(s,on?1:0,VehicleState.Source.DEMO,SystemClock.elapsedRealtime());for(CockpitGraphic g:graphics)g.invalidate();});body.addView(sw);
        }
    }
    private void stopScenario(){scenarioPlaying=false;handler.removeCallbacks(scenarioTick);}
    private void applyScenario(){
        VehicleReplay.at(scenarioPosition).applyTo(demo,SystemClock.elapsedRealtime());
        if(scenarioStatus!=null)scenarioStatus.setText(String.format(uiLocale(),"DEMO • %.1f / %.1f s",scenarioPosition/1000.0,VehicleReplay.DURATION_MS/1000.0));
        if(page==SCENARIO&&foreground)refreshVehicleReadings();
    }
    private void renderScenario(LinearLayout body){
        addFull(body,text("Synthetic signals only. Never sent to the vehicle.",15,ACCENT,true),-2);
        scenarioStatus=text("",14,MUTED,true);body.addView(scenarioStatus);
        LinearLayout gauges=row();addWeighted(gauges,gauge(demo,VehicleState.Signal.SPEED,"Speed"),dp(145));
        addWeighted(gauges,gauge(demo,VehicleState.Signal.RPM,"Engine RPM"),dp(145));
        addWeighted(gauges,gauge(demo,null,"Simulated vehicle"),dp(145));body.addView(gauges);
        LinearLayout controls=row();
        scenarioPlay=button(scenarioPlaying?"Pause scenario":"Replay scenario",v->{
            if(scenarioPlaying){stopScenario();scenarioPlay.setText(tr("Replay scenario"));return;}
            if(scenarioPosition>=VehicleReplay.DURATION_MS-1)scenarioPosition=0;
            scenarioAnchor=SystemClock.elapsedRealtime()-scenarioPosition;scenarioPlaying=true;
            scenarioPlay.setText(tr("Pause scenario"));handler.post(scenarioTick);
        });addWeighted(controls,scenarioPlay,-2);
        addWeighted(controls,button("Reset scenario",v->{stopScenario();scenarioPosition=0;applyScenario();scenarioPlay.setText(tr("Replay scenario"));}),-2);body.addView(controls);
        LinearLayout values=row();for(VehicleState.Signal signal:new VehicleState.Signal[]{VehicleState.Signal.HEADLIGHTS,VehicleState.Signal.LEFT_INDICATOR,VehicleState.Signal.RIGHT_INDICATOR,VehicleState.Signal.BRAKE_LIGHT,VehicleState.Signal.REVERSE,VehicleState.Signal.TRUNK}){
            addWeighted(values,vehicleMetric(signal,demo),-2);if(values.getChildCount()==3){body.addView(values);values=row();}
        }
        applyScenario();
    }
    private void renderSaver(LinearLayout body){
        body.setGravity(Gravity.CENTER);TextClock clock=new TextClock(this);clock.setFormat24Hour("HH:mm");clock.setFormat12Hour("h:mm a");clock.setTextSize(52);clock.setTextColor(TEXT);body.addView(clock);
        TextClock day=new TextClock(this);day.setFormat24Hour("EEEE, d MMMM");day.setFormat12Hour("EEEE, d MMMM");day.setTextColor(MUTED);body.addView(day);
        addFull(body,button("Return to dashboard",v->navigate(HOME)),-2);
    }
    private void reloadApps(){
        apps.clear();
        PackageManager pm=getPackageManager();
        Intent queryIntent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        HashSet<String> seen=new HashSet<>();
        for(ResolveInfo r:pm.queryIntentActivities(queryIntent,0)){
            if(r.activityInfo==null||getPackageName().equals(r.activityInfo.packageName)||!r.activityInfo.exported||!r.activityInfo.enabled)continue;
            ComponentName component=new ComponentName(r.activityInfo.packageName,r.activityInfo.name);
            if(!seen.add(component.flattenToString()))continue;
            try{
                CharSequence name=r.loadLabel(pm);
                apps.add(new AppEntry(component,name==null?component.getPackageName():name.toString(),r.loadIcon(pm)));
            }catch(RuntimeException ignored){ /* App may have just been removed. */ }
        }
        Collator collator=Collator.getInstance();
        Collections.sort(apps,(a,b)->{int compare=collator.compare(a.label,b.label);return compare!=0?compare:a.component.flattenToString().compareTo(b.component.flattenToString());});
    }
    private AppEntry findFavorite(int index){
        String saved=prefs.getString("slot_"+index,"");
        for(AppEntry e:apps)if(e.component.flattenToString().equals(saved))return e;
        return null;
    }
    private void chooseFavorite(int index){
        reloadApps();
        List<AppEntry> candidates=new ArrayList<>(apps);
        String[] labels=new String[candidates.size()+1];labels[0]=tr("Clear shortcut");
        for(int i=0;i<candidates.size();i++)labels[i+1]=candidates.get(i).label+" · "+candidates.get(i).component.getPackageName();
        new AlertDialog.Builder(this).setTitle(tr(SLOTS[index])).setItems(labels,(dialog,which)->{
            SharedPreferences.Editor edit=prefs.edit();
            if(which==0)edit.remove("slot_"+index);else edit.putString("slot_"+index,candidates.get(which-1).component.flattenToString());
            edit.apply();render();
        }).setNegativeButton(tr("Cancel"),null).show();
    }
    private void renderDrawer(LinearLayout body){
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(TEXT);search.setHintTextColor(MUTED);search.setHint(tr("Search apps"));search.setText(query);
        addFull(body,search,-2);results=column(0);addFull(body,results,-2);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){query=s.toString();fillApps();}
            public void afterTextChanged(Editable e){}
        });
        fillApps();
    }
    private void fillApps(){
        results.removeAllViews();
        int cols=LauncherPolicy.appColumns(widthDp()), found=0;
        LinearLayout row=null;
        for(AppEntry entry:apps){
            if(!LauncherPolicy.matches(entry.label,entry.component.getPackageName(),query))continue;
            if(found%cols==0){row=new LinearLayout(this);results.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            LinearLayout tile=column(8);tile.setGravity(Gravity.CENTER);tile.setBackgroundResource(android.R.drawable.list_selector_background);tile.setFocusable(true);
            ImageView icon=new ImageView(this);icon.setImageDrawable(entry.icon);tile.addView(icon,new LinearLayout.LayoutParams(dp(38),dp(38)));
            TextView label=text(entry.label,13,TEXT,false);label.setText(entry.label);label.setGravity(Gravity.CENTER);label.setMaxLines(2);label.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(label);
            tile.setContentDescription(entry.label);tile.setOnClickListener(v->launch(entry));
            addWeighted(row,tile,dp(96));found++;
        }
        if(found==0)results.addView(text("No matching apps",16,MUTED,false));
        else if(found%cols!=0)for(int i=found%cols;i<cols;i++)addWeighted(row,new View(this),dp(96));
    }
    private void renderConfig(LinearLayout body){
        addFull(body,text("Vehicortex Launcher",15,TEXT,true),-2);
        String lang=prefs.getString("language","system");
        addFull(body,button(tr("Language")+": "+tr("tr".equals(lang)?"Turkish":"en".equals(lang)?"English":"System"),v->{
            String[] ids={"system","en","tr"};
            new AlertDialog.Builder(this).setTitle(tr("Language")).setItems(new String[]{tr("System"),"English","Türkçe"},(d,w)->{prefs.edit().putString("language",ids[w]).apply();render();}).show();
        }),-2);
        addFull(body,button(tr("Vehicle color")+": "+tr(prefs.getString("car_color","Silver")),v->{
            String[] ids={"Blue","Silver","Graphite"};new AlertDialog.Builder(this).setTitle(tr("Vehicle color")).setItems(new String[]{tr(ids[0]),tr(ids[1]),tr(ids[2])},(d,w)->{prefs.edit().putString("car_color",ids[w]).apply();render();}).show();
        }),-2);
        addFull(body,button(tr("Display scale")+": "+tr(prefs.getString("display_scale","Standard")),v->{
            String[] ids={"Compact","Standard","Large"};new AlertDialog.Builder(this).setTitle(tr("Display scale")).setItems(new String[]{tr(ids[0]),tr(ids[1]),tr(ids[2])},(d,w)->{prefs.edit().putString("display_scale",ids[w]).apply();render();}).show();
        }),-2);
        addFull(body,button("Edit destinations",v->editDestinations()),-2);
        addFull(body,button(tr("Theme")+": "+tr(prefs.getString("theme","Dark")),v->new AlertDialog.Builder(this).setTitle(tr("Theme")).setItems(new String[]{tr("Dark"),tr("Light"),tr("Auto")},(d,w)->{prefs.edit().putString("theme",new String[]{"Dark","Light","Auto"}[w]).apply();render();}).show()),-2);
        for(int i=0;i<4;i++){final int index=i;addFull(body,button(tr("Card")+" "+(i+1)+" · "+tr(metric(i).label),v->chooseMetric(index)),-2);}
        addFull(body,button(tr("Dashboard cards")+": "+metricCount(),v->{prefs.edit().putInt("metric_count",metricCount()==4?2:4).apply();render();}),-2);
        addFull(body,button("Reset dashboard cards",v->{SharedPreferences.Editor edit=prefs.edit().remove("metric_count");for(int i=0;i<4;i++)edit.remove("metric_"+i);edit.apply();render();}),-2);
        addFull(body,button(tr("GPS speed")+": "+tr(prefs.getBoolean("gps",false)?"On":"Off"),v->toggleGps()),-2);
        addFull(body,button(tr("OEM display data")+": "+tr(prefs.getBoolean("oem_read",true)?"On":"Off"),v->{boolean on=!prefs.getBoolean("oem_read",true);prefs.edit().putBoolean("oem_read",on).apply();oem.resume(on);render();}),-2);
        addFull(body,button(tr("Projection observation")+": "+tr(prefs.getBoolean("projection_read",true)?"On":"Off"),v->{boolean on=!prefs.getBoolean("projection_read",true);prefs.edit().putBoolean("projection_read",on).apply();if(on)projection.start();else projection.stop();render();}),-2);
        addFull(body,button("Bluetooth status permission",v->requestBluetooth()),-2);
        addFull(body,button("Media notification access (optional)",v->openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)),-2);
        addFull(body,button("GPS journeys",v->navigate(TRIPS)),-2);
        addFull(body,button("Vehicle data / parked demo",v->navigate(VEHICLE)),-2);
        addFull(body,button("Screen saver now",v->navigate(SAVER)),-2);
        addFull(body,button(tr("Idle clock")+": "+tr(prefs.getBoolean("idle_saver",false)?"On":"Off"),v->{prefs.edit().putBoolean("idle_saver",!prefs.getBoolean("idle_saver",false)).apply();render();}),-2);
        addFull(body,button("Add / replace Android widget",v->pickWidget()),-2);
        addFull(body,button("Remove Android widget",v->{int id=prefs.getInt("widget_id",-1);if(id>=0)widgetHost.deleteAppWidgetId(id);prefs.edit().remove("widget_id").apply();render();}),-2);
        // Preserve the stored slot indices for navigation, music, radio and camera.
        for(int i:new int[]{0,1,4,5}){
            final int index=i;AppEntry a=findFavorite(i);
            addFull(body,button(tr(SLOTS[i])+" · "+(a==null?tr("Choose app"):a.label),v->chooseFavorite(index)),-2);
        }
        addFull(body,button("Default home app",v->openSettings(Settings.ACTION_HOME_SETTINGS)),-2);
        renderCortexSettings(body);
        addFull(body,button("Android settings",v->openSettings(Settings.ACTION_SETTINGS)),-2);
        TextView hint=text("Choose or restore the factory home app in Android settings. Test only while parked.",14,MUTED,false);addFull(body,hint,-2);
    }
    private void editDestinations(){
        String[] names={"Home destination","Work destination","Other destination"};
        String[] labels=new String[3];for(int i=0;i<3;i++)labels[i]=tr(names[i])+" · "+(prefs.getString("destination_"+i,"").isEmpty()?tr("No destination saved"):prefs.getString("destination_"+i,""));
        new AlertDialog.Builder(this).setTitle(tr("Saved destinations")).setItems(labels,(d,w)->{
            EditText input=new EditText(this);input.setSingleLine(true);input.setHint(tr("Destination"));input.setText(prefs.getString("destination_"+w,""));
            new AlertDialog.Builder(this).setTitle(tr(names[w])).setMessage(tr("Enter an address or place, or leave blank to remove.")).setView(input)
                .setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Save"),(dialog,which)->{
                    String value=input.getText().toString().trim();if(value.length()>160){toast("Destination too long");return;}
                    prefs.edit().putString("destination_"+w,value).apply();render();
                }).show();
        }).setNegativeButton(tr("Cancel"),null).show();
    }
    private void openDestination(int index){
        String value=prefs.getString("destination_"+index,"").trim();if(value.isEmpty()){editDestinations();return;}
        Intent search=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("geo:0,0?q="+android.net.Uri.encode(value)));
        AppEntry chosen=findFavorite(0);
        if(chosen!=null){try{startActivity(new Intent(search).setPackage(chosen.component.getPackageName()));return;}catch(ActivityNotFoundException|SecurityException ignored){}}
        try{startActivity(Intent.createChooser(search,tr("Navigation")));}catch(ActivityNotFoundException|SecurityException e){toast("No compatible maps app");}
    }
    private void openSlot(int i){AppEntry e=findFavorite(i);if(e==null)chooseFavorite(i);else launch(e);}
    // Avoid redundant accessibility events and layout work on each polling tick.
    private static void updateText(TextView view, String value){
        if(!android.text.TextUtils.equals(view.getText(),value))view.setText(value);
    }
    private static void updateDescription(View view, String value){
        if(!android.text.TextUtils.equals(view.getContentDescription(),value))view.setContentDescription(value);
    }
    private void refreshVehicleReadings(){
        long now=SystemClock.elapsedRealtime();VehicleState data=page==PREVIEW||page==SCENARIO?demo:live;
        for(java.util.Map.Entry<VehicleState.Signal,TextView> e:readings.entrySet()){
            VehicleState.Signal signal=e.getKey();String display=displayed(data,signal,now);updateText(e.getValue(),display);
            VehicleState.Reading r=data.read(signal,now);
            String source=r==null?tr(LauncherPolicy.availabilityLabel(data.availability(signal,now))):r.source.name()+" · "+tr(r.quality.name())+(data.isDemo()?"":String.format(uiLocale()," · %.1f s",r.ageMs(now)/1000.0));
            TextView tag=provenance.get(signal);if(tag!=null)updateText(tag,source);
            updateDescription(e.getValue(),tr(signal.label)+" "+display+" "+source);
        }
        if(homeSpeed!=null){refreshHomeInstrument(homeSpeed,homeSpeedSource,VehicleState.Signal.SPEED,now);refreshHomeInstrument(homeRpm,homeRpmSource,VehicleState.Signal.RPM,now);}
        if(oemStatus!=null){String key=oem.lastKey(now);updateText(oemStatus,tr(oem.enabled()?"OEM K2401 detected":"OEM data not enabled")+" · "+tr("Last steering key")+": "+(key==null?"—":tr(key)));}
        if(outsideValue!=null){
            updateText(outsideValue,displayed(live,VehicleState.Signal.OUTSIDE,now));
        }
        if(studio!=null)studio.update(LauncherPolicy.studioSignals(live,now));
        if(oemDoorStatus!=null){
            String status=tr("Front door packets")+": "+oem.doorPackets()+" · "+tr(oem.doorRoutingLabel());
            updateText(oemDoorStatus,status);
        }
        if(liveCoverage!=null){
            LauncherPolicy.Coverage c=LauncherPolicy.coverage(live,now);
            updateText(liveCoverage,tr("Live signals")+": "+(c.reported+c.estimated)+"/"+c.total+"  •  "+tr("REPORTED")+" "+c.reported+"  •  "+tr("ESTIMATED")+" "+c.estimated+"  •  "+tr("Unavailable")+" "+c.unknown
                +"\nCAN "+c.source(VehicleState.Source.CAN)+"  •  OEM "+c.source(VehicleState.Source.OEM)+"  •  OBD "+c.source(VehicleState.Source.OBD)+"  •  MCU "+c.source(VehicleState.Source.MCU)+"  •  GPS "+c.source(VehicleState.Source.GPS));
        }
        for(CockpitGraphic graphic:graphics)graphic.invalidate();
    }
    private void refreshHomeInstrument(TextView value,TextView source,VehicleState.Signal signal,long now){
        String display=displayed(live,signal,now);updateText(value,display);
        VehicleState.Reading reading=live.read(signal,now);
        String label=reading==null?tr(LauncherPolicy.availabilityLabel(live.availability(signal,now))):
            reading.source.name()+" · "+tr(reading.quality.name());
        source.setVisibility(reading!=null&&reading.source==VehicleState.Source.GPS?View.VISIBLE:View.GONE);updateText(source,label);updateDescription(value,tr(signal==VehicleState.Signal.RPM?"Engine RPM":"Speed")+" "+display+" "+label);
    }
    private void refreshLive(){
        refreshVehicleReadings();long now=SystemClock.elapsedRealtime();
        if(statusLine!=null){
            updateText(statusLine,connectionStatus().split("  •  ")[0]);
        }
        if(homeProjection!=null){
            ProjectionState state=projection.state();
            boolean connected=state.connection(now)==ProjectionState.Connection.CONNECTED;
            String name="ZLink";
            switch(state.mode(now)){
                case CARPLAY_WIRED:case CARPLAY_WIRELESS:name="CarPlay";break;
                case ANDROID_AUTO_WIRED:case ANDROID_AUTO_WIRELESS:name="Android Auto";break;
                default:break;
            }
            updateText(homeProjection,projection.registered()?name+(connected?"  ●":state.connection(now)==ProjectionState.Connection.DISCONNECTED?"  ○":"  —"):tr("Projection observation unavailable"));
            homeProjection.setTextColor(connected?ACCENT:TEXT);
        }
        if(projectionStatus!=null)updateText(projectionStatus,projectionDetail(now));
        if(tripSummary!=null)updateText(tripSummary,trip==null?tr("Not recording"):formatTrip(trip));
        if(mediaTitle!=null)refreshMedia();
        if(cortexKeyCandidate!=null){
            String candidate=oem.keyCandidate(now);
            updateText(cortexKeyCandidate,tr("Last OEM key event (type / code / long press)")+": "+(candidate==null?"—":candidate));
        }
        refreshNavigation();reconcileCortex();
    }
    @SuppressLint("MissingPermission")
    private String connectionStatus(){
        String network="Offline",bluetooth="BT —",gps="GPS —";
        try{ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());if(caps!=null)network=caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Mobile": "Network";
        }catch(RuntimeException ignored){}
        try{if(Build.VERSION.SDK_INT<31||checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED){
            BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);BluetoothAdapter adapter=bm==null?null:bm.getAdapter();if(adapter!=null)bluetooth=adapter.isEnabled()?"BT on":"BT off";}
        }catch(RuntimeException ignored){}
        try{LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);if(lm!=null)gps=lm.isProviderEnabled(LocationManager.GPS_PROVIDER)?"GPS on":"GPS off";}catch(RuntimeException ignored){}
        return tr(network)+"  •  "+tr(bluetooth)+"  •  "+tr(gps);
    }
    private void requestBluetooth(){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},BT_PERMISSION);
        else toast(connectionStatus());
    }
    private boolean gpsGranted(){return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    private boolean navLocationGranted(){return gpsGranted()||checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    private void toggleGps(){
        if(prefs.getBoolean("gps",false)){prefs.edit().putBoolean("gps",false).apply();live.clear(VehicleState.Source.GPS);render();}
        else if(!gpsGranted()){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_PERMISSION);}
        else{prefs.edit().putBoolean("gps",true).apply();startGps();render();}
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code==CORTEX_PERMISSION){cortexPermissionPending=false;cortexArmed=page==ASSISTANT&&microphoneGranted();
            if(ready){render();reconcileCortex();}return;}
        if(code==NAV_GPS_PERMISSION){if(navLocationGranted())prefs.edit().putBoolean("navigation_gps",true).apply();}
        if(code==LOCATION_PERMISSION){if(gpsGranted()){prefs.edit().putBoolean("gps",true).apply();startGps();}else toast("Precise location not granted; GPS speed unavailable");}
        if(ready)render();
    }
    @SuppressLint("MissingPermission")
    private void startGps(){
        lastLocationCheck=SystemClock.elapsedRealtime();
        if(!foreground){stopGps();return;}
        boolean nav=navGpsActive()&&navLocationGranted();
        boolean wantGps=gpsGranted()&&(prefs.getBoolean("gps",false)||trip!=null||nav);
        if(!nav){navSatellite=navNetwork=null;places.clear();}
        if(!gpsGranted())navSatellite=null;
        LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);
        if(lm==null){stopGps();return;}
        if(!wantGps&&gpsListening){
            try{lm.removeUpdates(gpsListener);}catch(RuntimeException ignored){}
            gpsListening=false;live.clear(VehicleState.Source.GPS);
        }
        if(!nav&&networkListening){
            try{lm.removeUpdates(networkListener);}catch(RuntimeException ignored){}
            networkListening=false;
        }
        gpsProviderEnabled=wantGps&&providerEnabled(lm,LocationManager.GPS_PROVIDER);
        networkProviderEnabled=nav&&providerEnabled(lm,LocationManager.NETWORK_PROVIDER);
        if(!gpsProviderEnabled)navSatellite=null;
        if(!networkProviderEnabled)navNetwork=null;
        if(gpsProviderEnabled&&!gpsListening)try{
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,gpsListener);
            gpsListening=true;
        }catch(RuntimeException ignored){gpsProviderEnabled=false;}
        if(networkProviderEnabled&&!networkListening)try{
            lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,15000,0,networkListener);
            networkListening=true;
        }catch(RuntimeException ignored){networkProviderEnabled=false;}
        // Reuse permitted cached fixes when returning to Home, never for live speed or trip.
        if(nav&&gpsProviderEnabled&&navSatellite==null)try{
            acceptNavPosition(lm.getLastKnownLocation(LocationManager.GPS_PROVIDER),true,true);
        }catch(RuntimeException ignored){}
        if(nav&&networkProviderEnabled&&navNetwork==null)try{
            acceptNavPosition(lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER),false,true);
        }catch(RuntimeException ignored){}
    }
    private boolean providerEnabled(LocationManager lm,String provider){
        try{return lm.isProviderEnabled(provider);}catch(RuntimeException ignored){return false;}
    }
    private void stopGps(){
        places.clear();
        navSatellite=navNetwork=null;gpsProviderEnabled=networkProviderEnabled=false;
        if(!gpsListening&&!networkListening)return;
        LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);
        if(lm!=null&&gpsListening)try{lm.removeUpdates(gpsListener);}catch(RuntimeException ignored){}
        if(lm!=null&&networkListening)try{lm.removeUpdates(networkListener);}catch(RuntimeException ignored){}
        gpsListening=networkListening=false;
    }
    private boolean validGpsSpeed(Location location){
        return location.hasSpeed()&&!Float.isNaN(location.getSpeed())&&!Float.isInfinite(location.getSpeed())&&location.getSpeed()>=0
                &&(Build.VERSION.SDK_INT<26||!location.hasSpeedAccuracy()||location.getSpeedAccuracyMetersPerSecond()<=3);
    }
    private void acceptNavPosition(Location location,boolean satellite,boolean cached){
        if(!foreground||!navGpsActive()||!navLocationGranted()||location==null||!location.hasAccuracy()
                ||(satellite&&!gpsGranted()))return;
        long now=SystemClock.elapsedRealtime(),t=location.getElapsedRealtimeNanos()/1000000;
        int bearing=-1;
        if(satellite&&!cached&&LauncherPolicy.navigationFix(now,t,location.getAccuracy(),location.isFromMockProvider())&&validGpsSpeed(location)){
            float accuracy=Build.VERSION.SDK_INT>=26&&location.hasBearingAccuracy()?location.getBearingAccuracyDegrees():Float.NaN;
            bearing=LauncherPolicy.navigationBearing(location.hasBearing()?location.getBearing():Float.NaN,location.getSpeed(),accuracy);
        }
        LauncherPolicy.NavigationPosition fix=LauncherPolicy.navigationPosition(now,t,location.getLatitude(),location.getLongitude(),
            location.getAccuracy(),satellite,location.isFromMockProvider(),bearing);
        if(fix==null)return;
        if(satellite){if(navSatellite==null||fix.time>=navSatellite.time)navSatellite=fix;}
        else if(navNetwork==null||fix.time>=navNetwork.time)navNetwork=fix;
        refreshNavigation();
    }
    private void acceptLocation(Location location){
        if(!foreground||!gpsListening||!gpsGranted()||location==null)return;
        acceptNavPosition(location,true,false);
        long now=SystemClock.elapsedRealtime(),t=location.getElapsedRealtimeNanos()/1000000;
        if(!location.hasAccuracy()||!LauncherPolicy.navigationFix(now,t,location.getAccuracy(),location.isFromMockProvider())
                ||!validGpsSpeed(location))return;
        if(prefs.getBoolean("gps",false))live.put(VehicleState.Signal.SPEED,location.getSpeed()*3.6,VehicleState.Source.GPS,t);
        if(trip!=null)trip.add(location.getLatitude(),location.getLongitude(),location.getAccuracy(),location.getSpeed(),t);
    }
    private String formatTrip(TripAccumulator t){return tripText(t.km(),t.durationMs(),t.average(),t.max(),t.fixes());}
    private String tripText(double distance,long duration,double avg,double max,int fixes){
        return String.format(uiLocale(),"%.2f km  •  %d %s  •  %s %.0f / %s %.0f km/h  •  %d %s",distance,duration/60000,tr("min"),tr("avg"),avg,tr("max"),max,fixes,tr("fixes"));
    }
    private TripSummary structured(JSONObject o){
        try{if(o.optInt("schema")!=2)return null;
            return new TripSummary(o.getLong("start"),o.getLong("duration_ms"),o.getDouble("distance_km"),o.getDouble("max_kmh"),o.getInt("fixes"));
        }catch(Exception e){return null;}
    }
    private void exportTrips(){
        if(trip!=null){toast("Stop and save");return;}
        boolean any=false;JSONArray history=history();for(int i=0;i<history.length();i++){JSONObject o=history.optJSONObject(i);if(o!=null&&structured(o)!=null){any=true;break;}}
        if(!any){toast("No structured journeys yet");return;}
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"Vehicortex-GPS-journeys.csv");
        try{startActivityForResult(intent,TRIP_EXPORT);}catch(RuntimeException e){toast("Export unavailable");}
    }
    private void writeTrips(android.net.Uri uri){
        StringBuilder csv=new StringBuilder(TripSummary.HEADER);JSONArray records=history();
        for(int i=0;i<records.length();i++){JSONObject o=records.optJSONObject(i);TripSummary t=o==null?null:structured(o);if(t!=null)csv.append(t.csv()).append('\n');}
        String payload=csv.toString();new Thread(()->{
            try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new java.io.IOException("No stream");out.write(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
            catch(Exception e){runOnUiThread(()->toast("Export failed"));return;}
            runOnUiThread(()->toast("Export saved"));
        },"journey-export").start();
    }
    private void renderTrips(LinearLayout body){
        addFull(body,text("GPS estimates only. Recording is manual, while Launcher is visible; opening another app stops and saves the trip. No coordinates are stored.",13,MUTED,false),-2);
        tripSummary=text(trip==null?tr("Not recording"):formatTrip(trip),18,ACCENT,true);addFull(body,tripSummary,-2);
        addFull(body,button(trip==null?"Start GPS journey":"Stop and save",v->{
            if(trip!=null){finishTrip();render();return;}
            if(!gpsGranted()){toast("Allow precise location to record a journey");requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_PERMISSION);return;}
            trip=new TripAccumulator();tripStarted=System.currentTimeMillis();startGps();render();
        }),-2);
        int filter=prefs.getInt("trip_filter_days",0);
        if(filter!=7&&filter!=30)filter=0;
        long cutoff=filter==0?0:System.currentTimeMillis()-filter*86400000L;
        addFull(body,button(tr("Journey period")+" · "+tr(filter==7?"Last 7 days":filter==30?"Last 30 days":"All journeys"),v->{
            String[] labels={tr("All journeys"),tr("Last 7 days"),tr("Last 30 days")};
            new AlertDialog.Builder(this).setTitle(tr("Journey period")).setItems(labels,(d,w)->{prefs.edit().putInt("trip_filter_days",new int[]{0,7,30}[w]).apply();render();}).show();
        }),-2);
        JSONArray hist=history();double total=0,top=0;long elapsed=0;int count=0;
        for(int i=0;i<hist.length();i++){JSONObject o=hist.optJSONObject(i);TripSummary t=o==null?null:structured(o);if(t!=null&&t.start>=cutoff){total+=t.km;elapsed+=t.duration;top=Math.max(top,t.max);count++;}}
        addFull(body,text(tr("Trip statistics")+" · "+(count==0?tr("No structured journeys yet"):String.format(uiLocale(),"%d · %.2f km · %d %s · %s %.0f km/h",count,total,elapsed/60000,tr("min"),tr("max"),top)),16,ACCENT,true),-2);
        addFull(body,button("Export summary CSV (all)",v->exportTrips()),-2);
        ArrayList<TripSummary> latest=new ArrayList<>();double maxDistance=0;
        for(int i=hist.length()-1;i>=0&&latest.size()<7;i--){JSONObject o=hist.optJSONObject(i);TripSummary t=o==null?null:structured(o);if(t!=null&&t.start>=cutoff){latest.add(t);maxDistance=Math.max(maxDistance,t.km);}}
        if(!latest.isEmpty()){
            LinearLayout chart=column(5);chart.setBackground(shape(PANEL,12));chart.addView(text("Recent journey distances",14,TEXT,true));
            for(TripSummary t:latest){
                String date=java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT,uiLocale()).format(new java.util.Date(t.start));
                String label=date+" · "+String.format(uiLocale(),"%.2f km",t.km);
                chart.addView(text(label,12,TEXT,false));ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
                bar.setMax(1000);bar.setProgress(maxDistance<=0?0:(int)Math.round(1000*t.km/maxDistance));bar.setContentDescription(label);chart.addView(bar,new LinearLayout.LayoutParams(-1,dp(8)));
            }addFull(body,chart,-2);
        }
        for(int i=hist.length()-1;i>=0;i--){JSONObject o=hist.optJSONObject(i);if(o==null||o.optLong("start")<cutoff)continue;
            String date=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,uiLocale()).format(new java.util.Date(o.optLong("start")));
            TripSummary t=structured(o);String summary=t==null?tr("Legacy summary")+": "+o.optString("summary"):tripText(t.km,t.duration,t.average(),t.max,t.fixes);
            addFull(body,text(date+" • "+summary,14,TEXT,false),-2);}
        addFull(body,button("Clear history",v->new AlertDialog.Builder(this).setMessage(tr("Delete local journey summaries?")).setPositiveButton(tr("Delete"),(d,w)->{prefs.edit().remove("journeys").apply();render();}).setNegativeButton(tr("Cancel"),null).show()),-2);
    }
    private JSONArray history(){try{return new JSONArray(prefs.getString("journeys","[]"));}catch(Exception e){return new JSONArray();}}
    private void finishTrip(){
        if(trip==null)return;TripAccumulator done=trip;trip=null;if(done.fixes()<2)return;
        try{JSONArray old=history(),out=new JSONArray();for(int i=Math.max(0,old.length()-49);i<old.length();i++)out.put(old.get(i));
            JSONObject record=new JSONObject();TripSummary summary=new TripSummary(tripStarted,done.durationMs(),done.km(),done.max(),done.fixes());record.put("schema",2);record.put("start",summary.start);record.put("duration_ms",summary.duration);record.put("distance_km",summary.km);record.put("max_kmh",summary.max);record.put("fixes",summary.fixes);out.put(record);prefs.edit().putString("journeys",out.toString()).apply();}catch(Exception ignored){}
    }
    private LinearLayout renderMedia(){
        LinearLayout card=column(5);card.setBackground(shape(PANEL,12));
        LinearLayout header=row();albumArt=new ImageView(this);albumArt.setContentDescription(tr("Album art"));albumArt.setScaleType(ImageView.ScaleType.CENTER_CROP);header.addView(albumArt,new LinearLayout.LayoutParams(dp(38),dp(38)));
        LinearLayout details=column(2);mediaTitle=text("Media",14,TEXT,true);mediaTitle.setMaxLines(1);details.addView(mediaTitle);
        mediaSubtitle=text("No active source",11,MUTED,false);mediaSubtitle.setMaxLines(1);details.addView(mediaSubtitle);header.addView(details,new LinearLayout.LayoutParams(0,-2,1));card.addView(header);
        mediaProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);mediaProgress.setMax(1000);card.addView(mediaProgress,new LinearLayout.LayoutParams(-1,dp(4)));
        LinearLayout controls=row();mediaPrevious=button("⏮",v->mediaAction(0));mediaPrevious.setContentDescription(tr("Previous"));mediaPlay=button("▶",v->mediaAction(1));mediaPlay.setContentDescription(tr("Play or pause"));mediaNext=button("⏭",v->mediaAction(2));mediaNext.setContentDescription(tr("Next"));
        addWeighted(controls,mediaPrevious,-2);addWeighted(controls,mediaPlay,-2);addWeighted(controls,mediaNext,-2);card.addView(controls);
        LinearLayout volume=row();addWeighted(volume,button("−",v->adjustVolume(-1)),-2);nowPlayingVolume=text("Volume —",12,TEXT,true);volume.addView(nowPlayingVolume);addWeighted(volume,button("+",v->adjustVolume(1)),-2);card.addView(volume);
        if(projection.installed())addProjection(card);
        card.addView(button("Open music",v->openSlot(1)));card.addView(button("Media source",v->chooseMediaSource()));return card;
    }
    private String projectionLabel(long now){
        ProjectionState state=projection.state();
        String mode;
        switch(state.mode(now)){
            case CARPLAY_WIRED: mode="CarPlay · "+tr("Wired");break;
            case CARPLAY_WIRELESS: mode="CarPlay · "+tr("Wireless");break;
            case ANDROID_AUTO_WIRED: mode="Android Auto · "+tr("Wired");break;
            case ANDROID_AUTO_WIRELESS: mode="Android Auto · "+tr("Wireless");break;
            default: mode="ZLink";
        }
        return mode+" · "+tr(state.connection(now)==ProjectionState.Connection.CONNECTED?"Last reported connected":
                state.connection(now)==ProjectionState.Connection.DISCONNECTED?"Last reported disconnected":"Status unavailable");
    }
    private String projectionDetail(long now){
        if(!projection.registered())return tr("Projection observation unavailable");
        ProjectionState state=projection.state();
        return projectionLabel(now)+"\n"+tr("Audio stream")+": "+projectionActivity(state.audio(now))+" · "+tr("Phone call")+": "+projectionActivity(state.call(now))
                +"\n"+tr("Unverified OEM events; track and route metadata require a separate source.");
    }
    private String projectionActivity(ProjectionState.Activity state){
        return tr(state==ProjectionState.Activity.ACTIVE?"ON":state==ProjectionState.Activity.INACTIVE?"OFF":"Unavailable");
    }
    private void addProjection(LinearLayout card){
        projectionStatus=text(projectionDetail(SystemClock.elapsedRealtime()),11,MUTED,false);
        card.addView(projectionStatus);
        card.addView(button("Open ZLink",v->{if(!projection.open())toast("App unavailable");}));
    }
    private void chooseMediaSource(){
        java.util.ArrayList<String> names=new java.util.ArrayList<>(),ids=new java.util.ArrayList<>();names.add(tr("Auto"));ids.add("");
        try{MediaSessionManager mm=(MediaSessionManager)getSystemService(MEDIA_SESSION_SERVICE);
            for(MediaController c:mm.getActiveSessions(new ComponentName(this,MediaAccess.class))){
                String id=c.getPackageName();if(ids.contains(id))continue;ids.add(id);
                try{names.add(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(id,0)).toString());}catch(Exception e){names.add(id);}
                if(OemDiscovery.radioCandidate(id))names.set(names.size()-1,tr("OEM radio candidate")+" · "+names.get(names.size()-1));
            }
        }catch(RuntimeException ignored){}
        new AlertDialog.Builder(this).setTitle(tr("Media source")).setItems(names.toArray(new String[0]),(d,w)->{prefs.edit().putString("media_source",ids.get(w)).apply();refreshMedia();}).show();
    }
    private void refreshMedia(){
        controller=null;
        try{MediaSessionManager mm=(MediaSessionManager)getSystemService(MEDIA_SESSION_SERVICE);
            List<MediaController> sessions=mm.getActiveSessions(new ComponentName(this,MediaAccess.class));
            String preferred=prefs.getString("media_source","");
            for(MediaController c:sessions){if(!preferred.isEmpty()&&!preferred.equals(c.getPackageName()))continue;if(controller==null)controller=c;PlaybackState state=c.getPlaybackState();if(state!=null&&state.getState()==PlaybackState.STATE_PLAYING){controller=c;break;}}
        }catch(RuntimeException ignored){}
        boolean playing=false;long actions=0,duration=0,position=0;String title=page==HOME?"Now playing":"Media",sub="No active source";android.graphics.Bitmap art=null;
        if(controller!=null){try{PlaybackState state=controller.getPlaybackState();if(state!=null){playing=state.getState()==PlaybackState.STATE_PLAYING;actions=state.getActions();position=LauncherPolicy.mediaPosition(state.getPosition(),state.getLastPositionUpdateTime(),SystemClock.elapsedRealtime(),state.getPlaybackSpeed(),playing);}
            String source=controller.getPackageName();
            boolean radio=OemDiscovery.radioCandidate(source);
            MediaMetadata m=controller.getMetadata();
            LauncherPolicy.MediaText mt=LauncherPolicy.mediaText(radio,source,
                m==null?null:m.getString(MediaMetadata.METADATA_KEY_TITLE),
                m==null?null:m.getString(MediaMetadata.METADATA_KEY_ARTIST),
                m==null?null:m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
                m==null?null:m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
                m==null?null:m.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION));
            title=mt.title;sub=mt.subtitle;
            if(m!=null){duration=m.getLong(MediaMetadata.METADATA_KEY_DURATION);art=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);if(art==null)art=m.getBitmap(MediaMetadata.METADATA_KEY_ART);}
            if(radio){sub=tr("OEM radio candidate")+(sub.isEmpty()?"":" · "+sub);duration=0;}
        }catch(RuntimeException ignored){}
        }
        updateText(mediaTitle,controller==null?tr(title):title);updateText(mediaSubtitle,controller==null?tr(sub):sub);if(art!=lastMediaArt){albumArt.setImageBitmap(art);lastMediaArt=art;}if(page==HOME)albumArt.setVisibility(art==null?View.INVISIBLE:View.VISIBLE);mediaProgress.setVisibility(duration>0?View.VISIBLE:View.GONE);if(duration>0)mediaProgress.setProgress((int)Math.min(1000,1000.0*position/duration));
        updateText(mediaPlay,playing?"Ⅱ":"▶");mediaPrevious.setEnabled((actions&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0);mediaNext.setEnabled((actions&PlaybackState.ACTION_SKIP_TO_NEXT)!=0);
        mediaPlay.setEnabled((actions&(PlaybackState.ACTION_PLAY_PAUSE|(playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY)))!=0);
        if(page==HOME){mediaPrevious.setAlpha(mediaPrevious.isEnabled()?1f:.45f);mediaPlay.setAlpha(mediaPlay.isEnabled()?1f:.45f);mediaNext.setAlpha(mediaNext.isEnabled()?1f:.45f);}
        if(nowPlayingVolume!=null)try{AudioManager audio=(AudioManager)getSystemService(AUDIO_SERVICE);updateText(nowPlayingVolume,tr("Volume")+" "+audio.getStreamVolume(AudioManager.STREAM_MUSIC)+"/"+audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));}catch(RuntimeException ignored){}
    }
    private void mediaAction(int action){
        if(controller==null)return;try{PlaybackState s=controller.getPlaybackState();if(s==null)return;long a=s.getActions();boolean playing=s.getState()==PlaybackState.STATE_PLAYING;
            MediaController.TransportControls t=controller.getTransportControls();
            if(action==0&&(a&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0)t.skipToPrevious();
            else if(action==2&&(a&PlaybackState.ACTION_SKIP_TO_NEXT)!=0)t.skipToNext();
            else if(action==1&&(a&(PlaybackState.ACTION_PLAY_PAUSE|(playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY)))!=0){if(playing)t.pause();else t.play();}
        }catch(RuntimeException e){toast("Media action unavailable");}
    }
    private void adjustVolume(int direction){
        try{AudioManager a=(AudioManager)getSystemService(AUDIO_SERVICE);a.adjustStreamVolume(AudioManager.STREAM_MUSIC,direction>0?AudioManager.ADJUST_RAISE:AudioManager.ADJUST_LOWER,0);refreshMedia();}catch(RuntimeException e){toast("Volume unavailable");}
    }
    private void pickWidget(){
        if(pendingWidget>=0){widgetHost.deleteAppWidgetId(pendingWidget);pendingWidget=-1;}
        try{pendingWidget=widgetHost.allocateAppWidgetId();Intent pick=new Intent(AppWidgetManager.ACTION_APPWIDGET_PICK);pick.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,pendingWidget);startActivityForResult(pick,WIDGET_PICK);}
        catch(RuntimeException e){discardPending();toast("Widget picker unavailable");}
    }
    private void discardPending(){if(pendingWidget>=0)try{widgetHost.deleteAppWidgetId(pendingWidget);}catch(RuntimeException ignored){}pendingWidget=-1;}
    private void saveWidget(){int previous=prefs.getInt("widget_id",-1);if(previous>=0&&previous!=pendingWidget)widgetHost.deleteAppWidgetId(previous);prefs.edit().putInt("widget_id",pendingWidget).apply();pendingWidget=-1;render();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==CORTEX_MODEL){if(result==RESULT_OK&&data!=null&&data.getData()!=null)importCortexModel(data.getData());return;}
        if(request==TRIP_EXPORT){if(result==RESULT_OK&&data!=null&&data.getData()!=null)writeTrips(data.getData());return;}
        if(request!=WIDGET_PICK&&request!=WIDGET_CONFIG)return;
        if(result!=RESULT_OK||pendingWidget<0){discardPending();return;}
        try{AppWidgetProviderInfo info=AppWidgetManager.getInstance(this).getAppWidgetInfo(pendingWidget);
            if(info==null){discardPending();toast("Widget binding unavailable");return;}
            if(request==WIDGET_PICK&&info.configure!=null){widgetHost.startAppWidgetConfigureActivityForResult(this,pendingWidget,0,WIDGET_CONFIG,null);return;}
            saveWidget();
        }catch(RuntimeException e){discardPending();toast("Widget unavailable");}
    }
    private void launch(AppEntry app){
        Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try{startActivity(i);}catch(ActivityNotFoundException|SecurityException e){toast("App unavailable");reloadApps();render();}
    }
    private void openInspector(){
        for(AppEntry e:apps)if(INSPECTOR.equals(e.component.getPackageName())){launch(e);return;}
        toast("Vehicortex Inspector is not installed or visible");
    }
    private void openSettings(String action){
        try{startActivity(new Intent(action));}
        catch(ActivityNotFoundException|SecurityException e){toast("Settings screen unavailable");}
    }
    private void toast(String message){Toast.makeText(this,tr(message),Toast.LENGTH_LONG).show();}
}
