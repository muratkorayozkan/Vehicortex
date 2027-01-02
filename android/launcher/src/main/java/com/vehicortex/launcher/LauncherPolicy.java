package com.vehicortex.launcher;
import com.vehicortex.vehicle.VehicleState.Signal;

import java.text.Normalizer;
import com.vehicortex.vehicle.VehicleState;
import java.util.EnumMap;
import java.util.Locale;

/** Independent, platform-neutral layout and search rules. */
final class LauncherPolicy {
    private LauncherPolicy() {}
    private static final java.util.EnumSet<Signal> STUDIO = java.util.EnumSet.of(
        Signal.DOOR_FL,Signal.DOOR_FR,Signal.DOOR_RL,Signal.DOOR_RR,Signal.TRUNK,
        Signal.OPENINGS,Signal.ILLUMINATION,Signal.HEADLIGHTS,Signal.BRAKE_LIGHT,
        Signal.REVERSE,Signal.LEFT_INDICATOR,Signal.RIGHT_INDICATOR);

    static java.util.EnumSet<Signal> studioSignals(VehicleState state,long now){
        java.util.EnumSet<Signal> active=java.util.EnumSet.noneOf(Signal.class);
        for(Signal signal:STUDIO) if(state.active(signal,now)) active.add(signal);
        if(active.contains(Signal.DOOR_FL)||active.contains(Signal.DOOR_FR)||
           active.contains(Signal.DOOR_RL)||active.contains(Signal.DOOR_RR)||active.contains(Signal.TRUNK))
            active.remove(Signal.OPENINGS);
        return active;
    }
    static int appColumns(int widthDp) { return widthDp >= 900 ? 5 : widthDp >= 600 ? 4 : widthDp >= 440 ? 3 : 2; }
    static boolean splitHome(int widthDp, boolean landscape) { return landscape && widthDp >= 520; }
    /** Budget against the actual scroll viewport, preserving touch targets on small windows.
     * At reduced sizes the secondary telemetry scrolls instead of shrinking the controls. */
    static int minimalPanelHeightDp(int availableDp,float textScale){
        float scale=!Float.isNaN(textScale)&&!Float.isInfinite(textScale)?Math.max(.9f,Math.min(1.2f,textScale)):1f;
        int minimum=216+Math.round(Math.max(0f,scale-1f)*100);
        return Math.max(minimum,Math.min(340,availableDp));
    }
    static String fold(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace('ı','i'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").trim();
    }
    static boolean matches(String label,String pkg,String query) {
        String q = fold(query);
        return q.isEmpty() || fold(label).contains(q) || fold(pkg).contains(q);
    }
    static final class MediaText {
        final String title,subtitle;
        MediaText(String title,String subtitle){this.title=title;this.subtitle=subtitle;}
    }
    private static String clean(String text){
        if(text==null)return "";
        String value=text.trim().replace('\n',' ').replace('\r',' ');
        if(value.length()>180){int end=180;if(Character.isHighSurrogate(value.charAt(end-1)))end--;return value.substring(0,end)+"…";}
        return value;
    }
    private static String firstDifferent(String exclude,String... options){
        for(String option:options){String value=clean(option);if(!value.isEmpty()&&!value.equals(exclude))return value;}
        return "";
    }
    /** Public MediaMetadata fields only. No inference of frequency or RDS. */
    static MediaText mediaText(boolean radio,String source,String title,String artist,
                               String displayTitle,String displaySubtitle,String displayDescription){
        String primary=radio?firstDifferent("",displayTitle,title,source):firstDifferent("",title,displayTitle,source);
        String secondary=radio?firstDifferent(primary,displaySubtitle,artist,title,displayDescription,source)
            :firstDifferent(primary,artist,displaySubtitle,displayDescription,source);
        return new MediaText(primary,secondary);
    }
    /** Estimate a media-session position in milliseconds without narrowing the base
     * position to float or wrapping a long addition. Invalid metadata is not extrapolated. */
    static long mediaPosition(long reported,long updatedAt,long now,float speed,boolean playing){
        long base=Math.max(0L,reported);
        if(reported<0||!playing||updatedAt<=0||now<=updatedAt
                ||Float.isNaN(speed)||Float.isInfinite(speed))return base;
        // Both timestamps are positive and ordered, so subtraction cannot overflow.
        // Math.round(double) explicitly rounds and saturates at the long boundaries.
        long delta=Math.round((double)(now-updatedAt)*speed);
        if(delta>Long.MAX_VALUE-base)return Long.MAX_VALUE;
        if(delta < -base)return 0L;
        return base+delta;
    }
    /** Counts effective fresh readings, not connected transports or supported vehicle features. */
    static final class Coverage {
        final int total=VehicleState.Signal.values().length;
        final int reported,estimated,unknown;
        private final EnumMap<VehicleState.Source,Integer> sources;
        private Coverage(VehicleState state,long now){
            sources=new EnumMap<>(VehicleState.Source.class);int r=0,e=0;
            if(state!=null&&!state.isDemo())for(VehicleState.Signal signal:VehicleState.Signal.values()){
                VehicleState.Reading reading=state.read(signal,now);
                if(reading==null||reading.quality==VehicleState.Quality.SYNTHETIC)continue;
                if(reading.quality==VehicleState.Quality.ESTIMATED)e++;else r++;
                Integer count=sources.get(reading.source);sources.put(reading.source,count==null?1:count+1);
            }
            reported=r;estimated=e;unknown=total-r-e;
        }
        int source(VehicleState.Source source){Integer n=sources.get(source);return n==null?0:n;}
    }
    static Coverage coverage(VehicleState state,long now){return new Coverage(state,now);}
    static String availabilityLabel(VehicleState.Availability availability){
        switch(availability){
            case STALE:return "Stale";
            case INVALIDATED:return "Invalidated";
            case FUTURE_TIMESTAMP:return "Future timestamp";
            default:return "Unavailable";
        }
    }
    private static boolean finite(float n){return !Float.isNaN(n)&&!Float.isInfinite(n);}
    static boolean navigationFix(long now,long timestamp,float accuracy,boolean mock) {
        return !mock&&timestamp>0&&timestamp<=now&&now-timestamp<=5000&&finite(accuracy)&&accuracy>=0&&accuracy<=35;
    }
    /** Position display tolerates weaker fixes than speed/trip or motion direction. */
    static final class NavigationPosition {
        final long time;
        final double latitude,longitude;
        final float accuracy;
        final boolean satellite;
        final int bearing;
        NavigationPosition(long time,double latitude,double longitude,float accuracy,boolean satellite,int bearing){
            this.time=time;this.latitude=latitude;this.longitude=longitude;
            this.accuracy=accuracy;this.satellite=satellite;this.bearing=satellite&&bearing>=0&&bearing<360?bearing:-1;
        }
        boolean fresh(long now){
            return time>0&&time<=now&&now-time<=(satellite?30000:120000);
        }
        int direction(long now){
            return satellite&&fresh(now)&&now-time<=5000&&accuracy<=35?bearing:-1;
        }
    }
    static NavigationPosition navigationPosition(long now,long time,double lat,double lon,float accuracy,
            boolean satellite,boolean mock,int bearing){
        if(mock||time<=0||time>now||!finite(accuracy)||accuracy<0||accuracy>(satellite?150:5000)
                ||Double.isNaN(lat)||Double.isInfinite(lat)||lat < -90||lat>90
                ||Double.isNaN(lon)||Double.isInfinite(lon)||lon < -180||lon>180)return null;
        NavigationPosition position=new NavigationPosition(time,lat,lon,accuracy,satellite,bearing);
        return position.fresh(now)?position:null;
    }
    static NavigationPosition bestNavigationPosition(long now,NavigationPosition satellite,NavigationPosition network){
        if(satellite!=null&&satellite.fresh(now))return satellite;
        return network!=null&&network.fresh(now)?network:null;
    }
    static int navigationBearing(float bearing,float speed,float bearingAccuracy) {
        if(!finite(bearing)||bearing<0||bearing>=360||!finite(speed)||speed<1.5f
                ||(!Float.isNaN(bearingAccuracy)&&(!finite(bearingAccuracy)||bearingAccuracy<0||bearingAccuracy>35)))return -1;
        return Math.round(bearing)%360;
    }
    static String cardinal(int degrees) {
        if(degrees<0||degrees>=360)return "—";
        return new String[]{"N","NE","E","SE","S","SW","W","NW"}[((degrees+22)/45)%8];
    }
}
