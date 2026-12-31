package com.vehicortex.inspector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/** Offline association analysis. Neither a signal mapping nor a causal test. */
final class CanComparison {
    static final int MIN_SAMPLES=3;
    static final double SHIFT_THRESHOLD=.75;
    enum Status { COMPARED, LOW_SAMPLE, BASELINE_ONLY, ACTION_ONLY }
    static final class Row {
        final String key;
        final int dlc,baselineCount,actionCount;
        final Status status;
        final byte[] rise,fall,shift;
        final int stableBits,shiftedBits;
        final double maxShift;
        Row(String key,int dlc,CanLog.BitStats a,CanLog.BitStats b){
            this.key=key;this.dlc=dlc;baselineCount=a==null?0:a.count;actionCount=b==null?0:b.count;
            status=a==null?Status.ACTION_ONLY:b==null?Status.BASELINE_ONLY:
                Math.min(a.count,b.count)<MIN_SAMPLES?Status.LOW_SAMPLE:Status.COMPARED;
            rise=new byte[dlc];fall=new byte[dlc];shift=new byte[dlc];
            int stable=0,changed=0;double max=0;
            if(a!=null&&b!=null){
                for(int i=0;i<dlc*8;i++){
                    double pa=(double)a.ones[i]/a.count,pb=(double)b.ones[i]/b.count,delta=Math.abs(pb-pa);
                    max=Math.max(max,delta);
                    if(status!=Status.COMPARED)continue;
                    int mask=1<<(i%8);
                    if(a.ones[i]==0&&b.ones[i]==b.count){rise[i/8]|=(byte)mask;stable++;}
                    else if(a.ones[i]==a.count&&b.ones[i]==0){fall[i/8]|=(byte)mask;stable++;}
                    else if(delta>=SHIFT_THRESHOLD){shift[i/8]|=(byte)mask;changed++;}
                }
            }
            stableBits=stable;shiftedBits=changed;maxShift=max;
        }
        boolean candidate(){return stableBits+shiftedBits>0;}
        static String hex(byte[] bytes){
            if(bytes.length==0)return "-";
            StringBuilder out=new StringBuilder();
            final String digits="0123456789ABCDEF";
            for(byte b:bytes){int v=b&255;out.append(digits.charAt(v>>>4)).append(digits.charAt(v&15));}
            return out.toString();
        }
        String line(){
            return key+" DLC "+dlc+" | "+baselineCount+" → "+actionCount+" | "+status
                +(candidate()?" | rise "+hex(rise)+" | fall "+hex(fall)+" | shift "+hex(shift):"");
        }
    }
    final List<Row> rows;
    final int candidates,baselineOnly,actionOnly,lowSample;
    final boolean baselineLimited,actionLimited;
    final int baselineAccepted,actionAccepted,baselineRejected,actionRejected;
    private CanComparison(CanLog.Result baseline,CanLog.Result action){
        baselineLimited=baseline.limited;actionLimited=action.limited;
        baselineAccepted=baseline.accepted;actionAccepted=action.accepted;
        baselineRejected=baseline.rejected;actionRejected=action.rejected;
        TreeSet<String> keys=new TreeSet<>(baseline.ids.keySet());keys.addAll(action.ids.keySet());
        ArrayList<Row> out=new ArrayList<>();
        int ca=0,bo=0,ao=0,ls=0;
        for(String key:keys){
            CanLog.Stats a=baseline.ids.get(key),b=action.ids.get(key);
            for(int dlc=0;dlc<=8;dlc++){
                CanLog.BitStats x=a==null?null:a.byDlc[dlc],y=b==null?null:b.byDlc[dlc];
                if(x==null&&y==null)continue;
                Row row=new Row(key,dlc,x,y);
                if(row.candidate())ca++;
                if(row.status==Status.BASELINE_ONLY)bo++;
                if(row.status==Status.ACTION_ONLY)ao++;
                if(row.status==Status.LOW_SAMPLE)ls++;
                out.add(row);
            }
        }
        // Rank reproducible-looking constant flips first, then other large prevalence shifts.
        // A high rank is not evidence of causality or statistical confidence.
        Collections.sort(out,(a,b)->{
            int c=Integer.compare(b.stableBits,a.stableBits);if(c!=0)return c;
            c=Integer.compare(b.shiftedBits,a.shiftedBits);if(c!=0)return c;
            c=a.status.compareTo(b.status);if(c!=0)return c;
            c=a.key.compareTo(b.key);return c!=0?c:Integer.compare(a.dlc,b.dlc);
        });
        rows=Collections.unmodifiableList(out);candidates=ca;baselineOnly=bo;actionOnly=ao;lowSample=ls;
    }
    static CanComparison compare(CanLog.Result baseline,CanLog.Result action){
        if(baseline==null||action==null)throw new IllegalArgumentException("Two logs required");
        return new CanComparison(baseline,action);
    }
    String summary(){
        return "OFFLINE COMPARISON • UNVERIFIED ASSOCIATIONS\n"
            +"Baseline accepted/skipped: "+baselineAccepted+"/"+baselineRejected
            +(baselineLimited?" (IMPORT LIMITED)":"")+" | action: "+actionAccepted+"/"+actionRejected
            +(actionLimited?" (IMPORT LIMITED)":"")+"\n"
            +"Candidate groups: "+candidates+" | baseline only: "+baselineOnly+" | action only: "+actionOnly+" | low sample: "+lowSample+"\n"
            +"Same bus + ID + DLC only. Minimum "+MIN_SAMPLES+" frames per condition; byte masks, bit 0 = LSB.\n"
            +"Rise/fall: constant opposite bits; shift: other ≥75 percentage point differences. No causal or CAN-map claim.\n";
    }
    private static boolean matches(Row row,String filter){return row.key.toUpperCase(Locale.ROOT).contains(filter.trim().toUpperCase(Locale.ROOT));}
    String render(String filter,boolean candidatesOnly){
        StringBuilder out=new StringBuilder(summary());int displayed=0,matched=0;
        for(Row row:rows){
            if(!matches(row,filter)||(candidatesOnly&&!row.candidate()))continue;
            matched++;if(displayed<200){out.append(row.line()).append('\n');displayed++;}
        }
        if(matched==0)out.append("No matching groups.\n");
        if(matched>displayed)out.append("Showing ").append(displayed).append('/').append(matched).append(" groups; export filtered CSV for all.\n");
        return out.toString();
    }
    String csv(String filter,boolean candidatesOnly){
        StringBuilder out=new StringBuilder("bus_and_id,dlc,baseline_frames,action_frames,status,rise_mask_hex,fall_mask_hex,shift_mask_hex,stable_flip_bits,shift_bits,max_prevalence_delta,baseline_import_limited,action_import_limited,provenance\n");
        for(Row row:rows){
            if(!matches(row,filter)||(candidatesOnly&&!row.candidate()))continue;
            String key=row.key;if(!key.isEmpty()&&"=+-@".indexOf(key.charAt(0))>=0)key="'"+key;
            out.append('"').append(key.replace("\"","\"\"")).append('"').append(',').append(row.dlc)
                .append(',').append(row.baselineCount).append(',').append(row.actionCount).append(',').append(row.status)
                .append(',').append(Row.hex(row.rise)).append(',').append(Row.hex(row.fall)).append(',').append(Row.hex(row.shift))
                .append(',').append(row.stableBits).append(',').append(row.shiftedBits).append(',');
            if(row.baselineCount>0&&row.actionCount>0)out.append(String.format(Locale.ROOT,"%.3f",row.maxShift));
            out.append(',').append(baselineLimited).append(',').append(actionLimited).append(",OFFLINE_UNVERIFIED\n");
        }
        return out.toString();
    }
}
