package com.vehicortex.vehicle;

/** K2401/Hiworld read-only OEM event mapping; not raw vehicle CAN. */
public final class NwdSignals {
    private NwdSignals() {}
    public static final String DOOR_DATA="com.nwd.can.action_data4_out";
    public static final String DOOR_STATE="com.nwd.ACTION_CAN_DOOR_STATE_CHANGE";
    public static final String REVERSE="com.android.action.ACTION_BACKCAR_STATE_CHANGE";
    public static final String ILLUMINATION="com.nwd.ACTION_ILL_STATE_CHANGE";
    public static final String KEY="com.nwd.action.ACTION_KEY_VALUE";
    public static Integer binary(Object value){
        if(value instanceof Byte||value instanceof Short||value instanceof Integer){
            int n=((Number)value).intValue();return n==0||n==1?n:null;
        }
        if("0".equals(value))return 0;if("1".equals(value))return 1;
        return null;
    }
    public static void snapshot(VehicleState s,VehicleState.Signal signal,Object value,long now){
        Integer v=binary(value);
        if(v==null)s.invalidate(signal,VehicleState.Source.OEM,now);
        else s.put(signal,v,VehicleState.Source.OEM,now);
    }
    /** Type 3 door bitmap. Front bits confirmed against parked trials. Other bits
     * are deliberately grouped until their positions are individually re-tested. */
    public static boolean doors(VehicleState s,byte[] payload,long now){
        if(payload==null||payload.length<3||payload.length>64||payload[1]!=3)return false;
        int mask=payload[2]&0xff;
        snapshot(s,VehicleState.Signal.DOOR_FL,(mask&0x80)!=0?1:0,now);
        snapshot(s,VehicleState.Signal.DOOR_FR,(mask&0x40)!=0?1:0,now);
        snapshot(s,VehicleState.Signal.OPENINGS,(mask&0xfc)!=0?1:0,now);
        return true;
    }
    public static boolean reverse(VehicleState s,Object from,Object value,long now){
        if(!Integer.valueOf(1).equals(binary(from))||binary(value)==null)return false;
        snapshot(s,VehicleState.Signal.REVERSE,value,now);return true;
    }
    public static String key(Object type,Object code,Object longClick){
        if(!(type instanceof Byte||type instanceof Integer)||((Number)type).intValue()!=2
                ||!Boolean.FALSE.equals(longClick)||!(code instanceof Byte||code instanceof Integer))return null;
        switch(((Number)code).intValue()){
            case 0x0e:return "Volume up";case 0x0f:return "Volume down";
            case 0x06:return "Previous";case 0x05:return "Next";case 0x02:return "Mute";
            default:return null;
        }
    }
}
