package com.vehicortex.launcher;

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
    private static final int HOME=0, DRAWER=1, CONFIG=2, VEHICLE=3, TRIPS=4, PREVIEW=5, ASSISTANT=6, SAVER=7;
    private static final int LOCATION_PERMISSION=12, BT_PERMISSION=13, WIDGET_PICK=14,WIDGET_CONFIG=15;
    private static final VehicleState.Signal[] DEFAULT_METRICS={VehicleState.Signal.FUEL,VehicleState.Signal.COOLANT,VehicleState.Signal.VOLTAGE,VehicleState.Signal.RANGE};
    private final VehicleState live=new VehicleState(), demo=new VehicleState();
    private final EnumMap<VehicleState.Signal,TextView> readings=new EnumMap<>(VehicleState.Signal.class);
    private final List<CockpitGraphic> graphics=new ArrayList<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private TextView statusLine,mediaTitle,mediaSubtitle,tripSummary,nowPlayingVolume;
    private ImageView albumArt;
    private ProgressBar mediaProgress;
    private Button mediaPlay,mediaPrevious,mediaNext;
    private boolean foreground,light,gpsListening;
    private long lastInteraction;
    private TripAccumulator trip;
    private long tripStarted;
    private MediaController controller;
    private AppWidgetHost widgetHost;
    private int pendingWidget=-1;
    private final LocationListener gpsListener=new LocationListener(){
        @Override public void onLocationChanged(Location l){acceptLocation(l);}
        @Override public void onProviderEnabled(String provider){}
        @Override public void onProviderDisabled(String provider){live.clear();}
        @Override public void onStatusChanged(String provider,int status,Bundle extras){}
    };
    private final Runnable tick=new Runnable(){public void run(){
        if(!foreground)return;
        if(page==HOME&&prefs.getBoolean("idle_saver",false)&&SystemClock.elapsedRealtime()-lastInteraction>60000){page=SAVER;render();}
        else if(page!=SAVER&&light!=isLight()){render();}
        refreshLive();handler.postDelayed(this,1000);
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
        if(page<HOME||page>SAVER||page==PREVIEW||page==SAVER)page=HOME;
        widgetHost=new AppWidgetHost(this,401);
        if(state!=null)pendingWidget=state.getInt("pendingWidget",-1);
        ready=true;
    }
    @Override protected void onResume(){
        super.onResume();
        if(ready){foreground=true;lastInteraction=SystemClock.elapsedRealtime();
            try{widgetHost.startListening();}catch(RuntimeException ignored){}
            reloadApps();render();startGps();handler.removeCallbacks(tick);handler.post(tick);}
    }
    @Override protected void onPause(){
        foreground=false;handler.removeCallbacks(tick);stopGps();finishTrip();
        live.clear();demo.clear();if(page==PREVIEW||page==SAVER)page=HOME;
        try{widgetHost.stopListening();}catch(RuntimeException ignored){}
        super.onPause();
    }
    @Override public void onUserInteraction(){super.onUserInteraction();lastInteraction=SystemClock.elapsedRealtime();}
    @Override protected void onDestroy(){handler.removeCallbacks(tick);stopGps();super.onDestroy();
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);demo.clear();page=HOME;query="";reloadApps();render();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putInt("page",page);state.putString("query",query);state.putInt("pendingWidget",pendingWidget);
    }
    @Override public void onBackPressed(){
        if(page!=HOME){navigate(HOME);return;}
        ResolveInfo handler=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
        if(handler==null||handler.activityInfo==null||!getPackageName().equals(handler.activityInfo.packageName))super.onBackPressed();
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
        TextView t=new TextView(this);t.setText(title);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private Button button(String label, View.OnClickListener click){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(split()?12:15);b.setTextColor(TEXT);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(TILE));b.setMinHeight(dp(48));b.setOnClickListener(click);return b;
    }
    private void addWeighted(LinearLayout row,View view,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,height,1);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(view,lp);
    }
    private void addFull(LinearLayout col,View v,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height);
        lp.setMargins(0,dp(4),0,dp(4));col.addView(v,lp);
    }
    private void navigate(int next){if(page==PREVIEW)demo.clear();page=next;if(next!=DRAWER)query="";lastInteraction=SystemClock.elapsedRealtime();render();}
    private void render(){
        light=isLight();BG=light?0xffedf3f7:0xff0b1019;PANEL=light?0xfff9fcff:0xff151e2c;TILE=light?0xffdce8ed:0xff243345;TEXT=light?0xff142538:0xffedf5f6;MUTED=light?0xff456172:0xffaac0ca;ACCENT=light?0xff08776e:0xff69e0c7;
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR:0);
        readings.clear();graphics.clear();statusLine=mediaTitle=mediaSubtitle=tripSummary=nowPlayingVolume=null;albumArt=null;mediaProgress=null;mediaPlay=mediaPrevious=mediaNext=null;
        int margin=split()?4:10;root=column(margin);root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(dp(margin)+insets.getSystemWindowInsetLeft(),dp(margin)+insets.getSystemWindowInsetTop(),
                    dp(margin)+insets.getSystemWindowInsetRight(),dp(margin)+insets.getSystemWindowInsetBottom());return insets;
        });
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        String[] titles={"VEHICORTEX","Applications","Launcher settings","Vehicle data","GPS journeys","PARKED DEMO — NOT LIVE","Local assistant","Screen saver"};
        TextView title=text(titles[page],split()?18:23,TEXT,true);
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(page==HOME){TextClock time=new TextClock(this);time.setFormat24Hour("d MMM · HH:mm");time.setFormat12Hour("d MMM · h:mm a");time.setTextColor(TEXT);time.setTextSize(14);bar.addView(time);bar.addView(button("Customize",v->navigate(CONFIG)));}
        else bar.addView(button("Home",v->navigate(HOME)));
        root.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout body=column(0);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(page==HOME)renderHome(body);
        else if(page==DRAWER)renderDrawer(body);
        else if(page==CONFIG)renderConfig(body);
        else if(page==VEHICLE)renderVehicle(body);
        else if(page==TRIPS)renderTrips(body);
        else if(page==PREVIEW)renderPreview(body);
        else if(page==SAVER)renderSaver(body);
        else addFull(body,text(" ",18,TEXT,false),-2);
        if(page==HOME){
            LinearLayout dock=new LinearLayout(this);
            addWeighted(dock,button("Apps",v->navigate(DRAWER)),-2);
            addWeighted(dock,button("Radio",v->openSlot(4)),-2);
            addWeighted(dock,button("Camera",v->openSlot(5)),-2);
            addWeighted(dock,button("Assistant",v->navigate(ASSISTANT)),-2);
            addWeighted(dock,button("Inspector",v->openInspector()),-2);
            addWeighted(dock,button("Settings",v->navigate(CONFIG)),-2);
            if(widthDp()<560){HorizontalScrollView hs=new HorizontalScrollView(this);hs.setFillViewport(false);for(int i=0;i<dock.getChildCount();i++){View child=dock.getChildAt(i);child.setLayoutParams(new LinearLayout.LayoutParams(dp(92),-2));}hs.addView(dock);root.addView(hs,new LinearLayout.LayoutParams(-1,-2));}
            else root.addView(dock,new LinearLayout.LayoutParams(-1,-2));
        }
        setContentView(root);root.requestFocus();
        if(Build.VERSION.SDK_INT>=35)root.requestApplyInsets();refreshLive();
    }

    private boolean isLight(){
        String theme=prefs.getString("theme","Dark");
        int hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return "Light".equals(theme)||("Auto".equals(theme)&&hour>=7&&hour<19);
    }
    private LinearLayout row(){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);return row;}
    private void renderHome(LinearLayout body){
        statusLine=text("Vehicle data unavailable",11,MUTED,false);body.addView(statusLine);
        boolean compact=split()&&getResources().getConfiguration().screenHeightDp<410;
        LinearLayout cockpit=column(0), side=column(0);
        LinearLayout gauges=row();
        addWeighted(gauges,gauge(live,VehicleState.Signal.SPEED,"Speed"),dp(112));
        addWeighted(gauges,gauge(live,VehicleState.Signal.RPM,"Engine RPM"),dp(112));
        addWeighted(gauges,gauge(live,null,"Vehicle status"),dp(112));cockpit.addView(gauges);
        LinearLayout metrics=row();
        for(int i=0;i<4;i++){final int index=i;VehicleState.Signal signal=metric(i);View card=vehicleMetric(signal,live);
            card.setOnClickListener(v->navigate(VEHICLE));card.setOnLongClickListener(v->{chooseMetric(index);return true;});
            addWeighted(metrics,card,-2);
            if(!split()&&i==1){cockpit.addView(metrics);metrics=row();}
        }cockpit.addView(metrics);
        LinearLayout mediaNav=new LinearLayout(this);mediaNav.setOrientation(split()&&!compact?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        LinearLayout media=renderMedia(),nav=column(6);nav.setBackground(shape(PANEL,12));
        nav.addView(text("Navigation",15,TEXT,true));
        AppEntry assigned=findFavorite(0);nav.addView(text(assigned==null?"Select navigation app":assigned.label,12,MUTED,false));
        nav.addView(button("Open navigation",v->openSlot(0)));
        nav.addView(button("GPS journey",v->navigate(TRIPS)));
        if(split()&&!compact){addWeighted(mediaNav,media,-2);addWeighted(mediaNav,nav,-2);}else{addFull(mediaNav,media,-2);addFull(mediaNav,nav,-2);}
        if(compact){side.addView(mediaNav);LinearLayout layout=row();layout.setGravity(Gravity.TOP);layout.addView(cockpit,new LinearLayout.LayoutParams(0,-2,3));layout.addView(side,new LinearLayout.LayoutParams(0,-2,2));body.addView(layout);}
        else{body.addView(cockpit);body.addView(mediaNav);}
        LinearLayout favorites=row();
        for(int i=0;i<4;i++){addWeighted(favorites,favoriteTile(i),dp(72));if(!split()&&i==1){body.addView(favorites);favorites=row();}}body.addView(favorites);
        int widget=prefs.getInt("widget_id",-1);
        if(widget>=0){try{AppWidgetProviderInfo info=AppWidgetManager.getInstance(this).getAppWidgetInfo(widget);
            if(info!=null)addFull(body,widgetHost.createView(this,widget,info),dp(110));
            else addFull(body,text("Widget unavailable — remove or replace in settings",12,MUTED,false),-2);
        }catch(RuntimeException e){addFull(body,text("Widget unavailable",12,MUTED,false),-2);}}
    }
    private View gauge(VehicleState data,VehicleState.Signal signal,String title){
        LinearLayout card=column(3);card.setGravity(Gravity.CENTER);card.setBackground(shape(PANEL,12));
        CockpitGraphic graphic=new CockpitGraphic(this,data,signal,light);graphics.add(graphic);
        card.addView(graphic,new LinearLayout.LayoutParams(-1,0,1));
        TextView label=text(title,11,MUTED,true);label.setGravity(Gravity.CENTER);card.addView(label);
        if(data==live)card.setOnClickListener(v->navigate(VEHICLE));return card;
    }
    private VehicleState.Signal metric(int i){
        try{return VehicleState.Signal.valueOf(prefs.getString("metric_"+i,DEFAULT_METRICS[i].name()));}catch(IllegalArgumentException e){return DEFAULT_METRICS[i];}
    }
    private void chooseMetric(int i){
        VehicleState.Signal[] all=VehicleState.Signal.values();String[] labels=new String[all.length];
        for(int j=0;j<all.length;j++)labels[j]=all[j].label;
        new AlertDialog.Builder(this).setTitle("Dashboard card "+(i+1)).setItems(labels,(d,w)->{
            for(int k=0;k<4;k++)if(k!=i&&metric(k)==all[w]){toast("Already shown in another card");return;}
            prefs.edit().putString("metric_"+i,all[w].name()).apply();render();
        }).setNegativeButton("Cancel",null).show();
    }
    private View vehicleMetric(VehicleState.Signal signal,VehicleState data){
        LinearLayout card=column(5);card.setBackground(shape(PANEL,9));
        TextView name=text(signal.label,11,MUTED,false);name.setMaxLines(1);card.addView(name);
        TextView value=text(data.display(signal,SystemClock.elapsedRealtime()),split()?17:21,ACCENT,true);
        value.setMaxLines(1);card.addView(value);readings.put(signal,value);return card;
    }
    private void renderVehicle(LinearLayout body){
        addFull(body,text("No verified CAN, OBD or MCU transport attached. GPS, if enabled, is a separately labeled estimate.",13,MUTED,false),-2);
        LinearLayout row=row();int n=0;
        for(VehicleState.Signal signal:VehicleState.Signal.values()){addWeighted(row,vehicleMetric(signal,live),-2);if(++n%(split()?4:2)==0){body.addView(row);row=row();}}
        if(n%(split()?4:2)!=0)body.addView(row);
        addFull(body,button("Parked vehicle graphic demo",v->navigate(PREVIEW)),-2);
    }
    private void renderPreview(LinearLayout body){
        addFull(body,text("DEMO only. Switches change this schematic, never the vehicle.",15,ACCENT,true),-2);
        body.addView(gauge(demo,null,"Simulated vehicle"),new LinearLayout.LayoutParams(-1,dp(180)));
        for(VehicleState.Signal s:new VehicleState.Signal[]{VehicleState.Signal.HEADLIGHTS,VehicleState.Signal.DOOR_FL,VehicleState.Signal.DOOR_FR,VehicleState.Signal.DOOR_RL,VehicleState.Signal.DOOR_RR,VehicleState.Signal.TRUNK,VehicleState.Signal.LEFT_INDICATOR,VehicleState.Signal.RIGHT_INDICATOR,VehicleState.Signal.BRAKE_LIGHT,VehicleState.Signal.REVERSE}){
            Switch sw=new Switch(this);sw.setText(s.label);sw.setTextColor(TEXT);sw.setChecked(demo.active(s,SystemClock.elapsedRealtime()));sw.setOnCheckedChangeListener((v,on)->{demo.put(s,on?1:0,VehicleState.Source.DEMO,SystemClock.elapsedRealtime());for(CockpitGraphic g:graphics)g.invalidate();});body.addView(sw);
        }
    }
    private void renderSaver(LinearLayout body){
        body.setGravity(Gravity.CENTER);TextClock clock=new TextClock(this);clock.setFormat24Hour("HH:mm");clock.setFormat12Hour("h:mm a");clock.setTextSize(52);clock.setTextColor(TEXT);body.addView(clock);
        TextClock day=new TextClock(this);day.setFormat24Hour("EEEE, d MMMM");day.setFormat12Hour("EEEE, d MMMM");day.setTextColor(MUTED);body.addView(day);
        addFull(body,button("Return to dashboard",v->navigate(HOME)),-2);
    }
    private View favoriteTile(int index){
        AppEntry entry=findFavorite(index);
        LinearLayout tile=column(split()?6:9);tile.setGravity(Gravity.CENTER);tile.setBackground(shape(TILE,13));tile.setFocusable(true);
        if(entry!=null){
            ImageView icon=new ImageView(this);icon.setImageDrawable(entry.icon);tile.addView(icon,new LinearLayout.LayoutParams(dp(split()?26:32),dp(split()?26:32)));
        }else{
            TextView plus=text("+",25,ACCENT,true);plus.setGravity(Gravity.CENTER);tile.addView(plus);
        }
        TextView label=text(SLOTS[index],14,TEXT,true);label.setGravity(Gravity.CENTER);label.setMaxLines(1);tile.addView(label);
        TextView sub=text(entry!=null?entry.label:"Choose app",11,MUTED,false);sub.setGravity(Gravity.CENTER);sub.setMaxLines(1);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(sub);
        tile.setContentDescription(SLOTS[index]+". "+(entry==null?"Choose app":entry.label));
        tile.setOnClickListener(v->{if(entry==null)chooseFavorite(index);else launch(entry);});
        tile.setOnLongClickListener(v->{chooseFavorite(index);return true;});
        return tile;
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
        String[] labels=new String[candidates.size()+1];labels[0]="Clear shortcut";
        for(int i=0;i<candidates.size();i++)labels[i+1]=candidates.get(i).label+" · "+candidates.get(i).component.getPackageName();
        new AlertDialog.Builder(this).setTitle(SLOTS[index]).setItems(labels,(dialog,which)->{
            SharedPreferences.Editor edit=prefs.edit();
            if(which==0)edit.remove("slot_"+index);else edit.putString("slot_"+index,candidates.get(which-1).component.flattenToString());
            edit.apply();render();
        }).setNegativeButton("Cancel",null).show();
    }
    private void renderDrawer(LinearLayout body){
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(TEXT);search.setHintTextColor(MUTED);search.setHint("Search apps");search.setText(query);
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
            LinearLayout tile=column(8);tile.setGravity(Gravity.CENTER);tile.setBackground(shape(PANEL,12));tile.setFocusable(true);
            ImageView icon=new ImageView(this);icon.setImageDrawable(entry.icon);tile.addView(icon,new LinearLayout.LayoutParams(dp(38),dp(38)));
            TextView label=text(entry.label,13,TEXT,false);label.setGravity(Gravity.CENTER);label.setMaxLines(2);label.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(label);
            tile.setContentDescription(entry.label);tile.setOnClickListener(v->launch(entry));
            addWeighted(row,tile,dp(96));found++;
        }
        if(found==0)results.addView(text("No matching apps",16,MUTED,false));
        else if(found%cols!=0)for(int i=found%cols;i<cols;i++)addWeighted(row,new View(this),dp(96));
    }
    private void renderConfig(LinearLayout body){
        addFull(body,button("Theme: "+prefs.getString("theme","Dark"),v->new AlertDialog.Builder(this).setTitle("Theme").setItems(new String[]{"Dark","Light","Auto"},(d,w)->{prefs.edit().putString("theme",new String[]{"Dark","Light","Auto"}[w]).apply();render();}).show()),-2);
        for(int i=0;i<4;i++){final int index=i;addFull(body,button("Card "+(i+1)+" · "+metric(i).label,v->chooseMetric(index)),-2);}
        addFull(body,button("GPS speed: "+(prefs.getBoolean("gps",false)?"On":"Off"),v->toggleGps()),-2);
        addFull(body,button("Bluetooth status permission",v->requestBluetooth()),-2);
        addFull(body,button("Media notification access (optional)",v->openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)),-2);
        addFull(body,button("GPS journeys",v->navigate(TRIPS)),-2);
        addFull(body,button("Vehicle data / parked demo",v->navigate(VEHICLE)),-2);
        addFull(body,button("Screen saver now",v->navigate(SAVER)),-2);
        addFull(body,button("Idle clock: "+(prefs.getBoolean("idle_saver",false)?"On":"Off"),v->{prefs.edit().putBoolean("idle_saver",!prefs.getBoolean("idle_saver",false)).apply();render();}),-2);
        addFull(body,button("Add / replace Android widget",v->pickWidget()),-2);
        addFull(body,button("Remove Android widget",v->{int id=prefs.getInt("widget_id",-1);if(id>=0)widgetHost.deleteAppWidgetId(id);prefs.edit().remove("widget_id").apply();render();}),-2);
        for(int i=0;i<SLOTS.length;i++){
            final int index=i;AppEntry a=findFavorite(i);
            addFull(body,button(SLOTS[i]+" · "+(a==null?"Choose app":a.label),v->chooseFavorite(index)),-2);
        }
        addFull(body,button("Default home app",v->openSettings(Settings.ACTION_HOME_SETTINGS)),-2);
        addFull(body,button("Android settings",v->openSettings(Settings.ACTION_SETTINGS)),-2);
        TextView hint=text("Choose or restore the factory home app in Android settings. Test only while parked.",14,MUTED,false);addFull(body,hint,-2);
    }
    private void openSlot(int i){AppEntry e=findFavorite(i);if(e==null)chooseFavorite(i);else launch(e);}
    private void refreshLive(){
        long now=SystemClock.elapsedRealtime();VehicleState data=page==PREVIEW?demo:live;
        for(java.util.Map.Entry<VehicleState.Signal,TextView> e:readings.entrySet()){
            VehicleState.Signal signal=e.getKey();e.getValue().setText(data.display(signal,now));
            e.getValue().setContentDescription(signal.label+" "+data.display(signal,now)+" "+data.source(signal,now));
        }
        for(CockpitGraphic graphic:graphics)graphic.invalidate();
        if(statusLine!=null){statusLine.setText("CAN offline  •  "+(live.read(VehicleState.Signal.SPEED,now)!=null?"GPS speed":"GPS speed unavailable")+"  •  "+connectionStatus());}
        if(tripSummary!=null)tripSummary.setText(trip==null?"Not recording":formatTrip(trip));
        if(mediaTitle!=null)refreshMedia();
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
        return network+"  •  "+bluetooth+"  •  "+gps;
    }
    private void requestBluetooth(){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},BT_PERMISSION);
        else toast(connectionStatus());
    }
    private boolean gpsGranted(){return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    private void toggleGps(){
        if(prefs.getBoolean("gps",false)){prefs.edit().putBoolean("gps",false).apply();if(trip==null)stopGps();live.clear();render();}
        else if(!gpsGranted()){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_PERMISSION);}
        else{prefs.edit().putBoolean("gps",true).apply();startGps();render();}
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code==LOCATION_PERMISSION){if(gpsGranted()){prefs.edit().putBoolean("gps",true).apply();startGps();}else toast("Precise location not granted; GPS speed unavailable");}
        if(ready)render();
    }
    @SuppressLint("MissingPermission")
    private void startGps(){
        if(!foreground||gpsListening||!gpsGranted()||(!prefs.getBoolean("gps",false)&&trip==null))return;
        try{LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);
            if(lm!=null&&lm.isProviderEnabled(LocationManager.GPS_PROVIDER)){lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,gpsListener);gpsListening=true;}
        }catch(RuntimeException e){toast("GPS unavailable");}
    }
    private void stopGps(){
        if(!gpsListening)return;gpsListening=false;
        try{LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);if(lm!=null)lm.removeUpdates(gpsListener);}catch(RuntimeException ignored){}
    }
    private void acceptLocation(Location location){
        long now=SystemClock.elapsedRealtime(),t=location.getElapsedRealtimeNanos()/1000000;
        if(!foreground||!gpsListening||t<=0||t>now||now-t>5000||!location.hasAccuracy()||location.getAccuracy()>35||!location.hasSpeed()
                ||(Build.VERSION.SDK_INT>=26&&location.hasSpeedAccuracy()&&location.getSpeedAccuracyMetersPerSecond()>3))return;
        if(location.isFromMockProvider())return;
        if(prefs.getBoolean("gps",false))live.put(VehicleState.Signal.SPEED,location.getSpeed()*3.6,VehicleState.Source.GPS,t);
        if(trip!=null)trip.add(location.getLatitude(),location.getLongitude(),location.getAccuracy(),location.getSpeed(),t);
    }
    private String formatTrip(TripAccumulator t){
        return String.format(Locale.getDefault(),"%.2f km  •  %d min  •  avg %.0f / max %.0f km/h  •  %d fixes",t.km(),t.durationMs()/60000,t.average(),t.max(),t.fixes());
    }
    private void renderTrips(LinearLayout body){
        addFull(body,text("GPS estimates only. Recording is manual, while Launcher is visible; opening another app stops and saves the trip. No coordinates are stored.",13,MUTED,false),-2);
        tripSummary=text(trip==null?"Not recording":formatTrip(trip),18,ACCENT,true);addFull(body,tripSummary,-2);
        addFull(body,button(trip==null?"Start GPS journey":"Stop and save",v->{
            if(trip!=null){finishTrip();if(!prefs.getBoolean("gps",false))stopGps();render();return;}
            if(!gpsGranted()){toast("Allow precise location to record a journey");requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_PERMISSION);return;}
            trip=new TripAccumulator();tripStarted=System.currentTimeMillis();startGps();render();
        }),-2);
        JSONArray hist=history();for(int i=hist.length()-1;i>=0;i--){JSONObject o=hist.optJSONObject(i);if(o==null)continue;
            String date=java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(o.optLong("start")));
            addFull(body,text(date+" • "+o.optString("summary"),14,TEXT,false),-2);}
        addFull(body,button("Clear history",v->new AlertDialog.Builder(this).setMessage("Delete local journey summaries?").setPositiveButton("Delete",(d,w)->{prefs.edit().remove("journeys").apply();render();}).setNegativeButton("Cancel",null).show()),-2);
    }
    private JSONArray history(){try{return new JSONArray(prefs.getString("journeys","[]"));}catch(Exception e){return new JSONArray();}}
    private void finishTrip(){
        if(trip==null)return;TripAccumulator done=trip;trip=null;if(done.fixes()<2)return;
        try{JSONArray old=history(),out=new JSONArray();for(int i=Math.max(0,old.length()-49);i<old.length();i++)out.put(old.get(i));
            JSONObject record=new JSONObject();record.put("start",tripStarted);record.put("summary",formatTrip(done));out.put(record);prefs.edit().putString("journeys",out.toString()).apply();}catch(Exception ignored){}
    }
    private LinearLayout renderMedia(){
        LinearLayout card=column(5);card.setBackground(shape(PANEL,12));
        LinearLayout header=row();albumArt=new ImageView(this);albumArt.setContentDescription("Album art");albumArt.setScaleType(ImageView.ScaleType.CENTER_CROP);header.addView(albumArt,new LinearLayout.LayoutParams(dp(38),dp(38)));
        LinearLayout details=column(2);mediaTitle=text("Media",14,TEXT,true);mediaTitle.setMaxLines(1);details.addView(mediaTitle);
        mediaSubtitle=text("No active source",11,MUTED,false);mediaSubtitle.setMaxLines(1);details.addView(mediaSubtitle);header.addView(details,new LinearLayout.LayoutParams(0,-2,1));card.addView(header);
        mediaProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);mediaProgress.setMax(1000);card.addView(mediaProgress,new LinearLayout.LayoutParams(-1,dp(4)));
        LinearLayout controls=row();mediaPrevious=button("⏮",v->mediaAction(0));mediaPrevious.setContentDescription("Previous");mediaPlay=button("▶",v->mediaAction(1));mediaPlay.setContentDescription("Play or pause");mediaNext=button("⏭",v->mediaAction(2));mediaNext.setContentDescription("Next");
        addWeighted(controls,mediaPrevious,-2);addWeighted(controls,mediaPlay,-2);addWeighted(controls,mediaNext,-2);card.addView(controls);
        LinearLayout volume=row();addWeighted(volume,button("−",v->adjustVolume(-1)),-2);nowPlayingVolume=text("Volume —",12,TEXT,true);volume.addView(nowPlayingVolume);addWeighted(volume,button("+",v->adjustVolume(1)),-2);card.addView(volume);
        card.addView(button("Open music",v->openSlot(1)));return card;
    }
    private void refreshMedia(){
        controller=null;
        try{MediaSessionManager mm=(MediaSessionManager)getSystemService(MEDIA_SESSION_SERVICE);
            List<MediaController> sessions=mm.getActiveSessions(new ComponentName(this,MediaAccess.class));
            for(MediaController c:sessions){if(controller==null)controller=c;PlaybackState state=c.getPlaybackState();if(state!=null&&state.getState()==PlaybackState.STATE_PLAYING){controller=c;break;}}
        }catch(RuntimeException ignored){}
        boolean playing=false;long actions=0,duration=0,position=0;String title="Media",sub="No active source";android.graphics.Bitmap art=null;
        if(controller!=null){try{PlaybackState state=controller.getPlaybackState();if(state!=null){playing=state.getState()==PlaybackState.STATE_PLAYING;actions=state.getActions();position=Math.max(0,state.getPosition());if(playing&&state.getLastPositionUpdateTime()>0)position+=Math.max(0,SystemClock.elapsedRealtime()-state.getLastPositionUpdateTime())*state.getPlaybackSpeed();}
            MediaMetadata m=controller.getMetadata();title=controller.getPackageName();
            if(m!=null){duration=m.getLong(MediaMetadata.METADATA_KEY_DURATION);String t=m.getString(MediaMetadata.METADATA_KEY_TITLE);if(t!=null&&!t.isEmpty())title=t;String a=m.getString(MediaMetadata.METADATA_KEY_ARTIST);sub=a==null?controller.getPackageName():a;art=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);if(art==null)art=m.getBitmap(MediaMetadata.METADATA_KEY_ART);}
        }catch(RuntimeException ignored){}}
        mediaTitle.setText(title);mediaSubtitle.setText(sub);albumArt.setImageBitmap(art);mediaProgress.setVisibility(duration>0?View.VISIBLE:View.GONE);if(duration>0)mediaProgress.setProgress((int)Math.min(1000,1000.0*position/duration));
        mediaPlay.setText(playing?"Ⅱ":"▶");mediaPrevious.setEnabled((actions&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0);mediaNext.setEnabled((actions&PlaybackState.ACTION_SKIP_TO_NEXT)!=0);
        mediaPlay.setEnabled((actions&(PlaybackState.ACTION_PLAY_PAUSE|(playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY)))!=0);
        try{AudioManager audio=(AudioManager)getSystemService(AUDIO_SERVICE);nowPlayingVolume.setText("Volume "+audio.getStreamVolume(AudioManager.STREAM_MUSIC)+"/"+audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));}catch(RuntimeException ignored){}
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
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
}
