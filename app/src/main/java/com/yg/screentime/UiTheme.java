package com.yg.screentime;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

/** 跟随系统明暗模式的配色，不提供应用内开关。 */
final class UiTheme {

    private UiTheme() {
    }

    static boolean isDark(Context c) {
        return (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    static int text(Context c) {
        return isDark(c) ? 0xFFF1F5F9 : 0xFF1E293B;
    }

    static int sub(Context c) {
        return isDark(c) ? 0xFFCBD5E1 : 0xFF475569;
    }

    static int hint(Context c) {
        return isDark(c) ? 0xFF94A3B8 : 0xFF64748B;
    }

    static int accent(Context c) {
        return isDark(c) ? 0xFFA5B4FC : 0xFF4F46E5;
    }

    static int card(Context c) {
        return isDark(c) ? 0xD9141B2E : 0xB3FFFFFF;
    }

    static int cardStroke(Context c) {
        return isDark(c) ? 0x33FFFFFF : 0xD9FFFFFF;
    }

    static int innerCard(Context c) {
        return isDark(c) ? 0x1FFFFFFF : 0x66FFFFFF;
    }

    static int innerStroke(Context c) {
        return isDark(c) ? 0x33FFFFFF : 0x99FFFFFF;
    }

    static int tabBar(Context c) {
        return isDark(c) ? 0x1FFFFFFF : 0x4DFFFFFF;
    }

    static int tabBarStroke(Context c) {
        return isDark(c) ? 0x33FFFFFF : 0x80FFFFFF;
    }

    static int tabActive(Context c) {
        return isDark(c) ? 0xFF334155 : 0xF2FFFFFF;
    }

    static int tabActiveText(Context c) {
        return isDark(c) ? 0xFFF8FAFC : 0xFF1E1E2E;
    }

    static int tabInactiveText(Context c) {
        return isDark(c) ? 0xFF94A3B8 : 0xFF64748B;
    }

    static int statusBar(Context c) {
        return isDark(c) ? 0xFF0B1020 : 0xFFEDF2FF;
    }

    static int navigationBar(Context c) {
        if (isDark(c) || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return 0xFF0B1020;
        }
        return 0xFFF5F7FF;
    }

    static int rankRest(Context c) {
        return isDark(c) ? 0x1FFFFFFF : 0x33FFFFFF;
    }

    static int lockDot(Context c) {
        return isDark(c) ? 0xFF94A3B8 : 0xFF64748B;
    }

    static int lockBar(Context c) {
        return isDark(c) ? 0xFFCBD5E1 : 0xFF94A3B8;
    }

    static int lockBarRest(Context c) {
        return isDark(c) ? 0x1FFFFFFF : 0x26FFFFFF;
    }

    static int probeOn(Context c) {
        return isDark(c) ? 0xFF6EE7B7 : 0xFF0F766E;
    }

    static int probeOff(Context c) {
        return isDark(c) ? 0xFFCBD5E1 : 0xFF64748B;
    }

    static int stripBg(Context c) {
        return isDark(c) ? 0x1FFFFFFF : 0x33FFFFFF;
    }

    static int stripOn(Context c) {
        return 0xFF34D399;
    }

    static int stripCursor(Context c) {
        return isDark(c) ? 0xCCF1F5F9 : 0xCC1E293B;
    }

    static int emptyPalette(Context c) {
        return isDark(c) ? 0xFF94A3B8 : 0xFFBDBDBD;
    }
}
