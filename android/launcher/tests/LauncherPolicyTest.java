package com.vehicortex.launcher;

public final class LauncherPolicyTest {
    private static int count;
    private static void check(boolean valid,String message){if(!valid)throw new AssertionError(message);count++;}
    public static void main(String[] args){
        check(LauncherPolicy.appColumns(320)==2,"compact portrait");
        check(LauncherPolicy.appColumns(440)==3,"medium width");
        check(LauncherPolicy.appColumns(682)==4,"1024x600 at 240 dpi");
        check(LauncherPolicy.appColumns(900)==5,"large screen");
        check(LauncherPolicy.splitHome(682,true),"target landscape layout");
        check(!LauncherPolicy.splitHome(400,true),"narrow landscape");
        check(!LauncherPolicy.splitHome(682,false),"portrait layout");
        check(LauncherPolicy.matches("İstanbul Harita","example.maps","istanbul"),"Turkish I");
        check(LauncherPolicy.matches("Müzik","example.audio","muzik"),"diacritics");
        check(LauncherPolicy.matches("Maps","example.maps","EXAMPLE"),"package search");
        check(LauncherPolicy.matches("Maps","example.maps"," "),"empty search");
        check(!LauncherPolicy.matches("Maps","example.maps","camera"),"nonmatching search");
        System.out.println("PASS: "+count+" launcher policy checks");
    }
}
