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
}
