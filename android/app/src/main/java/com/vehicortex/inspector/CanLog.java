package com.vehicortex.inspector;

import java.io.*;
import java.util.*;
import java.util.regex.*;

 /** Offline classic CAN log analysis. No CAN device access or signal guessing. */
final class CanLog {
    static final int MAX_LINES = 100_000;
    static final int MAX_LINE = 512;
    private static final Pattern COMPACT = Pattern.compile("^(?:\\((\\d+(?:\\.\\d+)?)\\)\\s+)?(\\S+)\\s+([0-9a-fA-F]{3}|[0-9a-fA-F]{8})#([0-9a-fA-F]{0,16})$");
    private static final Pattern DISPLAY = Pattern.compile("^(?:\\((\\d+(?:\\.\\d+)?)\\)\\s+)?(\\S+)\\s+([0-9a-fA-F]{3}|[0-9a-fA-F]{8})\\s+\\[(\\d)\\]\\s*(.*?)$");
    static final class Frame {
        final String time, bus, id;
        final byte[] data;
        Frame(String time, String bus, String id, byte[] data) {
            this.time=time; this.bus=bus; this.id=id.toUpperCase(Locale.ROOT); this.data=data;
        }
        String key(){return bus+" "+id;}
        String hex(){StringBuilder b=new StringBuilder(); for(byte v:data)b.append(String.format(Locale.ROOT,"%02X",v&255));return b.toString();}
    }
    static Frame parse(String line){
        line=line.trim();
        Matcher m=COMPACT.matcher(line);
        String time,bus,id,hex;
        if(m.matches()){
            time=m.group(1);bus=m.group(2);id=m.group(3);hex=m.group(4);
        }else{
            m=DISPLAY.matcher(line);
            if(!m.matches())return null;
            time=m.group(1);bus=m.group(2);id=m.group(3);
            int dlc=Integer.parseInt(m.group(4));
            hex=m.group(5).replaceAll("\\s+","");
            if(dlc>8||hex.length()!=2*dlc||!hex.matches("[0-9a-fA-F]*"))return null;
        }
        if((hex.length()&1)!=0||hex.length()>16)return null;
        long identifier=Long.parseLong(id,16);
        if(identifier>(id.length()==3?0x7ffL:0x1fffffffL))return null;
        byte[] bytes=new byte[hex.length()/2];
        for(int i=0;i<bytes.length;i++)bytes[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
        return new Frame(time==null?"":time,bus,id,bytes);
    }
    static final class Stats {
        int count, lengthChanges, payloadChanges;
        final int[] byteChanges=new int[8];
        byte[] last;
        void add(Frame f){
            count++;
            if(last!=null){
                if(last.length!=f.data.length)lengthChanges++;
                if(!Arrays.equals(last,f.data))payloadChanges++;
                for(int i=0;i<Math.min(last.length,f.data.length);i++)
                    if(last[i]!=f.data[i])byteChanges[i]++;
            }
            last=f.data;
        }
    }
    static final class Result {
        int lines, accepted, rejected;
        boolean limited;
        final SortedMap<String,Stats> ids=new TreeMap<>();
        final Map<String,String> obd=new LinkedHashMap<>();
        final ArrayDeque<Frame> recent=new ArrayDeque<>();
        String render(String filter){
            String f=filter.trim().toUpperCase(Locale.ROOT);
            StringBuilder s=new StringBuilder("OFFLINE LOG — not live vehicle data\n");
            s.append("Parsed: ").append(accepted).append(" / ").append(lines).append(" | skipped: ").append(rejected)
                .append(" | IDs: ").append(ids.size()).append(limited?" | LIMIT REACHED":"").append("\n");
            s.append("Standard OBD response candidates (not VIN or verified vehicle data):\n");
            if(obd.isEmpty())s.append("None\n");
            else for(Map.Entry<String,String> e:obd.entrySet())s.append(e.getKey()).append(": ").append(e.getValue()).append('\n');
            s.append("\nID | frames | payload changes | DLC changes | changes by byte\n");
            for(Map.Entry<String,Stats> e:ids.entrySet()){
                if(!e.getKey().toUpperCase(Locale.ROOT).contains(f))continue;
                Stats x=e.getValue();s.append(e.getKey()).append(" | ").append(x.count).append(" | ").append(x.payloadChanges)
                    .append(" | ").append(x.lengthChanges).append(" | ").append(Arrays.toString(x.byteChanges)).append('\n');
            }
            s.append("\nLast ").append(recent.size()).append(" accepted frames (filtered)\n");
            for(Frame x:recent)if(x.key().toUpperCase(Locale.ROOT).contains(f))s.append(x.time).append(' ').append(x.key()).append('#').append(x.hex()).append('\n');
            return s.toString();
        }
    }
    static Result read(Reader reader) throws IOException {
        Result r=new Result(); BufferedReader in=new BufferedReader(reader);
        StringBuilder line=new StringBuilder();
        boolean oversized=false; int ch;
        long chars=0;
        while((ch=in.read())!=-1){
            if(++chars>16L*1024*1024){r.limited=true;break;}
            if(ch=='\n'){
                consume(r,line,oversized); line.setLength(0); oversized=false;
                if(r.lines>=MAX_LINES){r.limited=true;break;}
            }else if(line.length()<MAX_LINE)line.append((char)ch);
            else oversized=true;
        }
        if(ch==-1&&(line.length()>0||oversized))consume(r,line,oversized);
        return r;
    }
    private static void consume(Result r,StringBuilder line,boolean oversized){
        r.lines++;
        Frame f=oversized?null:parse(line.toString());
        if(f==null){r.rejected++;return;}
        Stats stat=r.ids.get(f.key());
        if(stat==null){
            if(r.ids.size()>=2048){r.rejected++;r.limited=true;return;}
            stat=new Stats();r.ids.put(f.key(),stat);
        }
        stat.add(f);r.accepted++;
        if(r.recent.size()==200)r.recent.removeFirst();
        r.recent.addLast(f);
        decodeObd(f,r.obd);
    }
    private static void decodeObd(Frame f,Map<String,String> out){
        // Only unambiguous 11-bit OBD-II ISO-TP single-frame positive response candidates.
        if(f.id.length()!=3)return;
        int id=Integer.parseInt(f.id,16);
        if(id<0x7e8||id>0x7ef||f.data.length<4)return;
        byte[] d=f.data;
        int len=d[0]&255;
        if(len<3||len>7||len>d.length-1||(d[1]&255)!=0x41)return;
        int a=d[3]&255;
        String key=f.key()+" ";
        switch(d[2]&255){
            case 0x0C: if(len==4)out.put(key+"RPM",String.format(Locale.ROOT,"%.2f rpm",(a*256+(d[4]&255))/4.0));break;
            case 0x0D: if(len==3)out.put(key+"speed",a+" km/h");break;
            case 0x05: if(len==3)out.put(key+"coolant",(a-40)+" °C");break;
            case 0x11: if(len==3)out.put(key+"throttle",String.format(Locale.ROOT,"%.1f %%",a*100.0/255));break;
            default: break;
        }
    }
}
