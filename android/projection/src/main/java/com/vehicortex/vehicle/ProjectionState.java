package com.vehicortex.vehicle;

/** Passive, RAM-only interpretation of a candidate ZLink broadcast contract.
 * Values are last observations, not authenticated live state or a vehicle signal. */
public final class ProjectionState {
    public static final String PACKAGE = "com.zjinnova.zlink";
    public static final long MAX_AGE_MS = 15 * 60 * 1000L;
    public enum Mode { UNKNOWN, CARPLAY_WIRED, CARPLAY_WIRELESS, ANDROID_AUTO_WIRED, ANDROID_AUTO_WIRELESS }
    public enum Connection { UNKNOWN, CONNECTED, DISCONNECTED }
    public enum Activity { UNKNOWN, ACTIVE, INACTIVE }
    private Mode mode = Mode.UNKNOWN;
    private Connection connection = Connection.UNKNOWN;
    private Activity audio = Activity.UNKNOWN, call = Activity.UNKNOWN;
    private long last = -1, connectionAt = -1, audioAt = -1, callAt = -1;
    private int accepted;
    private static Mode parseMode(Object value) {
        if (!(value instanceof String)) return Mode.UNKNOWN;
        switch ((String)value) {
            case "carplay_wired": return Mode.CARPLAY_WIRED;
            case "carplay_wireless": return Mode.CARPLAY_WIRELESS;
            case "auto_wired": return Mode.ANDROID_AUTO_WIRED;
            case "auto_wireless": return Mode.ANDROID_AUTO_WIRELESS;
            default: return Mode.UNKNOWN;
        }
    }
    private static boolean fresh(long time, long now) {
        return time >= 0 && now >= time && now - time < MAX_AGE_MS;
    }
    public boolean observe(String action, String sender, Object status, Object phoneMode, long now) {
        if (!PACKAGE.equals(action) || (sender != null && !PACKAGE.equals(sender))
                || !(status instanceof String) || now < 0 || now < last) return false;
        String event = (String)status;
        Mode incoming = parseMode(phoneMode);
        if (phoneMode != null && incoming == Mode.UNKNOWN) return false;
        switch (event) {
            case "CONNECTED": case "DISCONNECT": case "EXIT":
            case "MAIN_AUDIO_START": case "MAIN_AUDIO_STOP":
            case "PHONE_CALL_ON": case "PHONE_CALL_OFF": break;
            default: return false;
        }
        if (!fresh(last, now)) resetValues();
        if ("DISCONNECT".equals(event) || "EXIT".equals(event)) {
            // A mismatched explicit mode does not end the current session.
            if (incoming != Mode.UNKNOWN && mode != Mode.UNKNOWN && incoming != mode) return false;
            resetValues();
            if ("DISCONNECT".equals(event)) { connection = Connection.DISCONNECTED; connectionAt = now; }
        } else if ("CONNECTED".equals(event)) {
            resetValues();
            mode = incoming; connection = Connection.CONNECTED; connectionAt = now;
        } else {
            if (incoming != Mode.UNKNOWN && mode != Mode.UNKNOWN && incoming != mode) return false;
            // Media/call transitions alone are not proof of an established connection.
            if (connection == Connection.DISCONNECTED) return false;
            if (incoming != Mode.UNKNOWN) mode = incoming;
            if (event.startsWith("MAIN_AUDIO_")) {
                audio = event.endsWith("START") ? Activity.ACTIVE : Activity.INACTIVE; audioAt = now;
            } else {
                call = event.endsWith("ON") ? Activity.ACTIVE : Activity.INACTIVE; callAt = now;
            }
        }
        last = now;
        if (accepted < Integer.MAX_VALUE) accepted++;
        return true;
    }
    private void resetValues() {
        mode = Mode.UNKNOWN; connection = Connection.UNKNOWN; audio = call = Activity.UNKNOWN;
        connectionAt = audioAt = callAt = -1;
    }
    public void clear() { resetValues(); last = -1; accepted = 0; }
    public Mode mode(long now) { return fresh(last, now) ? mode : Mode.UNKNOWN; }
    public Connection connection(long now) { return fresh(connectionAt, now) ? connection : Connection.UNKNOWN; }
    public Activity audio(long now) { return fresh(audioAt, now) ? audio : Activity.UNKNOWN; }
    public Activity call(long now) { return fresh(callAt, now) ? call : Activity.UNKNOWN; }
    public int accepted() { return accepted; }
    public long ageMs(long now) { return last >= 0 && now >= last ? now - last : -1; }
}
