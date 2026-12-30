package com.yg.screentime;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;

import java.util.ArrayList;
import java.util.List;

/**
 * 一天的作息带：横向 24 小时，亮屏段涂绿，其余是锁屏。
 *
 * 支持探针：按住或横向滑动时出现游标，把那一刻的准确时刻、亮屏/锁屏状态、
 * 以及这一段持续多久回调给外面。竖向滑动仍然交给 ScrollView 滚页面。
 */
class DayStripView extends View {

    interface Probe {
        /**
         * @param time      手指对应的时刻
         * @param screenOn  那一刻是亮屏还是锁屏
         * @param rangeStart 所在区间的起点（亮屏段起点，或锁屏段的起点）
         * @param rangeEnd   所在区间的终点
         */
        void onProbe(DayStripView v, long time, boolean screenOn, long rangeStart, long rangeEnd);
    }

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint on = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cursor = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();

    private long dayStart;
    private long dayEnd;
    private final List<long[]> ranges = new ArrayList<>();
    private final float radiusPx;
    private final int slop;

    private Probe probe;
    private boolean cursorOn;
    private float cursorX;
    private float downX;
    private float downY;
    private boolean horizontal;

    DayStripView(Context c) {
        super(c);
        bg.setColor(UiTheme.stripBg(c));
        on.setColor(UiTheme.stripOn(c));
        cursor.setColor(UiTheme.stripCursor(c));
        cursor.setStrokeWidth(UiKit.dp(c, 2));
        radiusPx = UiKit.dp(c, 4);
        slop = (int) (UiKit.dp(c, 6));
        setClickable(true);
    }

    void setProbe(Probe p) {
        probe = p;
    }

    void setDay(long start, long end) {
        dayStart = start;
        dayEnd = end;
    }

    long getDayStart() {
        return dayStart;
    }

    void setOnRanges(List<long[]> list) {
        ranges.clear();
        ranges.addAll(list);
        if (cursorOn) {
            // 数据刷新后游标位置不变，重新算一次状态
            probeAt(cursorX, false);
        }
        invalidate();
    }

    void clearCursor() {
        if (cursorOn) {
            cursorOn = false;
            invalidate();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (dayEnd <= dayStart) {
            return false;
        }
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = ev.getX();
                downY = ev.getY();
                horizontal = false;
                ViewParent p = getParent();
                if (p != null) {
                    p.requestDisallowInterceptTouchEvent(true);
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float dx = Math.abs(ev.getX() - downX);
                float dy = Math.abs(ev.getY() - downY);
                if (!horizontal && dy > slop && dy > dx) {
                    // 竖向为主：把事件还给 ScrollView，让它滚页面
                    ViewParent p = getParent();
                    if (p != null) {
                        p.requestDisallowInterceptTouchEvent(false);
                    }
                    return false;
                }
                if (dx > slop) {
                    horizontal = true;
                }
                if (horizontal) {
                    probeAt(ev.getX(), true);
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (!horizontal) {
                    // 纯点击也算探针
                    probeAt(ev.getX(), true);
                }
                ViewParent p = getParent();
                if (p != null) {
                    p.requestDisallowInterceptTouchEvent(false);
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                ViewParent p = getParent();
                if (p != null) {
                    p.requestDisallowInterceptTouchEvent(false);
                }
                return true;
            }
            default:
                return super.onTouchEvent(ev);
        }
    }

    private void probeAt(float x, boolean notify) {
        int w = getWidth();
        if (w <= 0) {
            return;
        }
        cursorX = Math.max(0f, Math.min(w, x));
        cursorOn = true;
        invalidate();

        long t = dayStart + (long) ((cursorX / w) * (dayEnd - dayStart));

        boolean screenOn = false;
        long rs = dayStart;
        long re = dayStart;
        for (long[] r : ranges) {
            if (t >= r[0] && t < r[1]) {
                screenOn = true;
                rs = r[0];
                re = r[1];
                break;
            }
        }
        if (!screenOn) {
            long prevEnd = dayStart;
            long nextStart = dayEnd;
            for (long[] r : ranges) {
                if (r[1] <= t) {
                    prevEnd = Math.max(prevEnd, r[1]);
                } else if (r[0] > t) {
                    nextStart = Math.min(nextStart, r[0]);
                }
            }
            rs = prevEnd;
            re = nextStart;
        }
        if (notify && probe != null) {
            probe.onProbe(this, t, screenOn, rs, re);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || dayEnd <= dayStart) {
            return;
        }
        rect.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW);

        int save = canvas.save();
        canvas.clipPath(clip);
        canvas.drawRect(rect, bg);

        float span = (float) (dayEnd - dayStart);
        for (long[] r : ranges) {
            long s = Math.max(r[0], dayStart);
            long e = Math.min(r[1], dayEnd);
            if (e <= s) {
                continue;
            }
            float x1 = (s - dayStart) / span * w;
            float x2 = (e - dayStart) / span * w;
            if (x2 - x1 < 1f) {
                x2 = x1 + 1f;
            }
            canvas.drawRect(x1, 0, x2, h, on);
        }

        if (cursorOn) {
            float cx = cursorX;
            canvas.drawLine(cx, 0, cx, h, cursor);
        }
        canvas.restoreToCount(save);
    }
}
