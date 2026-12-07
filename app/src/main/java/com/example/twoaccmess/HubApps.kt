package com.example.twoaccmess

import java.net.URI
import java.util.Locale

/**
 * The apps the hub can host. Each entry is one HTTPS entry point plus the hosts its main-frame
 * navigation may use, so a slot can hold a session per app without inventing a native integration.
 *
 * [packages] lists the installed apps whose phone notifications this build can attribute to a slot.
 * An app without packages is web-only: it raises no "Account X has a message" card from notifications,
 * though a space for it that is open right now still badges off its own tab title ([WebUnread]).
 * Packages are left empty where a phone app mixes messages with likes/job alerts/feed noise (Facebook),
 * because a card titled "Account X has a message" has to stay accurate.
 */
data class HubApp(
    val id: String,
    val label: String,
    val home: String,
    val hosts: List<String>,
    val accent: Int,
    val note: String,
    /** Installed package names that post this app's notifications. Empty means web-only. */
    val packages: List<String> = emptyList(),
    /**
     * True when this service's *phone* layout has no messages view, so a fresh space for it must ask for
     * the desktop site or the user never reaches their chats at all. Measured against the live sites; see
     * [WebSessionPolicy.defaultDesktop]. Where the phone layout does have the messages page, it stays the
     * default, because that is the layout the service builds to fit an arbitrary screen width.
     *
     * Messenger and Instagram are in this group: the phone user agent takes Facebook's messages page to the
     * legacy `m.facebook.com` route (measured 12 November 2026, see [WebSessionPolicy.defaultDesktop]) and
     * Instagram's phone web layout has no direct inbox at all. Both used to work here on the desktop layout.
     *
     * AI sites do not use this to disguise their WebView as a desktop browser: identity providers can
     * reject embedded sign-in regardless of layout, so the AI entries use the supported system-browser
     * fallback instead.
     */
    val desktopSite: Boolean = false,
    /** Which group of the picker this app belongs to. See [HubApps.KIND_SOCIAL] and [HubApps.KIND_AI]. */
    val kind: String = HubApps.KIND_SOCIAL,
) {
    /** True only for apps whose phone notifications this build can observe. */
    val observed: Boolean get() = packages.isNotEmpty()
}

object HubApps {
    const val DEFAULT_ID = "messenger"
    const val MESSENGER_ID = "messenger"
    const val KIND_SOCIAL = "social"
    const val KIND_AI = "ai"
    /** Mailboxes. One space is one signed-in mailbox, so two Gmail accounts are two spaces. */
    const val KIND_MAIL = "mail"

    val MESSENGER = HubApp(
        "messenger", "Messenger", "https://www.facebook.com/messages/", listOf("facebook.com", "messenger.com"),
        0xFF5375FF.toInt(), "Facebook's messages page, opened on the Facebook website. Starts on the desktop site because the phone layout is redirected away from the messages page; your own switch in Options still wins. Cards need a Messenger installation bound to the slot.",
        listOf(MESSENGER_PACKAGE), desktopSite = true,
    )
    val FACEBOOK = HubApp("facebook", "Facebook", "https://www.facebook.com/", listOf("facebook.com", "messenger.com"),
        0xFF1877F2.toInt(), "The Facebook website, including its messages page. Facebook's own notifications mix likes, comments and page posts with messages, so this app raises no cards from them; Messenger carries those, while a Facebook space that is open still badges its slot off its own tab title.")
    val INSTAGRAM = HubApp("instagram", "Instagram", "https://www.instagram.com/direct/inbox/",
        listOf("instagram.com", "facebook.com"), 0xFFE1306C.toInt(),
        "Instagram direct messages. Starts on the desktop site, which keeps the direct inbox reachable; Instagram's phone web layout is built to hand you off to the phone app and does not offer the inbox. Cards need this app in exactly one slot.",
        listOf("com.instagram.android"), desktopSite = true)
    val WHATSAPP = HubApp("whatsapp", "WhatsApp", "https://web.whatsapp.com/",
        listOf("whatsapp.com", "whatsapp.net"), 0xFF25D366.toInt(),
        "WhatsApp Web needs you to link this phone by QR code, and this space asks for the desktop site because WhatsApp Web's phone layout serves its own landing page instead of the chat list. Cards need this app in exactly one slot.",
        listOf("com.whatsapp", "com.whatsapp.w4b"), desktopSite = true)
    val TIKTOK = HubApp("tiktok", "TikTok", "https://www.tiktok.com/messages",
        listOf("tiktok.com"), 0xFF6B4BFF.toInt(),
        "TikTok messages. This space asks for the desktop site, because TikTok's phone layout answers /messages by redirecting to the For You feed, where no chat exists. Cards need this app in exactly one slot.",
        listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), desktopSite = true)
    val TELEGRAM = HubApp("telegram", "Telegram", "https://web.telegram.org/",
        listOf("telegram.org", "t.me"), 0xFF2AABEE.toInt(),
        "Telegram Web: sign in with your phone number (the code arrives in your Telegram app) or scan a QR code shown on another device. Cards need this app in exactly one slot.",
        listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram"))
    val ZALO = HubApp("zalo", "Zalo", "https://chat.zalo.me/",
        listOf("zalo.me", "zaloapp.com"), 0xFF0068FF.toInt(),
        "Zalo Web chat. This space asks for the desktop site, because Zalo's phone layout sends chat.zalo.me to the Play Store listing instead of the chat. Cards need this app in exactly one slot.",
        listOf("com.zing.zalo"), desktopSite = true)
    val X = HubApp("x", "X", "https://x.com/messages", listOf("x.com", "twitter.com"),
        0xFF1DA1F2.toInt(), "X direct messages. Cards need this app in exactly one slot.",
        listOf("com.twitter.android", "com.twitter.android.lite"))
    val THREADS = HubApp("threads", "Threads", "https://www.threads.com/",
        listOf("threads.com", "threads.net"), 0xFF8B5CF6.toInt(),
        "Threads resolve. Cards need this app in exactly one slot.",
        listOf("com.instagram.barcelona"))
    val REDDIT = HubApp("reddit", "Reddit", "https://www.reddit.com/chat/",
        listOf("reddit.com", "redd.it"), 0xFFFF4500.toInt(), "Reddit chat. Cards need this app in exactly one slot.",
        listOf("com.reddit.frontpage"))
    val DISCORD = HubApp("discord", "Discord", "https://discord.com/app",
        listOf("discord.com", "discord.gg", "discordapp.com"), 0xFF5865F2.toInt(),
        "The Discord web app (invite links included). Cards need this app in exactly one slot.",
        listOf("com.discord"))
    val SNAPCHAT = HubApp("snapchat", "Snapchat", "https://web.snapchat.com/",
        listOf("snapchat.com"), 0xFFF5C518.toInt(),
        "Snapchat for Web. Cards need this app in exactly one slot.", listOf("com.snapchat.android"))
    val LINKEDIN = HubApp("linkedin", "LinkedIn", "https://www.linkedin.com/messaging/",
        listOf("linkedin.com"), 0xFF0A66C2.toInt(),
        "LinkedIn messaging. Cards need this app in exactly one slot.", listOf("com.linkedin.android"))
    val VIBER = HubApp("viber", "Viber", "https://web.viber.com/",
        listOf("viber.com"), 0xFF7360F2.toInt(),
        "Viber for Web. Cards need this app in exactly one slot.", listOf("com.viber.voip"))
    val SKYPE = HubApp("skype", "Skype", "https://web.skype.com/",
        listOf("skype.com", "live.com", "microsoft.com", "microsoftonline.com"), 0xFF00AFF0.toInt(),
        "Skype for Web. Sign-in continues on Microsoft's own live.com/microsoft.com pages, which is why those hosts are allowed in this slot. Cards need this app in exactly one slot.",
        listOf("com.skype.raider"))
    val GOOGLE_CHAT = HubApp("googlechat", "Google Chat", "https://chat.google.com/",
        listOf("chat.google.com", "accounts.google.com", "myaccount.google.com"), 0xFF00AC47.toInt(),
        "Google Chat on the web. Sign-in stays on Google's own accounts page. Cards need this app in exactly one slot.",
        listOf("com.google.android.apps.dynamite"))
    val VK = HubApp("vk", "VK", "https://vk.com/im",
        listOf("vk.com", "vk.me", "vk.cc"), 0xFF0077FF.toInt(), "VK messages. Cards need this app in exactly one slot.",
        listOf("com.vkontakte.android"))
    val BLUESKY = HubApp("bluesky", "Bluesky", "https://bsky.app/messages",
        listOf("bsky.app", "bsky.social"), 0xFF0085FF.toInt(),
        "Bluesky chat. Cards need this app in exactly one slot.", listOf("xyz.blueskyweb.app"))
    val WECHAT = HubApp("wechat", "WeChat", "https://web.wechat.com/",
        listOf("wechat.com", "weixin.qq.com"), 0xFF07C160.toInt(),
        "WeChat for Web links the session by scanning a QR code with WeChat on your phone. Cards need this app in exactly one slot.",
        listOf("com.tencent.mm"))
    val SLACK = HubApp("slack", "Slack", "https://app.slack.com/client",
        listOf("slack.com"), 0xFF4A154B.toInt(),
        "Slack web app. Starts on the desktop site because the phone layout goes to a workspace sign-in page instead of your channels. Web only: this build reads no unread count from it, so it raises no cards.",
        desktopSite = true,
    )
    val TEAMS = HubApp("teams", "Microsoft Teams", "https://teams.microsoft.com/v2/",
        listOf("teams.microsoft.com", "teams.cloud.microsoft", "microsoftonline.com", "live.com", "microsoft.com"), 0xFF5B5FC7.toInt(),
        "Microsoft Teams on the web. Starts on the desktop site because the phone layout shows an unsupported-browser page. Sign-in continues on Microsoft's own login pages. Web only: no unread count, so no cards.",
        desktopSite = true,
    )
    val GOOGLE_MESSAGES = HubApp("googlemessages", "Google Messages", "https://messages.google.com/web/",
        listOf("messages.google.com", "accounts.google.com"), 0xFF1A73E8.toInt(),
        "Google Messages for Web, paired by scanning a QR code with your phone. Web only: no unread count, so no cards.")
    val PINTEREST = HubApp("pinterest", "Pinterest", "https://www.pinterest.com/",
        listOf("pinterest.com"), 0xFFE60023.toInt(), "Pinterest on the web. Web only: no unread count, so no cards.")
    val TUMBLR = HubApp("tumblr", "Tumblr", "https://www.tumblr.com/",
        listOf("tumblr.com"), 0xFF36465D.toInt(), "Tumblr on the web. Web only: no unread count, so no cards.")
    val WEIBO = HubApp("weibo", "Weibo", "https://weibo.com/",
        listOf("weibo.com", "weibo.cn"), 0xFFE6162D.toInt(),
        "Weibo on the web. Sign-in may continue on Weibo's passport pages, which stay under weibo.com. Web only: no unread count, so no cards.")

    // ---- mailboxes ----------------------------------------------------------------------------
    // A mailbox is a web page like every other space: its own cookies, its own login, its own tab
    // title. The allow-list carries the identity hosts each provider hands the sign-in to. A provider
    // may still refuse an embedded browser; the browser's own menu offers "Open outside Bop" for that,
    // and the note below says so instead of promising a login that cannot happen here.
    val GMAIL = HubApp("gmail", "Gmail", "https://mail.google.com/",
        listOf("mail.google.com", "accounts.google.com", "myaccount.google.com"), 0xFFEA4335.toInt(),
        "Sign in with your Google account. Google may refuse its sign-in inside an embedded browser: if the page says the browser is not secure, use Open outside Bop. Add the mailbox again for a second Google account — each space keeps its own cookies. Starts on the desktop site, because Google's phone layout is its older mobile web app. No phone app is watched, so cards come only from this page's own title.",
        kind = KIND_MAIL, desktopSite = true)
    val OUTLOOK = HubApp("outlook", "Outlook", "https://outlook.live.com/mail/",
        listOf("outlook.live.com", "outlook.office.com", "outlook.office365.com", "login.microsoftonline.com",
            "login.live.com", "account.live.com"), 0xFF0078D4.toInt(),
        "Sign in with your Microsoft account, work or personal. Sign-in continues on Microsoft's own login hosts, which is why they are allowed in this space. Starts on the desktop site, because the phone layout is Outlook's older mobile web client.",
        kind = KIND_MAIL, desktopSite = true)
    val YAHOO_MAIL = HubApp("yahoomail", "Yahoo Mail", "https://mail.yahoo.com/",
        listOf("mail.yahoo.com", "login.yahoo.com", "accounts.yahoo.com"), 0xFF6001D2.toInt(),
        "Sign in with your Yahoo account. Two spaces can hold two Yahoo mailboxes side by side. Starts on the desktop site, because the phone layout is Yahoo's older mobile web client.",
        kind = KIND_MAIL, desktopSite = true)
    val ICLOUD_MAIL = HubApp("icloudmail", "iCloud Mail", "https://www.icloud.com/mail",
        listOf("icloud.com", "appleid.apple.com"), 0xFF007AFF.toInt(),
        "Sign in with your Apple Account. Apple sends a two-factor code to a trusted device, and its sign-in page stays on appleid.apple.com. Starts on the desktop site, because the phone layout is iCloud's older mobile web client.",
        kind = KIND_MAIL, desktopSite = true)
    val PROTON_MAIL = HubApp("protonmail", "Proton Mail", "https://mail.proton.me/",
        listOf("proton.me", "protonmail.com", "account.proton.me"), 0xFF6D4AFF.toInt(),
        "Sign in with your Proton account. Proton may ask for a second password; both stay inside this space. Starts on the desktop site, because the phone layout is Proton's older mobile web client.",
        kind = KIND_MAIL, desktopSite = true)
    val ZOHO_MAIL = HubApp("zohomail", "Zoho Mail", "https://mail.zoho.com/",
        listOf("mail.zoho.com", "accounts.zoho.com"), 0xFFF0483B.toInt(),
        "Sign in with your Zoho account, including a custom-domain mailbox hosted by Zoho. Starts on the desktop site, because the phone layout is Zoho's older mobile web client.",
        kind = KIND_MAIL, desktopSite = true)

    // ---- AI accounts --------------------------------------------------------------------------
    // One space = one signed-in account. Selecting the same entry in a second space gives it a second
    // isolated WebView profile, so two accounts stay signed in side by side. These entries are web-only:
    // they have no phone package, and their provider owns sign-in. The allow-list carries the identity
    // providers each service actually redirects to. Google rejects OAuth in embedded WebViews, so Bop
    // must not try to disguise these spaces as desktop Chrome.
    val CHATGPT = HubApp("chatgpt", "ChatGPT", "https://chatgpt.com/",
        listOf("chatgpt.com", "openai.com", "accounts.google.com", "appleid.apple.com", "idmsa.apple.com",
            "login.microsoftonline.com", "login.live.com", "account.live.com"),
        0xFF10A37F.toInt(),
        "Sign in with email, Google, Microsoft or Apple. Some identity providers block embedded browsers. Open the official site in your system browser for sign-in; that session will not sync into this Bop space. No phone app is watched, so cards come only from this page's own title.",
        kind = KIND_AI)
    val CLAUDE = HubApp("claude", "Claude", "https://claude.ai/",
        listOf("claude.ai", "anthropic.com", "accounts.google.com"), 0xFFD97757.toInt(),
        "Sign in with email or Google. Google may block sign-in inside embedded browsers; an external browser's session remains outside Bop. No phone app is watched, so cards come only from this page's own title.",
        kind = KIND_AI)
    val GEMINI = HubApp("gemini", "Gemini", "https://gemini.google.com/",
        listOf("gemini.google.com", "accounts.google.com", "myaccount.google.com"), 0xFF4285F4.toInt(),
        "Gemini requires Google sign-in, which Google blocks inside embedded browsers. Open Gemini in your system browser; that session will not sign in this isolated Bop space. No phone app is watched, so cards come only from this page's own title.",
        kind = KIND_AI)

    val ALL = listOf(MESSENGER, FACEBOOK, INSTAGRAM, WHATSAPP, TIKTOK, TELEGRAM, ZALO, X, THREADS, REDDIT,
        DISCORD, SNAPCHAT, LINKEDIN, VIBER, SKYPE, GOOGLE_CHAT, VK, BLUESKY, WECHAT,
        SLACK, TEAMS, GOOGLE_MESSAGES, PINTEREST, TUMBLR, WEIBO,
        GMAIL, OUTLOOK, YAHOO_MAIL, ICLOUD_MAIL, PROTON_MAIL, ZOHO_MAIL,
        CHATGPT, CLAUDE, GEMINI)
    val DEFAULT = MESSENGER

    /**
     * Prefix of the id an "Any other site" space carries: `custom:` followed by the https address the user typed.
     * The address travels inside the id, so the slot's stored app, the web session intent and the preference
     * copy all keep it without a second field. Desktop's custom space works the same way.
     */
    const val CUSTOM_PREFIX = "custom:"
    const val CUSTOM_ACCENT = 0xFF7862BC.toInt()
    private val CUSTOM_HOST = Regex("(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,63}|(?:\\d{1,3}\\.){3}\\d{1,3}")

    /**
     * The typed address when it is an https page on a real host with no credentials and no port other than 443;
     * otherwise null. Plain http is refused, the same as desktop, so a space never loads unencrypted.
     */
    fun normalizedCustomUrl(input: String?): String? = try {
        val text = input?.trim().orEmpty()
        val uri = URI(text)
        val host = uri.host?.lowercase(Locale.ROOT)
        val ok = uri.scheme.equals("https", ignoreCase = true) && uri.rawUserInfo == null &&
            (uri.port == -1 || uri.port == 443) && host != null && CUSTOM_HOST.matches(host)
        if (ok) text else null
    } catch (_: Exception) {
        null
    }

    /**
     * A space on a site the user typed in. Its only host is the one typed, so it cannot wander to other sites
     * the way a catalog app's sign-in hosts can. Null when the address is refused.
     */
    fun customApp(input: String?): HubApp? {
        val url = normalizedCustomUrl(input) ?: return null
        val host = URI(url).host.lowercase(Locale.ROOT)
        return HubApp(
            CUSTOM_PREFIX + url, host, url, listOf(host), CUSTOM_ACCENT,
            "A page you typed in. Only its own host opens inside the space; links to other sites leave for the system browser.",
        )
    }

    fun isCustom(app: HubApp): Boolean = app.id.startsWith(CUSTOM_PREFIX)

    fun byId(id: String?): HubApp? =
        if (id != null && id.startsWith(CUSTOM_PREFIX)) customApp(id.removePrefix(CUSTOM_PREFIX))
        else ALL.firstOrNull { it.id == id }

    /** AI assistants, in the order the picker and the quick-add card show them. */
    fun ai(): List<HubApp> = ALL.filter { it.kind == KIND_AI }

    /** Mailboxes, in the order the picker and the quick-add card show them. */
    fun mail(): List<HubApp> = ALL.filter { it.kind == KIND_MAIL }

    /** Stored ids are validated on read, so a stale or hand-edited id falls back to Messenger. */
    fun orDefault(id: String?): HubApp = byId(id) ?: DEFAULT

    fun label(id: String?): String = orDefault(id).label

    /** The app that owns [packageName]; an unknown package fails closed instead of being guessed. */
    fun byPackage(packageName: String?): HubApp? = packageName?.let { name -> ALL.firstOrNull { name in it.packages } }

    /** Apps whose phone notifications can raise a card in this build. */
    fun observing(): List<HubApp> = ALL.filter { it.observed }

    fun observingCount(): Int = observing().size

    /** Only the web-only apps, so copy can say exactly which apps cannot raise a card. */
    fun webOnly(): List<HubApp> = ALL.filter { !it.observed }

    fun observingLabels(): String = observing().joinToString(", ") { it.label }
}
