package com.yg.screentime;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 「锁屏记录」页 */
class LockPage {

    private static final int CARD_LIMIT = 60;
    private static final int STRIP_DAYS = 7;

    /** 一次锁屏按 0 点切开后，落在某一天里的那一段 */
    static class Slice {
        final Reading.Lock src;
        final long start;
        final long end;
        final boolean partial;

        Slice(Reading.Lock src, long start, long end, boolean partial) {
            this.src = src;
            this.start = start;
            this.end = end;
            this.partial = partial;
        }

        long ms() {
            return end > start ? end - start : 0;
        }
    }

    private final Activity a;
    private final UsagePage.Host host;

    private LinearLayout root;
    private Reading.Result data;
    private TextView probeView;

    /** 所有作息带，保证同时只有一个游标 */
    private final List<DayStripView> strips = new ArrayList<>();

    private final Map<String, Boolean> expanded = new HashMap<>();
    private final Map<String, LinearLayout> dayBodies = new HashMap<>();

    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat hms = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
    private final SimpleDateFormat md = new SimpleDateFormat("MM-dd", Locale.getDefault());
    private final SimpleDateFormat dayTitleFmt =
            new SimpleDateFormat("M月d日 EEE", Locale.CHINA);
    private final SimpleDateFormat dayKeyFmt =
            new SimpleDateFormat("yyyyMMdd", Locale.getDefault());

    LockPage(Activity a, UsagePage.Host host) {
        this.a = a;
        this.host = host;
    }

    void build(LinearLayout container, Reading.Result result) {
        this.root = container;
        this.data = result;
        container.removeAllViews();
        dayBodies.clear();
        strips.clear();
        probeView = null;

        List<Reading.Lock> locks = result.locks;
        if (locks.isEmpty()) {
            LinearLayout card = UiKit.glassCard(a);
            card.addView(UiKit.text(a, "最近 7 天没有锁屏记录。", 14, UiKit.C_SUB), UiKit.match());
            container.addView(card, UiKit.matchTop(a, 12));
            return;
        }

        container.addView(summaryCard(locks), UiKit.matchTop(a, 12));
        container.addView(stripCard(result), UiKit.matchTop(a, 12));
        renderDays(sliceAll(locks));
    }

    private void rebuild() {
        if (root != null && data != null) {
            if (host != null) {
                host.rerender();
            } else {
                build(root, data);
            }
        }
    }

    // ---------------- 汇总 ----------------

    private View summaryCard(List<Reading.Lock> locks) {
        LinearLayout card = UiKit.glassCard(a);

        long totalMs = 0;
        Reading.Lock longest = null;
        Reading.Lock shortest = null;
        long closed = 0;
        boolean ongoing = false;
        Set<String> days = new HashSet<>();
        for (Reading.Lock l : locks) {
            totalMs += l.ms();
            days.add(dayKeyFmt.format(new Date(l.start)));
            if (l.ongoing) {
                ongoing = true;
            } else {
                closed++;
            }
            if (longest == null || l.ms() > longest.ms()) {
                longest = l;
            }
            if (l.ms() > 0 && (shortest == null || l.ms() < shortest.ms())) {
                shortest = l;
            }
        }
        final int dayCount = Math.max(1, days.size());
        long avgEach = closed > 0 ? totalMs / closed : totalMs;

        card.addView(UiKit.textBold(a, UiKit.dur(totalMs), 30, UiKit.C_TEXT), UiKit.match());

        card.addView(UiKit.text(a,
                "最近 7 天锁屏合计 · 共 " + closed + " 次" + (ongoing ? "，另有一次进行中" : ""),
                13, UiKit.C_SUB), UiKit.matchTop(a, 6));

        LinearLayout avgRow = UiKit.row(a);
        card.addView(avgRow, UiKit.matchTop(a, 10));
        avgRow.addView(UiKit.text(a,
                "日均 " + UiKit.dur(Math.round((double) totalMs / dayCount))
                        + "  ·  平均每次 " + UiKit.dur(avgEach),
                15, UiKit.C_TEXT), UiKit.weight());
        avgRow.addView(UiKit.text(a, "按 " + dayCount + " 天算", 11, UiKit.C_HINT), UiKit.wrap());

        if (longest != null && longest.ms() > 0) {
            card.addView(UiKit.text(a,
                    "最长一次 " + UiKit.dur(longest.ms()) + " · "
                            + dayTitleFmt.format(new Date(longest.start)) + " "
                            + hm.format(new Date(longest.start)) + " 起",
                    12, UiKit.C_HINT), UiKit.matchTop(a, 8));
        }
        if (shortest != null && shortest.ms() > 0) {
            card.addView(UiKit.text(a,
                    "最短一次 " + UiKit.dur(shortest.ms()) + " · "
                            + dayTitleFmt.format(new Date(shortest.start)) + " "
                            + hm.format(new Date(shortest.start)),
                    12, UiKit.C_HINT), UiKit.matchTop(a, 4));
        }

        card.addView(UiKit.text(a,
                "跨 0 点的锁屏按 0 点切开，各算本日部分，所以每天的合计不会超过 24 小时",
                11, UiKit.C_HINT), UiKit.matchTop(a, 8));
        return card;
    }

    // ---------------- 作息带 ----------------

    private View stripCard(Reading.Result result) {
        LinearLayout card = UiKit.glassCard(a);

        LinearLayout head = UiKit.row(a);
        card.addView(head, UiKit.match());
        head.addView(UiKit.text(a, "作息（亮屏时段）", 14, UiKit.C_SUB), UiKit.weight());

        View legend = UiKit.dot(a, 0xFF34D399, 9);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                UiKit.dp(a, 9), UiKit.dp(a, 9));
        llp.setMargins(0, 0, UiKit.dp(a, 5), 0);
        head.addView(legend, llp);
        head.addView(UiKit.text(a, "亮屏", 11, UiKit.C_HINT), UiKit.wrap());

        probeView = UiKit.text(a, "按住任意一条带子，可以看那一刻的准确时间和状态",
                12, UiKit.C_HINT);
        probeView.setSingleLine(true);
        card.addView(probeView, UiKit.matchTop(a, 8));

        long todayStart = dayStartOf(System.currentTimeMillis());
        long earliest = Long.MAX_VALUE;
        for (Reading.Screen s : result.screens) {
            earliest = Math.min(earliest, s.start);
        }
        for (Reading.Lock l : result.locks) {
            earliest = Math.min(earliest, l.start);
        }
        if (earliest == Long.MAX_VALUE) {
            earliest = todayStart;
        }
        long firstDay = dayStartOf(earliest);

        int shown = 0;
        for (long d = todayStart; d >= firstDay && shown < STRIP_DAYS; d -= Reading.DAY) {
            card.addView(stripRow(result, d), UiKit.matchTop(a, shown == 0 ? 10 : 6));
            shown++;
        }
        return card;
    }

    private View stripRow(Reading.Result result, long dayStart) {
        long dayEnd = dayStart + Reading.DAY;

        LinearLayout row = UiKit.row(a);

        TextView label = UiKit.text(a, md.format(new Date(dayStart)), 12, UiKit.C_SUB);
        row.addView(label, new LinearLayout.LayoutParams(
                UiKit.dp(a, 54), ViewGroup.LayoutParams.WRAP_CONTENT));

        List<long[]> ranges = new ArrayList<>();
        long onMs = 0;
        for (Reading.Screen s : result.screens) {
            long x = Math.max(s.start, dayStart);
            long y = Math.min(s.end, dayEnd);
            if (y > x) {
                ranges.add(new long[]{x, y});
                onMs += y - x;
            }
        }

        DayStripView strip = new DayStripView(a);
        strip.setDay(dayStart, dayEnd);
        strip.setOnRanges(ranges);
        strip.setProbe(new DayStripView.Probe() {
            @Override
            public void onProbe(DayStripView v, long time, boolean screenOn,
                                long rangeStart, long rangeEnd) {
                showProbe(v, time, screenOn, rangeStart, rangeEnd);
            }
        });
        strips.add(strip);

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                0, UiKit.dp(a, 20), 1f);
        slp.setMargins(0, 0, UiKit.dp(a, 10), 0);
        row.addView(strip, slp);

        row.addView(UiKit.text(a, UiKit.durShort(onMs), 12, UiKit.C_HINT), UiKit.wrap());
        return row;
    }

    /** 手指落点 -> 探针文案；同时把其它带子的游标清掉，保证全局只有一个 */
    private void showProbe(DayStripView v, long time, boolean screenOn,
                           long rangeStart, long rangeEnd) {
        for (DayStripView other : strips) {
            if (other != v) {
                other.clearCursor();
            }
        }
        if (probeView == null) {
            return;
        }
        String day = md.format(new Date(v.getDayStart()));
        String t = hm.format(new Date(time));
        long len = rangeEnd - rangeStart;
        String detail = screenOn
                ? "亮屏 · 这一段 " + UiKit.dur(len)
                : "锁屏 · 持续 " + UiKit.dur(len);
        probeView.setText(day + "   " + t + "   " + detail);
        probeView.setTextColor(screenOn ? 0xFF0F766E : 0xFF64748B);
    }

    // ---------------- 按 0 点切分 ----------------

    /**
     * 一次锁屏可能横跨 0 点，整段算到开始那天会让某天超过 24 小时。
     * 这里按 0 点切开，每段各算本日部分，两天的合计都不会超过 24 小时。
     */
    private List<Slice> sliceAll(List<Reading.Lock> locks) {
        List<Slice> out = new ArrayList<>();
        for (Reading.Lock l : locks) {
            if (l.ms() <= 0) {
                continue;
            }
            long day = dayStartOf(l.start);
            int guard = 0;
            while (day < l.end && guard++ < 40) {
                long dayEnd = day + Reading.DAY;
                long x = Math.max(l.start, day);
                long y = Math.min(l.end, dayEnd);
                if (y > x) {
                    boolean partial = (x != l.start) || (y != l.end);
                    out.add(new Slice(l, x, y, partial));
                }
                day = dayEnd;
            }
        }
        return out;
    }

    // ---------------- 按天列表 ----------------

    private void renderDays(List<Slice> slices) {
        Map<String, List<Slice>> byDay = new LinkedHashMap<>();
        for (int i = slices.size() - 1; i >= 0; i--) {
            Slice s = slices.get(i);
            String key = dayKeyFmt.format(new Date(s.start));
            List<Slice> list = byDay.get(key);
            if (list == null) {
                list = new ArrayList<>();
                byDay.put(key, list);
            }
            list.add(s);
        }

        for (Map.Entry<String, List<Slice>> en : byDay.entrySet()) {
            String key = en.getKey();
            List<Slice> list = en.getValue();
            root.addView(dayHeader(key, list), UiKit.matchTop(a, 16));

            LinearLayout body = new LinearLayout(a);
            body.setOrientation(LinearLayout.VERTICAL);
            dayBodies.put(key, body);
            root.addView(body, UiKit.match());

            if (isExpanded(key)) {
                fillDay(body, list);
                body.setVisibility(View.VISIBLE);
            } else {
                body.setVisibility(View.GONE);
            }
        }
    }

    private View dayHeader(String key, List<Slice> list) {
        long acc = 0;
        long longest = 0;
        for (Slice s : list) {
            acc += s.ms();
            longest = Math.max(longest, s.ms());
        }
        final long total = acc;
        final long longestMs = longest;

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiKit.dp(a, 6), UiKit.dp(a, 10), UiKit.dp(a, 6), UiKit.dp(a, 6));

        LinearLayout row = UiKit.row(a);
        box.addView(row, UiKit.match());
        row.addView(UiKit.textBold(a, dayLabel(key), 16, UiKit.C_TEXT), UiKit.weight());

        final TextView toggle = UiKit.text(a, isExpanded(key) ? "收起" : "展开", 12, UiKit.C_HINT);
        row.addView(toggle, UiKit.wrap());

        final TextView stats = UiKit.text(a,
                list.size() + " 次 · 合计 " + UiKit.dur(total)
                        + " · 最长一次 " + UiKit.dur(longestMs),
                12, UiKit.C_HINT);
        box.addView(stats, UiKit.matchTop(a, 2));

        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean nowExpanded = !isExpanded(key);
                expanded.put(key, nowExpanded);
                LinearLayout body = dayBodies.get(key);
                if (body != null) {
                    if (nowExpanded && body.getChildCount() == 0) {
                        fillDay(body, list);
                    }
                    body.setVisibility(nowExpanded ? View.VISIBLE : View.GONE);
                }
                toggle.setText(nowExpanded ? "收起" : "展开");
            }
        });
        return box;
    }

    private void fillDay(LinearLayout body, List<Slice> list) {
        body.removeAllViews();
        long max = 1;
        for (Slice s : list) {
            max = Math.max(max, s.ms());
        }
        int n = Math.min(CARD_LIMIT, list.size());
        for (int i = 0; i < n; i++) {
            body.addView(sliceCard(list.get(i), max), UiKit.matchTop(a, 8));
        }
        if (list.size() > n) {
            body.addView(UiKit.text(a,
                    "这一天还有 " + (list.size() - n) + " 段锁屏没显示（上限 " + CARD_LIMIT + "）",
                    12, UiKit.C_HINT), UiKit.matchTop(a, 6));
        }
    }

    private boolean isExpanded(String key) {
        Boolean v = expanded.get(key);
        if (v != null) {
            return v;
        }
        return key.equals(dayKeyFmt.format(new Date())) || key.equals(yesterdayKey());
    }

    private String yesterdayKey() {
        return dayKeyFmt.format(new Date(System.currentTimeMillis() - Reading.DAY));
    }

    private String dayLabel(String key) {
        if (key.equals(dayKeyFmt.format(new Date()))) {
            return "今天";
        }
        if (key.equals(yesterdayKey())) {
            return "昨天";
        }
        try {
            return dayTitleFmt.format(dayKeyFmt.parse(key));
        } catch (Throwable t) {
            return key;
        }
    }

    // ---------------- 单段锁屏 ----------------

    private View sliceCard(Slice s, long dayMax) {
        LinearLayout card = UiKit.glassCard(a);

        LinearLayout head = UiKit.row(a);
        card.addView(head, UiKit.match());

        View dot = UiKit.dot(a, 0xFF64748B, 8);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                UiKit.dp(a, 8), UiKit.dp(a, 8));
        dlp.setMargins(0, 0, UiKit.dp(a, 9), 0);
        head.addView(dot, dlp);

        TextView span = UiKit.text(a, rangeText(s), 14, UiKit.C_TEXT);
        span.setSingleLine(true);
        head.addView(span, UiKit.weight());

        head.addView(UiKit.text(a, UiKit.dur(s.ms()) + (s.src.ongoing && !s.partial ? " · 进行中" : ""),
                13, UiKit.C_SUB), UiKit.wrap());

        if (s.partial) {
            card.addView(UiKit.text(a,
                    "跨天 · 本日部分 · 整段 " + UiKit.dur(s.src.ms()) + "（"
                            + hm.format(new Date(s.src.start)) + " → "
                            + (s.src.ongoing ? "现在" : hm.format(new Date(s.src.end))) + "）",
                    11, UiKit.C_HINT), UiKit.matchTop(a, 6));
        }

        LinearLayout track = new LinearLayout(a);
        track.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(a, 4));
        tlp.setMargins(0, UiKit.dp(a, 9), 0, 0);
        card.addView(track, tlp);

        float ratio = dayMax <= 0 ? 0f : Math.max(0.02f, Math.min(1f, (float) s.ms() / dayMax));
        View fill = new View(a);
        GradientDrawable fg = new GradientDrawable();
        fg.setColor(0xFF94A3B8);
        fg.setCornerRadius(UiKit.dp(a, 2));
        fill.setBackground(fg);
        track.addView(fill, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, ratio));
        View rest = new View(a);
        GradientDrawable rg = new GradientDrawable();
        rg.setColor(0x26FFFFFF);
        rg.setCornerRadius(UiKit.dp(a, 2));
        rest.setBackground(rg);
        track.addView(rest, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(0.001f, 1f - ratio)));

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDetail(s);
            }
        });
        return card;
    }

    /** 段内起止；恰好停在 0 点的那一端显示 24:00 而不是 00:00 */
    private String rangeText(Slice s) {
        long dayStart = dayStartOf(s.start);
        long dayEnd = dayStart + Reading.DAY;

        String from = hm.format(new Date(s.start));
        String to;
        if (!s.src.ongoing && s.end == dayEnd) {
            to = "24:00";
        } else if (s.src.ongoing && s.end == s.src.end) {
            to = "现在";
        } else {
            to = hm.format(new Date(s.end));
        }
        return from + " → " + to;
    }

    private void showDetail(Slice s) {
        StringBuilder sb = new StringBuilder();
        sb.append(dayTitleFmt.format(new Date(s.start))).append(' ')
                .append(hms.format(new Date(s.start))).append(" 熄屏\n");
        if (s.src.ongoing && !s.partial) {
            sb.append("到现在还没亮屏\n");
        } else {
            sb.append(dayTitleFmt.format(new Date(s.end))).append(' ')
                    .append(hms.format(new Date(s.end))).append(" 亮屏\n");
        }
        sb.append("本段时长 ").append(UiKit.dur(s.ms()));
        if (s.partial) {
            sb.append("\n\n跨天，已按 0 点切开。整段 ")
                    .append(dayTitleFmt.format(new Date(s.src.start))).append(' ')
                    .append(hms.format(new Date(s.src.start))).append(" → ")
                    .append(dayTitleFmt.format(new Date(s.src.end))).append(' ')
                    .append(hms.format(new Date(s.src.end)))
                    .append("，共 ").append(UiKit.dur(s.src.ms()));
        }

        final String text = sb.toString();
        new AlertDialog.Builder(a)
                .setTitle("这一段锁屏")
                .setMessage(text)
                .setPositiveButton("复制", (d, w) -> copy(text))
                .setNegativeButton("关闭", null)
                .show();
    }

    private void copy(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("screentime", text));
                Toast.makeText(a, "已复制", Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable ignored) {
        }
    }

    private static long dayStartOf(long t) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(t);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
