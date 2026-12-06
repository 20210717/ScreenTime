package com.yg.screentime;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Build;
import android.os.Process;

import java.util.ArrayList;
import java.util.List;

/**
 * 纯读取：一次 queryEvents 同时喂三个状态机。
 *
 * 亮屏状态机 -> Screen（一次亮屏 + 这次亮屏里依次用过哪些 App）
 * 熄屏状态机 -> Lock（一次锁屏，从熄屏到下次亮屏）
 *
 * 不落盘、不常驻、不联网。
 */
public final class Reading {

    public static final long DAY = 24L * 3600 * 1000;

    /** 一次亮屏里的一段前台应用 */
    public static class Seg {
        public final String pkg;
        public final long start;
        public final long end;

        Seg(String pkg, long start, long end) {
            this.pkg = pkg;
            this.start = start;
            this.end = end;
        }

        public long ms() {
            return end > start ? end - start : 0;
        }
    }

    /** 一次亮屏 */
    public static class Screen {
        public final long start;
        public long end;
        public boolean ongoing;
        public final List<Seg> segs = new ArrayList<>();

        Screen(long start) {
            this.start = start;
            this.end = start;
        }

        public long ms() {
            return end > start ? end - start : 0;
        }

        public long appMs() {
            long s = 0;
            for (Seg g : segs) {
                s += g.ms();
            }
            return s;
        }
    }

    /** 一次锁屏（熄屏到下次亮屏） */
    public static class Lock {
        public final long start;
        public long end;
        public boolean ongoing;

        Lock(long start) {
            this.start = start;
            this.end = start;
        }

        public long ms() {
            return end > start ? end - start : 0;
        }
    }

    /** 一次读出来的全部数据 */
    public static class Result {
        public final List<Screen> screens = new ArrayList<>();
        public final List<Lock> locks = new ArrayList<>();

        public boolean isEmpty() {
            return screens.isEmpty() && locks.isEmpty();
        }
    }

    private Reading() {
    }

    /** 「使用情况访问权限」是否已授予 */
    public static boolean hasUsageAccess(Context c) {
        AppOpsManager aom = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        if (aom == null) {
            return false;
        }
        try {
            int mode;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mode = aom.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(), c.getPackageName());
            } else {
                mode = aom.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(), c.getPackageName());
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 读 [from, to)，按时间升序返回。
     *
     * 窗口起点之前就已经亮着/熄着的状态不会有对应的开关事件，那一段直接丢弃，
     * 所以 from 取「现在 - 7 天」这种粗边界不会造成脏数据。
     */
    public static Result loadAll(Context c, long from, long to) {
        Result r = new Result();
        UsageStatsManager usm =
                (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) {
            return r;
        }
        UsageEvents events = usm.queryEvents(from, to);
        if (events == null) {
            return r;
        }

        Screen curScreen = null;
        Lock curLock = null;
        String focusPkg = null;
        long focusStart = 0;

        UsageEvents.Event e = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            long t = e.getTimeStamp();
            switch (e.getEventType()) {
                case UsageEvents.Event.SCREEN_INTERACTIVE: {
                    // 亮屏：先收掉锁屏，再开一段亮屏
                    if (curLock != null) {
                        curLock.end = t;
                        curLock.ongoing = false;
                        r.locks.add(curLock);
                        curLock = null;
                    }
                    if (curScreen == null) {
                        curScreen = new Screen(t);
                        focusPkg = null;
                    }
                    break;
                }
                case UsageEvents.Event.SCREEN_NON_INTERACTIVE: {
                    // 熄屏：先收掉亮屏，再开一段锁屏
                    if (curScreen != null) {
                        flush(curScreen, focusPkg, focusStart, t);
                        focusPkg = null;
                        curScreen.end = t;
                        curScreen.ongoing = false;
                        r.screens.add(curScreen);
                        curScreen = null;
                    }
                    if (curLock == null) {
                        curLock = new Lock(t);
                    }
                    break;
                }
                case UsageEvents.Event.ACTIVITY_RESUMED: {
                    String pkg = e.getPackageName();
                    if (curScreen == null || pkg == null) {
                        break;
                    }
                    if (focusPkg != null && !focusPkg.equals(pkg)) {
                        flush(curScreen, focusPkg, focusStart, t);
                    }
                    if (focusPkg == null || !focusPkg.equals(pkg)) {
                        focusPkg = pkg;
                        focusStart = t;
                    }
                    break;
                }
                case UsageEvents.Event.ACTIVITY_PAUSED: {
                    String pkg = e.getPackageName();
                    if (curScreen == null || pkg == null || focusPkg == null) {
                        break;
                    }
                    if (focusPkg.equals(pkg)) {
                        flush(curScreen, focusPkg, focusStart, t);
                        focusPkg = null;
                    }
                    break;
                }
                default:
                    break;
            }
        }

        // 窗口末端还没等到相反事件：按「到 now 为止」收尾，标记进行中
        if (curScreen != null) {
            flush(curScreen, focusPkg, focusStart, to);
            curScreen.end = to;
            curScreen.ongoing = true;
            r.screens.add(curScreen);
        }
        if (curLock != null) {
            curLock.end = to;
            curLock.ongoing = true;
            r.locks.add(curLock);
        }
        return r;
    }

    private static void flush(Screen s, String pkg, long start, long end) {
        if (s == null || pkg == null || end <= start) {
            return;
        }
        if (AppNames.isNoise(pkg)) {
            return;
        }
        s.segs.add(new Seg(pkg, start, end));
    }
}
