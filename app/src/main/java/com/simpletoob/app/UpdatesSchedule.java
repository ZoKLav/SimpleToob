package com.simpletoob.app;

/** Common scheduling rules for both the job and the native settings screen. */
final class UpdatesSchedule {
    static final int DEFAULT_MINUTES=360;
    static final int[] MINUTES={15,30,60,120,360,720,1440};
    static int minutes(int value){for(int allowed:MINUTES)if(allowed==value)return value;return DEFAULT_MINUTES;}
    static boolean due(boolean force,long now,long checked,long attempted,int minutes){
        if(force)return true;
        if(checked>0&&now>=checked&&now-checked<minutes(minutes)*60000L)return false;
        return attempted<=checked||now<attempted||now-attempted>=5*60000L;
    }
}
