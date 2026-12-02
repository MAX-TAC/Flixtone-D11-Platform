package com.techgenius.tvoslauncher;

/** Monotonic time only. Long holds/repeats/cancelled events never become a double tap. */
final class MenuTapDetector {
    static final long WINDOW_MS=500;
    private long firstUp=-1,downAt;private boolean second,held;
    boolean down(long now,int repeats){if(repeats>0){held=true;return second;}downAt=now;held=false;second=firstUp>=0&&now-firstUp<WINDOW_MS;return second;}
    int up(long now,boolean cancelled){boolean consumed=second;boolean fire=second&&!held&&!cancelled&&now-downAt<WINDOW_MS;if(held||cancelled||now-downAt>=WINDOW_MS||second)firstUp=-1;else firstUp=now;second=false;return fire?2:consumed?1:0;}
}
