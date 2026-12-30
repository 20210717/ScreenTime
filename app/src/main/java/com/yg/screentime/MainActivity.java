package com.yg.screentime;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 外壳：液态玻璃底 + 双页切换（亮屏使用 / 锁屏记录） */
public class MainActivity extends Activity implements UsagePage.Host {

    private static final long WINDOW = 7 * Reading.DAY;

    private ScrollView scroll;
    private LinearLayout contentRoot;
    private TextView tabUsage;
    private TextView tabLock;

    private int tab = 0;
    private Reading.Result data;
    private UsagePage usagePage;
    private LockPage lockPage;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLocale.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            boolean dark = UiTheme.isDark(this);
            getWindow().setStatusBarColor(UiTheme.statusBar(this));
            getWindow().setNavigationBarColor(UiTheme.navigationBar(this));
            int flags = 0;
            if (!dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable ignored) {
        }
        usagePage = new UsagePage(this, this);
        lockPage = new LockPage(this, this);
        buildShell();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    // ---------------- 外壳 ----------------

    private void buildShell() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new LiquidBackground(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        col.addView(header(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(tabBar(), tabBarParams());

        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.TRANSPARENT);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        contentRoot = new LinearLayout(this);
        contentRoot.setOrientation(LinearLayout.VERTICAL);
        contentRoot.setPadding(UiKit.dp(this, 16), 0, UiKit.dp(this, 16), UiKit.dp(this, 28));
        scroll.addView(contentRoot, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private View header() {
        LinearLayout h = UiKit.row(this);
        h.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 20), UiKit.dp(this, 20),
                UiKit.dp(this, 10));
        h.addView(UiKit.textBold(this, getString(R.string.app_name), 24, UiTheme.text(this)),
                UiKit.weight());

        TextView refresh = UiKit.text(this, getString(R.string.refresh), 13, UiTheme.accent(this));
        refresh.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 6), 0, UiKit.dp(this, 6));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refresh();
                Toast.makeText(MainActivity.this, R.string.refreshed, Toast.LENGTH_SHORT).show();
            }
        });
        h.addView(refresh, UiKit.wrap());
        return h;
    }

    private View tabBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(UiTheme.tabBar(this));
        g.setCornerRadius(UiKit.dp(this, 22));
        g.setStroke(UiKit.dp(this, 1), UiTheme.tabBarStroke(this));
        bar.setBackground(g);
        bar.setPadding(UiKit.dp(this, 5), UiKit.dp(this, 5), UiKit.dp(this, 5),
                UiKit.dp(this, 5));

        tabUsage = makeTab(getString(R.string.tab_usage));
        tabLock = makeTab(getString(R.string.tab_lock));
        tabUsage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchTab(0);
            }
        });
        tabLock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchTab(1);
            }
        });
        bar.addView(tabUsage, UiKit.weight());
        bar.addView(tabLock, UiKit.weight());
        return bar;
    }

    private LinearLayout.LayoutParams tabBarParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(UiKit.dp(this, 18), 0, UiKit.dp(this, 18), UiKit.dp(this, 12));
        return lp;
    }

    private TextView makeTab(String text) {
        TextView t = UiKit.textBold(this, text, 14, UiTheme.tabInactiveText(this));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, UiKit.dp(this, 11), 0, UiKit.dp(this, 11));
        return t;
    }

    private void switchTab(int t) {
        if (tab == t) {
            return;
        }
        tab = t;
        updateTabs();
        renderContent();
        scroll.scrollTo(0, 0);
    }

    private void updateTabs() {
        applyTabStyle(tabUsage, tab == 0);
        applyTabStyle(tabLock, tab == 1);
    }

    private void applyTabStyle(TextView t, boolean on) {
        if (on) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(UiTheme.tabActive(this));
            g.setCornerRadius(UiKit.dp(this, 17));
            t.setBackground(g);
            t.setTextColor(UiTheme.tabActiveText(this));
            t.setElevation(UiKit.dp(this, 2));
        } else {
            t.setBackground(null);
            t.setTextColor(UiTheme.tabInactiveText(this));
            t.setElevation(0);
        }
    }

    // ---------------- 数据 ----------------

    private void refresh() {
        if (scroll == null) {
            return;
        }
        int keepY = scroll.getScrollY();
        long now = System.currentTimeMillis();
        try {
            data = Reading.loadAll(this, now - WINDOW, now);
        } catch (Throwable t) {
            data = new Reading.Result();
        }
        updateTabs();
        renderContent();
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.scrollTo(0, keepY);
            }
        });
    }

    @Override
    public void rerender() {
        int keepY = scroll.getScrollY();
        renderContent();
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.scrollTo(0, keepY);
            }
        });
    }

    private void renderContent() {
        contentRoot.removeAllViews();

        if (!Reading.hasUsageAccess(this)) {
            contentRoot.addView(permissionCard(), UiKit.matchTop(this, 12));
            return;
        }
        if (data == null || data.isEmpty()) {
            LinearLayout card = UiKit.glassCard(this);
            card.addView(UiKit.text(this,
                    getString(R.string.empty_all),
                    14, UiTheme.sub(this)), UiKit.match());
            contentRoot.addView(card, UiKit.matchTop(this, 12));
            return;
        }

        if (tab == 0) {
            usagePage.build(contentRoot, data);
        } else {
            lockPage.build(contentRoot, data);
        }
    }

    private View permissionCard() {
        LinearLayout card = UiKit.glassCard(this);
        card.addView(UiKit.text(this,
                getString(R.string.permission_message),
                14, UiTheme.sub(this)), UiKit.match());

        Button b = new Button(this);
        b.setText(R.string.grant_access);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                gotoUsageAccess();
            }
        });
        card.addView(b, UiKit.matchTop(this, 10));
        return card;
    }

    private void gotoUsageAccess() {
        try {
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            Toast.makeText(this, R.string.grant_toast, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.grant_settings_failed,
                    Toast.LENGTH_LONG).show();
        }
    }
}
