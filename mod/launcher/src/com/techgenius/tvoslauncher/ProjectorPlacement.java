package com.techgenius.tvoslauncher;

/** Grid order: desktop front, ceiling front, desktop rear, ceiling rear. OEM is 0,3,1,2. */
final class ProjectorPlacement {
    static int mode(int card){switch(card){case 0:return 0;case 1:return 3;case 2:return 1;case 3:return 2;default:throw new IllegalArgumentException("placement");}}
    static int card(int mode){switch(mode){case 0:return 0;case 3:return 1;case 1:return 2;case 2:return 3;default:return -1;}}
}
