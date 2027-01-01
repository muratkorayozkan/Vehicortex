package com.vehicortex.inspector;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class VisionLab extends Activity {
    private static final int MAX_TILES=12, MAX_PHOTO=1600;
    private Bitmap photo,bev;
    private GroundPlane.Size spec;
    private VisionProfile.Ground activeGround;
    private final float[] points=new float[8];
    private int corners;
    private boolean showHistory,showCoverage,busy,synthetic;
    private boolean timeMask,experimentalExposure;
    private boolean adaptiveFeatures=true;
    private static final long DEMO_MAX_AGE_MS=2000;
    private HistoryCoverage.Result coverage;
    private boolean checkMode;
    private float[] checkQuad;
    private double checkWidth,checkDepth;
    private final ArrayList<GroundCheck.Point> checkpoints=new ArrayList<>();
    private String lastReport,pendingText;
    private TextView message,legend;
    private PhotoView source;
    private MapView map;
    private EditText x,y,angle,widthM,depthM;
    private Button add,save,saveHistory,estimate,coverageButton,reportButton;
    private final ArrayList<Button> controls=new ArrayList<>();
    private final ArrayList<Tile> tiles=new ArrayList<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final class Tile {
        final Bitmap image;final RigidMotion.Pose pose;final boolean measured;final VisionProfile.Ground ground;final long captureMs;
        Tile(Bitmap b,RigidMotion.Pose p,boolean measured,VisionProfile.Ground ground){this(b,p,measured,ground,-1);}
        Tile(Bitmap b,RigidMotion.Pose p,boolean measured,VisionProfile.Ground ground,long captureMs){image=b;pose=p;this.measured=measured;this.ground=ground;this.captureMs=captureMs;}
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(8),dp(6),dp(8),dp(6));
        message=new TextView(this);message.setText("OFFLINE VISION • no camera access • not a parking aid");message.setTextColor(0xffffbf64);l.addView(message);
        boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout controlsPanel=new LinearLayout(this);controlsPanel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row=new LinearLayout(this);controlsPanel.addView(row);
        button(row,"Open photo",v->pick());button(row,"Demo pair",v->demo());button(row,"Reset corners",v->{corners=0;invalidateWarp();refresh();});
        LinearLayout profiles=new LinearLayout(this);controlsPanel.addView(profiles);
        button(profiles,"Warp",v->warp());button(profiles,"Save profile",v->saveProfile());button(profiles,"Load profile",v->loadProfile());
        LinearLayout lensRow=new LinearLayout(this);controlsPanel.addView(lensRow);
        button(lensRow,"Lens calibration",v->startActivity(new Intent(this,LensLab.class)));button(lensRow,"Ground profile files",v->profileFiles());
        LinearLayout calibration=new LinearLayout(this);controlsPanel.addView(calibration);
        widthM=field(calibration,"Ground width (m)","0");depthM=field(calibration,"Ground depth (m)","0");
        TextView hint=new TextView(this);hint.setText("Both 0: relative warp. Both 1–6 m: measured rectangle.");controlsPanel.addView(hint);
        LinearLayout pose=new LinearLayout(this);controlsPanel.addView(pose);
        x=field(pose,"X pixels","0");y=field(pose,"Y pixels","0");angle=field(pose,"Yaw °","0");
        LinearLayout match=new LinearLayout(this);controlsPanel.addView(match);
        estimate=button(match,"Match pose",v->estimate());add=button(match,"Add tile",v->add());button(match,"Clear history",v->{tiles.clear();coverage=null;timeMask=false;showHistory=false;showCoverage=false;refresh();message.setText("History cleared.");});
        LinearLayout exports=new LinearLayout(this);controlsPanel.addView(exports);
        button(exports,"Current / history",v->{showHistory=!showHistory;refresh();});
        button(exports,"Stitch sequence",v->pickSequence());
        LinearLayout inspection=new LinearLayout(this);controlsPanel.addView(inspection);
        coverageButton=button(inspection,"Coverage mask",v->{showHistory=true;showCoverage=!showCoverage;timeMask=false;coverage=null;refresh();});
        button(inspection,"Demo sequence",v->demoSequence());
        button(inspection,"Time mask",v->{
            if(!hasTimeline()){message.setText("Capture times unknown. Run the synthetic sequence to test timed coverage.");return;}
            timeMask=!timeMask;coverage=null;showHistory=true;showCoverage=true;refresh();
        });
        LinearLayout stressRow=new LinearLayout(this);controlsPanel.addView(stressRow);button(stressRow,"Vision stress test",v->stressTest());
        LinearLayout exposureRow=new LinearLayout(this);controlsPanel.addView(exposureRow);
        button(exposureRow,"Gain recovery: Off",v->{experimentalExposure=!experimentalExposure;((Button)v).setText(experimentalExposure?"Gain recovery: On":"Gain recovery: Off");message.setText(experimentalExposure?"Experimental gain recovery enabled for offline matching only.":"Standard offline matching selected.");});
        button(exposureRow,"Exposure test",v->exposureTest());
        LinearLayout featureRow=new LinearLayout(this);controlsPanel.addView(featureRow);
        button(featureRow,"Feature recovery: On",v->{adaptiveFeatures=!adaptiveFeatures;((Button)v).setText(adaptiveFeatures?"Feature recovery: On":"Feature recovery: Off");message.setText(adaptiveFeatures?"Bounded feature fallback enabled for offline registration.":"Direct registration only.");});
        button(featureRow,"Feature test",v->featureTest());
        LinearLayout checkRow=new LinearLayout(this);controlsPanel.addView(checkRow);
        button(checkRow,"Ground check",v->startGroundCheck());button(checkRow,"Check result",v->finishGroundCheck());
        reportButton=button(inspection,"Vision report",v->reportFiles());
        LinearLayout png=new LinearLayout(this);controlsPanel.addView(png);
        save=button(png,"Save warp PNG",v->chooseImageExport(false));
        saveHistory=button(png,"Save history PNG",v->chooseImageExport(true));
        LinearLayout panels=new LinearLayout(this);
        LinearLayout left=new LinearLayout(this);left.setOrientation(LinearLayout.VERTICAL);
        TextView label=new TextView(this);label.setText("Source • tap TL → TR → BR → BL");left.addView(label);
        source=new PhotoView();left.addView(source,new LinearLayout.LayoutParams(-1,0,1));panels.addView(left,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout right=new LinearLayout(this);right.setOrientation(LinearLayout.VERTICAL);
        legend=new TextView(this);right.addView(legend);
        map=new MapView();right.addView(map,new LinearLayout.LayoutParams(-1,0,1));panels.addView(right,new LinearLayout.LayoutParams(0,-1,1));
        if(landscape){
            LinearLayout work=new LinearLayout(this);
            ScrollView controlScroll=new ScrollView(this);controlScroll.addView(controlsPanel);controlsPanel.setPadding(0,0,dp(6),0);
            work.addView(controlScroll,new LinearLayout.LayoutParams(0,-1,2));
            work.addView(panels,new LinearLayout.LayoutParams(0,-1,3));
            l.addView(work,new LinearLayout.LayoutParams(-1,0,1));
        }else{
            ScrollView scroll=new ScrollView(this);LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
            content.addView(controlsPanel,new LinearLayout.LayoutParams(-1,-2));
            content.addView(panels,new LinearLayout.LayoutParams(-1,dp(280)));
            scroll.addView(content);l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        }
        setContentView(l);refresh();
    }
    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private Button button(LinearLayout l,String title,View.OnClickListener action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setOnClickListener(action);
        l.addView(b,new LinearLayout.LayoutParams(0,-2,1));controls.add(b);return b;
    }
    private EditText field(LinearLayout l,String name,String value){
        LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);l.addView(col,new LinearLayout.LayoutParams(0,-2,1));
        TextView label=new TextView(this);label.setText(name);col.addView(label);
        EditText e=new EditText(this);e.setSingleLine();e.setContentDescription(name);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(value);col.addView(e);return e;
    }
    private void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");
        try{startActivityForResult(i,1);}catch(Exception e){message.setText("Image picker unavailable");}
    }
    private void pickSequence(){
        checkMode=false;checkpoints.clear();checkQuad=null;
        if(synthetic||photo==null||corners!=4||!VisionMath.clockwiseConvex(points)){
            message.setText("Select a valid ground rectangle first. Sequence photos must have the same camera/crop.");return;
        }
        try{size();}catch(Exception e){message.setText("Invalid ground dimensions.");return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        try{startActivityForResult(i,4);}catch(Exception e){message.setText("Multi-image picker unavailable");}
    }
    private void refresh(){
        for(Button b:controls)b.setEnabled(!busy);
        for(EditText e:new EditText[]{x,y,angle,widthM,depthM})e.setEnabled(!busy);
        if(!busy){save.setEnabled(bev!=null);add.setEnabled(bev!=null);estimate.setEnabled(bev!=null&&!tiles.isEmpty());saveHistory.setEnabled(!tiles.isEmpty());coverageButton.setEnabled(!tiles.isEmpty());reportButton.setEnabled(lastReport!=null);}
        coverageButton.setText(showCoverage?"History images":"Coverage mask");
        String size=spec==null?"":(" • "+spec.width+"×"+spec.height+(spec.measured?" • 80 px/m (user-measured rectangle)":" • unscaled"));
        HistoryCoverage.Result mask=historyCoverage();
        if(showHistory&&mask!=null&&timeMask&&hasTimeline())
            legend.setText(String.format(Locale.US,"TIMED MASK: synthetic 2 s window\n≤0.5s teal %.0f%% • 0.5–1s blue %.0f%%\n1–2s amber %.0f%% • unknown %.0f%%",mask.percent(mask.ageCells[0]),mask.percent(mask.ageCells[1]),mask.percent(mask.ageCells[2]),mask.percent(mask.unknown)));
        else legend.setText(showHistory&&mask!=null?String.format(Locale.US,"%s • %d tiles\nFootprint %.0f%% • unknown %.0f%%",showCoverage?"MASK: teal latest, amber old • age unknown":"HISTORY: dimmer=older • age unknown",tiles.size(),mask.percent(mask.latest+mask.older),mask.percent(mask.unknown)):"Current offline warp"+size);
        source.invalidate();map.invalidate();
    }
    private void invalidateWarp(){bev=null;spec=null;activeGround=null;showHistory=false;checkMode=false;checkpoints.clear();checkQuad=null;}
    private boolean hasTimeline(){
        if(tiles.isEmpty())return false;
        long prev=-1;for(Tile t:tiles){if(t.captureMs<0||t.captureMs<prev)return false;prev=t.captureMs;}return true;
    }
    private HistoryCoverage.Result historyCoverage(){
        if(tiles.isEmpty())return null;
        if(coverage==null){ArrayList<HistoryCoverage.Footprint> list=new ArrayList<>();for(Tile t:tiles)list.add(new HistoryCoverage.Footprint(t.image.getWidth(),t.image.getHeight(),t.pose,t.captureMs));coverage=timeMask&&hasTimeline()?HistoryCoverage.measureAt(list,tiles.get(tiles.size()-1).captureMs,DEMO_MAX_AGE_MS):HistoryCoverage.measure(list);}
        return coverage;
    }
    private void setBusy(boolean busy,String status){this.busy=busy;message.setText(status);refresh();}
    private GroundPlane.Size size(){return GroundPlane.output(Double.parseDouble(widthM.getText().toString()),Double.parseDouble(depthM.getText().toString()));}
    private VisionProfile.Ground selectedGround(){
        if(photo==null||corners!=4)throw new IllegalArgumentException("Select four corners");
        double[] normalized=new double[8];for(int i=0;i<8;i++)normalized[i]=points[i]/(double)(i%2==0?photo.getWidth():photo.getHeight());
        VisionProfile.Ground p=new VisionProfile.Ground((double)photo.getWidth()/photo.getHeight(),Double.parseDouble(widthM.getText().toString()),Double.parseDouble(depthM.getText().toString()),normalized);
        p.corners(photo.getWidth(),photo.getHeight());return p;
    }
    private void warp(){
        checkMode=false;checkpoints.clear();checkQuad=null;
        if(photo==null||corners!=4){message.setText("Select all four corners clockwise.");return;}
        try{
            VisionProfile.Ground ground=selectedGround();GroundPlane.Size target=ground.size();Bitmap input=photo;float[] quad=ground.corners(input.getWidth(),input.getHeight());boolean demo=synthetic;
            setBusy(true,"Computing offline perspective warp…");
            worker.execute(()->{long started=System.nanoTime();Bitmap out=null;try{out=warpBitmap(input,quad,target);}catch(RuntimeException ignored){}
                Bitmap result=out;double ms=(System.nanoTime()-started)/1e6;
                runOnUiThread(()->{if(isFinishing()||isDestroyed()){if(result!=null)result.recycle();return;}
                    if(result==null){setBusy(false,"Invalid or degenerate ground rectangle.");return;}
                    bev=result;spec=target;activeGround=demo?null:ground;showHistory=false;
                    lastReport=String.format(Locale.US,"OFFLINE WARP • NOT LIVE\nOutput %d×%d px\nWarp %.2f ms (measured on this device)\n%s\n",target.width,target.height,ms,target.measured?"User-entered dimensions; not physically validated":"Relative warp; unscaled");
                    setBusy(false,String.format(Locale.US,"Offline warp %.1f ms • %s",ms,target.measured?"nominal 80 px/m, not validated":"unscaled"));
                });
            });
        }catch(IllegalArgumentException e){message.setText("Use both dimensions 0, or measured width/depth from 1–6 m.");}
    }
    private void startGroundCheck(){
        if(synthetic||photo==null||corners!=4){message.setText("Open a real upright measured photo, select four corners and enter rectangle dimensions.");return;}
        try{VisionProfile.Ground ground=selectedGround();if(!ground.size().measured)throw new IllegalArgumentException("Measured ground required");
            checkQuad=ground.corners(photo.getWidth(),photo.getHeight());checkWidth=ground.width;checkDepth=ground.depth;checkpoints.clear();checkMode=true;
            message.setText("GROUND CHECK • tap 3–12 independent interior points; enter measured metres from top-left (right/down).");refresh();
        }catch(IllegalArgumentException e){message.setText("Select a valid measured rectangle (1–6 m per side).");}
    }
    private void enterGroundPoint(float px,float py){
        if(!checkMode||checkpoints.size()>=GroundCheck.MAX_POINTS)return;
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(dp(16),0,dp(16),0);
        EditText x=new EditText(this),y=new EditText(this);x.setHint("Reference X (metres from left)");y.setHint("Reference Y (metres from top)");
        x.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);y.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        fields.addView(x);fields.addView(y);
        new AlertDialog.Builder(this).setTitle("Independent measured point "+(checkpoints.size()+1)).setMessage("Enter physical coordinates measured separately, not estimated from the image. Use a decimal point.").setView(fields)
            .setNegativeButton("Cancel",null).setPositiveButton("Add",(d,w)->{
                try{GroundCheck.Point point=new GroundCheck.Point(px,py,Double.parseDouble(x.getText().toString()),Double.parseDouble(y.getText().toString()));
                    GroundCheck.validate(checkQuad,checkWidth,checkDepth,point,checkpoints);checkpoints.add(point);message.setText("GROUND CHECK • "+checkpoints.size()+"/12 independent points; tap more or Check result.");source.invalidate();
                }catch(Exception e){message.setText("Invalid or duplicate reference; choose an interior point and measured coordinates.");}
            }).show();
    }
    private void finishGroundCheck(){
        if(!checkMode){message.setText("Start Ground check on a measured real photo.");return;}
        try{VisionProfile.Ground current=selectedGround();if(Math.abs(current.width-checkWidth)>1e-8||Math.abs(current.depth-checkDepth)>1e-8)throw new IllegalArgumentException("Dimensions changed");
            GroundCheck.Result result=GroundCheck.evaluate(checkQuad,checkWidth,checkDepth,checkpoints);checkMode=false;lastReport=result.report;
            message.setText(String.format(Locale.US,"OFFLINE %d reference points • RMS %.1f mm • max %.1f mm • report available",result.count,result.rms*1000,result.max*1000));refresh();
        }catch(IllegalArgumentException e){message.setText("Need 3–12 distinct valid interior references and unchanged geometry. Restart if dimensions changed.");}
    }
    private static Bitmap warpBitmap(Bitmap source,float[] corners,GroundPlane.Size target){
        float[] dst={0,0,target.width,0,target.width,target.height,0,target.height};
        double[] h=GroundPlane.homography(corners,dst);if(h==null)return null;
        float[] v=new float[9];for(int i=0;i<9;i++)v[i]=(float)h[i];Matrix matrix=new Matrix();matrix.setValues(v);
        Bitmap b=Bitmap.createBitmap(target.width,target.height,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(Color.BLACK);c.drawBitmap(source,matrix,new Paint(Paint.FILTER_BITMAP_FLAG));return b;
    }
    private SharedPreferences profiles(){return getSharedPreferences("offline_ground_profile",MODE_PRIVATE);}
    private VisionProfile.Ground savedGround()throws JSONException{
        String text=profiles().getString("profile","");
        if(!text.startsWith("{"))return VisionProfile.ground(text);
        // Read profiles saved by v0.6.x; backups use the versioned portable format.
        JSONObject j=new JSONObject(text);JSONArray xy=j.getJSONArray("normalized_xy");
        if(xy.length()!=8)throw new IllegalArgumentException("Invalid profile");double[] p=new double[8];
        for(int i=0;i<8;i++)p[i]=xy.getDouble(i);
        return new VisionProfile.Ground(j.getDouble("aspect"),j.getDouble("width_m"),j.getDouble("depth_m"),p);
    }
    private void saveProfile(){
        if(synthetic||photo==null||corners!=4){message.setText("Select a valid ground rectangle on a real photo first.");return;}
        try{
            VisionProfile.Ground p=selectedGround();
            new AlertDialog.Builder(this).setTitle("Save local ground profile?").setMessage("Replaces the saved ground profile. Reuse only with the same camera, crop and mounting.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{profiles().edit().putString("profile",p.encode()).apply();message.setText("Ground profile saved locally.");}).show();
        }catch(Exception e){message.setText("Invalid profile dimensions.");}
    }
    private void loadProfile(){
        if(photo==null||synthetic){message.setText("Open a real upright photo first.");return;}
        try{
            VisionProfile.Ground ground=savedGround();float[] p=ground.corners(photo.getWidth(),photo.getHeight());
            new AlertDialog.Builder(this).setTitle("Same camera and mounting?").setMessage("Aspect ratio alone cannot verify identical camera, lens correction, crop or ground-plane alignment. Confirm before using the saved corners.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Load",(d,w)->{
                        System.arraycopy(p,0,points,0,8);corners=4;invalidateWarp();widthM.setText(String.valueOf(ground.width));depthM.setText(String.valueOf(ground.depth));
                        message.setText("Ground profile loaded. Review corners before Warp.");refresh();
                    }).show();
        }catch(Exception e){message.setText("No valid compatible saved calibration profile.");}
    }
    private void profileFiles(){
        String[] options=android.os.Build.VERSION.SDK_INT>=29?new String[]{"Import ground profile","Export saved ground profile","Export to Downloads"}:new String[]{"Import ground profile","Export saved ground profile"};
        new AlertDialog.Builder(this).setTitle("Ground profile files").setItems(options,(d,which)->{
            if(which==0){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");try{startActivityForResult(i,5);}catch(Exception e){message.setText("Document picker unavailable.");}}
            else try{String text=savedGround().encode();if(which==2)ReportFiles.downloads(this,"Vehicortex-ground-profile",".txt","text/plain",text);
                else{pendingText=text;ReportFiles.choose(this,6,"Vehicortex-ground-profile.txt","text/plain");}}
            catch(Exception e){message.setText("Save a valid ground profile before exporting.");}
        }).show();
    }
    private void reportFiles(){
        if(lastReport==null)return;
        String text=lastReport;
        String[] options=android.os.Build.VERSION.SDK_INT>=29?new String[]{"Save report TXT","Save to Downloads"}:new String[]{"Save report TXT"};
        new AlertDialog.Builder(this).setTitle("Offline vision report").setItems(options,(d,w)->{
            if(w==1)ReportFiles.downloads(this,"Vehicortex-vision-report",".txt","text/plain",text);
            else{pendingText=text;ReportFiles.choose(this,7,"Vehicortex-vision-report.txt","text/plain");}
        }).show();
    }
    private void chooseImageExport(boolean history){
        String stage=history?(showCoverage?"Vehicortex-coverage-not-live":"Vehicortex-history-not-live"):"Vehicortex-warp-offline";
        if(android.os.Build.VERSION.SDK_INT<29){ReportFiles.choose(this,history?3:2,stage+".png","image/png");return;}
        new AlertDialog.Builder(this).setTitle("Save offline PNG").setItems(new String[]{"Choose file location","Save to Downloads"},(d,w)->{
            if(w==0)ReportFiles.choose(this,history?3:2,stage+".png","image/png");else exportImage(history,null);
        }).show();
    }
    private void exportImage(boolean history,Uri uri){
        Bitmap image;String stem=history?(showCoverage?"Vehicortex-coverage-not-live":"Vehicortex-history-not-live"):"Vehicortex-warp-offline";
        if(history){image=Bitmap.createBitmap(960,960,Bitmap.Config.ARGB_8888);drawHistory(new Canvas(image),960,960,true);}
        else{image=Bitmap.createBitmap(Math.max(320,bev.getWidth()),bev.getHeight()+32,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(image);c.drawColor(0xff101c26);c.drawBitmap(bev,(image.getWidth()-bev.getWidth())/2f,0,null);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.WHITE);p.setTextSize(16);c.drawText("OFFLINE WARP • NOT LIVE",4,bev.getHeight()+21,p);}
        setBusy(true,"Saving offline image…");worker.execute(()->{
            String result;try{if(uri==null)result=ReportFiles.bitmapDownload(this,stem,image);
                else try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){result=out!=null&&image.compress(Bitmap.CompressFormat.PNG,100,out)?"Offline PNG saved.":"PNG save failed.";}}
            catch(Exception e){result="PNG save failed.";}finally{image.recycle();}
            final String outcome=result;runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())setBusy(false,outcome);});
        });
    }
    private void importProfile(Uri uri){
        setBusy(true,"Reading ground profile…");worker.execute(()->{
            VisionProfile.Ground value=null;try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in!=null)value=VisionProfile.ground(VisionProfile.read(new InputStreamReader(in,StandardCharsets.UTF_8)));
            }catch(Exception ignored){}
            VisionProfile.Ground imported=value;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;
                setBusy(false,imported==null?"Invalid or incompatible ground profile. Existing settings preserved.":"Profile file parsed; review before replacing saved profile.");
                if(imported!=null)new AlertDialog.Builder(this).setTitle("Import ground profile?").setMessage("Replace the saved ground profile only? It will not change this image or current history until you explicitly load and apply it.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Import",(d,w)->{profiles().edit().putString("profile",imported.encode()).apply();message.setText("Ground profile imported. Open a matching real photo and Load profile to apply.");}).show();
            });
        });
    }
    private static int[] luma(Bitmap image,int w,int h){
        Bitmap scaled=Bitmap.createScaledBitmap(image,w,h,true);int[] pixels=new int[w*h];scaled.getPixels(pixels,0,w,0,0,w,h);
        for(int i=0;i<pixels.length;i++){int v=pixels[i];pixels[i]=(77*Color.red(v)+150*Color.green(v)+29*Color.blue(v))>>8;}
        if(scaled!=image)scaled.recycle();return pixels;
    }
    private boolean compatible(Tile tile){
        return spec!=null&&tile.measured==spec.measured&&tile.image.getWidth()==bev.getWidth()&&tile.image.getHeight()==bev.getHeight()&&
                (tile.ground==null?synthetic&&activeGround==null:!synthetic&&tile.ground.sameGeometry(activeGround));
    }
    private static AdaptiveMotion.Outcome matchBitmaps(Bitmap previous,Bitmap current,boolean experimental,boolean adaptive){
        int w=current.getWidth()/4,h=current.getHeight()/4;
        int radius=Math.min(12,(Math.min(w,h)-12)/2-(int)Math.ceil(Math.hypot(w/2.0,h/2.0)*Math.sin(Math.toRadians(12)))-2);
        if(radius<2)return new AdaptiveMotion.Outcome(null,"Warp dimensions too small for bounded registration.");
        int[] a=luma(previous,w,h),b=luma(current,w,h),fineA=luma(previous,w*2,h*2),fineB=luma(current,w*2,h*2);
        if(adaptive)return AdaptiveMotion.estimate(a,b,w,h,radius,fineA,fineB,experimental);
        MotionQuality.Result direct=experimental?ExposureMotion.estimate(a,b,w,h,radius,fineA,fineB):MotionQuality.estimate(a,b,w,h,radius,fineA,fineB);
        return new AdaptiveMotion.Outcome(direct,direct==null?"Direct registration rejected; feature fallback disabled.":"Bounded direct registration accepted.");
    }
    private void estimate(){
        if(bev==null||tiles.isEmpty())return;Tile last=tiles.get(tiles.size()-1);
        if(!compatible(last)){message.setText("Match requires the same ground profile, warp dimensions and source kind.");return;}
        Bitmap current=bev;final boolean experimental=experimentalExposure,adaptive=adaptiveFeatures;setBusy(true,"Multi-scale offline pose and region verification…");
        worker.execute(()->{
            long started=System.nanoTime();AdaptiveMotion.Outcome candidate;
            try{candidate=matchBitmaps(last.image,current,experimental,adaptive);}catch(RuntimeException e){candidate=new AdaptiveMotion.Outcome(null,"Matching error: "+e.getClass().getSimpleName());}
            final AdaptiveMotion.Outcome outcome=candidate;final MotionQuality.Result match=outcome.motion;double ms=(System.nanoTime()-started)/1e6;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                if(match==null){lastReport=String.format(Locale.US,"OFFLINE POSE • NOT LIVE\nRejected: no reliable bounded match\nExperimental exposure enabled: %s\nMatch %.2f ms (this device)\n%s\n",experimental,ms,outcome.detail);setBusy(false,String.format(Locale.US,"No reliable pose match (%.1f ms); history unchanged.",ms));return;}
                RigidMotion.Pose pose=last.pose.compose(new RigidMotion.Pose(match.pose.x*4,match.pose.y*4,match.pose.yaw));
                if(!poseWithinBounds(pose)){lastReport="OFFLINE POSE • NOT LIVE\nRejected: mosaic bounds reached\n";setBusy(false,"Pose outside mosaic bounds; history unchanged.");return;}
                x.setText(String.format(Locale.US,"%.1f",pose.x));y.setText(String.format(Locale.US,"%.1f",pose.y));angle.setText(String.format(Locale.US,"%.1f",pose.yaw));
                lastReport=String.format(Locale.US,"OFFLINE POSE CANDIDATE • NOT LIVE\nInput warp %d×%d px\nMatch %.2f ms (this device)\n%s\nCandidate only; no measured motion ground truth.\n",current.getWidth(),current.getHeight(),ms,matchLine(match,pose)+"\n"+outcome.detail);
                setBusy(false,String.format(Locale.US,"Candidate • %.1f ms | agreement %.0f%% | %d/9 regions. Review then Add tile.",ms,match.inliers*100,match.regions));
            });
        });
    }
    private static boolean poseWithinBounds(RigidMotion.Pose p){return GroundPlane.finite(p.x)&&GroundPlane.finite(p.y)&&GroundPlane.finite(p.yaw)&&Math.abs(p.x)<=2000&&Math.abs(p.y)<=2000&&Math.abs(p.yaw)<=360;}
    private static String matchLine(MotionQuality.Result m,RigidMotion.Pose pose){return String.format(Locale.US,"Relative %.1f / %.1f px / %.1f° | cumulative %.1f / %.1f px / %.1f° | error %.2f | gap %s | agreement %.1f%% | %d/9 regions | %s gain %.3f offset %.1f",m.pose.x*4,m.pose.y*4,m.pose.yaw,pose.x,pose.y,pose.yaw,m.error,m.method.equals("FEATURE_RANSAC")?"n/a":String.format(Locale.US,"%.2f",m.gap),100*m.inliers,m.regions,m.method,m.gain,m.offset);}
    private void add(){
        if(bev==null||spec==null)return;
        if(!tiles.isEmpty()&&!compatible(tiles.get(tiles.size()-1))){message.setText("Different ground profile or source kind. Clear history before adding.");return;}
        try{
            double px=Double.parseDouble(x.getText().toString()),py=Double.parseDouble(y.getText().toString()),deg=Double.parseDouble(angle.getText().toString());
            RigidMotion.Pose place=new RigidMotion.Pose(px,py,deg);if(!poseWithinBounds(place))throw new IllegalArgumentException();
            if(tiles.size()==MAX_TILES)tiles.remove(0);
            tiles.add(new Tile(bev,place,spec.measured,activeGround));timeMask=false;coverage=null;showHistory=true;
            message.setText("Offline history only • "+tiles.size()+"/"+MAX_TILES+" tiles • not current surroundings.");refresh();
        }catch(Exception e){message.setText("Offsets: X/Y within ±2000 pixels, yaw within ±360°.");}
    }
    private static Bitmap demoBitmap(int[] values){
        return grayBitmap(values,96);
    }
    private static Bitmap grayBitmap(int[] values,int side){
        int[] colors=new int[values.length];for(int i=0;i<colors.length;i++)colors[i]=Color.rgb(values[i],values[i],values[i]);
        Bitmap small=Bitmap.createBitmap(colors,side,side,Bitmap.Config.ARGB_8888);
        Bitmap big=Bitmap.createScaledBitmap(small,384,384,false);if(big!=small)small.recycle();return big;
    }
    private void demo(){
        checkMode=false;checkpoints.clear();checkQuad=null;
        int[] ref=RigidMotion.texture(96,96);Bitmap before=demoBitmap(ref);
        Bitmap after=demoBitmap(RigidMotion.syntheticView(ref,96,96,new RigidMotion.Pose(6,-4,6)));
        tiles.clear();coverage=null;timeMask=false;tiles.add(new Tile(before,new RigidMotion.Pose(0,0,0),false,null));photo=after;bev=after;corners=0;spec=GroundPlane.output(0,0);synthetic=true;activeGround=null;lastReport=null;
        x.setText("0");y.setText("0");angle.setText("0");widthM.setText("0");depthM.setText("0");showHistory=false;showCoverage=false;
        message.setText("SYNTHETIC reference pair • expected pose +24 px, −16 px, +6°. Press Match pose.");refresh();
    }
    private void demoSequence(){
        checkMode=false;checkpoints.clear();checkQuad=null;
        setBusy(true,"Running five-frame synthetic motion benchmark…");worker.execute(()->{
            VisionBenchmark.Result result;ArrayList<Tile> frames=new ArrayList<>();
            try{result=VisionBenchmark.run();for(VisionBenchmark.Frame f:result.frames)frames.add(new Tile(grayBitmap(f.fine,VisionBenchmark.FINE),f.estimated,false,null,frames.size()*1000L));}
            catch(RuntimeException e){for(Tile t:frames)t.image.recycle();runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())setBusy(false,"Synthetic benchmark failed. Previous history preserved.");});return;}
            runOnUiThread(()->{if(isFinishing()||isDestroyed()){for(Tile t:frames)t.image.recycle();return;}
                tiles.clear();tiles.addAll(frames);coverage=null;timeMask=false;Tile finalTile=frames.get(frames.size()-1);photo=finalTile.image;bev=photo;
                spec=GroundPlane.output(0,0);synthetic=true;activeGround=null;corners=0;showHistory=true;showCoverage=false;
                x.setText(String.format(Locale.US,"%.1f",finalTile.pose.x));y.setText(String.format(Locale.US,"%.1f",finalTile.pose.y));angle.setText(String.format(Locale.US,"%.1f",finalTile.pose.yaw));widthM.setText("0");depthM.setText("0");
                long bytes=0;for(Tile t:frames)bytes+=t.image.getAllocationByteCount();lastReport=result.report+String.format(Locale.US,"Retained tile bitmap allocation: %d bytes (not total process memory)%n",bytes);
                setBusy(false,String.format(Locale.US,"SYNTHETIC %d/5 placed • max drift %.2f px / %.2f° • report available",frames.size(),result.maxErrorPx,result.maxYawError));
            });
        });
    }
    private void exposureTest(){
        setBusy(true,"Comparing standard and experimental gain recovery…");
        worker.execute(()->{
            String text;try{text=ExposureBenchmark.run();}catch(RuntimeException e){text=null;}
            final String report=text;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(report==null){setBusy(false,"Exposure test failed; history unchanged.");return;}
                lastReport=report;setBusy(false,"SYNTHETIC exposure report ready • history unchanged.");
                new AlertDialog.Builder(this).setTitle("Synthetic gain recovery test").setMessage(report).setPositiveButton("OK",null).show();
            });
        });
    }
    private void featureTest(){
        setBusy(true,"Running bounded feature registration tests…");
        worker.execute(()->{
            String result;try{result=AdaptiveBenchmark.run();}catch(RuntimeException e){result=null;}
            final String report=result;
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;
                if(report==null){setBusy(false,"Feature test failed. Existing history unchanged.");return;}
                lastReport=report;setBusy(false,"SYNTHETIC feature report ready • history unchanged.");
                new AlertDialog.Builder(this).setTitle("Synthetic feature registration test").setMessage(report).setPositiveButton("OK",null).show();
            });
        });
    }
    private void stressTest(){
        setBusy(true,"Running synthetic registration stress tests…");
        worker.execute(()->{
            String result;try{result=VisionStress.run();}catch(RuntimeException e){result=null;}
            final String report=result;
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;if(report==null){setBusy(false,"Stress test failed. Previous history preserved.");return;}
                lastReport=report;setBusy(false,"Synthetic stress report ready. Existing image history unchanged.");
                new AlertDialog.Builder(this).setTitle("Synthetic vision stress test").setMessage(report).setPositiveButton("OK",null).show();
            });
        });
    }
    private Bitmap decode(Uri uri) throws IOException{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Invalid image");
        int n=1;while(Math.max(o.outWidth,o.outHeight)/(double)n>MAX_PHOTO)n*=2;
        o.inJustDecodeBounds=false;o.inSampleSize=n;
        try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException("Decode failed");if(b.getWidth()<2||b.getHeight()<2||Math.max(b.getWidth(),b.getHeight())>MAX_PHOTO){b.recycle();throw new IOException("Invalid image dimensions");}return b;}
    }
    private String displayName(Uri uri){
        try(android.database.Cursor c=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()){String name=c.getString(0);return name==null?"":name;}
        }catch(Exception ignored){}return "";
    }
    private static final class NamedImage {
        final Uri uri;final String name;
        NamedImage(Uri uri,String name){this.uri=uri;this.name=name;}
    }
    private void stitch(Intent data){
        if(synthetic||photo==null||corners!=4)return;
        ArrayList<Uri> selected=new ArrayList<>();
        if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount()&&i<=MAX_TILES;i++){
            Uri uri=data.getClipData().getItemAt(i).getUri();if(uri!=null)selected.add(uri);
        }}else if(data.getData()!=null)selected.add(data.getData());
        if(selected.size()<2||selected.size()>MAX_TILES){message.setText("Select 2–12 images with chronological filenames (001, 002…).");return;}
        VisionProfile.Ground ground;
        try{ground=selectedGround();}catch(Exception e){message.setText("Invalid ground profile or dimensions.");return;}
        GroundPlane.Size target=ground.size();
        final boolean experimental=experimentalExposure,adaptive=adaptiveFeatures;setBusy(true,"Stitching new offline sequence by filename…");
        worker.execute(()->{
            ArrayList<NamedImage> ordered=new ArrayList<>();
            for(Uri uri:selected)ordered.add(new NamedImage(uri,displayName(uri)));
            Collections.sort(ordered,(a,b)->a.name.compareToIgnoreCase(b.name));
            for(int i=0;i<ordered.size();i++){
                if(ordered.get(i).name.isEmpty()||(i>0&&ordered.get(i).name.equalsIgnoreCase(ordered.get(i-1).name))){
                    runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())setBusy(false,"Sequence requires unique visible chronological filenames. Prior history preserved.");});return;
                }
            }
            ArrayList<Tile> accepted=new ArrayList<>();String result="Completed offline sequence.";
            long totalStart=System.nanoTime();StringBuilder report=new StringBuilder("OFFLINE SEQUENCE • NOT LIVE\nOrder: unique visible filenames sorted lexicographically, no verified capture timestamps.\nPixels/yaw are estimated, not ground truth.\n");
            report.append(String.format(Locale.US,"Warp %d×%d px | %s | experimental exposure: %s | feature fallback: %s\n",target.width,target.height,target.measured?"nominal 80 px/m (unverified)":"unscaled",experimental,adaptive));
            int ordinal=0;for(NamedImage item:ordered){
                if(Thread.currentThread().isInterrupted())return;
                ordinal++;report.append("Frame ").append(ordinal).append(": ");
                Bitmap full=null,warped=null;
                try{
                    long start=System.nanoTime();full=decode(item.uri);report.append(String.format(Locale.US,"decode %.2f ms | ",(System.nanoTime()-start)/1e6));
                    float[] q;try{q=ground.corners(full.getWidth(),full.getHeight());}catch(IllegalArgumentException e){result="Stopped: incompatible image aspect or ground corners.";break;}
                    start=System.nanoTime();warped=warpBitmap(full,q,target);report.append(String.format(Locale.US,"warp %.2f ms | ",(System.nanoTime()-start)/1e6));
                    if(warped==null){result="Stopped: invalid ground transform.";break;}
                    RigidMotion.Pose pose=new RigidMotion.Pose(0,0,0);
                    if(!accepted.isEmpty()){
                        Tile prior=accepted.get(accepted.size()-1);start=System.nanoTime();AdaptiveMotion.Outcome outcome=matchBitmaps(prior.image,warped,experimental,adaptive);MotionQuality.Result m=outcome.motion;report.append(String.format(Locale.US,"match %.2f ms | %s | ",(System.nanoTime()-start)/1e6,outcome.detail));
                        if(m==null){result="Stopped at an uncertain match; remaining frames not placed.";break;}
                        pose=prior.pose.compose(new RigidMotion.Pose(m.pose.x*4,m.pose.y*4,m.pose.yaw));
                        if(!poseWithinBounds(pose)){result="Stopped: mosaic bounds reached.";break;}
                        report.append(matchLine(m,pose));
                    }else report.append("Anchor frame");
                    report.append('\n');accepted.add(new Tile(warped,pose,target.measured,ground));warped=null;
                }catch(Exception e){result="Stopped: image or matching error ("+e.getClass().getSimpleName()+").";break;}
                finally{if(full!=null)full.recycle();if(warped!=null)warped.recycle();}
            }
            final String summary=result;
            if(accepted.size()<ordered.size())report.append("REJECTED: ").append(summary).append('\n');
            double elapsed=(System.nanoTime()-totalStart)/1e6;report.append(String.format(Locale.US,"\nPlaced %d/%d | total %.2f ms (this device)\n",accepted.size(),ordered.size(),elapsed));
            if(!accepted.isEmpty()){ArrayList<HistoryCoverage.Footprint> footprints=new ArrayList<>();long bytes=0;for(Tile t:accepted){footprints.add(new HistoryCoverage.Footprint(t.image.getWidth(),t.image.getHeight(),t.pose));bytes+=t.image.getAllocationByteCount();}HistoryCoverage.Result cov=HistoryCoverage.measure(footprints);report.append(String.format(Locale.US,"Fitted footprint grid: latest %.1f%% | older %.1f%% | unknown %.1f%% (approximate, not physical area)\nRetained tile bitmap allocation: %d bytes (not total process memory)\n",cov.percent(cov.latest),cov.percent(cov.older),cov.percent(cov.unknown),bytes));}
            final String finishedReport=report.toString();
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()){for(Tile t:accepted)t.image.recycle();return;}
                lastReport=finishedReport;
                if(accepted.isEmpty()){setBusy(false,summary+" Prior history preserved.");return;}
                tiles.clear();tiles.addAll(accepted);coverage=null;timeMask=false;spec=target;activeGround=ground;bev=accepted.get(accepted.size()-1).image;showHistory=true;showCoverage=false;
                RigidMotion.Pose pose=accepted.get(accepted.size()-1).pose;
                x.setText(String.format(Locale.US,"%.1f",pose.x));y.setText(String.format(Locale.US,"%.1f",pose.y));angle.setText(String.format(Locale.US,"%.1f",pose.yaw));
                setBusy(false,String.format(Locale.US,"%s %d/%d placed • %.0f ms • HISTORY ONLY.",summary,accepted.size(),ordered.size(),elapsed));
            });
        });
    }
    @Override protected void onActivityResult(int request,int response,Intent data){
        super.onActivityResult(request,response,data);
        if(response!=RESULT_OK||data==null||busy){if(request==6||request==7)pendingText=null;return;}
        if(request==4){stitch(data);return;}
        if(data.getData()==null)return;
        Uri uri=data.getData();
        if(request==5){importProfile(uri);return;}
        if(request==6||request==7){if(pendingText!=null)ReportFiles.write(this,uri,pendingText);else message.setText("Export request expired. Retry from profile files or Vision report.");pendingText=null;return;}
        if(request==1){
            setBusy(true,"Decoding upright source photo…");
            worker.execute(()->{
                Bitmap b=null;
                try{b=decode(uri);}catch(Exception ignored){}
                Bitmap loaded=b;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;
                    if(loaded==null){setBusy(false,"Photo could not be decoded.");return;}
                    photo=loaded;corners=0;synthetic=false;invalidateWarp();lastReport=null;setBusy(false,"Select corners TL → TR → BR → BL, or load a profile.");
                });
            });
        }else if((request==2&&bev!=null)||(request==3&&!tiles.isEmpty()))exportImage(request==3,uri);
    }
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
    private class PhotoView extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final RectF rect=new RectF();
        PhotoView(){super(VisionLab.this);}
        @Override protected void onDraw(Canvas c){
            c.drawColor(0xff101c26);if(photo==null){p.setColor(Color.WHITE);p.setTextSize(dp(18));c.drawText("Open a photo or demo pair",dp(10),dp(30),p);return;}
            float scale=Math.min((float)getWidth()/photo.getWidth(),(float)getHeight()/photo.getHeight());
            float w=photo.getWidth()*scale,h=photo.getHeight()*scale;rect.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            p.setAlpha(255);c.drawBitmap(photo,null,rect,p);p.setColor(0xff00ebbc);p.setStrokeWidth(dp(2));p.setTextSize(dp(18));
            for(int i=0;i<corners;i++){
                float a=rect.left+points[2*i]*scale,b=rect.top+points[2*i+1]*scale;c.drawCircle(a,b,dp(5),p);c.drawText(String.valueOf(i+1),a+8,b-8,p);
                if(i>0)c.drawLine(rect.left+points[2*i-2]*scale,rect.top+points[2*i-1]*scale,a,b,p);
                if(i==3)c.drawLine(a,b,rect.left+points[0]*scale,rect.top+points[1]*scale,p);
            }
            p.setColor(0xffffbf64);for(int i=0;i<checkpoints.size();i++){GroundCheck.Point point=checkpoints.get(i);float a=rect.left+(float)point.px*scale,b=rect.top+(float)point.py*scale;c.drawCircle(a,b,dp(4),p);c.drawText("V"+(i+1),a+8,b-8,p);}
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(e.getAction()==MotionEvent.ACTION_UP&&!busy&&photo!=null&&checkMode&&rect.contains(e.getX(),e.getY())){
                enterGroundPoint((e.getX()-rect.left)*photo.getWidth()/rect.width(),(e.getY()-rect.top)*photo.getHeight()/rect.height());performClick();return true;
            }
            if(e.getAction()==MotionEvent.ACTION_UP&&!busy&&photo!=null&&corners<4&&rect.contains(e.getX(),e.getY())){
                points[2*corners]=(e.getX()-rect.left)*photo.getWidth()/rect.width();points[2*corners+1]=(e.getY()-rect.top)*photo.getHeight()/rect.height();
                corners++;invalidateWarp();message.setText("Selected "+corners+"/4 • TL → TR → BR → BL");refresh();performClick();
            }return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
    private final Paint mapPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF tileRect=new RectF();
    private void grid(Canvas c,int w,int h){
        c.drawColor(0xff101c26);mapPaint.setColorFilter(null);mapPaint.setAlpha(255);mapPaint.setStyle(Paint.Style.FILL);mapPaint.setColor(0xff25384a);mapPaint.setStrokeWidth(1);
        for(int a=0;a<w;a+=32)c.drawLine(a,0,a,h,mapPaint);for(int a=0;a<h;a+=32)c.drawLine(0,a,w,a,mapPaint);
    }
    private void drawHistory(Canvas c,int w,int h,boolean export){
        grid(c,w,h);HistoryCoverage.Result mask=historyCoverage();if(mask==null)return;
        float scale=(float)(Math.min(w,h)/mask.side);if(scale<=0)return;
        c.save();c.translate(w/2f,h/2f);c.scale(scale,scale);c.translate((float)-mask.centerX,(float)-mask.centerY);
        float extent=(float)(mask.side/2);mapPaint.setColor(0xff4c6271);mapPaint.setStyle(Paint.Style.STROKE);mapPaint.setStrokeWidth(1/scale);
        c.drawRect((float)mask.centerX-extent,(float)mask.centerY-extent,(float)mask.centerX+extent,(float)mask.centerY+extent,mapPaint);mapPaint.setStyle(Paint.Style.FILL);
        for(int i:mask.drawOrder()){
            Tile t=tiles.get(i);boolean latest=i==mask.newestIndex;
            float tw=t.image.getWidth()/2f,th=t.image.getHeight()/2f;tileRect.set(-tw,-th,tw,th);
            c.save();c.translate((float)t.pose.x,(float)t.pose.y);c.rotate((float)t.pose.yaw);
            if(showCoverage){
                int band=mask.ageBand(i);
                mapPaint.setColor(band==0?0xff00bba0:band==1?0xff477fd4:band==2?0xffaa7736:latest?0xff00bba0:0xffaa7736);
                c.drawRect(tileRect,mapPaint);
            }
            else{
                int light=latest?255:Math.max(70,170-(tiles.size()-1-i)*9);
                // Draw opaque footprints. Dimming colors (rather than alpha) prevents ghosting and visible grid in observed areas.
                mapPaint.setColor(Color.WHITE);mapPaint.setAlpha(255);mapPaint.setColorFilter(latest?null:new LightingColorFilter(Color.rgb(light,light,light),0));
                c.drawBitmap(t.image,null,tileRect,mapPaint);mapPaint.setColorFilter(null);
            }
            mapPaint.setColor(latest?0xff00ebbc:0xffffb900);mapPaint.setStyle(Paint.Style.STROKE);mapPaint.setStrokeWidth(2/scale);c.drawRect(tileRect,mapPaint);mapPaint.setStyle(Paint.Style.FILL);c.restore();
        }
        c.restore();mapPaint.setColor(0xfff7d58a);mapPaint.setTextSize(export?26:dp(11));c.drawText(export?"HISTORY ONLY • NOT LIVE":"NOT LIVE",8,export?33:dp(16),mapPaint);
        if(export){mapPaint.setColor(0xff101c26);c.drawRect(0,h-36,w,h,mapPaint);mapPaint.setColor(0xfff7d58a);mapPaint.setTextSize(20);String footer=timeMask&&hasTimeline()?String.format(Locale.US,"SYNTHETIC AGE: ≤0.5s %.0f%% | 0.5–1s %.0f%% | 1–2s %.0f%% | unknown %.0f%%",mask.percent(mask.ageCells[0]),mask.percent(mask.ageCells[1]),mask.percent(mask.ageCells[2]),mask.percent(mask.unknown)):String.format(Locale.US,"%s | latest %.0f%% • older %.0f%% • unknown %.0f%%",showCoverage?"FOOTPRINT MASK (age unknown)":"FITTED FOOTPRINTS",mask.percent(mask.latest),mask.percent(mask.older),mask.percent(mask.unknown));c.drawText(footer,8,h-12,mapPaint);}
    }
    private class MapView extends View{
        MapView(){super(VisionLab.this);}
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();if(showHistory&&!tiles.isEmpty()){drawHistory(c,w,h,false);return;}
            grid(c,w,h);if(bev!=null){float scale=Math.min((float)w/bev.getWidth(),(float)h/bev.getHeight());float bw=bev.getWidth()*scale,bh=bev.getHeight()*scale;
                tileRect.set((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2);mapPaint.setAlpha(255);c.drawBitmap(bev,null,tileRect,mapPaint);}
        }
    }
}
