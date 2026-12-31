package com.vehicortex.inspector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Two independent baseline/action pairs and optional baseline holdout; offline evidence only. */
final class CanRepeatability {
    private static final int MAX_ROWS=4096;
    static final class Capture {
        private final Map<String,CanLog.BitStats[]> groups=new TreeMap<>();
        final int accepted,rejected;
        final boolean limited;
        Capture(CanLog.Result source){
            if(source==null||source.accepted==0)throw new IllegalArgumentException("Empty capture");
            accepted=source.accepted;rejected=source.rejected;limited=source.limited;
            // Keep only count arrays, not raw frame history or replay payloads.
            for(Map.Entry<String,CanLog.Stats> e:source.ids.entrySet())groups.put(e.getKey(),e.getValue().byDlc.clone());
        }
        CanLog.BitStats bits(String key,int dlc){
            CanLog.BitStats[] all=groups.get(key);return all==null?null:all[dlc];
        }
    }
    static final class Row {
        final String key;final int dlc;
        final byte[] rise,fall,conflict,unrepeated,insufficient,controlMatch,controlMismatch,controlUnknown;
        final int repeatBits,matchedBits,anyBits;
        final int b1,a1,b2,a2,ctrl;
        Row(String key,int dlc,CanLog.BitStats baseline1,CanLog.BitStats action1,CanLog.BitStats baseline2,
            CanLog.BitStats action2,CanLog.BitStats control){
            this.key=key;this.dlc=dlc;
            b1=count(baseline1);a1=count(action1);b2=count(baseline2);a2=count(action2);ctrl=count(control);
            rise=new byte[dlc];fall=new byte[dlc];conflict=new byte[dlc];unrepeated=new byte[dlc];insufficient=new byte[dlc];
            controlMatch=new byte[dlc];controlMismatch=new byte[dlc];controlUnknown=new byte[dlc];
            int repeats=0,matched=0,any=0;
            for(int i=0;i<dlc*8;i++){
                int first=direction(baseline1,action1,i),second=direction(baseline2,action2,i);
                if(Math.abs(first)!=1&&Math.abs(second)!=1)continue;
                any++;
                if(first==second){
                    mark(first==1?rise:fall,i);repeats++;
                    if(ctrl<CanComparison.MIN_SAMPLES)mark(controlUnknown,i);
                    else if(first==1?control.ones[i]==0:control.ones[i]==control.count){mark(controlMatch,i);matched++;}
                    else mark(controlMismatch,i);
                }else if(first==2||second==2)mark(insufficient,i);
                else if(first==-second)mark(conflict,i);
                else mark(unrepeated,i);
            }
            repeatBits=repeats;matchedBits=matched;anyBits=any;
        }
        private static int count(CanLog.BitStats stat){return stat==null?0:stat.count;}
        // +1 constant rising, -1 falling, 0 observed without constant flip, 2 insufficient evidence.
        private static int direction(CanLog.BitStats a,CanLog.BitStats b,int bit){
            if(count(a)<CanComparison.MIN_SAMPLES||count(b)<CanComparison.MIN_SAMPLES)return 2;
            if(a.ones[bit]==0&&b.ones[bit]==b.count)return 1;
            if(a.ones[bit]==a.count&&b.ones[bit]==0)return -1;
            return 0;
        }
        private static void mark(byte[] bytes,int bit){bytes[bit/8]|=(byte)(1<<(bit%8));}
        String line(){
            return key+" DLC "+dlc+" | "+b1+"/"+a1+"; "+b2+"/"+a2+"; ctrl "+ctrl
                +" | repeat rise "+hex(rise)+" fall "+hex(fall)+" | conflict "+hex(conflict)
                +" | not repeated "+hex(unrepeated)+" | insufficient "+hex(insufficient)
                +" | control match "+hex(controlMatch)+" mismatch "+hex(controlMismatch)+" unknown "+hex(controlUnknown);
        }
        private static String hex(byte[] bytes){return CanComparison.Row.hex(bytes);}
    }
    final List<Row> rows;
    final int repeatGroups,matchedGroups,allGroups,omitted;
    final int limitedCaptures;
    final boolean controlProvided;
    private CanRepeatability(Capture b1,Capture a1,Capture b2,Capture a2,Capture holdout){
        if(b1==null||a1==null||b2==null||a2==null)throw new IllegalArgumentException("Two capture pairs required");
        controlProvided=holdout!=null;
        int limited=0;for(Capture c:new Capture[]{b1,a1,b2,a2,holdout})if(c!=null&&c.limited)limited++;
        limitedCaptures=limited;
        TreeSet<String> keys=new TreeSet<>();for(Capture c:new Capture[]{b1,a1,b2,a2})keys.addAll(c.groups.keySet());
        ArrayList<Row> found=new ArrayList<>();int repeats=0,matches=0;
        for(String key:keys)for(int dlc=1;dlc<=8;dlc++){
            CanLog.BitStats x=b1.bits(key,dlc),y=a1.bits(key,dlc),z=b2.bits(key,dlc),w=a2.bits(key,dlc);
            // At least one complete pair can produce a constant-role candidate.
            if((x==null||y==null)&&(z==null||w==null))continue;
            Row row=new Row(key,dlc,x,y,z,w,holdout==null?null:holdout.bits(key,dlc));
            if(row.anyBits==0)continue;
            if(row.repeatBits>0)repeats++;if(row.matchedBits>0)matches++;found.add(row);
        }
        Collections.sort(found,(a,b)->{
            int c=Integer.compare(b.matchedBits,a.matchedBits);if(c!=0)return c;
            c=Integer.compare(b.repeatBits,a.repeatBits);if(c!=0)return c;
            c=a.key.compareTo(b.key);return c!=0?c:Integer.compare(a.dlc,b.dlc);
        });
        allGroups=found.size();repeatGroups=repeats;matchedGroups=matches;omitted=Math.max(0,allGroups-MAX_ROWS);
        rows=Collections.unmodifiableList(new ArrayList<>(found.subList(0,Math.min(found.size(),MAX_ROWS))));
    }
    static CanRepeatability compare(Capture b1,Capture a1,Capture b2,Capture a2,Capture ctrl){
        return new CanRepeatability(b1,a1,b2,a2,ctrl);
    }
    String summary(){
        return "REPEATED CAN TRIALS • OFFLINE UNVERIFIED\n"
            +"Repeated groups: "+repeatGroups+" | control-matched groups: "+matchedGroups+" | all candidate groups: "+allGroups+"\n"
            +"Control: "+(controlProvided?"loaded":"not loaded")+" | limited captures: "+limitedCaptures+" | omitted by row cap: "+omitted+"\n"
            +"Same bus/ID/DLC; ≥3 frames per condition. Constant flips must repeat in the same direction. No live map, confidence or causality claim.\n";
    }
    private static boolean matches(Row r,String filter){return r.key.toUpperCase(Locale.ROOT).contains(filter.trim().toUpperCase(Locale.ROOT));}
    String render(String filter,boolean onlyRepeated){
        StringBuilder out=new StringBuilder(summary());int total=0;
        for(Row r:rows)if(matches(r,filter)&&(!onlyRepeated||r.repeatBits>0)){if(total++<150)out.append(r.line()).append('\n');}
        if(total==0)out.append("No matching groups.\n");else if(total>150)out.append("Showing 150/").append(total).append(" retained groups; use CSV.\n");
        return out.toString();
    }
    String csv(String filter,boolean onlyRepeated,boolean synthetic){
        StringBuilder out=new StringBuilder("bus_and_id,dlc,baseline1_frames,action1_frames,baseline2_frames,action2_frames,control_frames,repeat_rise_hex,repeat_fall_hex,conflict_hex,not_repeated_hex,insufficient_hex,control_match_hex,control_mismatch_hex,control_unknown_hex,limited_captures,omitted_groups,provenance\n");
        for(Row r:rows){
            if(!matches(r,filter)||(onlyRepeated&&r.repeatBits==0))continue;
            String key=r.key;if(!key.isEmpty()&&"=+-@".indexOf(key.charAt(0))>=0)key="'"+key;
            out.append('"').append(key.replace("\"","\"\"")).append('"').append(',').append(r.dlc).append(',').append(r.b1).append(',').append(r.a1).append(',').append(r.b2).append(',').append(r.a2).append(',').append(r.ctrl);
            for(byte[] mask:new byte[][]{r.rise,r.fall,r.conflict,r.unrepeated,r.insufficient,r.controlMatch,r.controlMismatch,r.controlUnknown})out.append(',').append(CanComparison.Row.hex(mask));
            out.append(',').append(limitedCaptures).append(',').append(omitted).append(',').append(synthetic?"SYNTHETIC_UNVERIFIED":"OFFLINE_UNVERIFIED").append('\n');
        }
        return out.toString();
    }
}
