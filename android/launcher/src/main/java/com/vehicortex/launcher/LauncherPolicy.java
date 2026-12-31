package com.vehicortex.launcher;

import java.text.Normalizer;
import java.util.Locale;

/** Independent, platform-neutral layout and search rules. */
final class LauncherPolicy {
    private LauncherPolicy() {}
    static int appColumns(int widthDp) { return widthDp >= 900 ? 5 : widthDp >= 600 ? 4 : widthDp >= 440 ? 3 : 2; }
    static boolean splitHome(int widthDp, boolean landscape) { return landscape && widthDp >= 520; }
    static String fold(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace('ı','i'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").trim();
    }
    static boolean matches(String label,String pkg,String query) {
        String q = fold(query);
        return q.isEmpty() || fold(label).contains(q) || fold(pkg).contains(q);
    }
}
