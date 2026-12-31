package com.vehicortex.inspector;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Local, explicit capture selection. No hardware or live telemetry access. */
public final class CanRepeatLab extends Activity {
    private final String[] labels={"Baseline 1","Action 1","Baseline 2","Action 2","Control baseline"};
    private CanRepeatability.Capture[] captures=new CanRepeatability.Capture[5];
    private Uri[] inputs=new Uri[5];
    private CanRepeatability comparison;
    private boolean busy,synthetic;
    private String pendingCsv;
    private TextView status,output;
    private Button[] slots=new Button[5];
    private Button sample,clear,save;
    private CheckBox repeated;
    private EditText filter;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(8),dp(6),dp(8),dp(6));
        TextView title=new TextView(this);title.setText("CAN repeated trials • offline only");root.addView(title);
        LinearLayout pairs=new LinearLayout(this);root.addView(pairs);
        for(int i=0;i<4;i++){final int slot=i;slots[i]=button(pairs,labels[i],v->pick(slot));}
        LinearLayout actions=new LinearLayout(this);root.addView(actions);
        slots[4]=button(actions,labels[4],v->pick(4));
        sample=button(actions,"Trial sample",v->sample());
        clear=button(actions,"Clear trials",v->{captures=new CanRepeatability.Capture[5];inputs=new Uri[5];comparison=null;synthetic=false;update("Select independent capture files.");});
        save=button(actions,"Trial CSV",v->export());
        status=new TextView(this);root.addView(status);
        LinearLayout filters=new LinearLayout(this);root.addView(filters);
        filter=new EditText(this);filter.setSingleLine();filter.setHint("Bus or CAN ID");filters.addView(filter,new LinearLayout.LayoutParams(0,-2,1));
        repeated=new CheckBox(this);repeated.setText("Repeated groups only");repeated.setChecked(false);filters.addView(repeated);
        output=new TextView(this);output.setTextIsSelectable(true);
        ScrollView scroll=new ScrollView(this);scroll.addView(output);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        filter.addTextChangedListener(new android.text.TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){render();}
            @Override public void afterTextChanged(android.text.Editable e){}
        });
        repeated.setOnCheckedChangeListener((v,on)->render());
        setContentView(root);update("Select two separate baseline/action pairs and optionally a third baseline holdout.");
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private Button button(LinearLayout row,String text,View.OnClickListener click){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(click);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    private boolean active(){return !isFinishing()&&!isDestroyed();}
    private void update(String message){
        int loaded=0;for(int i=0;i<5;i++){
            CanRepeatability.Capture c=captures[i];if(c!=null)loaded++;
            slots[i].setText(labels[i]+(c==null?"":"\n"+c.accepted+" frames"));slots[i].setEnabled(!busy);
        }
        status.setText((synthetic?"SYNTHETIC • ":"")+loaded+"/5 captures • "+message);
        sample.setEnabled(!busy);clear.setEnabled(!busy);save.setEnabled(!busy&&comparison!=null);
        repeated.setEnabled(!busy);filter.setEnabled(!busy);render();
    }
    private void render(){
        if(busy)return;
        output.setText(comparison==null?"Collect distinct parked trials with the same baseline conditions and only one changed state. An optional independent baseline holdout checks whether the repeated candidate remains at the baseline bit value. No vehicle mapping is inferred.":comparison.render(filter.getText().toString(),repeated.isChecked()));
    }
    private void pick(int slot){
        if(busy)return;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("*/*");
        try{startActivityForResult(intent,10+slot);}catch(Exception e){update("Document picker unavailable.");}
    }
    private static CanRepeatability evaluate(CanRepeatability.Capture[] c){
        return c[0]!=null&&c[1]!=null&&c[2]!=null&&c[3]!=null?CanRepeatability.compare(c[0],c[1],c[2],c[3],c[4]):null;
    }
    private void load(int slot,Uri uri){
        if(busy)return;
        for(int i=0;i<inputs.length;i++)if(i!=slot&&uri.equals(inputs[i])){update("Select a different capture file for each condition.");return;}
        final CanRepeatability.Capture[] next=synthetic?new CanRepeatability.Capture[5]:captures.clone();
        final Uri[] nextInputs=synthetic?new Uri[5]:inputs.clone();
        busy=true;update("Reading local capture…");
        new Thread(()->{
            try(InputStream input=getContentResolver().openInputStream(uri)){
                if(input==null)throw new IOException("No input stream");
                next[slot]=new CanRepeatability.Capture(CanLog.read(new InputStreamReader(input,StandardCharsets.UTF_8)));
                nextInputs[slot]=uri;CanRepeatability result=evaluate(next);
                runOnUiThread(()->{if(!active())return;captures=next;inputs=nextInputs;comparison=result;synthetic=false;busy=false;update("Capture loaded; independence must be confirmed by the user.");});
            }catch(Exception e){runOnUiThread(()->{if(!active())return;busy=false;update("Import rejected; previous selection preserved.");});}
        },"can-repeat-import").start();
    }
    private static CanRepeatability.Capture generated(String valueA,String valueB)throws IOException{
        StringBuilder s=new StringBuilder();for(int i=0;i<3;i++)s.append("can0 123#").append(valueA).append("\ncan0 555#").append(valueB).append('\n');
        return new CanRepeatability.Capture(CanLog.read(new StringReader(s.toString())));
    }
    private void sample(){
        if(busy)return;
        try{
            CanRepeatability.Capture[] c={generated("00","00"),generated("04","02"),generated("00","02"),generated("04","00"),generated("00","00")};
            comparison=evaluate(c);captures=c;inputs=new Uri[5];synthetic=true;filter.setText("");repeated.setChecked(false);update("Generated sample with one repeated bit and one direction conflict.");
        }catch(IOException e){update("Sample could not be generated.");}
    }
    private void export(){
        if(busy||comparison==null)return;
        final CanRepeatability result=comparison;final String query=filter.getText().toString();final boolean only=repeated.isChecked(),demo=synthetic;
        busy=true;update("Preparing local trial CSV…");
        new Thread(()->{
            String csv=result.csv(query,only,demo);
            runOnUiThread(()->{if(!active())return;busy=false;update("CSV prepared.");
                if(Build.VERSION.SDK_INT>=29)ReportFiles.downloads(this,"Vehicortex-CAN-trials",".csv","text/csv",csv);
                else{pendingCsv=csv;ReportFiles.choose(this,20,"Vehicortex-CAN-trials.csv","text/csv");}
            });
        },"can-repeat-csv").start();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==20){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null&&pendingCsv!=null)ReportFiles.write(this,data.getData(),pendingCsv);
            pendingCsv=null;return;
        }
        if(request>=10&&request<15&&result==RESULT_OK&&data!=null&&data.getData()!=null)load(request-10,data.getData());
    }
}
