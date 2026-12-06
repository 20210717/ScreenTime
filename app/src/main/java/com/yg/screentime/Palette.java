package com.yg.screentime;

import android.graphics.Color;

/** 包名 -> 稳定颜色：同一个 App 在任何地方都是同一个色，方便扫视 */
public final class Palette {

    private Palette() {
    }

    public static int of(String pkg) {
        if (pkg == null) {
            return 0xFFBDBDBD;
        }
        int h = pkg.hashCode() & 0x7fffffff;
        float hue = h % 360;
        return Color.HSVToColor(new float[]{hue, 0.42f, 0.80f});
    }

    /** 排行横条用更饱和一点的同色系 */
    public static int bar(String pkg) {
        if (pkg == null) {
            return 0xFFBDBDBD;
        }
        int h = pkg.hashCode() & 0x7fffffff;
        float hue = h % 360;
        return Color.HSVToColor(new float[]{hue, 0.55f, 0.72f});
    }
}
