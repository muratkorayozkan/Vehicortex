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
import org.json.JSONObject;

/** Offline still-image experiment. This Activity never opens a camera. */
public class LensLab extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final double[] clicks=new double[LensModel.LINES*6];
    private final ArrayList<Button> buttons=new ArrayList<>();
    private Bitmap original,corrected;
    private boolean busy,synthetic,showCorrected;
    private int count;
    private LensModel.Fit fit;
    private String pendingProfile;
    private TextView status,guide,metrics;
    private GridView image;
    private Button solve,undo,reset,toggle,export,saveProfile,loadProfile;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=vertical();root.setPadding(dp(8),dp(4),dp(8),dp(4));
        TextView title=new TextView(this);title.setText("OFFLINE LENS LAB • Experimental radial model");title.setTextColor(0xffffbf64);root.addView(title);
        LinearLayout controls=vertical();ScrollView scroll=new ScrollView(this);scroll.addView(controls);
        LinearLayout row=row(controls);
        button(row,"Open grid photo",v->pick());button(row,"Demo grid",v->demo());
        guide=new TextView(this);guide.setTextColor(0xff8dd8d0);controls.addView(guide);
        TextView instruction=new TextView(this);instruction.setText("Tap end, middle, end on six long straight checkerboard lines. First 4 fit; last 2 check. Use rows and columns away from center in both groups. Use an upright, flat grid covering the image.");controls.addView(instruction);
        row=row(controls);undo=button(row,"Undo point",v->{if(count>0){count--;invalidateFit();refresh();}});reset=button(row,"Reset points",v->{count=0;invalidateFit();refresh();});
        row=row(controls);solve=button(row,"Fit & correct",v->solve());toggle=button(row,"Original / corrected",v->{showCorrected=!showCorrected;refresh();});
        metrics=new TextView(this);controls.addView(metrics);
        row=row(controls);saveProfile=button(row,"Save lens",v->saveProfile());loadProfile=button(row,"Load lens",v->loadProfile());
        row=row(controls);button(row,"Lens profile files",v->profileFiles());
        row=row(controls);export=button(row,"Save corrected PNG",v->chooseImageExport());
        TextView limitation=new TextView(this);limitation.setText("Centered one-coefficient model, not full intrinsics or distance calibration. Validation uses held-out lines on this photo, not an independent camera measurement. Keep the original image.");limitation.setTextColor(0xffa8bbc8);controls.addView(limitation);
        status=new TextView(this);status.setText("Open an upright checkerboard photo or try the generated demo.");controls.addView(status);
        image=new GridView();
        boolean wide=getResources().getConfiguration().screenWidthDp>=getResources().getConfiguration().screenHeightDp;
        LinearLayout body=new LinearLayout(this);body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(wide){body.addView(scroll,new LinearLayout.LayoutParams(0,-1,2));body.addView(image,new LinearLayout.LayoutParams(0,-1,3));}
        else{body.addView(image,new LinearLayout.LayoutParams(-1,0,3));body.addView(scroll,new LinearLayout.LayoutParams(-1,0,2));}
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);refresh();
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(LinearLayout parent){LinearLayout r=new LinearLayout(this);parent.addView(r);return r;}
    private Button button(LinearLayout row,String label,View.OnClickListener action){
        Button b=new Button(this);b.setAllCaps(false);b.setTextSize(12);b.setText(label);b.setOnClickListener(action);
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));buttons.add(b);return b;
    }
    private void invalidateFit(){
        fit=null;showCorrected=false;if(corrected!=null){corrected.recycle();corrected=null;}
    }
    private void refresh(){
        for(Button b:buttons)b.setEnabled(!busy);
        undo.setEnabled(!busy&&count>0);reset.setEnabled(!busy&&original!=null);
        solve.setEnabled(!busy&&original!=null&&count==LensModel.LINES*3);
        toggle.setEnabled(!busy&&corrected!=null);export.setEnabled(!busy&&corrected!=null);
        saveProfile.setEnabled(!busy&&!synthetic&&count==LensModel.LINES*3&&fit!=null&&fit.accepted()&&corrected!=null);
        loadProfile.setEnabled(!busy&&original!=null&&!synthetic);
        String step=count==LensModel.LINES*3?"18/18 marked • Fit & correct":String.format(Locale.US,"Line %d/6 • %s • %s",count/3+1,count/3<4?"FIT":"HOLDOUT",new String[]{"first end","middle","last end"}[count%3]);
        guide.setText((synthetic?"SYNTHETIC GRID • ":"")+(showCorrected?"CORRECTED • ":step));
        if(fit==null)metrics.setText("No estimated lens model.");
        else{
            double r=LensModel.radius(original.getWidth(),original.getHeight());
            metrics.setText(String.format(Locale.US,"k = %.4f • crop %.3f\nFit RMS %.2f → %.2f px\nHoldout RMS %.2f → %.2f px\n%s",fit.k,LensModel.crop(fit.k),
                    fit.trainBefore*r,fit.trainAfter*r,fit.testBefore*r,fit.testAfter*r,fit.accepted()?"Line check accepted (not physical calibration)":fit.reason));
        }
        image.invalidate();
    }
    private void setBusy(boolean value,String text){busy=value;status.setText(text);refresh();}
    private void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");
        try{startActivityForResult(i,1);}catch(Exception e){status.setText("Image picker unavailable.");}
    }
    private Bitmap decode(Uri uri)throws IOException{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<2||o.outHeight<2)throw new IOException("Invalid image");
        int n=1;while(Math.max(o.outWidth,o.outHeight)/(double)n>LensModel.MAX_SIDE)n*=2;
        o.inSampleSize=n;o.inJustDecodeBounds=false;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            Bitmap b=BitmapFactory.decodeStream(in,null,o);
            if(b==null||b.getWidth()<2||b.getHeight()<2||Math.max(b.getWidth(),b.getHeight())>LensModel.MAX_SIDE){
                if(b!=null)b.recycle();throw new IOException("Invalid dimensions");
            }return b;
        }
    }
    private void install(Bitmap b,boolean demo){
        invalidateFit();if(original!=null)original.recycle();
        original=b;synthetic=demo;count=0;
    }
    private void demo(){
        setBusy(true,"Generating distorted checkerboard with known k = -0.22…");
        worker.execute(()->{
            int w=800,h=600;double r=LensModel.radius(w,h);int[] pixels=new int[w*h];
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                double u=(x-(w-1)/2.0)/r,v=(y-(h-1)/2.0)/r,s=1/(1-0.22*(u*u+v*v));
                int a=(int)Math.floor(u*s/0.1),b=(int)Math.floor(v*s/0.1);
                pixels[y*w+x]=((a+b)&1)==0?0xffe3e8e9:0xff25313b;
            }
            Bitmap grid=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
            runOnUiThread(()->{if(isFinishing()||isDestroyed()){grid.recycle();return;}
                install(grid,true);double[] p=LensModel.demoPoints(w,h,-0.22);System.arraycopy(p,0,clicks,0,p.length);count=LensModel.LINES*3;
                setBusy(false,"Synthetic lines premarked. Fit & correct to verify the known model.");
            });
        });
    }
    private Bitmap rectify(Bitmap b,double k){
        int w=b.getWidth(),h=b.getHeight();int[] pixels=new int[w*h];b.getPixels(pixels,0,w,0,0,w,h);
        return Bitmap.createBitmap(LensModel.rectify(pixels,w,h,k),w,h,Bitmap.Config.ARGB_8888);
    }
    private void solve(){
        if(original==null||count!=LensModel.LINES*3)return;
        invalidateFit();Bitmap b=original;double[] p=clicks.clone();setBusy(true,"Estimating lens model and checking held-out lines…");
        worker.execute(()->{
            long start=System.nanoTime();LensModel.Fit candidate=LensModel.fit(p,b.getWidth(),b.getHeight());double fitMs=(System.nanoTime()-start)/1e6;Bitmap output=null;
            start=System.nanoTime();
            if(candidate.accepted())try{output=rectify(b,candidate.k);}catch(RuntimeException ignored){}
            final Bitmap result=output;double remapMs=(System.nanoTime()-start)/1e6;
            runOnUiThread(()->{if(isDestroyed()||isFinishing()){if(result!=null)result.recycle();return;}
                fit=candidate;corrected=result;showCorrected=result!=null;
                setBusy(false,result!=null?String.format(Locale.US,"Fit %.1f ms • remap %.1f ms • experimental correction.",fitMs,remapMs):candidate.accepted()?"Remapping failed; no corrected export.":candidate.reason);
            });
        });
    }
    private SharedPreferences prefs(){return getSharedPreferences("offline_lens_v1",MODE_PRIVATE);}
    private VisionProfile.Lens savedLens()throws Exception{
        String text=prefs().getString("profile","");
        if(!text.startsWith("{"))return VisionProfile.lens(text);
        JSONObject j=new JSONObject(text);if(j.getInt("schema")!=1)throw new IllegalArgumentException("Invalid lens schema");
        return new VisionProfile.Lens(j.getDouble("k"),j.getDouble("aspect"),j.getDouble("fit_before"),j.getDouble("fit_after"),j.getDouble("hold_before"),j.getDouble("hold_after"));
    }
    private void saveProfile(){
        if(synthetic||fit==null||!fit.accepted()||corrected==null)return;
        try{
            VisionProfile.Lens profile=new VisionProfile.Lens(fit.k,(double)original.getWidth()/original.getHeight(),fit.trainBefore,fit.trainAfter,fit.testBefore,fit.testAfter);
            new AlertDialog.Builder(this).setTitle("Save local lens profile?").setMessage("Replaces the saved lens profile. Reuse only with identical camera, crop and orientation.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{prefs().edit().putString("profile",profile.encode()).apply();status.setText("Local lens profile saved.");}).show();
        }catch(Exception e){status.setText("Profile save failed.");}
    }
    private void loadProfile(){
        if(original==null||synthetic)return;
        try{
            VisionProfile.Lens profile=savedLens();if(!profile.compatible(original.getWidth(),original.getHeight()))throw new IllegalArgumentException();
            new AlertDialog.Builder(this).setTitle("Same camera and crop?").setMessage("Only reuse this experimental profile with identical lens, image crop and orientation. Aspect ratio alone does not establish compatibility.")
                .setNegativeButton("Cancel",null).setPositiveButton("Apply",(dialog,which)->applySaved(profile.k)).show();
        }catch(Exception e){status.setText("No compatible local lens profile.");}
    }
    private void profileFiles(){
        String[] options=android.os.Build.VERSION.SDK_INT>=29?new String[]{"Import lens profile","Export saved lens profile","Export to Downloads"}:new String[]{"Import lens profile","Export saved lens profile"};
        new AlertDialog.Builder(this).setTitle("Lens profile files").setItems(options,(d,w)->{
            if(w==0){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");try{startActivityForResult(i,3);}catch(Exception e){status.setText("Document picker unavailable.");}}
            else try{String text=savedLens().encode();if(w==2)ReportFiles.downloads(this,"Vehicortex-lens-profile",".txt","text/plain",text);
                else{pendingProfile=text;ReportFiles.choose(this,4,"Vehicortex-lens-profile.txt","text/plain");}}
            catch(Exception e){status.setText("Save a valid lens profile before exporting.");}
        }).show();
    }
    private void importProfile(Uri uri){
        setBusy(true,"Reading lens profile…");worker.execute(()->{
            VisionProfile.Lens value=null;try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in!=null)value=VisionProfile.lens(VisionProfile.read(new InputStreamReader(in,StandardCharsets.UTF_8)));
            }catch(Exception ignored){}
            VisionProfile.Lens imported=value;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;
                setBusy(false,imported==null?"Invalid or incompatible lens profile. Existing settings preserved.":"Lens profile file parsed; review before replacing saved settings.");
                if(imported!=null)new AlertDialog.Builder(this).setTitle("Import experimental lens profile?").setMessage("Replace the saved lens profile? File values are checked, not independently calibrated. The image will not change until you explicitly load the profile.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Import",(d,w)->{prefs().edit().putString("profile",imported.encode()).apply();status.setText("Lens profile imported. Load on a matching real photo to apply.");}).show();
            });
        });
    }
    private void applySaved(double k){
        invalidateFit();count=0;Bitmap b=original;setBusy(true,"Applying saved experimental lens profile…");
        worker.execute(()->{
            Bitmap out=null;try{out=rectify(b,k);}catch(RuntimeException ignored){}
            Bitmap result=out;runOnUiThread(()->{if(isDestroyed()||isFinishing()){if(result!=null)result.recycle();return;}
                corrected=result;showCorrected=result!=null;setBusy(false,result==null?"Remapping failed.":String.format(Locale.US,"Saved k %.4f • crop %.3f • not validated on this photo.",k,LensModel.crop(k)));
            });
        });
    }
    private void chooseImageExport(){
        if(corrected==null)return;
        if(android.os.Build.VERSION.SDK_INT<29){ReportFiles.choose(this,2,"Vehicortex-lens-offline.png","image/png");return;}
        new AlertDialog.Builder(this).setTitle("Save corrected PNG").setItems(new String[]{"Choose file location","Save to Downloads"},(d,w)->{
            if(w==0)ReportFiles.choose(this,2,"Vehicortex-lens-offline.png","image/png");else exportImage(null);
        }).show();
    }
    private void exportImage(Uri uri){
        Bitmap b=corrected;setBusy(true,"Saving offline corrected PNG…");worker.execute(()->{
            String result;try{if(uri==null)result=ReportFiles.bitmapDownload(this,"Vehicortex-lens-offline",b);
                else try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){result=out!=null&&b.compress(Bitmap.CompressFormat.PNG,100,out)?"PNG saved. Reopen in Vision Lab and reselect ground corners.":"PNG export failed.";}}
            catch(Exception e){result="PNG export failed.";}
            final String outcome=result;runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())setBusy(false,outcome);});
        });
    }
    @Override protected void onActivityResult(int request,int response,Intent data){
        super.onActivityResult(request,response,data);
        if(response!=RESULT_OK||data==null||data.getData()==null||busy){if(request==4)pendingProfile=null;return;}Uri uri=data.getData();
        if(request==3){importProfile(uri);return;}
        if(request==4){if(pendingProfile!=null)ReportFiles.write(this,uri,pendingProfile);else status.setText("Profile export request expired. Retry from Lens profile files.");pendingProfile=null;return;}
        if(request==1){
            setBusy(true,"Decoding upright photo…");worker.execute(()->{
                Bitmap b=null;try{b=decode(uri);}catch(Exception ignored){}
                Bitmap loaded=b;runOnUiThread(()->{if(isDestroyed()||isFinishing()){if(loaded!=null)loaded.recycle();return;}
                    if(loaded!=null)install(loaded,false);setBusy(false,loaded==null?"Photo could not be decoded.":"Mark the first four fit lines, then two holdout lines.");
                });
            });
        }else if(request==2&&corrected!=null)exportImage(uri);
    }
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
    private class GridView extends View{
        final RectF bounds=new RectF();final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        GridView(){super(LensLab.this);setContentDescription("Offline checkerboard calibration image");}
        @Override protected void onDraw(Canvas canvas){
            canvas.drawColor(0xff101c26);Bitmap b=showCorrected&&corrected!=null?corrected:original;
            if(b==null){paint.setColor(Color.WHITE);paint.setTextSize(dp(16));canvas.drawText("Open a checkerboard photo",dp(8),dp(24),paint);return;}
            float scale=Math.min((float)getWidth()/b.getWidth(),(float)getHeight()/b.getHeight());
            if(scale<=0)return;float w=b.getWidth()*scale,h=b.getHeight()*scale;
            bounds.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);paint.setAlpha(255);canvas.drawBitmap(b,null,bounds,paint);
            if(!showCorrected){paint.setStrokeWidth(dp(2));paint.setTextSize(dp(11));
                for(int i=0;i<count;i++){
                    paint.setColor(i/3<LensModel.TRAIN?0xff00ebbc:0xffffc060);
                    float x=bounds.left+(float)clicks[i*2]*scale,y=bounds.top+(float)clicks[i*2+1]*scale;
                    canvas.drawCircle(x,y,dp(4),paint);
                    if(i%3!=0)canvas.drawLine(bounds.left+(float)clicks[(i-1)*2]*scale,bounds.top+(float)clicks[(i-1)*2+1]*scale,x,y,paint);
                    if(i%3==0)canvas.drawText(""+(i/3+1),x+dp(5),y-dp(4),paint);
                }
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            if(event.getAction()==MotionEvent.ACTION_UP&&!busy&&original!=null&&!showCorrected&&count<LensModel.LINES*3&&bounds.contains(event.getX(),event.getY())){
                clicks[2*count]=Math.min(original.getWidth()-1,(event.getX()-bounds.left)*original.getWidth()/bounds.width());
                clicks[2*count+1]=Math.min(original.getHeight()-1,(event.getY()-bounds.top)*original.getHeight()/bounds.height());
                count++;invalidateFit();refresh();performClick();
            }return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
