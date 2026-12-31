package com.vehicortex.inspector;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Compare two explicitly selected offline captures. No transport, mapping or vehicle actuation. */
public final class CanCompareLab extends Activity {
    private CanLog.Result baseline,action;
    private CanComparison comparison;
    private boolean busy,synthetic;
    private String pendingCsv;
    private TextView status,output;
    private EditText filter;
    private CheckBox candidatesOnly;
    private Button baseButton,actionButton,sampleButton,exportButton;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(8),dp(6),dp(8),dp(6));
        TextView title=new TextView(this);title.setText("CAN log comparison • offline only");root.addView(title);
        LinearLayout controls=new LinearLayout(this);root.addView(controls);
        baseButton=button(controls,"Baseline log",v->pick(1));
        actionButton=button(controls,"Action log",v->pick(2));
        sampleButton=button(controls,"Comparison sample",v->sample());
        exportButton=button(controls,"Comparison CSV",v->export());
        status=new TextView(this);root.addView(status);
        LinearLayout filterRow=new LinearLayout(this);root.addView(filterRow);
        filter=new EditText(this);filter.setSingleLine();filter.setHint("Bus or CAN ID");filterRow.addView(filter,new LinearLayout.LayoutParams(0,-2,1));
        candidatesOnly=new CheckBox(this);candidatesOnly.setText("Candidate groups only");candidatesOnly.setChecked(true);filterRow.addView(candidatesOnly);
        output=new TextView(this);output.setTextIsSelectable(true);
        ScrollView scroll=new ScrollView(this);scroll.addView(output);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        filter.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){render();}
            @Override public void afterTextChanged(Editable e){}
        });
        candidatesOnly.setOnCheckedChangeListener((v,checked)->render());
        setContentView(root);update("Collect two separate parked captures under controlled conditions.");
    }
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private Button button(LinearLayout row,String text,View.OnClickListener click){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(click);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    private void pick(int request){
        if(busy)return;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("*/*");
        try{startActivityForResult(intent,request);}catch(Exception e){update("Document picker unavailable.");}
    }
    private String counts(){
        return (synthetic?"SYNTHETIC SAMPLE • ":"")+"Baseline: "+(baseline==null?"not loaded":baseline.accepted+" frames")
            +" | Action: "+(action==null?"not loaded":action.accepted+" frames");
    }
    private void update(String message){
        status.setText(counts()+"\n"+message);
        baseButton.setEnabled(!busy);actionButton.setEnabled(!busy);sampleButton.setEnabled(!busy);
        exportButton.setEnabled(!busy&&comparison!=null);filter.setEnabled(!busy);candidatesOnly.setEnabled(!busy);render();
    }
    private void render(){
        if(busy)return;
        output.setText(comparison==null?"Load a baseline log and an action log, or run the generated comparison sample. A change may be unrelated to the selected action; repeat trials and independently validate.":comparison.render(filter.getText().toString(),candidatesOnly.isChecked()));
    }
    private boolean active(){return !isFinishing()&&!isDestroyed();}
    private void load(Uri uri,boolean isBaseline){
        if(busy)return;busy=true;update("Reading local capture…");
        // If replacing a synthetic capture, require a new pair of real input files.
        final CanLog.Result priorBaseline=synthetic?null:baseline,priorAction=synthetic?null:action;
        new Thread(()->{
            try(InputStream input=getContentResolver().openInputStream(uri)){
                if(input==null)throw new IOException("No input stream");
                CanLog.Result loaded=CanLog.read(new InputStreamReader(input,StandardCharsets.UTF_8));
                if(loaded.accepted==0)throw new IOException("No accepted CAN frames");
                CanLog.Result a=isBaseline?loaded:priorBaseline,b=isBaseline?priorAction:loaded;
                CanComparison compared=a!=null&&b!=null?CanComparison.compare(a,b):null;
                runOnUiThread(()->{if(!active())return;baseline=a;action=b;comparison=compared;synthetic=false;busy=false;update("Local capture loaded.");});
            }catch(Exception e){runOnUiThread(()->{if(!active())return;busy=false;update("Import rejected; previous captures unchanged ("+e.getClass().getSimpleName()+").");});}
        },"can-comparison-import").start();
    }
    private void sample(){
        if(busy)return;
        try{
            // Arbitrary synthetic IDs/values. No Fiat/Hiworld signal mapping.
            baseline=CanLog.read(new StringReader("can0 123#0010\ncan0 123#0010\ncan0 123#0010\ncan0 321#00\ncan0 555#00\ncan0 555#00\ncan0 555#00\n"));
            action=CanLog.read(new StringReader("can0 123#0410\ncan0 123#0410\ncan0 123#0410\ncan0 456#01\ncan0 555#00\ncan0 555#00\ncan0 555#00\n"));
            comparison=CanComparison.compare(baseline,action);synthetic=true;filter.setText("");candidatesOnly.setChecked(true);update("Generated example: 123 byte 0 bit 2 changes; no actual vehicle signal.");
        }catch(IOException e){update("Could not generate sample.");}
    }
    private void export(){
        if(busy||comparison==null)return;
        final CanComparison result=comparison;final boolean demo=synthetic,only=candidatesOnly.isChecked();final String query=filter.getText().toString();
        busy=true;update("Preparing local CSV…");
        new Thread(()->{
            String payload=result.csv(query,only).replace(",OFFLINE_UNVERIFIED\n",demo?",SYNTHETIC_UNVERIFIED\n":",OFFLINE_UNVERIFIED\n");
            runOnUiThread(()->{
                if(!active())return;busy=false;update("CSV prepared.");
                if(Build.VERSION.SDK_INT>=29)ReportFiles.downloads(this,"Vehicortex-CAN-comparison",".csv","text/csv",payload);
                else{pendingCsv=payload;ReportFiles.choose(this,3,"Vehicortex-CAN-comparison.csv","text/csv");}
            });
        },"can-comparison-export").start();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==3){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null&&pendingCsv!=null)ReportFiles.write(this,data.getData(),pendingCsv);
            pendingCsv=null;return;
        }
        if((request==1||request==2)&&result==RESULT_OK&&data!=null&&data.getData()!=null)load(data.getData(),request==1);
    }
}
