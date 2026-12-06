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
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 「亮屏使用」页 */
class UsagePage {

    private static final int RANK_DEFAULT = 10;
    private static final int RANK_MAX = 30;
    private static final int CARD_LIMIT = 60;

    /** 一次亮屏按 0 点切开后，落在某一天里的那一段 */
    static class Slice {
        final Reading.Screen src;
        final long start;
        final long end;
        final boolean partial;
        final List<Reading.Seg> segs = new ArrayList<>();

        Slice(Reading.Screen src, long start, long end, boolean partial) {
            this.src = src;
            this.start = start;
            this.end = end;
            this.partial = partial;
        }

        long ms() {
            return end > start ? end - start : 0;
        }

        long appMs() {
            long s = 0;
            for (Reading.Seg g : segs) {
                s += g.ms();
            }
            return s;
        }
    }

    private final Activity a;
    private final Host host;

    private LinearLayout root;
    private Reading.Result data;

    private final Map<String, Boolean> expanded = new HashMap<>();
    private final Map<String, LinearLayout> dayBodies = new HashMap<>();
    private boolean rankExpanded;

    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat hms = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
    private final SimpleDateFormat dayTitleFmt =
            new SimpleDateFormat("M月d日 EEE", Locale.CHINA);
    private final SimpleDateFormat dayKeyFmt =
            new SimpleDateFormat("yyyyMMdd", Locale.getDefault());

    interface Host {
        void rerender();
    }

    UsagePage(Activity a, Host host) {
        this.a = a;
        this.host = host;
    }

    void build(LinearLayout container, Reading.Result result) {
        this.root = container;
        this.data = result;
        container.removeAllViews();
        dayBodies.clear();

        List<Reading.Screen> screens = result.screens;
        if (screens.isEmpty()) {
            container.addView(emptyHint("最近 7 天没有亮屏记录。"), UiKit.matchTop(a, 12));
            return;
        }
        container.addView(summaryCard(screens), UiKit.matchTop(a, 12));
        container.addView(rankCard(screens), UiKit.matchTop(a, 12));
        renderDays(sliceAll(screens));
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

    private View summaryCard(List<Reading.Screen> screens) {
        LinearLayout card = UiKit.glassCard(a);

        long totalMs = 0;
        long appMs = 0;
        Reading.Screen longest = null;
        long closed = 0;
        boolean ongoing = false;
        Set<String> days = new HashSet<>();
        for (Reading.Screen s : screens) {
            totalMs += s.ms();
            appMs += s.appMs();
            days.add(dayKeyFmt.format(new Date(s.start)));
            if (s.ongoing) {
                ongoing = true;
            } else {
                closed++;
            }
            if (longest == null || s.ms() > longest.ms()) {
                longest = s;
            }
        }
        final int dayCount = Math.max(1, days.size());

        card.addView(UiKit.textBold(a, UiKit.dur(totalMs), 30, UiKit.C_TEXT), UiKit.match());

        card.addView(UiKit.text(a,
                "最近 7 天亮屏合计 · 共 " + closed + " 次" + (ongoing ? "，另有一次进行中" : ""),
                13, UiKit.C_SUB), UiKit.matchTop(a, 6));

        LinearLayout avgRow = UiKit.row(a);
        card.addView(avgRow, UiKit.matchTop(a, 10));
        avgRow.addView(UiKit.text(a,
                "日均 " + UiKit.dur(Math.round((double) totalMs / dayCount))
                        + "  ·  应用内日均 " + UiKit.dur(Math.round((double) appMs / dayCount)),
                15, UiKit.C_TEXT), UiKit.weight());
        avgRow.addView(UiKit.text(a, "按 " + dayCount + " 天算", 11, UiKit.C_HINT), UiKit.wrap());

        int pct = totalMs > 0 ? (int) Math.round(appMs * 100.0 / totalMs) : 0;
        card.addView(UiKit.text(a,
                "应用内 " + UiKit.dur(appMs) + " · 占 " + pct + "%    ·    空闲/桌面 "
                        + UiKit.dur(Math.max(0, totalMs - appMs)),
                13, UiKit.C_SUB), UiKit.matchTop(a, 8));

        if (longest != null && longest.ms() > 0) {
            card.addView(UiKit.text(a,
                    "最长一次 " + UiKit.dur(longest.ms()) + " · "
                            + dayTitleFmt.format(new Date(longest.start)) + " "
                            + hm.format(new Date(longest.start)) + " 起",
                    12, UiKit.C_HINT), UiKit.matchTop(a, 6));
        }
        return card;
    }

    // ---------------- 排行 ----------------

    private View rankCard(List<Reading.Screen> screens) {
        Map<String, Long> sum = new HashMap<>();
        Map<String, Integer> cnt = new HashMap<>();
        for (Reading.Screen s : screens) {
            for (Reading.Seg seg : s.segs) {
                Long v = sum.get(seg.pkg);
                sum.put(seg.pkg, (v == null ? 0 : v) + seg.ms());
                Integer c = cnt.get(seg.pkg);
                cnt.put(seg.pkg, (c == null ? 0 : c) + 1);
            }
        }

        List<String> pkgs = new ArrayList<>(sum.keySet());
        Collections.sort(pkgs, (x, y) -> Long.compare(sum.get(y), sum.get(x)));

        LinearLayout card = UiKit.glassCard(a);

        LinearLayout head = UiKit.row(a);
        card.addView(head, UiKit.match());
        head.addView(UiKit.text(a, "最常用", 14, UiKit.C_SUB), UiKit.weight());

        TextView toggle = UiKit.text(a, "", 12, UiKit.C_ACCENT);
        toggle.setPadding(UiKit.dp(a, 10), UiKit.dp(a, 4), 0, UiKit.dp(a, 4));
        head.addView(toggle, UiKit.wrap());

        if (pkgs.size() > RANK_DEFAULT) {
            toggle.setText(rankExpanded ? "收起" : "展开全部 " + pkgs.size() + " 个");
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    rankExpanded = !rankExpanded;
                    rebuild();
                }
            });
        } else {
            toggle.setText("共 " + pkgs.size() + " 个");
            toggle.setTextColor(UiKit.C_HINT);
        }

        int limit = rankExpanded
                ? Math.min(RANK_MAX, pkgs.size())
                : Math.min(RANK_DEFAULT, pkgs.size());
        long max = pkgs.isEmpty() ? 1 : sum.get(pkgs.get(0));
        for (int i = 0; i < limit; i++) {
            String pkg = pkgs.get(i);
            card.addView(rankRow(pkg, sum.get(pkg), cnt.get(pkg), max), UiKit.match());
        }
        if (pkgs.size() > limit) {
            card.addView(UiKit.text(a, "还有 " + (pkgs.size() - limit) + " 个应用没列出",
                    12, UiKit.C_HINT), UiKit.matchTop(a, 8));
        }
        return card;
    }

    private View rankRow(String pkg, long ms, Integer cnt, long max) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, UiKit.dp(a, 9), 0, 0);

        LinearLayout head = UiKit.row(a);
        box.addView(head, UiKit.match());

        View dot = UiKit.dot(a, Palette.bar(pkg), 10);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                UiKit.dp(a, 10), UiKit.dp(a, 10));
        dlp.setMargins(0, 0, UiKit.dp(a, 8), 0);
        head.addView(dot, dlp);

        TextView name = UiKit.text(a, AppNames.label(a, pkg), 14, UiKit.C_TEXT);
        name.setSingleLine(true);
        head.addView(name, UiKit.weight());

        head.addView(UiKit.text(a, UiKit.dur(ms) + (cnt != null && cnt > 1 ? " · " + cnt + "次" : ""),
                13, UiKit.C_SUB), UiKit.wrap());

        LinearLayout track = new LinearLayout(a);
        track.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(a, 5));
        tlp.setMargins(0, UiKit.dp(a, 5), 0, 0);
        box.addView(track, tlp);

        float ratio = max <= 0 ? 0f : Math.max(0.02f, Math.min(1f, (float) ms / max));
        View fill = new View(a);
        GradientDrawable fg = new GradientDrawable();
        fg.setColor(Palette.bar(pkg));
        fg.setCornerRadius(UiKit.dp(a, 3));
        fill.setBackground(fg);
        track.addView(fill, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, ratio));
        View rest = new View(a);
        GradientDrawable rg = new GradientDrawable();
        rg.setColor(0x33FFFFFF);
        rg.setCornerRadius(UiKit.dp(a, 3));
        rest.setBackground(rg);
        track.addView(rest, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(0.001f, 1f - ratio)));

        return box;
    }

    // ---------------- 按 0 点切分 ----------------

    /**
     * 一次亮屏横跨 0 点时整段算到开始那天会让某天超过 24 小时。
     * 按 0 点切开，应用段跟着裁到本日部分，两天的合计都不会超过 24 小时。
     */
    private List<Slice> sliceAll(List<Reading.Screen> screens) {
        List<Slice> out = new ArrayList<>();
        for (Reading.Screen s : screens) {
            if (s.ms() <= 0) {
                continue;
            }
            long day = dayStartOf(s.start);
            int guard = 0;
            while (day < s.end && guard++ < 40) {
                long dayEnd = day + Reading.DAY;
                long x = Math.max(s.start, day);
                long y = Math.min(s.end, dayEnd);
                if (y > x) {
                    boolean partial = (x != s.start) || (y != s.end);
                    Slice slice = new Slice(s, x, y, partial);
                    for (Reading.Seg seg : s.segs) {
                        long p = Math.max(seg.start, x);
                        long q = Math.min(seg.end, y);
                        if (q > p) {
                            slice.segs.add(new Reading.Seg(seg.pkg, p, q));
                        }
                    }
                    out.add(slice);
                }
                day = dayEnd;
            }
        }
        return out;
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

    // ---------------- 时间线 ----------------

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
        int n = Math.min(CARD_LIMIT, list.size());
        for (int i = 0; i < n; i++) {
            body.addView(screenCard(list.get(i)), UiKit.matchTop(a, 8));
        }
        if (list.size() > n) {
            body.addView(UiKit.text(a,
                    "这一天还有 " + (list.size() - n) + " 次亮屏没显示（上限 " + CARD_LIMIT + "）",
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

    // ---------------- 单次亮屏 ----------------

    private View screenCard(Slice s) {
        LinearLayout card = UiKit.glassCard(a);

        LinearLayout head = UiKit.row(a);
        card.addView(head, UiKit.match());

        head.addView(UiKit.text(a, rangeText(s), 15, UiKit.C_TEXT), UiKit.weight());
        head.addView(UiKit.text(a, UiKit.dur(s.ms())
                        + (s.src.ongoing && !s.partial ? " · 进行中" : ""),
                13, UiKit.C_SUB), UiKit.wrap());

        card.addView(bar(s), barParams());

        TextView apps = UiKit.text(a, topText(s), 13, UiKit.C_SUB);
        apps.setPadding(0, UiKit.dp(a, 8), 0, 0);
        card.addView(apps, UiKit.match());

        if (s.partial) {
            card.addView(UiKit.text(a,
                    "跨天 · 本日部分 · 整段 " + UiKit.dur(s.src.ms()) + "（"
                            + hm.format(new Date(s.src.start)) + " → "
                            + (s.src.ongoing ? "现在" : hm.format(new Date(s.src.end))) + "）",
                    11, UiKit.C_HINT), UiKit.matchTop(a, 6));
        }

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDetail(s);
            }
        });
        return card;
    }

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

    private View bar(Slice s) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);

        if (s.segs.isEmpty() || s.ms() <= 0) {
            View flat = new View(a);
            GradientDrawable g = new GradientDrawable();
            g.setColor(0x33FFFFFF);
            g.setCornerRadius(UiKit.dp(a, 4));
            flat.setBackground(g);
            bar.addView(flat, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return bar;
        }

        for (int i = 0; i < s.segs.size(); i++) {
            Reading.Seg seg = s.segs.get(i);
            View v = new View(a);
            GradientDrawable g = new GradientDrawable();
            g.setColor(Palette.of(seg.pkg));
            g.setCornerRadius(UiKit.dp(a, 3));
            v.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, Math.max(0.5f, seg.ms() / 1000f));
            if (i > 0) {
                lp.setMarginStart(UiKit.dp(a, 1));
            }
            bar.addView(v, lp);
        }
        return bar;
    }

    private LinearLayout.LayoutParams barParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(a, 9));
        lp.setMargins(0, UiKit.dp(a, 10), 0, 0);
        return lp;
    }

    private String topText(Slice s) {
        if (s.segs.isEmpty()) {
            return "仅亮屏，没有记录到应用";
        }
        List<Reading.Seg> sorted = new ArrayList<>(s.segs);
        Collections.sort(sorted, (x, y) -> Long.compare(y.ms(), x.ms()));
        StringBuilder sb = new StringBuilder();
        int n = Math.min(4, sorted.size());
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                sb.append(" · ");
            }
            Reading.Seg seg = sorted.get(i);
            sb.append(AppNames.label(a, seg.pkg)).append(' ').append(UiKit.dur(seg.ms()));
        }
        if (sorted.size() > n) {
            sb.append(" · 等").append(sorted.size()).append("个");
        }
        return sb.toString();
    }

    // ---------------- 详情 ----------------

    private void showDetail(Slice s) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiKit.dp(a, 18);
        box.setPadding(pad, UiKit.dp(a, 6), pad, UiKit.dp(a, 6));

        box.addView(UiKit.text(a, dayTitleFmt.format(new Date(s.start)) + " "
                + hms.format(new Date(s.start)) + " → "
                + (s.src.ongoing && !s.partial ? "现在" : hms.format(new Date(s.end)))
                + " · " + UiKit.dur(s.ms()) + " · " + s.segs.size() + " 段",
                13, UiKit.C_HINT), UiKit.match());

        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        LinearLayout rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        sv.addView(rows, UiKit.match());
        box.addView(sv, UiKit.matchTop(a, 10));

        for (Reading.Seg seg : s.segs) {
            LinearLayout r = UiKit.row(a);
            r.setPadding(0, UiKit.dp(a, 6), 0, UiKit.dp(a, 6));
            rows.addView(r, UiKit.match());

            View dot = UiKit.dot(a, Palette.of(seg.pkg), 10);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    UiKit.dp(a, 10), UiKit.dp(a, 10));
            dlp.setMargins(0, 0, UiKit.dp(a, 8), 0);
            r.addView(dot, dlp);

            TextView t = UiKit.text(a, hms.format(new Date(seg.start)), 12, UiKit.C_HINT);
            LinearLayout.LayoutParams tlp = UiKit.wrap();
            tlp.setMargins(0, 0, UiKit.dp(a, 10), 0);
            r.addView(t, tlp);

            TextView name = UiKit.text(a, AppNames.label(a, seg.pkg), 14, UiKit.C_TEXT);
            name.setSingleLine(true);
            r.addView(name, UiKit.weight());

            r.addView(UiKit.text(a, UiKit.dur(seg.ms()), 13, UiKit.C_SUB), UiKit.wrap());
        }

        final String plain = plainText(s);
        new AlertDialog.Builder(a)
                .setTitle("这一次亮屏")
                .setView(box)
                .setPositiveButton("复制", (d, w) -> copy(plain))
                .setNegativeButton("关闭", null)
                .show();
    }

    private String plainText(Slice s) {
        StringBuilder sb = new StringBuilder();
        sb.append(dayTitleFmt.format(new Date(s.start))).append(' ')
                .append(hms.format(new Date(s.start))).append(" → ")
                .append(s.src.ongoing && !s.partial ? "现在" : hms.format(new Date(s.end)))
                .append("  ").append(UiKit.dur(s.ms())).append('\n');
        for (Reading.Seg seg : s.segs) {
            sb.append(hms.format(new Date(seg.start))).append('\t')
                    .append(AppNames.label(a, seg.pkg)).append('\t')
                    .append(UiKit.dur(seg.ms())).append('\t')
                    .append(seg.pkg).append('\n');
        }
        return sb.toString();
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

    private View emptyHint(String text) {
        LinearLayout card = UiKit.glassCard(a);
        card.addView(UiKit.text(a, text, 14, UiKit.C_SUB), UiKit.match());
        return card;
    }
}
