package com.vehicortex.launcher;

import java.util.EnumMap;
import java.util.Locale;

/** No transport or decoding assumptions. Every reading carries a source and monotonic timestamp. */
final class VehicleState {
    enum Source { GPS, CAN, OBD, MCU, DEMO }
    enum Signal {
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
        final String label,unit; final double min,max;
        Signal(String l,String u,double min,double max){label=l;unit=u;this.min=min;this.max=max;}
        boolean binary(){return unit.isEmpty();}
    }
    static boolean finite(double value){return !Double.isNaN(value)&&!Double.isInfinite(value);}
    static final long MAX_AGE_MS=5000;
    static final class Reading {
        final double value; final Source source; final long time;
        Reading(double v,Source s,long t){value=v;source=s;time=t;}
    }
    private final EnumMap<Signal,Reading> values=new EnumMap<>(Signal.class);
    boolean put(Signal signal,double value,Source source,long time){
        if(signal==null||source==null||time<0||!finite(value)||value<signal.min||value>signal.max
                ||(signal.binary()&&value!=0&&value!=1))return false;
        if(source==Source.GPS&&signal!=Signal.SPEED)return false;
        Reading old=values.get(signal);if(old!=null&&time<old.time)return false;
        values.put(signal,new Reading(value,source,time));return true;
    }
    Reading read(Signal s,long now){
        Reading r=values.get(s);
        return r!=null&&now>=r.time&&(r.source==Source.DEMO||now-r.time<=MAX_AGE_MS)?r:null;
    }
    void clear(){values.clear();}
    String display(Signal s,long now){
        Reading r=read(s,now);if(r==null)return s.unit.isEmpty()?"—":"— "+s.unit;
        if(s.binary())return r.value==1?"ON":"OFF";
        int decimals=s==Signal.VOLTAGE||s.unit.equals("bar")||s.unit.equals("L/100 km")?1:0;
        return String.format(Locale.getDefault(),"%."+decimals+"f %s",r.value,s.unit);
    }
    boolean active(Signal s,long now){Reading r=read(s,now);return r!=null&&r.value==1;}
    String source(Signal s,long now){Reading r=read(s,now);return r==null?"Unavailable":r.source.name();}
}
