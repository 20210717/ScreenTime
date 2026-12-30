package com.yg.screentime;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.util.HashMap;
import java.util.Map;

/** 包名 -> 应用显示名，带内存缓存；拿不到就退回包名，不抛异常 */
public final class AppNames {

    private static final Map<String, String> CACHE = new HashMap<>();

    private AppNames() {
    }

    public static String label(Context c, String pkg) {
        if (pkg == null) {
            return c.getString(R.string.unknown_app);
        }
        String key = AppLocale.locale(c).toLanguageTag() + '\0' + pkg;
        String hit = CACHE.get(key);
        if (hit != null) {
            return hit;
        }
        String name = pkg;
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence cs = pm.getApplicationLabel(ai);
            if (cs != null && cs.length() > 0) {
                name = cs.toString();
            }
        } catch (Throwable ignored) {
            // Android 11+ 包可见性、应用已卸载等，都退回包名
        }
        CACHE.put(key, name);
        return name;
    }

    /** 系统界面这类噪音，不计入「用了哪些 App」 */
    public static boolean isNoise(String pkg) {
        return pkg == null
                || pkg.equals("com.android.systemui")
                || pkg.equals("android");
    }
}
