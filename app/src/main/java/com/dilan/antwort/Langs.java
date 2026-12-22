package com.dilan.antwort;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** භාෂා තුනක් වෙන වෙනම: මගේ (කියවන/ලියන), reply යවන, සහ app එකේ. */
final class Langs {
    private Langs() {}

    /** පරිවර්තනයට තෝරන්න පුළුවන් ඒවා. නම් phone එකෙන්ම එනවා. */
    static final String[] ALL = {"de", "en", "si", "ta", "hi", "tr", "uk", "ar", "pl", "ro", "ru", "es", "fr", "it", "pt",
            "nl", "el", "bg", "hr", "sr", "bs", "sq", "mk", "hu", "cs", "sk", "sl", "lt", "lv", "et", "da", "sv", "nb", "fi",
            "fa", "ps", "ku", "ckb", "ur", "bn", "pa", "gu", "mr", "ne", "te", "ml", "kn", "vi", "th", "id", "ms", "fil",
            "zh-Hans", "zh-Hant", "ja", "ko", "he", "ka", "hy", "az", "kk", "uz", "am", "ti", "so", "sw", "ha", "yo", "ig"};
    /** App එකේ buttons පරිවර්තනය කරලා තියෙන ඒවා. */
    static final String[] UI = {"en", "si", "ta", "hi", "tr", "uk", "ar", "pl"};

    static String english(String code) { return Locale.forLanguageTag(code).getDisplayName(Locale.ENGLISH); }

    static String name(String code, Locale in) {
        String s = Locale.forLanguageTag(code).getDisplayName(in);
        return s.isEmpty() ? code : s.substring(0, 1).toUpperCase(in) + s.substring(1);
    }

    static String own(String code) { return name(code, Locale.forLanguageTag(code)); }

    /** "Sinhala · සිංහල": list එක පිළිවෙල වෙන්නෙත් මුල් නමෙන් */
    static String label(String code, Locale in) {
        String a = own(code), b = name(code, in);
        return a.equalsIgnoreCase(b) ? a : b + " · " + a;
    }

    /** Phone එකේ භාෂාව list එකේ තියෙනවා නම් ඒක, නැත්නම් English. */
    static String phone() {
        Locale l = Locale.getDefault();
        String tag = l.getLanguage().equals("zh") ? ("Hant".equals(l.getScript()) || "TW".equals(l.getCountry())
                || "HK".equals(l.getCountry()) ? "zh-Hant" : "zh-Hans") : l.getLanguage();
        for (String c : ALL) if (c.equals(tag)) return c;
        return "en";
    }

    /** first එක උඩින්ම, අනිත් ඒවා නමේ පිළිවෙලට. */
    static List<String> sorted(String first, Locale in) {
        List<String> l = new ArrayList<>();
        for (String c : ALL) if (!c.equals(first)) l.add(c);
        java.text.Collator k = java.text.Collator.getInstance(in);
        l.sort((a, b) -> k.compare(name(a, in), name(b, in)));
        l.add(0, first);
        return l;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("app", Context.MODE_PRIVATE); }

    /** App language එක තෝරලා නම් ඒකෙන්, නැත්නම් phone එකේ එකෙන්. */
    static Context wrap(Context c) {
        String ui = prefs(c).getString("ui", "");
        if (ui.isEmpty()) return c;
        Configuration f = new Configuration(c.getResources().getConfiguration());
        f.setLocale(Locale.forLanguageTag(ui));
        return c.createConfigurationContext(f);
    }
}
