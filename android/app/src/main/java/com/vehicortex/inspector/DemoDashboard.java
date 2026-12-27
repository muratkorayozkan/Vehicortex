package com.vehicortex.inspector;

import android.app.Activity;
import android.os.*;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.Locale;

public class DemoDashboard extends Activity {
    private TextView speedValue,rpmValue,steerValue,status;
    private SeekBar speed,rpm,steer,wheelbase,width,overhang;
    private CheckBox reverse;
    private Guidance view;
    private Button play;
    private boolean playing;
    private int phase;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){
        if(!playing||isFinishing()||isDestroyed())return;
        phase=(phase+1)%80;
        reverse.setChecked(phase<50);
        speed.setProgress(phase<50?Math.min(6,phase/4):Math.min(35,(phase-50)*2));
        rpm.setProgress(phase<50?800+speed.getProgress()*55:1200+speed.getProgress()*38);
        steer.setProgress(35+(int)Math.round(26*Math.sin(phase*0.15)));
        update();handler.postDelayed(this,180);
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(14),dp(8),dp(14),dp(8));
        TextView title=new TextView(this);title.setText("SIMULATION • no vehicle connection • not for driving");title.setTextSize(18);title.setTextColor(0xffffbf64);root.addView(title);
        LinearLayout stats=new LinearLayout(this);root.addView(stats);
        speedValue=stat(stats,"SPEED","km/h");rpmValue=stat(stats,"ENGINE","rpm");steerValue=stat(stats,"FRONT-WHEEL ANGLE","°");
        LinearLayout body=new LinearLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout settings=new LinearLayout(this);settings.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll=new ScrollView(this);scroll.addView(settings);body.addView(scroll,new LinearLayout.LayoutParams(0,-1,2));
        LinearLayout buttons=new LinearLayout(this);settings.addView(buttons);
        play=new Button(this);play.setText("Play scenario");buttons.addView(play,new LinearLayout.LayoutParams(0,-2,1));play.setOnClickListener(v->{if(playing)stop();else{playing=true;phase=0;play.setText("Pause");handler.post(tick);}});
        Button reset=new Button(this);reset.setText("Reset");buttons.addView(reset,new LinearLayout.LayoutParams(0,-2,1));reset.setOnClickListener(v->{stop();speed.setProgress(0);rpm.setProgress(800);steer.setProgress(35);reverse.setChecked(true);wheelbase.setProgress(165);width.setProgress(80);overhang.setProgress(80);update();});
        reverse=new CheckBox(this);reverse.setText("Simulated reverse gear");reverse.setChecked(true);reverse.setOnCheckedChangeListener((v,c)->update());settings.addView(reverse);
        speed=slider(settings,"Speed (km/h)",120,0);rpm=slider(settings,"Engine RPM",5000,800);steer=slider(settings,"Front-wheel angle (±35°)",70,35);
        wheelbase=slider(settings,"Illustrative wheelbase (1–4 m)",300,165);
        width=slider(settings,"Illustrative body width (1–3 m)",200,80);
        overhang=slider(settings,"Illustrative rear overhang (0–2 m)",200,80);
        LinearLayout visual=new LinearLayout(this);visual.setOrientation(LinearLayout.VERTICAL);body.addView(visual,new LinearLayout.LayoutParams(0,-1,3));
        status=new TextView(this);status.setTextColor(0xff8dd8d0);visual.addView(status);
        view=new Guidance();visual.addView(view,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);update();
    }
    private int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    private TextView stat(LinearLayout parent,String label,String unit){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(12),dp(8),dp(12),dp(8));box.setBackgroundColor(0xff142433);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(5),dp(3),dp(5));parent.addView(box,lp);
        TextView t=new TextView(this);t.setText(label);t.setTextColor(0xff91a8ba);box.addView(t);
        TextView value=new TextView(this);value.setTextSize(30);value.setTextColor(0xffe5f5f6);value.setContentDescription(label+" "+unit);box.addView(value);return value;
    }
    private SeekBar slider(LinearLayout l,String caption,int max,int progress){
        TextView t=new TextView(this);t.setText(caption);l.addView(t);SeekBar bar=new SeekBar(this);bar.setMax(max);bar.setProgress(progress);l.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){if(playing)stop();}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int p,boolean u){update();}});return bar;
    }
    private double wheelbaseM(){return 1+wheelbase.getProgress()/100.0;}
    private double bodyWidthM(){return 1+width.getProgress()/100.0;}
    private double overhangM(){return overhang.getProgress()/100.0;}
    private void stop(){playing=false;handler.removeCallbacks(tick);if(play!=null)play.setText("Play scenario");}
    @Override protected void onPause(){stop();super.onPause();}
    private void update(){
        if(speed==null||rpm==null||steer==null||view==null)return;
        speedValue.setText(speed.getProgress()+" km/h");rpmValue.setText(rpm.getProgress()+" rpm");steerValue.setText((steer.getProgress()-35)+"°");
        status.setText(String.format(Locale.US,"%s • WB %.2f m • width %.2f m • overhang %.2f m",reverse.isChecked()?"R":"D",wheelbaseM(),bodyWidthM(),overhangM()));
        view.invalidate();
    }
    private class Guidance extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Path path=new Path();final RectF body=new RectF();
        Guidance(){super(DemoDashboard.this);}
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();c.drawColor(0xff101c26);float scale=Math.min(w/10f,h/10f);
            if(scale<=0)return;boolean r=reverse.isChecked();float ox=w/2f,oy=r?h*0.34f:h*0.78f;
            p.setColor(0xff25384a);p.setStrokeWidth(1);
            for(float xx=ox%scale;xx<w;xx+=scale)c.drawLine(xx,0,xx,h,p);
            for(float yy=oy%scale;yy<h;yy+=scale)c.drawLine(0,yy,w,yy,p);
            double wheel=steer.getProgress()-35,half=bodyWidthM()/2;
            if(speed.getProgress()<=10){
                // The rear axle is the origin. Reverse paths follow negative travel distance.
                double rear=r?overhangM():0;
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));
                for(double offset:new double[]{-half,half}){
                    path.reset();
                    for(int i=0;i<=60;i++){
                        ParkingGeometry.Point pt=ParkingGeometry.path(wheelbaseM(),wheel,(r?-1:1)*i/10.0,offset,rear);
                        float px=(float)(ox+pt.x*scale),py=(float)(oy-pt.y*scale);
                        if(i==0)path.moveTo(px,py);else path.lineTo(px,py);
                    }
                    p.setColor(0xff00dbb6);c.drawPath(path,p);
                }
                p.setStyle(Paint.Style.FILL);
                for(int distance=1;distance<=3;distance++){
                    ParkingGeometry.Point left=ParkingGeometry.path(wheelbaseM(),wheel,(r?-distance:distance),-half,rear);
                    ParkingGeometry.Point right=ParkingGeometry.path(wheelbaseM(),wheel,(r?-distance:distance),half,rear);
                    p.setColor(distance==1?0xffef7a59:distance==2?0xffffbe52:0xff61d7b2);
                    p.setStrokeWidth(dp(2));c.drawLine((float)(ox+left.x*scale),(float)(oy-left.y*scale),(float)(ox+right.x*scale),(float)(oy-right.y*scale),p);
                }
            }else{p.setColor(0xffffbf64);p.setTextSize(dp(16));c.drawText("Guidance hidden above 10 simulated km/h",dp(8),dp(22),p);}
            // A simple original geometric vehicle symbol, not a real camera image.
            p.setColor(0xff5b7789);body.set((float)(ox-half*scale),(float)(oy-wheelbaseM()*scale),(float)(ox+half*scale),(float)(oy+overhangM()*scale));
            c.drawRoundRect(body,dp(6),dp(6),p);p.setColor(0xff213848);c.drawRect(body.left+5,body.top+6,body.right-5,Math.min(body.bottom,body.top+scale),p);
            p.setColor(0xffe4f2f3);p.setTextSize(dp(14));c.drawText("ILLUSTRATIVE GEOMETRY • NOT CALIBRATED",dp(8),h-dp(10),p);
        }
    }
}
