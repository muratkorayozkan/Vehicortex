package com.vehicortex.vehicle;

import java.util.EnumMap;
import java.util.Locale;

/** No transport or decoding assumptions. Every reading carries a source and monotonic timestamp. */
public final class VehicleState {
    public enum Source { GPS, CAN, OBD, MCU, DEMO }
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
        RIGHT_INDICATOR("Right indicator","",0,1), BRAKE_LIGHT("Brake light","",0,1);
        public final String label,unit; final double min,max;
        Signal(String l,String u,double min,double max){label=l;unit=u;this.min=min;this.max=max;}
        public boolean binary(){return unit.isEmpty();}
    }
    public static boolean finite(double value){return !Double.isNaN(value)&&!Double.isInfinite(value);}
    public static final long MAX_AGE_MS=5000;
    public static final class Reading {
        public final double value; public final Source source; public final long time;
        Reading(double v,Source s,long t){value=v;source=s;time=t;}
    }
    // Each instance is explicitly live or demo, never both. Per-source timestamps allow a
    // fresh preferred input to survive a later GPS fix and stale inputs to expire independently.
    private final boolean demo;
    private final EnumMap<Signal,EnumMap<Source,Reading>> values=new EnumMap<>(Signal.class);
    public VehicleState(){this(false);}
    private VehicleState(boolean demo){this.demo=demo;}
    public static VehicleState demo(){return new VehicleState(true);}
    public boolean isDemo(){return demo;}
    public boolean put(Signal signal,double value,Source source,long time){
        if(signal==null||source==null||time<0||!finite(value)||value<signal.min||value>signal.max
                ||(signal.binary()&&value!=0&&value!=1)||(source==Source.DEMO)!=demo)return false;
        if(source==Source.GPS&&signal!=Signal.SPEED)return false;
        EnumMap<Source,Reading> bySource=values.get(signal);
        if(bySource==null){bySource=new EnumMap<>(Source.class);values.put(signal,bySource);}
        Reading old=bySource.get(source);if(old!=null&&time<old.time)return false;
        bySource.put(source,new Reading(value,source,time));return true;
    }
    public long maxAge(Signal s){
        switch(s){case HEADLIGHTS:case LEFT_INDICATOR:case RIGHT_INDICATOR:case BRAKE_LIGHT:case REVERSE:
            return 1500;
        default:return MAX_AGE_MS;}
    }
    private static final Source[] PRIORITY={Source.CAN,Source.MCU,Source.OBD,Source.GPS};
    public Reading read(Signal s,long now){
        EnumMap<Source,Reading> bySource=values.get(s);
        if(bySource==null)return null;
        if(demo){Reading r=bySource.get(Source.DEMO);return r!=null&&now>=r.time?r:null;}
        for(Source source:PRIORITY){Reading r=bySource.get(source);
            if(r!=null&&now>=r.time&&now-r.time<=maxAge(s))return r;}
        return null;
    }
    public void clear(){values.clear();}
    public void clear(Source source){for(EnumMap<Source,Reading> map:values.values())map.remove(source);}
    public String display(Signal s,long now){
        Reading r=read(s,now);if(r==null)return s.unit.isEmpty()?"—":"— "+s.unit;
        if(s.binary())return r.value==1?"ON":"OFF";
        int decimals=s==Signal.VOLTAGE||s.unit.equals("bar")||s.unit.equals("L/100 km")?1:0;
        return String.format(Locale.getDefault(),"%."+decimals+"f %s",r.value,s.unit);
    }
    public boolean active(Signal s,long now){Reading r=read(s,now);return r!=null&&r.value==1;}
    public String source(Signal s,long now){Reading r=read(s,now);return r==null?"Unavailable":r.source.name();}
}
