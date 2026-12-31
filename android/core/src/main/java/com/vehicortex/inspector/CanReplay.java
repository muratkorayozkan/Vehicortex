package com.vehicortex.inspector;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/** Bounded offline log timeline. Never connects to hardware or populates live VehicleState. */
final class CanReplay {
    static final int MAX_FRAMES=10_000;
    static final long MAX_DURATION_MS=86_400_000L, SAMPLE_MAX_AGE_MS=5_000L;
    static final class Entry {
        final long elapsedMs;
        final CanLog.Frame frame;
        final ObdSample obd;
        Entry(long elapsedMs,CanLog.Frame frame,ObdSample obd){
            this.elapsedMs=elapsedMs;this.frame=frame;this.obd=obd;
        }
    }
    private final ArrayList<Entry> entries=new ArrayList<>();
    private final TreeSet<String> responders=new TreeSet<>();
    private BigDecimal origin,last;
    int untimed,regressions,omitted;
    boolean limited,sourceLimited;

    void add(CanLog.Frame frame,ObdSample obd){
        if(frame.time.isEmpty()){untimed++;return;}
        if(limited){omitted++;return;}
        // Decimal arithmetic retains millisecond resolution on epoch-based timestamps.
        BigDecimal timestamp;
        try{timestamp=new BigDecimal(frame.time);}catch(NumberFormatException e){untimed++;return;}
        if(last!=null&&timestamp.compareTo(last)<0){regressions++;return;}
        if(origin==null)origin=timestamp;
        BigDecimal elapsed=timestamp.subtract(origin).movePointRight(3);
        if(entries.size()>=MAX_FRAMES||elapsed.compareTo(BigDecimal.valueOf(MAX_DURATION_MS))>0){
            limited=true;omitted++;return;
        }
        entries.add(new Entry(elapsed.longValue(),frame,obd));
        last=timestamp;
        if(obd!=null)responders.add(frame.key());
    }
    int size(){return entries.size();}
    Entry at(int index){return entries.get(index);}
    long durationMs(){return entries.isEmpty()?0:at(size()-1).elapsedMs;}
    List<String> responders(){return Collections.unmodifiableList(new ArrayList<>(responders));}
    String summary(){
        return "Replay: "+size()+" timestamped frames / "+durationMs()+" ms | untimed: "+untimed
            +" | time regressions skipped: "+regressions+" | omitted by replay limit: "+omitted
            +(limited?" | REPLAY PREFIX ONLY":"")+(sourceLimited?" | SOURCE IMPORT LIMITED":"");
    }
    /** Last recorded frame at or before virtual time; equal-time frames retain file order. */
    int indexAt(long elapsedMs){
        int low=0,high=size();
        while(low<high){int mid=(low+high)>>>1;if(at(mid).elapsedMs<=elapsedMs)low=mid+1;else high=mid;}
        return low-1;
    }
    /** One bus+responder only, never merge ECUs. Stale/missing observations are omitted. */
    Map<ObdSample.Metric,Entry> snapshot(String responder,int index,long elapsedMs){
        EnumMap<ObdSample.Metric,Entry> result=new EnumMap<>(ObdSample.Metric.class);
        for(int i=Math.min(index,size()-1);i>=0;i--){
            Entry e=at(i);
            if(e.elapsedMs>elapsedMs)continue;
            if(elapsedMs-e.elapsedMs>SAMPLE_MAX_AGE_MS)break;
            if(e.obd!=null&&e.frame.key().equals(responder)&&!result.containsKey(e.obd.metric))
                result.put(e.obd.metric,e);
            if(result.size()==ObdSample.Metric.values().length)break;
        }
        return Collections.unmodifiableMap(result);
    }
    String csv(){
        StringBuilder out=new StringBuilder("elapsed_ms,bus_and_id,pid_hex,metric,value,unit,provenance\n");
        for(Entry e:entries){
            if(e.obd==null)continue;
            ObdSample s=e.obd;
            out.append(e.elapsedMs).append(',').append(csvText(e.frame.key())).append(',')
                .append(String.format(Locale.ROOT,"%02X",s.metric.pid)).append(',')
                .append(csvText(s.metric.label)).append(',').append(Double.toString(s.value)).append(',')
                .append(csvText(s.metric.unit)).append(",OFFLINE_UNVERIFIED\n");
        }
        return out.toString();
    }
    private static String csvText(String value){
        if(!value.isEmpty()&&"=+-@".indexOf(value.charAt(0))>=0)value="'"+value;
        return "\""+value.replace("\"","\"\"")+"\"";
    }
}
