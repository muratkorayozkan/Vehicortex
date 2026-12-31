package com.vehicortex.launcher;
import com.vehicortex.vehicle.VehicleState;
import java.util.Locale;

/** Numeric, coordinate-free journey summary. Legacy display strings are not parsed. */
final class TripSummary {
    final long start,duration;final double km,max;final int fixes;
    TripSummary(long start,long duration,double km,double max,int fixes){
        if(start<0||duration<0||duration>7*86400000L||!VehicleState.finite(km)||km<0||km>60000
                ||!VehicleState.finite(max)||max<0||max>306||fixes<2||fixes>10000000)
            throw new IllegalArgumentException("Invalid journey summary");
        this.start=start;this.duration=duration;this.km=km;this.max=max;this.fixes=fixes;
    }
    double average(){return duration==0?0:km/(duration/3600000.0);}
    String csv(){return String.format(Locale.US,"%d,%d,%.5f,%.2f,%.2f,%d",start,duration,km,average(),max,fixes);}
    static final String HEADER="start_epoch_ms,duration_ms,distance_km,average_kmh,max_kmh,fixes\n";
}
