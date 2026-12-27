package com.vehicortex.inspector;

import java.util.Locale;

/** One source of truth for the probe display and text export, without Android dependencies. */
final class CameraDiagnostics {
    private CameraDiagnostics(){}
    static double rate(boolean open,long frames,long previousFrames,long now,long previousSample){
        if(!open || previousSample<=0 || now<=previousSample || frames<previousFrames)return 0;
        return (frames-previousFrames)*1000.0/(now-previousSample);
    }
    static boolean recentChanging(boolean open,long now,long lastFrame,long lastChange){
        return open && lastFrame>0 && now-lastFrame<=1500 && lastChange>0 && now-lastChange<=2000;
    }
    static String summary(boolean open,long now,long lastFrame,long lastChange,int width,int height,
                          int format,int bytes,double fps,long frames,long changed){
        String state=!open?"CLOSED":lastFrame==0||now-lastFrame>1500?"NO RECENT CALLBACK":
                !recentChanging(true,now,lastFrame,lastChange)?"UNCHANGED SAMPLES - signal unverified":
                "CHANGING SAMPLES - signal unverified";
        return String.format(Locale.US,"%dx%d format=%d bytes=%d | FPS %.1f | frames %d changes %d | %s",
                width,height,format,bytes,open?fps:0.0,frames,changed,state);
    }
}
