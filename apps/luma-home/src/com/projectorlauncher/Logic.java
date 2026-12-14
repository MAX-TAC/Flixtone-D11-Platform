package com.projectorlauncher;

final class Logic {
    static int columns(String raw) {
        return "8".equals(raw) ? 8 : "9".equals(raw) ? 9 : 10;
    }
    static int visible(int focus, int count) {
        return Math.max(0, Math.min(focus, count - 1));
    }
    static int collapse(int focus, int count, int cols) {
        return visible(Math.max(0,focus) % cols, count);
    }
    static int down(int focus,int count,int cols) {
        return (focus / cols + 1) * cols < count ? visible(focus + cols, count) : focus;
    }
    static int rows(int count,int cols) { return (count + cols - 1) / cols; }
    static int scroll(int first, int row, int capacity, int rows) {
        return Math.max(1, Math.min(Math.max(1,rows-capacity),
                Math.max(row-capacity+1,Math.min(first,Math.max(1,row)))));
    }
    static long untilMinute(long now) { return 60000L - now % 60000L; }
    static boolean due(String policy,long last,long now,int savedBoot,int currentBoot) {
        if (last == 0) return true;
        if ("boot".equals(policy)) return currentBoot != savedBoot;
        if ("off".equals(policy)) return false;
        long hours = "24".equals(policy) ? 24 : "6".equals(policy) ? 6 : 1;
        return now < last || now - last >= hours * 3600000L;
    }
    static class Hold {
        private long start = -1;
        private boolean longPress;
        void down(long time,int repeat, boolean flagged) {
            if (repeat==0) { start=time; longPress=false; }
            if (start>=0 && flagged) longPress=true;
        }
        boolean up(long time,int threshold,boolean canceled) {
            long down=start;
            start=-1;
            return !canceled && down>=0 && (longPress || time-down>=threshold);
        }
    }
}
