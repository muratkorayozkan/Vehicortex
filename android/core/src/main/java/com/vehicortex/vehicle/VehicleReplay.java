package com.vehicortex.vehicle;

import java.util.EnumMap;
import java.util.Map;
import static com.vehicortex.vehicle.VehicleState.Signal.*;

/** A deterministic, entirely synthetic drive. No CAN mapping, transport or commands. */
public final class VehicleReplay {
    public static final long DURATION_MS=14400;
    private VehicleReplay(){}
    public static final class Frame {
        public final long position;
        public final boolean reverse;
        /** Synthetic front-wheel angle in degrees; never a measured steering-wheel angle. */
        public final double frontWheelAngle;
        private final EnumMap<VehicleState.Signal,Double> signals;
        private Frame(long position,boolean reverse,double angle,EnumMap<VehicleState.Signal,Double> values){
            this.position=position;this.reverse=reverse;frontWheelAngle=angle;signals=values;
        }
        public Double value(VehicleState.Signal signal){return signals.get(signal);}
        /** Replace the entire demonstration snapshot. Omitted signals become unknown. */
        public void applyTo(VehicleState target,long now){
            if(target==null||!target.isDemo()||now<0)throw new IllegalArgumentException("Demo target and monotonic time required");
            target.clear();
            for(Map.Entry<VehicleState.Signal,Double> e:signals.entrySet())
                target.put(e.getKey(),e.getValue(),VehicleState.Source.DEMO,now);
        }
    }
    /** Time is virtual, independent of wall clock; the caller controls looping/pausing. */
    public static Frame at(long elapsed){
        long t=Math.max(0,elapsed)%DURATION_MS;
        int phase=(int)(t/180);
        boolean reverse=phase<50;
        double speed=reverse?Math.min(6,phase/4):Math.min(35,(phase-50)*2);
        double rpm=reverse?800+speed*55:1200+speed*38;
        EnumMap<VehicleState.Signal,Double> v=new EnumMap<>(VehicleState.Signal.class);
        v.put(SPEED,speed);v.put(RPM,rpm);v.put(REVERSE,reverse?1d:0d);v.put(IGNITION,1d);
        v.put(HEADLIGHTS,t>=1800?1d:0d);
        boolean pulse=(t/500)%2==0;
        v.put(LEFT_INDICATOR,t>=9000&&t<12000&&pulse?1d:0d);
        v.put(RIGHT_INDICATOR,t>=3000&&t<6000&&pulse?1d:0d);
        v.put(BRAKE_LIGHT,t<900||t>=8100&&t<9000?1d:0d);
        // Door/trunk state included only when stationary in this synthetic sequence.
        if(speed==0){v.put(DOOR_FL,0d);v.put(DOOR_FR,0d);v.put(DOOR_RL,0d);v.put(DOOR_RR,0d);v.put(TRUNK,t<500?1d:0d);}
        // No invented coolant, steering-wheel angle, DPF, TPMS or park-sensor values.
        return new Frame(t,reverse,Math.round(26*Math.sin(phase*0.15)),v);
    }
}
