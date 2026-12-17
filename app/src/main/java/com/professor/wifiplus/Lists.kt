package com.professor.wifiplus

/** Built-in lists: site categories, app groups, DNS servers, MAC vendors. */
object Lists {

    // ---------- categories (Kurdish labels) ----------
    const val CAT_SOCIAL = "سۆشیاڵ میدیا"
    const val CAT_VIDEO = "ڤیدیۆ"
    const val CAT_GAMES = "یاری"
    const val CAT_STUDY = "خوێندن"
    const val CAT_CHAT = "نامەناردن"
    const val CAT_SEARCH = "گەڕان"
    const val CAT_SHOP = "بازاڕکردن"
    const val CAT_NEWS = "هەواڵ"
    const val CAT_ADS = "ڕێکلام"
    const val CAT_ADULT = "گەورەساڵان"
    const val CAT_SYSTEM = "سیستەم"
    const val CAT_OTHER = "هیتر"

    val categories = listOf(CAT_SOCIAL, CAT_VIDEO, CAT_GAMES, CAT_STUDY, CAT_CHAT, CAT_SEARCH, CAT_SHOP, CAT_NEWS, CAT_ADS, CAT_ADULT, CAT_SYSTEM, CAT_OTHER)

    private val catMap: Map<String, List<String>> = mapOf(
        CAT_SOCIAL to listOf("facebook.com", "fbcdn.net", "instagram.com", "cdninstagram.com", "tiktok.com", "tiktokcdn.com", "tiktokv.com", "byteoversea.com", "ibytedtos.com", "musical.ly", "snapchat.com", "sc-cdn.net", "snapkit.com", "twitter.com", "x.com", "twimg.com", "threads.net", "reddit.com", "redd.it", "pinterest.com", "linkedin.com", "likee.video", "kwai.com"),
        CAT_VIDEO to listOf("youtube.com", "googlevideo.com", "ytimg.com", "youtu.be", "netflix.com", "nflxvideo.net", "shahid.mbc.net", "twitch.tv", "ttvnw.net", "primevideo.com", "disneyplus.com", "vimeo.com", "dailymotion.com", "osn.com", "kick.com"),
        CAT_GAMES to listOf("pubgmobile.com", "igamecj.com", "gpubgm.com", "proximabeta.com", "freefiremobile.com", "garena.com", "roblox.com", "rbxcdn.com", "epicgames.com", "fortnite.com", "supercell.com", "clashofclans.com", "brawlstars.com", "steampowered.com", "steamcommunity.com", "playstation.net", "xboxlive.com", "minecraft.net", "activision.com", "callofduty.com", "ea.com", "riotgames.com", "mobilelegends.com", "moonton.com", "unity3d.com"),
        CAT_STUDY to listOf("wikipedia.org", "khanacademy.org", "classroom.google.com", "coursera.org", "edx.org", "duolingo.com", "udemy.com", "quizlet.com", "britannica.com", "zoom.us", "meet.google.com", "moodle.org", "edu.krd", "uod.ac", "su.edu.krd", "brainly.com", "wolframalpha.com", "translate.google.com", "chatgpt.com", "claude.ai", "scholar.google.com"),
        CAT_CHAT to listOf("whatsapp.com", "whatsapp.net", "telegram.org", "t.me", "telegram.me", "viber.com", "signal.org", "messenger.com", "discord.com", "discord.gg", "discordapp.com", "imo.im", "skype.com"),
        CAT_SEARCH to listOf("google.com", "bing.com", "duckduckgo.com", "yahoo.com", "yandex.com"),
        CAT_SHOP to listOf("amazon.com", "aliexpress.com", "temu.com", "shein.com", "ebay.com", "noon.com", "miswag.com"),
        CAT_NEWS to listOf("rudaw.net", "kurdistan24.net", "bbc.com", "bbc.co.uk", "aljazeera.net", "cnn.com", "nrttv.com", "kurdsat.tv", "basnews.com"),
        CAT_ADS to listOf("doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com", "admob.com", "adnxs.com", "applovin.com", "applvn.com", "unityads.unity3d.com", "ads.tiktok.com", "an.facebook.com", "taboola.com", "outbrain.com", "criteo.com", "moatads.com", "adcolony.com", "vungle.com", "ironsrc.com", "inmobi.com", "pubmatic.com", "rubiconproject.com", "scorecardresearch.com", "appsflyer.com", "adjust.com", "crashlytics.com", "app-measurement.com"),
        CAT_ADULT to listOf("pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "redtube.com", "youporn.com", "onlyfans.com", "chaturbate.com", "stripchat.com", "spankbang.com", "eporner.com", "brazzers.com", "livejasmin.com", "bongacams.com", "cam4.com", "porn.com", "tube8.com", "beeg.com", "motherless.com", "rule34.xxx"),
        CAT_SYSTEM to listOf("gstatic.com", "googleapis.com", "gvt1.com", "gvt2.com", "apple.com", "icloud.com", "mzstatic.com", "microsoft.com", "windows.com", "msftconnecttest.com", "samsung.com", "samsungcloud.com", "xiaomi.com", "miui.com", "cloudflare.com", "akamaihd.net", "akamaized.net", "amazonaws.com", "cloudfront.net", "connectivitycheck.gstatic.com", "android.com"),
    )

    private val tldCat = mapOf("xxx" to CAT_ADULT, "porn" to CAT_ADULT, "sex" to CAT_ADULT, "adult" to CAT_ADULT, "edu" to CAT_STUDY)

    fun category(domain: String): String {
        val d = domain.lowercase()
        for ((cat, list) in catMap) if (list.any { d == it || d.endsWith(".$it") }) return cat
        val tld = d.substringAfterLast('.')
        tldCat[tld]?.let { return it }
        if (d.contains(".edu.") || d.contains(".ac.")) return CAT_STUDY
        return CAT_OTHER
    }

    /** Short name for "base domain" (e.g. m.youtube.com -> youtube.com). */
    fun base(domain: String): String {
        val parts = domain.lowercase().trimEnd('.').split('.')
        if (parts.size <= 2) return parts.joinToString(".")
        val sld = parts[parts.size - 2]
        val take = if (sld in setOf("co", "com", "net", "org", "edu", "gov", "ac") && parts.last().length == 2) 3 else 2
        return parts.takeLast(take).joinToString(".")
    }

    // ---------- app groups (for per-app time limits) ----------
    val apps: Map<String, List<String>> = linkedMapOf(
        "TikTok" to listOf("tiktok.com", "tiktokcdn.com", "tiktokv.com", "byteoversea.com", "ibytedtos.com", "musical.ly", "tiktokcdn-us.com"),
        "YouTube" to listOf("youtube.com", "googlevideo.com", "ytimg.com", "youtu.be", "youtubei.googleapis.com"),
        "Instagram" to listOf("instagram.com", "cdninstagram.com"),
        "Facebook" to listOf("facebook.com", "fbcdn.net", "messenger.com"),
        "Snapchat" to listOf("snapchat.com", "sc-cdn.net", "snapkit.com", "snap-dev.net"),
        "Telegram" to listOf("telegram.org", "t.me", "telegram.me"),
        "WhatsApp" to listOf("whatsapp.com", "whatsapp.net"),
        "PUBG" to listOf("pubgmobile.com", "igamecj.com", "gpubgm.com", "proximabeta.com"),
        "Free Fire" to listOf("freefiremobile.com", "garena.com"),
        "Roblox" to listOf("roblox.com", "rbxcdn.com"),
        "Netflix" to listOf("netflix.com", "nflxvideo.net"),
        "Twitch" to listOf("twitch.tv", "ttvnw.net"),
        "Discord" to listOf("discord.com", "discord.gg", "discordapp.com"),
    )

    fun appOf(domain: String): String? {
        val d = domain.lowercase()
        for ((app, list) in apps) if (list.any { d == it || d.endsWith(".$it") }) return app
        return null
    }

    fun matches(domain: String, list: Collection<String>): Boolean {
        val d = domain.lowercase()
        return list.any { val s = it.trim().lowercase(); s.isNotEmpty() && (d == s || d.endsWith(".$s")) }
    }

    fun inCat(domain: String, cat: String): Boolean = matches(domain, catMap[cat] ?: emptyList()) || category(domain) == cat

    // ---------- security ----------
    val malware = listOf("malware.testing.google.test", "testsafebrowsing.appspot.com", "coinhive.com", "coin-hive.com", "cryptoloot.pro", "jsecoin.com", "minero.cc", "webminepool.com", "grabify.link", "iplogger.org", "iplogger.com", "2no.co", "yip.su", "blasze.com", "ps3cfw.com")
    val phishingWords = listOf("login-verify", "account-verify", "secure-update", "free-uc", "freeuc", "free-diamonds", "pubg-uc", "verify-account", "paypal-secure", "appleid-verify", "facebook-security", "instagram-verify", "binance-gift")

    fun isMalicious(domain: String): Boolean {
        val d = domain.lowercase()
        return matches(d, malware) || phishingWords.any { d.contains(it) }
    }

    // ---------- updates / big downloads ----------
    val updateDomains = listOf("windowsupdate.com", "update.microsoft.com", "delivery.mp.microsoft.com", "dl.delivery.mp.microsoft.com", "tlu.dl.delivery.mp.microsoft.com", "swcdn.apple.com", "swdist.apple.com", "updates.cdn-apple.com", "steamcontent.com", "dl.playstation.net", "assets1.xboxlive.com", "epicgames-download1.akamaized.net", "download.epicgames.com", "ota.googlezip.net", "fota-cloud-dn.ospserver.net", "akamai.steamstatic.com")

    // ---------- study allow-list (strict study mode) ----------
    val studyAllow = listOf("google.com", "gstatic.com", "googleapis.com", "googleusercontent.com", "wikipedia.org", "wikimedia.org", "khanacademy.org", "kastatic.org", "kasandbox.org", "classroom.google.com", "docs.google.com", "drive.google.com", "coursera.org", "edx.org", "duolingo.com", "quizlet.com", "zoom.us", "meet.google.com", "britannica.com", "wolframalpha.com", "translate.google.com", "edu.krd", "moodle.org", "cloudflare.com", "apple.com", "icloud.com", "microsoft.com", "office.com", "live.com", "msftconnecttest.com", "android.com", "samsung.com")

    // ---------- safe search ----------
    val safeSearchMap = mapOf(
        "google" to "forcesafesearch.google.com",
        "youtube.com" to "restrict.youtube.com",
        "m.youtube.com" to "restrict.youtube.com",
        "youtubei.googleapis.com" to "restrict.youtube.com",
        "youtube-nocookie.com" to "restrict.youtube.com",
        "bing.com" to "strict.bing.com",
        "duckduckgo.com" to "safe.duckduckgo.com",
    )

    fun safeSearchTarget(domain: String): String? {
        val d = domain.lowercase()
        if (d == "google.com" || d == "www.google.com" || Regex("^(www\\.)?google\\.[a-z.]{2,6}$").matches(d)) return "forcesafesearch.google.com"
        if (d == "youtube.com" || d == "www.youtube.com" || d == "m.youtube.com" || d == "youtubei.googleapis.com" || d == "www.youtube-nocookie.com") return "restrict.youtube.com"
        if (d == "bing.com" || d == "www.bing.com") return "strict.bing.com"
        if (d == "duckduckgo.com" || d == "www.duckduckgo.com") return "safe.duckduckgo.com"
        return null
    }

    // ---------- DNS servers ----------
    data class DnsServer(val name: String, val ip: String, val dot: String, val note: String)

    val dnsServers = listOf(
        DnsServer("Cloudflare", "1.1.1.1", "one.one.one.one", "خێرا و پارێزراو"),
        DnsServer("Google", "8.8.8.8", "dns.google", "جێگیر"),
        DnsServer("Quad9", "9.9.9.9", "dns.quad9.net", "سایتە مەترسیدارەکان بلۆک دەکات"),
        DnsServer("AdGuard", "94.140.14.14", "dns.adguard-dns.com", "ڕێکلام بلۆک دەکات"),
        DnsServer("AdGuard Family", "94.140.14.15", "family.adguard-dns.com", "ڕێکلام و سایتی گەورەساڵان"),
        DnsServer("Cloudflare Family", "1.1.1.3", "family.cloudflare-dns.com", "بۆ خێزان"),
        DnsServer("OpenDNS", "208.67.222.222", "", "Cisco"),
        DnsServer("CleanBrowsing", "185.228.168.9", "security-filter-dns.cleanbrowsing.org", "پارێزراو"),
        DnsServer("Control D", "76.76.2.0", "p0.freedns.controld.com", "خێرا"),
        DnsServer("NextDNS", "45.90.28.0", "dns.nextdns.io", "ڕێکخستن لە ماڵپەڕ"),
    )

    // ---------- MAC vendors (first 3 bytes) ----------
    private val oui = mapOf(
        "00:1A:11" to "Google", "3C:5A:B4" to "Google", "F4:F5:D8" to "Google", "54:60:09" to "Google",
        "F0:18:98" to "Apple", "A4:83:E7" to "Apple", "3C:22:FB" to "Apple", "BC:D0:74" to "Apple", "F4:0F:24" to "Apple", "AC:BC:32" to "Apple", "DC:A9:04" to "Apple", "8C:85:90" to "Apple", "28:CF:E9" to "Apple", "00:1C:B3" to "Apple",
        "8C:F5:A3" to "Samsung", "5C:0A:5B" to "Samsung", "A0:CB:FD" to "Samsung", "34:14:5F" to "Samsung", "F8:04:2E" to "Samsung", "00:16:32" to "Samsung", "E4:7D:BD" to "Samsung", "C0:BD:D1" to "Samsung", "84:25:DB" to "Samsung",
        "64:CC:2E" to "Xiaomi", "28:6C:07" to "Xiaomi", "9C:99:A0" to "Xiaomi", "F8:A4:5F" to "Xiaomi", "78:11:DC" to "Xiaomi", "50:8F:4C" to "Xiaomi",
        "00:E0:4C" to "Realtek", "48:5D:60" to "Huawei", "00:9A:CD" to "Huawei", "D0:7A:B5" to "Huawei", "E8:CD:2D" to "Huawei",
        "B0:E2:35" to "Xiaomi", "AC:C1:EE" to "Xiaomi", "94:65:2D" to "OnePlus", "C0:EE:FB" to "OnePlus",
        "A4:50:46" to "Xiaomi", "E0:B9:4D" to "Shenzhen", "70:3A:51" to "Xiaomi",
        "B8:27:EB" to "Raspberry Pi", "DC:A6:32" to "Raspberry Pi",
        "00:50:F2" to "Microsoft", "28:18:78" to "Microsoft", "7C:1E:52" to "Microsoft", "00:15:5D" to "Microsoft",
        "00:D9:D1" to "Sony", "FC:0F:E6" to "Sony", "70:9E:29" to "Sony PlayStation", "00:04:1F" to "Sony PlayStation",
        "3C:A0:67" to "LG", "A8:23:FE" to "LG", "10:68:3F" to "LG",
        "18:31:BF" to "ASUS", "04:D4:C4" to "ASUS", "F0:79:59" to "ASUS",
        "D8:BB:C1" to "Intel", "A4:C3:F0" to "Intel", "8C:8D:28" to "Intel", "F4:8C:50" to "Intel", "3C:A9:F4" to "Intel", "AC:ED:5C" to "Intel",
        "34:E6:D7" to "Dell", "F8:B1:56" to "Dell", "3C:52:82" to "HP", "9C:B6:54" to "HP", "70:5A:0F" to "HP",
        "F4:8E:38" to "Lenovo", "54:EE:75" to "Lenovo", "C8:5B:76" to "Lenovo",
        "60:AB:67" to "Xiaomi", "E8:6F:38" to "TCL", "BC:7E:8B" to "Samsung TV", "8C:79:F5" to "Samsung TV",
        "68:FF:7B" to "TP-Link", "50:C7:BF" to "TP-Link", "98:DA:C4" to "TP-Link",
        "24:F5:A2" to "Belkin", "00:0D:4B" to "Roku", "B0:A7:37" to "Roku", "44:65:0D" to "Amazon", "FC:65:DE" to "Amazon",
        "38:1D:D9" to "OPPO", "A8:1B:5A" to "OPPO", "88:D5:0C" to "OPPO", "64:A2:F9" to "OnePlus",
        "A0:8C:FD" to "HP Printer", "00:1E:0B" to "HP", "2C:FD:A1" to "ASUS", "1C:87:2C" to "ASUS",
        "D4:6E:0E" to "TP-Link", "00:26:5A" to "D-Link", "B8:A1:75" to "Roku", "7C:2E:BD" to "Google",
        "C8:3A:6B" to "Roku", "48:E7:DA" to "AzureWave", "E0:D0:83" to "Samsung", "10:3D:0A" to "Hui Zhou",
        "44:07:0B" to "Google", "D8:6C:63" to "Google", "70:BB:E9" to "Xiaomi", "0C:C4:13" to "Google",
        "9C:5C:F9" to "Sony", "E8:9E:B4" to "Hon Hai", "28:16:A8" to "Microsoft", "60:45:BD" to "Microsoft",
        "C4:9D:ED" to "Microsoft", "98:5F:D3" to "Microsoft Xbox", "7C:ED:8D" to "Microsoft Xbox",
        "00:24:E4" to "Withings", "00:04:4B" to "NVIDIA", "48:B0:2D" to "NVIDIA",
        "88:57:EE" to "Buffalo", "40:4E:36" to "HTC", "B4:CE:F6" to "HTC",
        "18:B4:30" to "Nest", "64:16:66" to "Nest", "34:CE:00" to "Xiaomi", "04:CF:8C" to "Xiaomi",
        "F0:6E:0B" to "Microsoft", "A0:99:9B" to "Apple", "70:56:81" to "Apple", "D0:03:4B" to "Apple",
        "40:B0:76" to "ASUS", "9C:2E:A1" to "Xiaomi", "20:34:FB" to "Xiaomi", "08:21:EF" to "Samsung",
        "CC:07:AB" to "Samsung", "30:07:4D" to "Samsung", "BC:72:B1" to "Samsung", "50:01:BB" to "Samsung",
        "08:EE:8B" to "Samsung", "24:18:1D" to "Samsung", "A8:9F:BA" to "Samsung", "C8:14:79" to "Samsung",
        "24:DA:33" to "Huawei", "F4:63:1F" to "Huawei", "80:B6:86" to "Huawei", "2C:AB:00" to "Huawei",
        "D4:61:9D" to "Apple", "F0:D1:A9" to "Apple", "98:01:A7" to "Apple", "8C:2D:AA" to "Apple",
    )

    fun vendor(mac: String): String {
        val m = mac.uppercase()
        if (m.length < 8) return ""
        if (isRandomMac(m)) return ""
        return oui[m.substring(0, 8)] ?: ""
    }

    /** Locally-administered (randomized) MAC, used by modern phones for privacy. */
    fun isRandomMac(mac: String): Boolean {
        val first = mac.take(2).toIntOrNull(16) ?: return false
        return (first and 0x02) != 0
    }

    /** Guesses a device type id from hostname / vendor. */
    fun guessType(hostname: String, vendor: String, mac: String): String {
        val h = (hostname + " " + vendor).lowercase()
        return when {
            Regex("iphone|android|galaxy|sm-|redmi|xiaomi|oppo|vivo|huawei|honor|pixel|oneplus|realme|poco|infinix|tecno").containsMatchIn(h) -> "phone"
            Regex("ipad|tab|tablet").containsMatchIn(h) -> "tablet"
            Regex("desktop|laptop|macbook|windows|pc|dell|hp|lenovo|asus|acer|intel|thinkpad|imac").containsMatchIn(h) -> "laptop"
            Regex("tv|roku|chromecast|firestick|shield|bravia|tcl|webos|tizen").containsMatchIn(h) -> "tv"
            Regex("playstation|ps4|ps5|xbox|nintendo|switch").containsMatchIn(h) -> "game"
            Regex("printer|epson|canon|brother").containsMatchIn(h) -> "printer"
            isRandomMac(mac) -> "phone"
            else -> "other"
        }
    }

    fun typeName(t: String): String = when (t) {
        "phone" -> "مۆبایل"
        "tablet" -> "تابلێت"
        "laptop" -> "کۆمپیوتەر"
        "tv" -> "تیڤی"
        "game" -> "ئامێری یاری"
        "printer" -> "پرینتەر"
        else -> "ئامێری نەناسراو"
    }

    // ---------- LTE band from EARFCN ----------
    private val lteBands = listOf(
        Triple(1, 0, 599), Triple(2, 600, 1199), Triple(3, 1200, 1949), Triple(4, 1950, 2399), Triple(5, 2400, 2649),
        Triple(7, 2750, 3449), Triple(8, 3450, 3799), Triple(12, 5010, 5179), Triple(13, 5180, 5279), Triple(17, 5730, 5849),
        Triple(20, 6150, 6449), Triple(25, 8040, 8689), Triple(26, 8690, 9039), Triple(28, 9210, 9659), Triple(38, 37750, 38249),
        Triple(39, 38250, 38649), Triple(40, 38650, 39649), Triple(41, 39650, 41589), Triple(42, 41590, 43589), Triple(43, 43590, 45589),
    )

    fun lteBand(earfcn: Int): Int = lteBands.firstOrNull { earfcn in it.second..it.third }?.first ?: 0

    fun bandFreq(band: Int): String = when (band) {
        1 -> "2100MHz"; 2 -> "1900MHz"; 3 -> "1800MHz"; 4 -> "1700MHz"; 5 -> "850MHz"; 7 -> "2600MHz"; 8 -> "900MHz"
        20 -> "800MHz"; 28 -> "700MHz"; 38 -> "2600MHz TDD"; 40 -> "2300MHz TDD"; 41 -> "2500MHz TDD"; 42, 43 -> "3500MHz TDD"
        else -> ""
    }
}
