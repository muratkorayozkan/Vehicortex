package com.vehicortex.inspector;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.net.Uri;
import android.widget.*;
import android.text.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class CanLab extends Activity {
    private TextView output;
    private EditText filter;
    private Button open, demo, save, csv, replayButton, replayCsv;
    private CanPlaybackDialog playback;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable filterUpdate=()->render();
    private CanLog.Result result;
    private boolean busy;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(12,12,12,12);
        TextView title=new TextView(this);title.setText("CAN log analyser • classic CAN • offline only");l.addView(title);
        LinearLayout row=new LinearLayout(this);l.addView(row);
        open=button(row,"Open log",v->open());demo=button(row,"Sample",v->sample());save=button(row,"Save TXT",v->save());csv=button(row,"Save CSV",v->{if(result!=null)ReportFiles.choose(this,3,"CAN-ID-stats.csv","text/csv");});
        LinearLayout replayRow=new LinearLayout(this);l.addView(replayRow);
        replayButton=button(replayRow,"Replay log",v->{if(result!=null&&result.replay.size()>0){playback=new CanPlaybackDialog(this,result.replay);playback.show();}});
        replayCsv=button(replayRow,"OBD timeline CSV",v->saveTimeline());
        button(replayRow,"Compare logs",v->startActivity(new Intent(this,CanCompareLab.class)));
        button(replayRow,"Repeat trials",v->startActivity(new Intent(this,CanRepeatLab.class)));
        filter=new EditText(this);filter.setSingleLine();filter.setHint("Filter bus or CAN ID (hex)");l.addView(filter);
        filter.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int c,int f){}
            public void onTextChanged(CharSequence s,int a,int b,int c){handler.removeCallbacks(filterUpdate);handler.postDelayed(filterUpdate,180);}
            public void afterTextChanged(Editable e){}
        });
        output=new TextView(this);output.setTextIsSelectable(true);ScrollView scroll=new ScrollView(this);scroll.addView(output);l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(l);render();
    }
    private Button button(LinearLayout l,String text,android.view.View.OnClickListener click){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(click);l.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    private void open(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
        try{startActivityForResult(i,1);}catch(Exception e){output.setText("File picker unavailable");}
    }
    private void sample(){
        parse(()->new StringReader("(0.000) can0 123#00010203\n(0.100) can0 123#01010204\n(0.200) can0 7E8#04410C0FA0000000\n(0.300) can0 7E8#03410D0A00000000\n(0.500) can0 7E8#0341057800000000\n(1.000) can0 7E8#04414236B0000000\n(2.000) can0 7E9#03410D1900000000\n(6.500) can0 123#01020304\n"));
    }
    interface Source {Reader open() throws IOException;}
    private void parse(Source source){
        if(busy)return;busy=true;result=null;open.setEnabled(false);demo.setEnabled(false);save.setEnabled(false);csv.setEnabled(false);replayButton.setEnabled(false);replayCsv.setEnabled(false);output.setText("Reading log…");
        new Thread(()->{
            CanLog.Result parsed=null;String error=null;
            try(Reader in=source.open()){parsed=CanLog.read(in);}catch(Exception e){error=e.getClass().getSimpleName();}
            final CanLog.Result r=parsed;final String msg=error;
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;busy=false;open.setEnabled(true);demo.setEnabled(true);result=r;if(msg!=null)output.setText("Import failed: "+msg);else render();});
        },"can-log-import").start();
    }
    private void render(){
        if(busy)return;
        save.setEnabled(result!=null);csv.setEnabled(result!=null);
        replayButton.setEnabled(result!=null&&result.replay.size()>0);replayCsv.setEnabled(result!=null&&!result.replay.responders().isEmpty());
        String display=result==null?"Open a candump text file or load the generated sample. No connection to the car. Classic data frames only; CAN FD, remote and error frames are skipped.":result.render(filter.getText().toString());
        output.setText(display.length()>45000?display.substring(0,45000)+"\n[Display truncated; filter by ID or save the complete report]":display);
    }
    private void saveTimeline(){
        if(result==null||result.replay.responders().isEmpty())return;
        if(android.os.Build.VERSION.SDK_INT>=29)ReportFiles.downloads(this,"Vehicortex-OBD-timeline",".csv","text/csv",result.replay.csv());
        else ReportFiles.choose(this,4,"Vehicortex-OBD-timeline.csv","text/csv");
    }
    private void save(){
        if(result==null)return;
        ReportFiles.choose(this,2,"CAN-analysis.txt","text/plain");
    }
    @Override protected void onActivityResult(int request,int response,Intent data){
        super.onActivityResult(request,response,data);
        if(response!=RESULT_OK||data==null||data.getData()==null)return;
        final Uri uri=data.getData();
        if(request==1)parse(()->{InputStream in=getContentResolver().openInputStream(uri);if(in==null)throw new IOException();return new InputStreamReader(in,StandardCharsets.UTF_8);});
        if(request==2&&result!=null)ReportFiles.write(this,uri,result.render(filter.getText().toString()));
        if(request==3&&result!=null)ReportFiles.write(this,uri,result.csv(filter.getText().toString()));
        if(request==4&&result!=null)ReportFiles.write(this,uri,result.replay.csv());
    }
    @Override protected void onPause(){if(playback!=null){playback.dismiss();playback=null;}super.onPause();}
    @Override protected void onDestroy(){handler.removeCallbacks(filterUpdate);if(playback!=null)playback.dismiss();super.onDestroy();}
}
