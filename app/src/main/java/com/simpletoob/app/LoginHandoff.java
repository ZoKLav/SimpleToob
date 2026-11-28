package com.simpletoob.app;
/** A stopped/native state cannot be overwritten by a callback from an older document or attempt. */
final class LoginHandoff {
    private int generation;private boolean verifying,ready;
    int begin(){if(verifying||ready)return -1;verifying=true;return ++generation;}
    boolean current(int token){return token==generation&&verifying;}
    boolean prepared(int token){if(!current(token))return false;verifying=false;ready=true;return true;}
    void failed(int token){if(current(token))verifying=false;}
    boolean busy(){return verifying;}boolean ready(){return ready;}
    void reset(){generation++;verifying=false;ready=false;}
}
