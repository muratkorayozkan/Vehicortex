package com.vehicortex.vehicle;

import java.util.EnumMap;
import java.util.Locale;

/** No transport or decoding assumptions. Every reading carries a source and monotonic timestamp. */
public final class VehicleState {
    public enum Source { GPS, CAN, OBD, MCU, DEMO, OEM }
    public enum Quality { REPORTED, ESTIMATED, SYNTHETIC }
    public enum Availability { FRESH, UNAVAILABLE, STALE, INVALIDATED, FUTURE_TIMESTAMP }
    public enum Signal {
        SPEED("Speed","km/h",0,300), RPM("Engine","rpm",0,12000),
        COOLANT("Coolant","°C",-50,180), FUEL("Fuel","%",0,100),
        VOLTAGE("Battery","V",0,35), INSTANT_FUEL("Instant fuel","L/100 km",0,150),
        AVG_FUEL("Average fuel","L/100 km",0,100), RANGE("Range","km",0,2500),
        OUTSIDE("Outside","°C",-60,80), STEERING("Steering","°",-1080,1080),
        REVERSE("Reverse","",0,1), BOOST("Boost","kPa",-100,500), LOAD("Engine load","%",0,100),
        DPF("DPF load","%",0,200), REGEN("DPF regeneration","",0,1),
        TP_FL("Front left tyre","bar",0,8), TP_FR("Front right tyre","bar",0,8),
        TP_RL("Rear left tyre","bar",0,8), TP_RR("Rear right tyre","bar",0,8),
        PARK_FRONT("Front park sensor","cm",0,500), PARK_REAR("Rear park sensor","cm",0,500),
        HEADLIGHTS("Headlights","",0,1), DOOR_FL("Front left door","",0,1),
        DOOR_FR("Front right door","",0,1), DOOR_RL("Rear left door","",0,1),
        DOOR_RR("Rear right door","",0,1), TRUNK("Trunk","",0,1),
        IGNITION("Ignition","",0,1), LEFT_INDICATOR("Left indicator","",0,1),
        RIGHT_INDICATOR("Right indicator","",0,1), BRAKE_LIGHT("Brake light","",0,1),
        ILLUMINATION("Illumination","",0,1), OPENINGS("Any opening","",0,1),
        TRIP_A_DISTANCE("Trip A distance","km",0,1000000), TRIP_A_CONSUMPTION("Trip A average fuel","L/100 km",0,150),
        TRIP_A_SPEED("Trip A average speed","km/h",0,300), TRIP_A_TIME("Trip A journey time","min",0,10000000),
        TRIP_B_DISTANCE("Trip B distance","km",0,1000000), TRIP_B_CONSUMPTION("Trip B average fuel","L/100 km",0,150),
        TRIP_B_SPEED("Trip B average speed","km/h",0,300), TRIP_B_TIME("Trip B journey time","min",0,10000000);
        public final String label,unit; final double min,max;
        Signal(String l,String u,double min,double max){label=l;unit=u;this.min=min;this.max=max;}
        public boolean binary(){return unit.isEmpty();}
        public boolean tripTime(){return this==TRIP_A_TIME||this==TRIP_B_TIME;}
        public boolean oneDecimal(){return this==VOLTAGE||this==OUTSIDE||this==TRIP_A_DISTANCE||this==TRIP_B_DISTANCE||this==TRIP_A_SPEED||this==TRIP_B_SPEED||unit.equals("bar")||unit.equals("L/100 km");}
    }
    public static boolean finite(double value){return !Double.isNaN(value)&&!Double.isInfinite(value);}
    public static final long MAX_AGE_MS=5000;
    public static final class Reading {
        public final double value; public final Source source; public final long time; public final Quality quality;
        Reading(double v,Source s,long t){value=v;source=s;time=t;quality=s==Source.DEMO?Quality.SYNTHETIC:s==Source.GPS?Quality.ESTIMATED:Quality.REPORTED;}
        public long ageMs(long now){return now>=time?now-time:-1;}
    }
    // Each instance is explicitly live or demo, never both. Per-source timestamps allow a
    // fresh preferred input to survive a later GPS fix and stale inputs to expire independently.
    private final boolean demo;
    private final EnumMap<Signal,EnumMap<Source,Reading>> values=new EnumMap<>(Signal.class);
    public VehicleState(){this(false);}
    private VehicleState(boolean demo){this.demo=demo;}
    public static VehicleState demo(){return new VehicleState(true);}
    public boolean isDemo(){return demo;}
    // Single owner-thread notification; observers must not mutate this state in callbacks.
    private Runnable changeListener;
    public void setChangeListener(Runnable listener){changeListener=listener;}
    private void changed(){if(changeListener!=null)changeListener.run();}
    private final EnumMap<Signal,EnumMap<Source,Long>> invalidated=new EnumMap<>(Signal.class);
    /** Explicit invalid/corrupt sample: remove the source, retain its timestamp watermark. */
    public boolean invalidate(Signal signal,Source source,long time){
        if(signal==null||source==null||time<0||(source==Source.DEMO)!=demo||(source==Source.GPS&&signal!=Signal.SPEED))return false;
        EnumMap<Source,Reading> readings=values.get(signal);
        Reading old=readings==null?null:readings.get(source);
        EnumMap<Source,Long> marks=invalidated.get(signal);
        Long mark=marks==null?null:marks.get(source);
        if((old!=null&&time<old.time)||(mark!=null&&time<mark))return false;
        if(marks==null){marks=new EnumMap<>(Source.class);invalidated.put(signal,marks);}
        marks.put(source,time);if(readings!=null)readings.remove(source);changed();return true;
    }
    public boolean put(Signal signal,double value,Source source,long time){
        if(signal==null||source==null||time<0||!finite(value)||value<signal.min||value>signal.max
                ||(signal.tripTime()&&value!=Math.floor(value))||(signal.binary()&&value!=0&&value!=1)||(source==Source.DEMO)!=demo)return false;
        if(source==Source.GPS&&signal!=Signal.SPEED)return false;
        EnumMap<Source,Reading> bySource=values.get(signal);
        if(bySource==null){bySource=new EnumMap<>(Source.class);values.put(signal,bySource);}
        Reading old=bySource.get(source);if(old!=null&&time<old.time)return false;
        EnumMap<Source,Long> marks=invalidated.get(signal);
        Long mark=marks==null?null:marks.get(source);if(mark!=null&&time<=mark)return false;
        bySource.put(source,new Reading(value,source,time));changed();return true;
    }
    public long maxAge(Signal s){
        switch(s){case ILLUMINATION:case HEADLIGHTS:case LEFT_INDICATOR:case RIGHT_INDICATOR:case BRAKE_LIGHT:case REVERSE:
            return 1500;
        default:return MAX_AGE_MS;}
    }
    private static final Source[] PRIORITY={Source.CAN,Source.MCU,Source.OBD,Source.OEM,Source.GPS};
    public Reading read(Signal s,long now){
        EnumMap<Source,Reading> bySource=values.get(s);
        if(bySource==null)return null;
        if(demo){Reading r=bySource.get(Source.DEMO);return r!=null&&now>=r.time?r:null;}
        for(Source source:PRIORITY){Reading r=bySource.get(source);
            if(r!=null&&now>=r.time&&now-r.time<=((s==Signal.OUTSIDE&&source==Source.OEM)?300000L:maxAge(s)))return r;}
        return null;
    }
    /** Explain missing effective data without exposing or reusing a stale value.
     * If several sources are missing, stale observed data takes precedence, then future, then invalidation.
     */
    public Availability availability(Signal signal,long now){
        if(signal==null||now<0)return Availability.UNAVAILABLE;
        if(read(signal,now)!=null)return Availability.FRESH;
        EnumMap<Source,Reading> bySource=values.get(signal);
        if(bySource!=null&&!bySource.isEmpty()){
            boolean future=false;
            for(Reading r:bySource.values()){
                if(now>=r.time)return Availability.STALE;
                future=true;
            }
            if(future)return Availability.FUTURE_TIMESTAMP;
        }
        EnumMap<Source,Long> marks=invalidated.get(signal);
        return marks!=null&&!marks.isEmpty()?Availability.INVALIDATED:Availability.UNAVAILABLE;
    }
    public void clear(){values.clear();invalidated.clear();changed();}
    public void clear(Source source){for(EnumMap<Source,Reading> map:values.values())map.remove(source);for(EnumMap<Source,Long> map:invalidated.values())map.remove(source);changed();}
    public String display(Signal s,long now){
        Reading r=read(s,now);if(r==null)return s.unit.isEmpty()?"—":"— "+s.unit;
        if(s.binary())return r.value==1?"ON":"OFF";
        if(s.tripTime()){long minutes=(long)r.value;return String.format(Locale.ROOT,"%d:%02d",minutes/60,minutes%60);}
        int decimals=s.oneDecimal()?1:0;
        return String.format(Locale.getDefault(),"%."+decimals+"f %s",r.value,s.unit);
    }
    public boolean active(Signal s,long now){Reading r=read(s,now);return r!=null&&r.value==1;}
    public String source(Signal s,long now){Reading r=read(s,now);return r==null?"Unavailable":r.source.name();}
}
