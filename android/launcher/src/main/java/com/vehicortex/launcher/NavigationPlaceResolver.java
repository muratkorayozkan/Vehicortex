package com.vehicortex.launcher;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** No map SDK, persistent location or UI-thread geocoding. At most one outstanding lookup. */
final class NavigationPlaceResolver implements AutoCloseable {
    private final Context app;
    private final Runnable changed;
    private final NavigationPlaceCache cache=new NavigationPlaceCache();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->new Thread(r,"navigation-place"));
    private boolean closed;

    NavigationPlaceResolver(Context context,Runnable changed){
        app=context.getApplicationContext();this.changed=changed;
    }

    void observe(LauncherPolicy.NavigationPosition fix,Locale locale,long now){
        if(closed)return;
        NavigationPlaceCache.Request request=cache.observe(fix,locale,now);
        if(request==null)return;
        worker.execute(()->{
            String label=lookup(request);
            main.post(()->{
                if(closed)return;
                cache.complete(request,label,SystemClock.elapsedRealtime());
                changed.run();
            });
        });
    }

    @SuppressWarnings("deprecation")
    private String lookup(NavigationPlaceCache.Request request){
        try{
            if(!Geocoder.isPresent())return null;
            // The compatible API is blocking, so run it exclusively on the bounded worker.
            List<Address> addresses=new Geocoder(app,request.locale).getFromLocation(request.latitude,request.longitude,1);
            if(addresses==null||addresses.isEmpty()||addresses.get(0)==null)return null;
            Address address=addresses.get(0);
            return NavigationPlaceCache.placeName(address.getSubAdminArea(),address.getLocality(),address.getAdminArea());
        }catch(java.io.IOException|RuntimeException ignored){return null;}
    }

    String label(long now){return cache.label(now);}
    boolean resolving(long now){return cache.resolving(now);}
    void clear(){cache.clear();}
    @Override public void close(){closed=true;cache.clear();worker.shutdownNow();}
}
