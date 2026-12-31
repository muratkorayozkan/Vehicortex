package com.vehicortex.launcher;

import android.app.Activity;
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
    private static final int BG=0xff0b141e, PANEL=0xff142635, TILE=0xff1c3445,
            TEXT=0xffedf5f6, MUTED=0xffaac0ca, ACCENT=0xff69e0c7;
    private static final String[] SLOTS={"Navigation","Music","Phone","Favorite"};
    private static final String INSPECTOR="com.vehicortex.inspector";
    private static final int HOME=0, DRAWER=1, CONFIG=2;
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
        if(page<HOME||page>CONFIG)page=HOME;
        ready=true;
    }
    @Override protected void onResume(){
        super.onResume();
        if(ready){reloadApps();render();}
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);page=HOME;query="";reloadApps();render();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putInt("page",page);state.putString("query",query);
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
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(15);b.setMinHeight(dp(48));b.setOnClickListener(click);return b;
    }
    private void addWeighted(LinearLayout row,View view,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,height,1);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(view,lp);
    }
    private void addFull(LinearLayout col,View v,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height);
        lp.setMargins(0,dp(4),0,dp(4));col.addView(v,lp);
    }
    private void navigate(int next){page=next;if(next!=DRAWER)query="";render();}
    private void render(){
        int margin=split()?8:12;root=column(margin);root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(dp(margin)+insets.getSystemWindowInsetLeft(),dp(margin)+insets.getSystemWindowInsetTop(),
                    dp(margin)+insets.getSystemWindowInsetRight(),dp(margin)+insets.getSystemWindowInsetBottom());return insets;
        });
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text(page==HOME?"Vehicortex":page==DRAWER?"Applications":"Launcher settings",23,TEXT,true);
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(page==HOME)bar.addView(button("Customize",v->navigate(CONFIG)));
        else bar.addView(button("Home",v->navigate(HOME)));
        root.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout body=column(0);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(page==HOME)renderHome(body);
        else if(page==DRAWER)renderDrawer(body);
        else renderConfig(body);
        if(page==HOME){
            LinearLayout dock=new LinearLayout(this);
            addWeighted(dock,button("Apps",v->navigate(DRAWER)),-2);
            addWeighted(dock,button("Inspector",v->openInspector()),-2);
            addWeighted(dock,button("Settings",v->openSettings(Settings.ACTION_SETTINGS)),-2);
            root.addView(dock,new LinearLayout.LayoutParams(-1,-2));
        }
        setContentView(root);root.requestFocus();
        if(Build.VERSION.SDK_INT>=35)root.requestApplyInsets();
    }

    private void renderHome(LinearLayout body){
        LinearLayout content=new LinearLayout(this);content.setOrientation(split()?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(content,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout clock=column(split()?10:16);clock.setGravity(Gravity.CENTER_VERTICAL);clock.setBackground(shape(PANEL,18));
        
        TextClock time=new TextClock(this);time.setFormat12Hour("h:mm a");time.setFormat24Hour("HH:mm");time.setTextSize(split()?30:40);
        time.setTextColor(TEXT);time.setTypeface(Typeface.DEFAULT,Typeface.BOLD);clock.addView(time);
        TextClock date=new TextClock(this);date.setFormat12Hour("EEE, d MMM");date.setFormat24Hour("EEE, d MMM");date.setTextSize(split()?13:18);date.setTextColor(MUTED);clock.addView(date);
        LinearLayout telemetry=new LinearLayout(this);telemetry.setGravity(Gravity.CENTER_VERTICAL);
        addWeighted(telemetry,vehicleMetric("Speed","— km/h"),-2);
        addWeighted(telemetry,vehicleMetric("Engine","— rpm"),-2);
        clock.addView(telemetry,new LinearLayout.LayoutParams(-1,-2));
        TextView status=text("No vehicle data",12,MUTED,false);clock.addView(status);
        LinearLayout favorites=column(0);
        for(int r=0;r<2;r++){
            LinearLayout row=new LinearLayout(this);
            for(int c=0;c<2;c++){int index=r*2+c;addWeighted(row,favoriteTile(index),dp(split()?80:96));}
            favorites.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
        if(split()){
            LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,-1,2);a.setMargins(0,dp(4),dp(8),dp(4));content.addView(clock,a);
            content.addView(favorites,new LinearLayout.LayoutParams(0,-2,3));
        }else{addFull(content,clock,-2);addFull(content,favorites,-2);}
    }
    private View vehicleMetric(String label,String value){
        LinearLayout metric=column(6);metric.setBackground(shape(TILE,9));
        TextView name=text(label,11,MUTED,false);metric.addView(name);
        TextView reading=text(value,split()?18:24,ACCENT,true);reading.setMaxLines(1);metric.addView(reading);
        metric.setContentDescription(label+". Unavailable. No verified vehicle signal.");
        return metric;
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
        for(int i=0;i<SLOTS.length;i++){
            final int index=i;AppEntry a=findFavorite(i);
            addFull(body,button(SLOTS[i]+" · "+(a==null?"Choose app":a.label),v->chooseFavorite(index)),-2);
        }
        addFull(body,button("Default home app",v->openSettings(Settings.ACTION_HOME_SETTINGS)),-2);
        addFull(body,button("Android settings",v->openSettings(Settings.ACTION_SETTINGS)),-2);
        TextView hint=text("Choose or restore the factory home app in Android settings. Test only while parked.",14,MUTED,false);addFull(body,hint,-2);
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
