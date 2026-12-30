package com.yg.screentime;

import android.content.Context;
import android.graphics.Color;

/** 包名 -> 稳定颜色：同一个 App 在任何地方都是同一个色，方便扫视 */
public final class Palette {

    private Palette() {
    }

    public static int of(Context c, String pkg) {
        if (pkg == null) {
            return UiTheme.emptyPalette(c);
        }
        int h = pkg.hashCode() & 0x7fffffff;
        float hue = h % 360;
        boolean dark = UiTheme.isDark(c);
        return Color.HSVToColor(new float[]{hue, dark ? 0.45f : 0.42f, dark ? 0.95f : 0.80f});
    }

    /** 排行横条用更饱和一点的同色系 */
    public static int bar(Context c, String pkg) {
        if (pkg == null) {
            return UiTheme.emptyPalette(c);
        }
        int h = pkg.hashCode() & 0x7fffffff;
        float hue = h % 360;
        boolean dark = UiTheme.isDark(c);
        return Color.HSVToColor(new float[]{hue, 0.55f, dark ? 0.90f : 0.72f});
    }
}
