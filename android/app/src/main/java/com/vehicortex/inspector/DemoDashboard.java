package com.vehicortex.inspector;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.*;
import android.view.View;
import android.widget.*;

public class DemoDashboard extends Activity {
    private TextView values;
    private SeekBar speed, rpm, steer;
    private Guidance view;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(16,12,16,12);
        TextView title=new TextView(this);title.setText("SIMULATION • no live vehicle data • not for driving");title.setTextSize(22);title.setTextColor(0xffffbd53);l.addView(title);
        values=new TextView(this);values.setTextSize(26);l.addView(values);
        speed=slider(l,"Simulated speed",120,0);rpm=slider(l,"Simulated engine RPM",5000,800);steer=slider(l,"Simulated front-wheel angle",70,35);
        view=new Guidance();l.addView(view,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);update();
    }
    private SeekBar slider(LinearLayout l,String caption,int max,int progress){
        TextView t=new TextView(this);t.setText(caption);l.addView(t);SeekBar bar=new SeekBar(this);bar.setMax(max);bar.setProgress(progress);l.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int p,boolean u){update();}});return bar;
    }
    private void update(){
        if(speed==null||rpm==null||steer==null||view==null)return;
        values.setText(speed.getProgress()+" km/h      "+rpm.getProgress()+" rpm      "+(steer.getProgress()-35)+"°");
        view.invalidate();
    }
    private class Guidance extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Guidance(){super(DemoDashboard.this);}
        @Override protected void onDraw(Canvas c){
            c.drawColor(0xff101c26);
            float ox=getWidth()/2f,oy=getHeight()-12f,scale=Math.min(getWidth()/10f,getHeight()/7f);
            if(scale<=0)return;
            // Bicycle model; illustrative 2.65 m wheelbase / 1.8 m body only.
            double k=Math.tan(Math.toRadians(steer.getProgress()-35))/2.65;
            p.setColor(0xff00dcb8);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
            for(double offset:new double[]{-0.9,0.9}){
                Path path=new Path();
                for(int i=0;i<=60;i++){
                    double length=i/10.0,heading=k*length;
                    double cx=Math.abs(k)<1e-8?0:(1-Math.cos(heading))/k;
                    double cy=Math.abs(k)<1e-8?length:Math.sin(heading)/k;
                    float x=(float)(ox+(cx+offset*Math.cos(heading))*scale);
                    float y=(float)(oy-(cy-offset*Math.sin(heading))*scale);
                    if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
                }c.drawPath(path,p);
            }
            p.setStyle(Paint.Style.FILL);p.setColor(0xfff0c575);p.setTextSize(20);c.drawText("Illustrative steering geometry • not calibrated",8,24,p);
        }
    }
}
