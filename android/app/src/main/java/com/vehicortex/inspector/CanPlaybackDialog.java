package com.vehicortex.inspector;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.*;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Foreground-only offline replay: no device connection and no live dashboard writes. */
final class CanPlaybackDialog {
    private final Activity activity;
    private final CanReplay replay;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private AlertDialog dialog;
    private TextView position,details;
    private Button play;
    private SeekBar seek;
    private Spinner responder;
    private final List<String> responders;
    private boolean playing;
    private int index;
    private long cursor,anchor;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(!playing||dialog==null||!dialog.isShowing())return;
            cursor=Math.min(replay.durationMs(),Math.max(0,SystemClock.elapsedRealtime()-anchor));
            index=Math.max(0,replay.indexAt(cursor));
            if(cursor>=replay.durationMs())pause();
            render();
            if(playing)handler.postDelayed(this,100);
        }
    };
    CanPlaybackDialog(Activity activity,CanReplay replay){
        this.activity=activity;this.replay=replay;responders=replay.responders();
    }
    private int dp(int value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}
    void show(){
        if(replay.size()==0)return;
        LinearLayout content=new LinearLayout(activity);content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12),dp(4),dp(12),dp(4));
        TextView note=new TextView(activity);note.setText("OFFLINE ONLY • "+replay.summary());content.addView(note);
        boolean wide=activity.getResources().getConfiguration().screenWidthDp>=520;
        LinearLayout panes=new LinearLayout(activity);panes.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);content.addView(panes);
        LinearLayout left=new LinearLayout(activity);left.setOrientation(LinearLayout.VERTICAL);
        panes.addView(left,wide?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2));
        position=new TextView(activity);left.addView(position);
        seek=new SeekBar(activity);seek.setMax(replay.size()-1);left.addView(seek);
        seek.setContentDescription("Replay frame position");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar bar){pause();}
            @Override public void onStopTrackingTouch(SeekBar bar){}
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean fromUser){if(fromUser)go(progress);}
        });
        LinearLayout controls=new LinearLayout(activity);left.addView(controls);
        addButton(controls,"Previous",v->go(index-1));
        play=addButton(controls,"Play",v->{if(playing)pause();else start();});
        addButton(controls,"Next",v->go(index+1));
        addButton(controls,"Restart",v->go(0));
        TextView label=new TextView(activity);label.setText("OBD responder (bus + CAN ID)");left.addView(label);
        responder=new Spinner(activity);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(activity,android.R.layout.simple_spinner_item,
            responders.isEmpty()?java.util.Collections.singletonList("No standard OBD candidates"):responders);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        responder.setAdapter(adapter);responder.setEnabled(!responders.isEmpty());left.addView(responder);
        details=new TextView(activity);details.setTextIsSelectable(true);
        ScrollView scroll=new ScrollView(activity);scroll.addView(details);
        panes.addView(scroll,wide?new LinearLayout.LayoutParams(0,dp(180),1):new LinearLayout.LayoutParams(-1,dp(130)));
        responder.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> parent,View view,int p,long id){render();}
            @Override public void onNothingSelected(AdapterView<?> parent){render();}
        });
        dialog=new AlertDialog.Builder(activity).setTitle("Recorded CAN replay").setView(content)
            .setNegativeButton("Close",null).create();
        dialog.setOnDismissListener(d->pause());dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-2);
        render();
    }
    void dismiss(){pause();if(dialog!=null&&dialog.isShowing())dialog.dismiss();}
    private Button addButton(LinearLayout row,String label,View.OnClickListener listener){
        Button b=new Button(activity);b.setText(label);b.setAllCaps(false);b.setOnClickListener(listener);
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    private void start(){
        if(replay.durationMs()==0){go(replay.size()-1);return;}
        if(cursor>=replay.durationMs()){index=0;cursor=0;}
        anchor=SystemClock.elapsedRealtime()-cursor;playing=true;play.setText("Pause");
        handler.removeCallbacks(tick);handler.post(tick);
    }
    private void pause(){playing=false;handler.removeCallbacks(tick);if(play!=null)play.setText("Play");}
    private void go(int target){
        pause();index=Math.max(0,Math.min(replay.size()-1,target));cursor=replay.at(index).elapsedMs;render();
    }
    private void render(){
        if(details==null||replay.size()==0)return;
        CanReplay.Entry e=replay.at(index);
        seek.setProgress(index);
        position.setText(String.format(Locale.ROOT,"Frame %d/%d  |  %.3f / %.3f s",index+1,replay.size(),cursor/1000.0,replay.durationMs()/1000.0));
        StringBuilder s=new StringBuilder("Recorded frame: ").append(e.frame.key()).append('#').append(e.frame.hex())
            .append(" @ ").append(e.frame.time).append("\n\nOBD candidates — not live or verified\n");
        if(responders.isEmpty())s.append("No supported OBD response in this replay.");
        else{
            int selected=Math.min(responders.size()-1,Math.max(0,responder.getSelectedItemPosition()));
            Map<ObdSample.Metric,CanReplay.Entry> snapshot=replay.snapshot(responders.get(selected),index,cursor);
            for(ObdSample.Metric metric:ObdSample.Metric.values()){
                CanReplay.Entry value=snapshot.get(metric);
                s.append(metric.label).append(": ");
                if(value==null)s.append("— (missing/stale)");
                else s.append(value.obd.display()).append("  [").append(cursor-value.elapsedMs).append(" ms old]");
                s.append('\n');
            }
        }
        details.setText(s.toString());
    }
}
