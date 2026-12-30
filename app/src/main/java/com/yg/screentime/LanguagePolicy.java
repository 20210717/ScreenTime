package com.yg.screentime;

import java.util.Locale;

/** 语言策略：系统首选语言是中文就用中文，其余一律用英文。 */
final class LanguagePolicy {

    private LanguagePolicy() {
    }

    static Locale localeFor(String language) {
        return language != null && "zh".equalsIgnoreCase(language)
                ? Locale.SIMPLIFIED_CHINESE
                : Locale.ENGLISH;
    }
}
