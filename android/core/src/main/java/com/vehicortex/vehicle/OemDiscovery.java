package com.vehicortex.vehicle;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** Name-based discovery hints only. No permissions, bindings, protocol or live signal claims. */
public final class OemDiscovery {
    private OemDiscovery() {}
    public enum Family { NWD, ALLWINNER, HIWORLD, OTHER }
    public enum Role { KERNEL, REVERSE_CAMERA, RADIO, SETTINGS, MEDIA, CAN_DECODER, LAUNCHER }

    private static String normalized(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }
    private static boolean namespace(String name, String prefix) {
        return name.equals(prefix) || name.startsWith(prefix + ".");
    }
    public static Family family(String packageName) {
        String n = normalized(packageName);
        if (namespace(n,"com.nwd")) return Family.NWD;
        if (namespace(n,"com.softwinner") || namespace(n,"com.allwinner")) return Family.ALLWINNER;
        if (namespace(n,"com.hiworld")) return Family.HIWORLD;
        return Family.OTHER;
    }
    public static Set<Role> roles(String packageName) {
        String n=normalized(packageName);
        EnumSet<Role> roles=EnumSet.noneOf(Role.class);
        if (family(n)==Family.OTHER) return Collections.unmodifiableSet(roles);
        for (String part:n.split("\\.")) {
            if (part.equals("kernel")||part.equals("kernelservice")) roles.add(Role.KERNEL);
            if (part.equals("backcar")||part.equals("usb2cvbs")||part.equals("reversecamera")) roles.add(Role.REVERSE_CAMERA);
            if (part.equals("radio")||part.equals("radioservice")||part.equals("fmradio")) roles.add(Role.RADIO);
            if (part.equals("setting")||part.equals("settings")||part.equals("factory")||part.equals("awlogsettings")) roles.add(Role.SETTINGS);
            if (part.equals("media")||part.equals("audioset")||part.equals("music")) roles.add(Role.MEDIA);
            if (part.equals("canbus")||part.equals("canbox")||part.equals("can")||part.equals("hiworld")) roles.add(Role.CAN_DECODER);
            if (part.equals("launcher")) roles.add(Role.LAUNCHER);
        }
        return Collections.unmodifiableSet(roles);
    }
    public static boolean radioCandidate(String packageName) {
        return roles(packageName).contains(Role.RADIO);
    }

    /** A profile is tentative even when a vendor package name matches. No installed package proves hardware or CAN availability. */
    public static final class Summary {
        private final EnumSet<Family> families=EnumSet.noneOf(Family.class);
        private final EnumSet<Role> roles=EnumSet.noneOf(Role.class);
        public void observe(String packageName) {
            Family f=family(packageName);
            if(f==Family.OTHER)return;
            families.add(f);
            roles.addAll(OemDiscovery.roles(packageName));
        }
        public Set<Family> families(){return Collections.unmodifiableSet(EnumSet.copyOf(families));}
        public Set<Role> roles(){return Collections.unmodifiableSet(EnumSet.copyOf(roles));}
        public String profile(){
            if(families.contains(Family.NWD)&&families.contains(Family.ALLWINNER))return "NWD / Allwinner candidate";
            if(families.contains(Family.NWD))return "NWD candidate";
            if(families.contains(Family.ALLWINNER))return "Allwinner candidate";
            if(families.contains(Family.HIWORLD))return "Hiworld candidate";
            return "Unknown (visibility may be restricted)";
        }
    }
}
