package com.professor.wifiplus.ui

import com.professor.wifiplus.Prefs

/** Main labels in Kurdish, Arabic and English. Kurdish is the default. */
object S {
    private val t: Map<String, Triple<String, String, String>> = mapOf(
        "home" to Triple("سەرەکی", "الرئيسية", "Home"),
        "devices" to Triple("ئامێرەکان", "الأجهزة", "Devices"),
        "family" to Triple("خێزان", "العائلة", "Family"),
        "more" to Triple("زیاتر", "المزيد", "More"),
        "speed" to Triple("تاقیکردنەوەی خێرایی", "اختبار السرعة", "Speed test"),
        "dns" to Triple("پشکنەری DNS", "فاحص DNS", "DNS checker"),
        "signal" to Triple("ئیشارەت و تاوەر", "الإشارة والبرج", "Signal & tower"),
        "usage" to Triple("داتا و پاکێج", "البيانات والباقة", "Data & plan"),
        "tools" to Triple("ئامرازەکانی تۆڕ", "أدوات الشبكة", "Network tools"),
        "security" to Triple("ئاسایش", "الأمان", "Security"),
        "hotspot" to Triple("هۆتسپۆت", "نقطة الاتصال", "Hotspot"),
        "settings" to Triple("ڕێکخستنەکان", "الإعدادات", "Settings"),
        "telegram" to Triple("بۆتی تێلێگرام", "بوت تيليجرام", "Telegram bot"),
        "reports" to Triple("ڕاپۆرتەکان", "التقارير", "Reports"),
        "about" to Triple("دەربارە", "حول", "About"),
        "search" to Triple("گەڕان", "بحث", "Search"),
        "apps" to Triple("ئەپەکانی مۆبایل", "تطبيقات الهاتف", "Phone apps"),
        "history" to Triple("مێژووی سایتەکان", "سجل المواقع", "Site history"),
        "health" to Triple("تەندروستیی مۆبایل", "صحة الهاتف", "Phone health"),
        "hello" to Triple("بەخێربێیت", "مرحباً", "Welcome"),
        "connected" to Triple("ئامێری بەستراو", "أجهزة متصلة", "Connected"),
        "today" to Triple("ئەمڕۆ", "اليوم", "Today"),
        "pause" to Triple("ڕاگرتنی ئینتەرنێت", "إيقاف الإنترنت", "Pause internet"),
        "resume" to Triple("بەردەوامبوون", "استئناف", "Resume"),
    )

    fun tr(key: String): String {
        val v = t[key] ?: return key
        return when (Prefs.effLang) { "ar" -> v.second; "en" -> v.third; else -> v.first }
    }
}
