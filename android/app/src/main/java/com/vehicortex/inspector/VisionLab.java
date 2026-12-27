package com.vehicortex.inspector;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public class VisionLab extends Activity {
    private static final int TILE=384, MAX_TILES=8;
    private Bitmap photo, bev;
    private final float[] points=new float[8];
    private int corners;
    private boolean showHistory;
    private TextView message;
    private PhotoView source;
    private MapView map;
    private EditText x,y,angle;
    private Button open, add, save;
    private final ArrayList<Tile> tiles=new ArrayList<>();

    private static final class Tile {
        final Bitmap image; final float x,y,angle;
        Tile(Bitmap b,float x,float y,float angle){image=b;this.x=x;this.y=y;this.angle=angle;}
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(12,8,12,8);
        message=new TextView(this);message.setText("OFFLINE image lab • no camera access • not a parking aid");l.addView(message);
        LinearLayout row=new LinearLayout(this);l.addView(row);
        open=button(row,"Open photo",v->pick());
        button(row,"Reset points",v->{corners=0;bev=null;refresh();});
        button(row,"Warp 4 corners",v->warp());
        button(row,"Toggle history",v->{showHistory=!showHistory;map.invalidate();});
        save=button(row,"Save BEV PNG",v->{if(bev!=null)ReportFiles.choose(this,2,"Vehicortex-BEV-offline.png","image/png");});save.setEnabled(false);
        LinearLayout pose=new LinearLayout(this);l.addView(pose);
        x=number(pose,"X px","0");y=number(pose,"Y px","0");angle=number(pose,"Yaw °","0");
        add=button(pose,"Add to history",v->add()); add.setEnabled(false);
        button(pose,"Estimate shift",v->estimate());
        button(pose,"Clear history",v->{tiles.clear();map.invalidate();});
        LinearLayout panels=new LinearLayout(this);l.addView(panels,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout left=new LinearLayout(this);left.setOrientation(LinearLayout.VERTICAL);
        TextView label=new TextView(this);label.setText("Source: tap TL → TR → BR → BL");left.addView(label);
        source=new PhotoView();left.addView(source,new LinearLayout.LayoutParams(-1,0,1));
        panels.addView(left,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout right=new LinearLayout(this);right.setOrientation(LinearLayout.VERTICAL);
        TextView legend=new TextView(this);legend.setText("Warp / manual history • dimmed = older image");right.addView(legend);
        map=new MapView();right.addView(map,new LinearLayout.LayoutParams(-1,0,1));
        panels.addView(right,new LinearLayout.LayoutParams(0,-1,1));
        setContentView(l);
    }
    private Button button(LinearLayout l,String title,View.OnClickListener action){
        Button b=new Button(this);b.setText(title);b.setOnClickListener(action);l.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    private EditText number(LinearLayout l,String hint,String value){
        EditText e=new EditText(this);e.setSingleLine();e.setHint(hint);e.setContentDescription(hint);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(value);l.addView(e,new LinearLayout.LayoutParams(0,-2,1));return e;
    }
    private void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");
        try{startActivityForResult(i,1);}catch(Exception e){message.setText("Image picker unavailable");}
    }
    private void refresh(){
        save.setEnabled(bev!=null);add.setEnabled(bev!=null);
        source.invalidate();map.invalidate();
    }
    private void warp(){
        if(photo==null||corners!=4){message.setText("Select all four corners in clockwise order.");return;}
        if(!VisionMath.clockwiseConvex(points)){message.setText("Invalid quadrilateral: use four distinct clockwise corners.");return;}
        Matrix m=new Matrix();float[] dst={0,0,TILE,0,TILE,TILE,0,TILE};
        if(!m.setPolyToPoly(points,0,dst,0,4)){message.setText("Perspective transform failed.");return;}
        Bitmap b=Bitmap.createBitmap(TILE,TILE,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(Color.BLACK);c.drawBitmap(photo,m,new Paint(Paint.FILTER_BITMAP_FLAG));
        bev=b;showHistory=false;message.setText("Offline perspective warp • NOT metric-calibrated. Pose offsets are manual tile pixels.");refresh();
    }
    private static int[] luma(Bitmap image){
        Bitmap scaled=Bitmap.createScaledBitmap(image,96,96,true);
        int[] pixels=new int[96*96];scaled.getPixels(pixels,0,96,0,0,96,96);
        for(int i=0;i<pixels.length;i++){int v=pixels[i];pixels[i]=(77*Color.red(v)+150*Color.green(v)+29*Color.blue(v))>>8;}
        if(scaled!=image)scaled.recycle();
        return pixels;
    }
    private void estimate(){
        if(bev==null||tiles.isEmpty()){message.setText("Warp a new photo after adding a reference tile to history.");return;}
        Tile prior=tiles.get(tiles.size()-1);
        if(Math.abs(prior.angle)>0.01f){message.setText("Translation estimate requires reference yaw = 0°.");return;}
        VisionMath.Shift shift=VisionMath.estimate(luma(prior.image),luma(bev),96,96,12);
        if(shift==null){message.setText("No reliable translation candidate. Rotate/position manually.");return;}
        x.setText(String.valueOf(prior.x+shift.dx*4));y.setText(String.valueOf(prior.y+shift.dy*4));angle.setText("0");
        message.setText("Estimated pixel shift only; review and adjust before adding. No vehicle motion inferred.");
    }
    private void add(){
        if(bev==null)return;
        try{
            float px=Float.parseFloat(x.getText().toString()),py=Float.parseFloat(y.getText().toString()),deg=Float.parseFloat(angle.getText().toString());
            if(Float.isNaN(px)||Float.isInfinite(px)||Float.isNaN(py)||Float.isInfinite(py)||Float.isNaN(deg)||Float.isInfinite(deg)||Math.abs(px)>2000||Math.abs(py)>2000||Math.abs(deg)>360)throw new IllegalArgumentException();
            if(tiles.size()==MAX_TILES)tiles.remove(0);
            tiles.add(new Tile(bev,px,py,deg));showHistory=true;message.setText("Offline history: "+tiles.size()+" tiles • tile pose is a manual/estimated pixel offset");map.invalidate();
        }catch(Exception e){message.setText("Enter X/Y offsets within ±2000 pixels and yaw within ±360°.");}
    }
    @Override protected void onActivityResult(int request,int response,Intent data){
        super.onActivityResult(request,response,data);
        if(response!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(request==1){
            open.setEnabled(false);message.setText("Loading photo…");
            new Thread(()->{
                Bitmap b=null;
                try{
                    BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
                    try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
                    if(o.outWidth<=0||o.outHeight<=0)throw new IOException();
                    int n=1;while(Math.max(o.outWidth,o.outHeight)/n>1600)n*=2;
                    o.inJustDecodeBounds=false;o.inSampleSize=n;
                    try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}
                }catch(Exception ignored){}
                Bitmap loaded=b;
                runOnUiThread(()->{if(isFinishing()||isDestroyed())return;open.setEnabled(true);
                    if(loaded==null){message.setText("Photo could not be decoded.");return;}
                    photo=loaded;corners=0;bev=null;showHistory=false;message.setText("Tap ground plane corners: TL → TR → BR → BL. Use an upright image.");refresh();
                });
            },"offline-image-load").start();
        }else if(request==2&&bev!=null){
            Bitmap image=bev;
            new Thread(()->{boolean ok=false;try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){ok=out!=null&&image.compress(Bitmap.CompressFormat.PNG,100,out);}catch(Exception ignored){}
                boolean result=ok;runOnUiThread(()->{if(!isDestroyed())message.setText(result?"Offline BEV PNG saved (not metric calibrated).":"PNG save failed.");});
            },"offline-image-save").start();
        }
    }
    private class PhotoView extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final RectF rect=new RectF();
        PhotoView(){super(VisionLab.this);}
        @Override protected void onDraw(Canvas c){
            c.drawColor(0xff101c26);if(photo==null){p.setColor(Color.WHITE);p.setTextSize(24);c.drawText("Open a photo",12,36,p);return;}
            float scale=Math.min((float)getWidth()/photo.getWidth(),(float)getHeight()/photo.getHeight());
            float w=photo.getWidth()*scale,h=photo.getHeight()*scale;rect.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            p.setAlpha(255);c.drawBitmap(photo,null,rect,p);
            p.setColor(0xff00ebbc);p.setStrokeWidth(3);p.setTextSize(24);
            for(int i=0;i<corners;i++){
                float a=rect.left+points[2*i]*scale,b=rect.top+points[2*i+1]*scale;
                c.drawCircle(a,b,6,p);c.drawText(String.valueOf(i+1),a+8,b-8,p);
                if(i>0)c.drawLine(rect.left+points[2*i-2]*scale,rect.top+points[2*i-1]*scale,a,b,p);
                if(i==3)c.drawLine(a,b,rect.left+points[0]*scale,rect.top+points[1]*scale,p);
            }
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            if(e.getAction()==MotionEvent.ACTION_UP&&photo!=null&&corners<4&&rect.contains(e.getX(),e.getY())){
                points[2*corners]=(e.getX()-rect.left)*photo.getWidth()/rect.width();points[2*corners+1]=(e.getY()-rect.top)*photo.getHeight()/rect.height();
                corners++;bev=null;message.setText("Selected "+corners+"/4 • TL → TR → BR → BL");refresh();performClick();return true;
            }return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
    private class MapView extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        MapView(){super(VisionLab.this);}
        @Override protected void onDraw(Canvas c){
            c.drawColor(0xff101c26);
            p.setColor(0xff25384a);p.setStrokeWidth(1);
            for(int a=0;a<getWidth();a+=32)c.drawLine(a,0,a,getHeight(),p);
            for(int a=0;a<getHeight();a+=32)c.drawLine(0,a,getWidth(),a,p);
            if(!showHistory||tiles.isEmpty()){
                if(bev!=null){float s=Math.min(getWidth(),getHeight());p.setAlpha(255);c.drawBitmap(bev,null,new RectF((getWidth()-s)/2,(getHeight()-s)/2,(getWidth()+s)/2,(getHeight()+s)/2),p);}
                return;
            }
            float radius=TILE;for(Tile t:tiles)radius=Math.max(radius,Math.max(Math.abs(t.x),Math.abs(t.y))+TILE);
            float scale=Math.min(getWidth(),getHeight())/(2*radius);
            c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
            for(int i=0;i<tiles.size();i++){
                Tile t=tiles.get(i);boolean newest=i==tiles.size()-1;
                c.save();c.translate(t.x,t.y);c.rotate(t.angle);p.setAlpha(newest?255:115);
                RectF r=new RectF(-TILE/2f,-TILE/2f,TILE/2f,TILE/2f);c.drawBitmap(t.image,null,r,p);
                p.setColor(newest?0xff00ebbc:0xffffb900);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4/scale);c.drawRect(r,p);p.setStyle(Paint.Style.FILL);c.restore();
            }
            c.restore();
            p.setColor(Color.WHITE);p.setTextSize(18);c.drawText("HISTORY ONLY • manual pose",8,24,p);
        }
    }
}
