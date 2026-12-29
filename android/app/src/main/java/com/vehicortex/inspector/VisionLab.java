package com.vehicortex.inspector;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class VisionLab extends Activity {
    private static final int MAX_TILES=12, MAX_PHOTO=1600;
    private Bitmap photo,bev;
    private GroundPlane.Size spec;
    private final float[] points=new float[8];
    private int corners;
    private boolean showHistory,busy;
    private TextView message,legend;
    private PhotoView source;
    private MapView map;
    private EditText x,y,angle,widthM,depthM;
    private Button add,save,saveHistory,estimate;
    private final ArrayList<Button> controls=new ArrayList<>();
    private final ArrayList<Tile> tiles=new ArrayList<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final class Tile {
        final Bitmap image;final RigidMotion.Pose pose;final boolean measured;
        Tile(Bitmap b,RigidMotion.Pose p,boolean measured){image=b;pose=p;this.measured=measured;}
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(8),dp(6),dp(8),dp(6));
        message=new TextView(this);message.setText("OFFLINE VISION • no camera access • not a parking aid");message.setTextColor(0xffffbf64);l.addView(message);
        boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout controlsPanel=new LinearLayout(this);controlsPanel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row=new LinearLayout(this);controlsPanel.addView(row);
        button(row,"Open photo",v->pick());button(row,"Demo pair",v->demo());button(row,"Reset corners",v->{corners=0;bev=null;spec=null;refresh();});
        LinearLayout profiles=new LinearLayout(this);controlsPanel.addView(profiles);
        button(profiles,"Warp",v->warp());button(profiles,"Save profile",v->saveProfile());button(profiles,"Load profile",v->loadProfile());
        LinearLayout lensRow=new LinearLayout(this);controlsPanel.addView(lensRow);
        button(lensRow,"Lens calibration",v->startActivity(new Intent(this,LensLab.class)));
        LinearLayout calibration=new LinearLayout(this);controlsPanel.addView(calibration);
        widthM=field(calibration,"Ground width (m)","0");depthM=field(calibration,"Ground depth (m)","0");
        TextView hint=new TextView(this);hint.setText("Both 0: relative warp. Both 1–6 m: measured rectangle.");controlsPanel.addView(hint);
        LinearLayout pose=new LinearLayout(this);controlsPanel.addView(pose);
        x=field(pose,"X pixels","0");y=field(pose,"Y pixels","0");angle=field(pose,"Yaw °","0");
        LinearLayout match=new LinearLayout(this);controlsPanel.addView(match);
        estimate=button(match,"Match pose",v->estimate());add=button(match,"Add tile",v->add());button(match,"Clear history",v->{tiles.clear();showHistory=false;refresh();message.setText("History cleared.");});
        LinearLayout exports=new LinearLayout(this);controlsPanel.addView(exports);
        button(exports,"Current / history",v->{showHistory=!showHistory;refresh();});
        button(exports,"Stitch sequence",v->pickSequence());
        LinearLayout png=new LinearLayout(this);controlsPanel.addView(png);
        save=button(png,"Save warp PNG",v->ReportFiles.choose(this,2,"Vehicortex-warp-offline.png","image/png"));
        saveHistory=button(png,"Save history PNG",v->ReportFiles.choose(this,3,"Vehicortex-history-not-live.png","image/png"));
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
        if(photo==null||corners!=4||!VisionMath.clockwiseConvex(points)){
            message.setText("Select a valid ground rectangle first. Sequence photos must have the same camera/crop.");return;
        }
        try{size();}catch(Exception e){message.setText("Invalid ground dimensions.");return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        try{startActivityForResult(i,4);}catch(Exception e){message.setText("Multi-image picker unavailable");}
    }
    private void refresh(){
        for(Button b:controls)b.setEnabled(!busy);
        if(!busy){save.setEnabled(bev!=null);add.setEnabled(bev!=null);estimate.setEnabled(bev!=null&&!tiles.isEmpty());saveHistory.setEnabled(!tiles.isEmpty());}
        String size=spec==null?"":(" • "+spec.width+"×"+spec.height+(spec.measured?" • 80 px/m (user-measured rectangle)":" • unscaled"));
        legend.setText(showHistory&&!tiles.isEmpty()?"HISTORY • "+tiles.size()+" tiles • dimmer=older • grid=unknown":"Current offline warp"+size);
        source.invalidate();map.invalidate();
    }
    private void setBusy(boolean busy,String status){this.busy=busy;message.setText(status);refresh();}
    private GroundPlane.Size size(){return GroundPlane.output(Double.parseDouble(widthM.getText().toString()),Double.parseDouble(depthM.getText().toString()));}
    private void warp(){
        if(photo==null||corners!=4){message.setText("Select all four corners clockwise.");return;}
        try{
            GroundPlane.Size target=size();
            Bitmap b=warpBitmap(photo,points,target);
            if(b==null){message.setText("Invalid or degenerate ground rectangle.");return;}
            bev=b;spec=target;showHistory=false;message.setText(target.measured?"Offline BEV at nominal 80 px/m; validate real lens and dimensions.":"Offline perspective warp; no metric calibration.");refresh();
        }catch(IllegalArgumentException e){message.setText("Use both dimensions 0, or measured width/depth from 1–6 m.");}
    }
    private static Bitmap warpBitmap(Bitmap source,float[] corners,GroundPlane.Size target){
        float[] dst={0,0,target.width,0,target.width,target.height,0,target.height};
        double[] h=GroundPlane.homography(corners,dst);if(h==null)return null;
        float[] v=new float[9];for(int i=0;i<9;i++)v[i]=(float)h[i];Matrix matrix=new Matrix();matrix.setValues(v);
        Bitmap b=Bitmap.createBitmap(target.width,target.height,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(Color.BLACK);c.drawBitmap(source,matrix,new Paint(Paint.FILTER_BITMAP_FLAG));return b;
    }
    private SharedPreferences profiles(){return getSharedPreferences("offline_ground_profile",MODE_PRIVATE);}
    private void saveProfile(){
        if(photo==null||corners!=4||!VisionMath.clockwiseConvex(points)){message.setText("Select a valid ground rectangle first.");return;}
        try{
            size();JSONObject j=new JSONObject();j.put("aspect",(double)photo.getWidth()/photo.getHeight());
            j.put("width_m",Double.parseDouble(widthM.getText().toString()));j.put("depth_m",Double.parseDouble(depthM.getText().toString()));
            JSONArray xy=new JSONArray();for(int i=0;i<8;i++)xy.put(points[i]/(i%2==0?photo.getWidth():photo.getHeight()));
            j.put("normalized_xy",xy);profiles().edit().putString("profile",j.toString()).apply();
            message.setText("Profile saved locally. Reuse only with the same camera, crop and mounting.");
        }catch(Exception e){message.setText("Invalid profile dimensions.");}
    }
    private void loadProfile(){
        if(photo==null){message.setText("Open an upright photo first.");return;}
        try{
            JSONObject j=new JSONObject(profiles().getString("profile",""));double aspect=(double)photo.getWidth()/photo.getHeight();
            if(Math.abs(j.getDouble("aspect")/aspect-1)>0.01){message.setText("Profile rejected: image aspect ratio differs.");return;}
            JSONArray xy=j.getJSONArray("normalized_xy");float[] p=new float[8];
            for(int i=0;i<8;i++){double n=xy.getDouble(i);if(!GroundPlane.finite(n)||n<0||n>1)throw new IllegalArgumentException();p[i]=(float)(n*(i%2==0?photo.getWidth():photo.getHeight()));}
            if(!VisionMath.clockwiseConvex(p))throw new IllegalArgumentException();
            GroundPlane.output(j.getDouble("width_m"),j.getDouble("depth_m"));
            System.arraycopy(p,0,points,0,8);corners=4;bev=null;spec=null;
            widthM.setText(String.valueOf(j.getDouble("width_m")));depthM.setText(String.valueOf(j.getDouble("depth_m")));
            message.setText("Profile loaded. Confirm identical camera mounting/crop before Warp.");refresh();
        }catch(Exception e){message.setText("No valid saved calibration profile.");}
    }
    private static int[] luma(Bitmap image,int w,int h){
        Bitmap scaled=Bitmap.createScaledBitmap(image,w,h,true);int[] pixels=new int[w*h];scaled.getPixels(pixels,0,w,0,0,w,h);
        for(int i=0;i<pixels.length;i++){int v=pixels[i];pixels[i]=(77*Color.red(v)+150*Color.green(v)+29*Color.blue(v))>>8;}
        if(scaled!=image)scaled.recycle();return pixels;
    }
    private boolean compatible(Tile tile){
        return spec!=null&&tile.measured==spec.measured&&tile.image.getWidth()==bev.getWidth()&&tile.image.getHeight()==bev.getHeight();
    }
    private static MotionQuality.Result matchBitmaps(Bitmap previous,Bitmap current){
        int w=current.getWidth()/4,h=current.getHeight()/4;
        int radius=Math.min(12,(Math.min(w,h)-12)/2-(int)Math.ceil(Math.hypot(w/2.0,h/2.0)*Math.sin(Math.toRadians(12)))-2);
        return radius<2?null:MotionQuality.estimate(luma(previous,w,h),luma(current,w,h),w,h,radius,luma(previous,w*2,h*2),luma(current,w*2,h*2));
    }
    private void estimate(){
        if(bev==null||tiles.isEmpty())return;Tile last=tiles.get(tiles.size()-1);
        if(!compatible(last)){message.setText("Match requires the same warp dimensions and measurement mode.");return;}
        Bitmap current=bev;setBusy(true,"Multi-scale offline pose and region verification…");
        worker.execute(()->{
            MotionQuality.Result candidate=null;
            try{candidate=matchBitmaps(last.image,current);}catch(RuntimeException ignored){}
            final MotionQuality.Result match=candidate;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                if(match==null){setBusy(false,"No reliable bounded pose match; enter offsets manually.");return;}
                RigidMotion.Pose pose=last.pose.compose(new RigidMotion.Pose(match.pose.x*4,match.pose.y*4,match.pose.yaw));
                x.setText(String.format(Locale.US,"%.1f",pose.x));y.setText(String.format(Locale.US,"%.1f",pose.y));angle.setText(String.format(Locale.US,"%.1f",pose.yaw));
                setBusy(false,String.format(Locale.US,"Candidate • error %.1f | gap %.1f | agreement %.0f%% | %d/9 regions. Review then Add tile.",match.error,match.gap,match.inliers*100,match.regions));
            });
        });
    }
    private void add(){
        if(bev==null||spec==null)return;
        if(!tiles.isEmpty()&&!compatible(tiles.get(tiles.size()-1))){message.setText("Different dimensions or measurement mode. Clear history before adding.");return;}
        try{
            double px=Double.parseDouble(x.getText().toString()),py=Double.parseDouble(y.getText().toString()),deg=Double.parseDouble(angle.getText().toString());
            if(!GroundPlane.finite(px)||!GroundPlane.finite(py)||!GroundPlane.finite(deg)||Math.abs(px)>2000||Math.abs(py)>2000||Math.abs(deg)>360)throw new IllegalArgumentException();
            if(tiles.size()==MAX_TILES)tiles.remove(0);
            tiles.add(new Tile(bev,new RigidMotion.Pose(px,py,deg),spec.measured));showHistory=true;
            message.setText("Offline history only • "+tiles.size()+"/"+MAX_TILES+" tiles • not current surroundings.");refresh();
        }catch(Exception e){message.setText("Offsets: X/Y within ±2000 pixels, yaw within ±360°.");}
    }
    private static Bitmap demoBitmap(int[] values){
        int[] colors=new int[values.length];for(int i=0;i<colors.length;i++)colors[i]=Color.rgb(values[i],values[i],values[i]);
        Bitmap small=Bitmap.createBitmap(colors,96,96,Bitmap.Config.ARGB_8888);
        Bitmap big=Bitmap.createScaledBitmap(small,384,384,false);small.recycle();return big;
    }
    private void demo(){
        int[] ref=RigidMotion.texture(96,96);Bitmap before=demoBitmap(ref);
        Bitmap after=demoBitmap(RigidMotion.syntheticView(ref,96,96,new RigidMotion.Pose(6,-4,6)));
        tiles.clear();tiles.add(new Tile(before,new RigidMotion.Pose(0,0,0),false));photo=after;bev=after;corners=0;spec=GroundPlane.output(0,0);
        x.setText("0");y.setText("0");angle.setText("0");widthM.setText("0");depthM.setText("0");showHistory=false;
        message.setText("SYNTHETIC reference pair • expected pose +24 px, −16 px, +6°. Press Match pose.");refresh();
    }
    private Bitmap decode(Uri uri) throws IOException{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Invalid image");
        int n=1;while(Math.max(o.outWidth,o.outHeight)/n>MAX_PHOTO)n*=2;
        o.inJustDecodeBounds=false;o.inSampleSize=n;
        try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException("Decode failed");return b;}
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
        if(photo==null||corners!=4)return;
        ArrayList<Uri> selected=new ArrayList<>();
        if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount()&&i<=MAX_TILES;i++){
            Uri uri=data.getClipData().getItemAt(i).getUri();if(uri!=null)selected.add(uri);
        }}else if(data.getData()!=null)selected.add(data.getData());
        if(selected.size()<2||selected.size()>MAX_TILES){message.setText("Select 2–12 images with chronological filenames (001, 002…).");return;}
        GroundPlane.Size target;
        try{target=size();}catch(Exception e){message.setText("Invalid dimensions.");return;}
        final float[] normalized=points.clone();
        for(int i=0;i<8;i++)normalized[i]/=i%2==0?photo.getWidth():photo.getHeight();
        final double aspect=(double)photo.getWidth()/photo.getHeight();
        setBusy(true,"Stitching new offline sequence by filename…");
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
            for(NamedImage item:ordered){
                if(Thread.currentThread().isInterrupted())return;
                Bitmap full=null,warped=null;
                try{
                    full=decode(item.uri);
                    if(Math.abs(((double)full.getWidth()/full.getHeight())/aspect-1)>0.01){result="Stopped: different image aspect ratio.";break;}
                    float[] q=normalized.clone();for(int i=0;i<8;i++)q[i]*=i%2==0?full.getWidth():full.getHeight();
                    warped=warpBitmap(full,q,target);
                    if(warped==null){result="Stopped: invalid ground transform.";break;}
                    RigidMotion.Pose pose=new RigidMotion.Pose(0,0,0);
                    if(!accepted.isEmpty()){
                        Tile prior=accepted.get(accepted.size()-1);MotionQuality.Result m=matchBitmaps(prior.image,warped);
                        if(m==null){result="Stopped at an uncertain match; remaining frames not placed.";break;}
                        pose=prior.pose.compose(new RigidMotion.Pose(m.pose.x*4,m.pose.y*4,m.pose.yaw));
                        if(Math.abs(pose.x)>2000||Math.abs(pose.y)>2000){result="Stopped: mosaic bounds reached.";break;}
                    }
                    accepted.add(new Tile(warped,pose,target.measured));warped=null;
                }catch(Exception e){result="Stopped: image or matching error ("+e.getClass().getSimpleName()+").";break;}
                finally{if(full!=null)full.recycle();if(warped!=null)warped.recycle();}
            }
            final String summary=result;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(accepted.isEmpty()){setBusy(false,summary+" Prior history preserved.");return;}
                tiles.clear();tiles.addAll(accepted);spec=target;bev=accepted.get(accepted.size()-1).image;showHistory=true;
                RigidMotion.Pose pose=accepted.get(accepted.size()-1).pose;
                x.setText(String.format(Locale.US,"%.1f",pose.x));y.setText(String.format(Locale.US,"%.1f",pose.y));angle.setText(String.format(Locale.US,"%.1f",pose.yaw));
                setBusy(false,summary+" "+accepted.size()+"/"+ordered.size()+" placed • HISTORY ONLY.");
            });
        });
    }
    @Override protected void onActivityResult(int request,int response,Intent data){
        super.onActivityResult(request,response,data);
        if(response!=RESULT_OK||data==null||busy)return;
        if(request==4){stitch(data);return;}
        if(data.getData()==null)return;
        Uri uri=data.getData();
        if(request==1){
            setBusy(true,"Decoding upright source photo…");
            worker.execute(()->{
                Bitmap b=null;
                try{b=decode(uri);}catch(Exception ignored){}
                Bitmap loaded=b;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;
                    if(loaded==null){setBusy(false,"Photo could not be decoded.");return;}
                    photo=loaded;corners=0;bev=null;spec=null;showHistory=false;setBusy(false,"Select corners TL → TR → BR → BL, or load a profile.");
                });
            });
        }else if((request==2&&bev!=null)||(request==3&&!tiles.isEmpty())){
            Bitmap image;
            if(request==3){image=Bitmap.createBitmap(960,960,Bitmap.Config.ARGB_8888);drawHistory(new Canvas(image),960,960,true);}
            else{image=Bitmap.createBitmap(Math.max(320,bev.getWidth()),bev.getHeight()+32,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(image);c.drawColor(0xff101c26);c.drawBitmap(bev,(image.getWidth()-bev.getWidth())/2f,0,null);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.WHITE);p.setTextSize(16);c.drawText("OFFLINE WARP • NOT LIVE",4,bev.getHeight()+21,p);}
            setBusy(true,"Saving offline image…");
            worker.execute(()->{boolean ok=false;try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){ok=out!=null&&image.compress(Bitmap.CompressFormat.PNG,100,out);}catch(Exception ignored){}
                image.recycle();boolean success=ok;runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())setBusy(false,success?"Offline PNG saved.":"PNG save failed.");});
            });
        }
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
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(e.getAction()==MotionEvent.ACTION_UP&&!busy&&photo!=null&&corners<4&&rect.contains(e.getX(),e.getY())){
                points[2*corners]=(e.getX()-rect.left)*photo.getWidth()/rect.width();points[2*corners+1]=(e.getY()-rect.top)*photo.getHeight()/rect.height();
                corners++;bev=null;spec=null;showHistory=false;message.setText("Selected "+corners+"/4 • TL → TR → BR → BL");refresh();performClick();
            }return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
    private final Paint mapPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF tileRect=new RectF();
    private void grid(Canvas c,int w,int h){
        c.drawColor(0xff101c26);mapPaint.setColor(0xff25384a);mapPaint.setStrokeWidth(1);
        for(int a=0;a<w;a+=32)c.drawLine(a,0,a,h,mapPaint);for(int a=0;a<h;a+=32)c.drawLine(0,a,w,a,mapPaint);
    }
    private void drawHistory(Canvas c,int w,int h,boolean export){
        grid(c,w,h);if(tiles.isEmpty())return;
        float radius=1;for(Tile t:tiles)radius=(float)Math.max(radius,Math.max(Math.abs(t.pose.x),Math.abs(t.pose.y))+Math.hypot(t.image.getWidth(),t.image.getHeight())/2+24);
        float scale=Math.min(w,h)/(2*radius);if(scale<=0)return;
        c.save();c.translate(w/2f,h/2f);c.scale(scale,scale);
        for(int i=0;i<tiles.size();i++){
            Tile t=tiles.get(i);boolean latest=i==tiles.size()-1;
            float tw=t.image.getWidth()/2f,th=t.image.getHeight()/2f;tileRect.set(-tw,-th,tw,th);
            c.save();c.translate((float)t.pose.x,(float)t.pose.y);c.rotate((float)t.pose.yaw);
            mapPaint.setAlpha(latest?255:Math.max(45,150-(tiles.size()-1-i)*10));c.drawBitmap(t.image,null,tileRect,mapPaint);
            mapPaint.setColor(latest?0xff00ebbc:0xffffb900);mapPaint.setStyle(Paint.Style.STROKE);mapPaint.setStrokeWidth(2/scale);c.drawRect(tileRect,mapPaint);mapPaint.setStyle(Paint.Style.FILL);c.restore();
        }
        c.restore();mapPaint.setColor(0xfff7d58a);mapPaint.setTextSize(export?26:dp(16));c.drawText("HISTORY ONLY • NOT LIVE",8,export?33:dp(20),mapPaint);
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
