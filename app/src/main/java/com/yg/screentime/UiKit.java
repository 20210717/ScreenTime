package com.yg.screentime;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 玻璃质感的公共零件 */
final class UiKit {

    static final int C_TEXT = 0xFF1E293B;
    static final int C_SUB = 0xFF475569;
    static final int C_HINT = 0xFF94A3B8;
    static final int C_ACCENT = 0xFF4F46E5;
    static final int C_GOOD = 0xFF10B981;

    private UiKit() {
    }

    static int dp(Context c, float v) {
        return Math.round(c.getResources().getDisplayMetrics().density * v);
    }

    /** 半透明白 + 高光描边 + 阴影 = 玻璃卡 */
    static LinearLayout glassCard(Context c) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = dp(c, 16);
        card.setPadding(p, p, p, p);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xB3FFFFFF);
        g.setCornerRadius(dp(c, 20));
        g.setStroke(dp(c, 1), 0xD9FFFFFF);
        card.setBackground(g);
        card.setElevation(dp(c, 3));
        return card;
    }

    /** 更轻的一层玻璃，用于内嵌块 */
    static GradientDrawable innerGlass(Context c, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x66FFFFFF);
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(dp(c, 1), 0x99FFFFFF);
        return g;
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    static TextView textBold(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    static LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams matchTop(Context c, int topDp) {
        LinearLayout.LayoutParams lp = match();
        lp.setMargins(0, dp(c, topDp), 0, 0);
        return lp;
    }

    static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return r;
    }

    static View dot(Context c, int color, int sizeDp) {
        View v = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, sizeDp / 3f));
        v.setBackground(g);
        return v;
    }

    static String dur(Context c, long ms) {
        long s = Math.round(ms / 1000.0);
        if (s <= 0) {
            return c.getString(R.string.dur_seconds, 0);
        }
        if (s < 60) {
            return c.getString(R.string.dur_seconds, s);
        }
        long m = s / 60;
        long ss = s % 60;
        if (m < 60) {
            return ss == 0
                    ? c.getString(R.string.dur_minutes, m)
                    : c.getString(R.string.dur_minutes_seconds, m, ss);
        }
        long h = m / 60;
        m = m % 60;
        if (m == 0) {
            return c.getString(R.string.dur_hours, h);
        }
        return ss == 0
                ? c.getString(R.string.dur_hours_minutes, h, m)
                : c.getString(R.string.dur_hours_minutes_seconds, h, m, ss);
    }

    /** 短一点的口径，用在横条说明里 */
    static String durShort(Context c, long ms) {
        long s = Math.round(ms / 1000.0);
        if (s < 60) {
            return c.getString(R.string.dur_seconds, s);
        }
        long m = s / 60;
        if (m < 60) {
            return c.getString(R.string.dur_minutes, m);
        }
        long h = m / 60;
        m = m % 60;
        return m == 0
                ? c.getString(R.string.dur_hours, h)
                : c.getString(R.string.dur_hours_minutes, h, m);
    }
}
