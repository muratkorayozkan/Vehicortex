package com.vehicortex.launcher;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import com.vehicortex.vehicle.NwdSignals;
import com.vehicortex.vehicle.VehicleState;

/** Optional display-only adapter. OEM settings are cached reported states, not a CAN heartbeat.
 * Broadcasts on older Android are not authenticated; no actions or camera routing depend on them. */
final class NwdTelemetry {
    private final Context context;
    private final VehicleState state;
    private boolean enabled,registered,foreground;
    private String lastKey,lastKeyCandidate;
    private long candidateAt;
    private long keyAt,doorPacketAt=-1,pausedAt=-1;
    private int doorPackets;
    private String doorRoute;
    private VehicleState.Reading lastOutside;
    NwdTelemetry(Context context,VehicleState state){this.context=context;this.state=state;}
    private boolean systemPackage(String name){
        try{
            ApplicationInfo a=context.getPackageManager().getApplicationInfo(name,0);
            return (a.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
        }catch(Exception e){return false;}
    }
    boolean supported(){return systemPackage("com.nwd.can.setting")&&systemPackage("com.nwd.backcar");}
    boolean enabled(){return enabled;}
    int doorPackets(){return doorPackets;}
    String doorRoutingLabel(){return NwdSignals.doorRoutingLabel(doorRoute,context.getPackageName());}
    String keyCandidate(long now){return lastKeyCandidate!=null&&now>=candidateAt&&now-candidateAt<=15000?lastKeyCandidate:null;}
    private static Integer keyNumber(Object value){
        if(value instanceof Byte)return ((Byte)value)&0xff;
        if(value instanceof Integer){int n=(Integer)value;if(n>=0&&n<=255)return n;}
        return null;
    }
    String lastKey(long now){return lastKey!=null&&now>=keyAt&&now-keyAt<=5000?lastKey:null;}
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    void resume(boolean allowed){
        foreground=true;pausedAt=-1;enabled=allowed&&supported();
        if(!enabled){stop();return;}
        if(!registered){
            IntentFilter f=new IntentFilter();
            for(String action:new String[]{NwdSignals.DOOR_DATA,NwdSignals.DOOR_STATE,NwdSignals.REVERSE,NwdSignals.ILLUMINATION,NwdSignals.KEY,NwdSignals.OUTSIDE})f.addAction(action);
            try{
                if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,f,Context.RECEIVER_EXPORTED);
                else context.registerReceiver(receiver,f);
                registered=true;
            }catch(RuntimeException ignored){/* settings-only if broadcasts unavailable */}
        }
        if(lastOutside!=null&&SystemClock.elapsedRealtime()-lastOutside.time<=300000L)
            state.put(VehicleState.Signal.OUTSIDE,lastOutside.value,VehicleState.Source.OEM,lastOutside.time);
        poll();
    }
    void pause(){foreground=false;lastKey=null;lastKeyCandidate=null;doorPacketAt=-1;pausedAt=SystemClock.elapsedRealtime();}
    void stop(){
        foreground=false;enabled=false;lastKey=null;lastKeyCandidate=null;doorPacketAt=-1;pausedAt=-1;doorRoute=null;doorPackets=0;lastOutside=null;
        if(registered){try{context.unregisterReceiver(receiver);}catch(RuntimeException ignored){}registered=false;}
        state.clear(VehicleState.Source.OEM);
    }
    private String setting(String key){
        try{return Settings.System.getString(context.getContentResolver(),key);}catch(RuntimeException e){return null;}
    }
    void poll(){
        if(!enabled||!foreground)return;
        long now=SystemClock.elapsedRealtime();
        NwdSignals.snapshot(state,VehicleState.Signal.ILLUMINATION,setting("high_beam_state"),now);
        // The aggregate setting is the only supported initial door state. A packet
        // supplies the position; do not refresh per-door timestamps from the aggregate.
        doorRoute=setting("can_send_info_package_name");
        String doors=setting("can_door_show_state");
        if((doorPacketAt<0||now-doorPacketAt>VehicleState.MAX_AGE_MS)&&NwdSignals.binary(doors)!=null)NwdSignals.snapshot(state,VehicleState.Signal.OPENINGS,doors,now);
    }
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context ignored,Intent i){
            if(!enabled||isInitialStickyBroadcast()||i==null)return;
            long now=SystemClock.elapsedRealtime();
            try{
                String action=i.getAction();Bundle b=i.getExtras();
                // Reverse exit may arrive while OEM camera has paused Launcher.
                if(NwdSignals.REVERSE.equals(action)&&b!=null){
                    NwdSignals.reverse(state,b.get("extra_check_from"),b.get("extra_back_state"),now);
                }else if((foreground||(pausedAt>=0&&now-pausedAt<=10000))&&NwdSignals.DOOR_DATA.equals(action)&&b!=null){
                    Object payload=b.get("extra_data4_out");
                    if(payload instanceof byte[]&&NwdSignals.doors(state,(byte[])payload,now)){doorPacketAt=now;doorPackets++;}
                }else if(foreground&&NwdSignals.OUTSIDE.equals(action)&&b!=null){
                    if(NwdSignals.outside(state,b.get("extra_string"),now)){
                        VehicleState.Reading reading=state.read(VehicleState.Signal.OUTSIDE,now);
                        if(reading!=null&&reading.source==VehicleState.Source.OEM)lastOutside=reading;
                    }
                }else if(foreground&&(NwdSignals.DOOR_STATE.equals(action)||NwdSignals.ILLUMINATION.equals(action))){
                    if(NwdSignals.DOOR_STATE.equals(action)&&b!=null&&NwdSignals.binary(b.get("extra_can_door_state"))!=null)
                        NwdSignals.snapshot(state,VehicleState.Signal.OPENINGS,b.get("extra_can_door_state"),now);
                    poll();
                }else if(foreground&&NwdSignals.KEY.equals(action)&&b!=null){
                    Integer kind=keyNumber(b.get("keyType")),code=keyNumber(b.get("keyValue"));
                    Object held=b.get("isLongClick");
                    if(kind!=null&&code!=null&&held instanceof Boolean){
                        lastKeyCandidate=String.format(java.util.Locale.ROOT,"0x%02X / 0x%02X / %s",kind,code,held);
                        candidateAt=now;
                    }
                    String key=NwdSignals.key(b.get("keyType"),b.get("keyValue"),held);
                    if(key!=null){lastKey=key;keyAt=now;}
                }
            }catch(RuntimeException malformedParcel){/* malformed or unreadable OEM parcel */}
        }
    };
}
