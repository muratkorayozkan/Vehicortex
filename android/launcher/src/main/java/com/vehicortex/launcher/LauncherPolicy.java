package com.vehicortex.launcher;

import java.text.Normalizer;
import com.vehicortex.vehicle.VehicleState;
import java.util.EnumMap;
import java.util.Locale;

/** Independent, platform-neutral layout and search rules. */
final class LauncherPolicy {
    private LauncherPolicy() {}
    static int appColumns(int widthDp) { return widthDp >= 900 ? 5 : widthDp >= 600 ? 4 : widthDp >= 440 ? 3 : 2; }
    static boolean splitHome(int widthDp, boolean landscape) { return landscape && widthDp >= 520; }
    /** Reserve room for labels, metrics and the fixed eight-icon dock on short landscapes.
     * The same 1024×600 pixels can represent 400 dp or 600 dp depending on density. */
    static int homeGaugeHeightDp(int heightDp,boolean split) {
        if(heightDp<340)return 96;
        return split&&heightDp>=460?136:112;
    }
    static int homeVehicleHeightDp(int heightDp,boolean split){
        if(heightDp<340)return 112;
        return split&&heightDp>=460?184:140;
    }
    /** Size both primary rows against the measured scroll viewport, not display height.
     * Budget 16 dp for row margins and 2 dp for pixel rounding. On tiny windows,
     * keep usable cards and allow vertical scrolling instead of collapsing labels. */
    static int[] homePrimaryHeightsDp(int availableDp,int preferredVehicle,int preferredGauge){
        int usable=Math.max(116,availableDp-18);
        int car=Math.max(62,Math.min(preferredVehicle,Math.round(usable*.54f)));
        int gauges=Math.max(54,Math.min(preferredGauge,usable-car));
        car=Math.min(preferredVehicle,usable-gauges);
        return new int[]{car,gauges};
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
}
