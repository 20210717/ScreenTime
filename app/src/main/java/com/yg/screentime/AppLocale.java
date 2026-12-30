package com.yg.screentime;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;

import java.util.Locale;

/** 把整个 App 的资源、日期和时长格式锁定到系统首选语言对应的中/英文。 */
final class AppLocale {

    private AppLocale() {
    }

    static Locale locale(Context c) {
        LocaleList locales = c.getResources().getConfiguration().getLocales();
        return locales.size() > 0 ? locales.get(0) : Locale.ENGLISH;
    }

    static Context wrap(Context base) {
        LocaleList systemLocales = Resources.getSystem().getConfiguration().getLocales();
        Locale systemPrimary = systemLocales.size() > 0 ? systemLocales.get(0) : null;
        Locale target = LanguagePolicy.localeFor(systemPrimary == null
                ? null : systemPrimary.getLanguage());
        Locale.setDefault(target);

        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(target);
        return base.createConfigurationContext(config);
    }
}
