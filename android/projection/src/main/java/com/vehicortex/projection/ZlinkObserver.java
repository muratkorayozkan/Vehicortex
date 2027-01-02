package com.vehicortex.projection;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import com.vehicortex.vehicle.ProjectionState;

/** Shared Android transport. No service, persistence, commands or network traffic. */
public final class ZlinkObserver {
    private final Context context;
    private final ProjectionState state = new ProjectionState();
    private boolean registered;
    public ZlinkObserver(Context context) { this.context = context; }
    public ProjectionState state() { return state; }
    public boolean installed() {
        try { return context.getPackageManager().getApplicationInfo(ProjectionState.PACKAGE, 0).enabled; }
        catch (Exception e) { return false; }
    }
    public boolean registered() { return registered; }
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    public void start() {
        if (registered || !installed()) return;
        try {
            IntentFilter filter = new IntentFilter(ProjectionState.PACKAGE);
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            else context.registerReceiver(receiver, filter);
            registered = true;
        } catch (RuntimeException ignored) { /* unavailable */ }
    }
    public void stop() {
        if (registered) {
            try { context.unregisterReceiver(receiver); } catch (RuntimeException ignored) {}
            registered = false;
        }
        state.clear();
    }
    public boolean open() {
        try {
            Intent launch = context.getPackageManager().getLaunchIntentForPackage(ProjectionState.PACKAGE);
            if (launch == null || !installed()) return false;
            context.startActivity(launch);
            return true;
        } catch (RuntimeException e) { return false; }
    }
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context ignored, Intent intent) {
            if (!registered || !installed() || intent == null || isInitialStickyBroadcast()) return;
            try {
                String sender = Build.VERSION.SDK_INT >= 34 ? getSentFromPackage() : null;
                Bundle extras = intent.getExtras();
                if (extras != null) state.observe(intent.getAction(), sender, extras.get("status"),
                        extras.get("phoneMode"), SystemClock.elapsedRealtime());
            } catch (RuntimeException ignoredMalformed) { /* never trust arbitrary parcel data */ }
        }
    };
}
