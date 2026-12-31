package com.vehicortex.inspector;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bounded, strictly offline data. Imported data is never treated as live telemetry. */
final class VehicleSession {
    static final int MAX_SAMPLES=3600, MAX_MS=720000, MAX_CHARS=524288, FRESH_MS=1000;
    static final String MAGIC="# Vehicortex offline session v1";
    static final String HEADER="time_ms,speed_kmh,rpm,front_wheel_deg,gear";
    enum Gear { FORWARD, REVERSE, NEUTRAL, UNKNOWN }
    static final class Profile {
        final String name;
        final double wheelbase,width,rear;
        Profile(String name,double wheelbase,double width,double rear){
            if(name==null||!name.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} _.-]{0,39}")||!name.equals(name.trim()))
                throw new IllegalArgumentException("Profile name: 1–40 letters, numbers, spaces, . _ -");
            range(wheelbase,1,4);range(width,1,3);range(rear,0,2);
            this.name=name;this.wheelbase=wheelbase;this.width=width;this.rear=rear;
        }
        String csv(){return "profile,"+name+","+wheelbase+","+width+","+rear;}
        static Profile parse(String row){
            String[] x=row.split(",",-1);
            if(x.length!=5||!x[0].equals("profile"))throw new IllegalArgumentException("Invalid profile");
            return new Profile(x[1],Double.parseDouble(x[2]),Double.parseDouble(x[3]),Double.parseDouble(x[4]));
        }
    }
    static final Profile DEFAULT=new Profile("Illustrative",2.65,1.8,0.8);
    static final class Sample {
        final long timeMs;
        final Double speed,rpm,angle;
        final Gear gear;
        Sample(long timeMs,Double speed,Double rpm,Double angle,Gear gear){
            if(timeMs<0||timeMs>MAX_MS||gear==null)throw new IllegalArgumentException("Invalid time or gear");
            range(speed,0,200);range(rpm,0,9000);range(angle,-45,45);
            this.timeMs=timeMs;this.speed=speed;this.rpm=rpm;this.angle=angle;this.gear=gear;
        }
        private static String value(Double v){return v==null?"":v.toString();}
        String csv(){return timeMs+","+value(speed)+","+value(rpm)+","+value(angle)+","+gear.name();}
        Sample at(long ms){return new Sample(ms,speed,rpm,angle,gear);}
        boolean guidance(){return speed!=null&&speed<=10&&angle!=null&&(gear==Gear.FORWARD||gear==Gear.REVERSE);}
        static Sample parse(String row){
            String[] x=row.split(",",-1);
            if(x.length!=5)throw new IllegalArgumentException("Invalid sample");
            return new Sample(Long.parseLong(x[0]),number(x[1]),number(x[2]),number(x[3]),Gear.valueOf(x[4]));
        }
        private static Double number(String s){return s.isEmpty()?null:Double.valueOf(s);}
    }
    private static void range(Double v,double min,double max){
        if(v!=null&&(Double.isNaN(v)||Double.isInfinite(v)||v<min||v>max))throw new IllegalArgumentException("Value outside bounds");
    }
    final Profile profile;
    final List<Sample> samples;
    VehicleSession(Profile profile,List<Sample> samples){
        if(profile==null||samples==null||samples.isEmpty()||samples.size()>MAX_SAMPLES)
            throw new IllegalArgumentException("Invalid session size");
        ArrayList<Sample> copy=new ArrayList<>(samples);
        long prev=-1;
        for(Sample s:copy){
            if(s==null||s.timeMs<=prev||(prev==-1&&s.timeMs!=0))throw new IllegalArgumentException("Timestamps must start at zero and increase");
            prev=s.timeMs;
        }
        this.profile=profile;this.samples=Collections.unmodifiableList(copy);
    }
    int duration(){return (int)samples.get(samples.size()-1).timeMs;}
    Sample latest(long cursor){
        if(cursor<0)return null;
        int lo=0,hi=samples.size()-1;
        while(lo<hi){int mid=(lo+hi+1)/2;if(samples.get(mid).timeMs<=cursor)lo=mid;else hi=mid-1;}
        return samples.get(lo);
    }
    Sample fresh(long cursor){
        Sample s=latest(cursor);
        return s!=null&&cursor-s.timeMs<=FRESH_MS?s:new Sample(0,null,null,null,Gear.UNKNOWN);
    }
    String csv(){
        StringBuilder out=new StringBuilder(MAGIC).append('\n').append(profile.csv()).append('\n').append(HEADER).append('\n');
        for(Sample sample:samples)out.append(sample.csv()).append('\n');
        return out.toString();
    }
    static VehicleSession read(Reader reader)throws IOException{
        char[] buffer=new char[4096];StringBuilder data=new StringBuilder();int n;
        while((n=reader.read(buffer))!=-1){
            if(data.length()+n>MAX_CHARS)throw new IOException("Session exceeds size limit");
            data.append(buffer,0,n);
        }
        String[] lines=data.toString().split("\\r?\\n",-1);
        int count=lines.length;
        // XML preferences can indent their closing tag after our final newline.
        // Accept only one whitespace-only terminal line; sample rows stay strict.
        if(count>0&&lines[count-1].matches("[ \\t]*"))count--;
        if(count<4||count>MAX_SAMPLES+3||!lines[0].equals(MAGIC)||!lines[2].equals(HEADER))
            throw new IllegalArgumentException("Unsupported session format");
        List<Sample> samples=new ArrayList<>();
        for(int i=3;i<count;i++)samples.add(Sample.parse(lines[i]));
        return new VehicleSession(Profile.parse(lines[1]),samples);
    }
    static Sample demo(long elapsed){
        com.vehicortex.vehicle.VehicleReplay.Frame frame=com.vehicortex.vehicle.VehicleReplay.at(elapsed);
        return new Sample(Math.min(MAX_MS,Math.max(0,elapsed)),
                frame.value(com.vehicortex.vehicle.VehicleState.Signal.SPEED),
                frame.value(com.vehicortex.vehicle.VehicleState.Signal.RPM),
                frame.frontWheelAngle,frame.reverse?Gear.REVERSE:Gear.FORWARD);
    }
}
