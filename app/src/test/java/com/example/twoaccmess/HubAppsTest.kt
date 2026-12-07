package com.example.twoaccmess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HubAppsTest {
    @Test fun catalogIsStableAndEveryEntryNamesOneHttpsEntryPoint() {
        assertEquals(HubApps.MESSENGER, HubApps.DEFAULT)
        assertEquals(HubApps.DEFAULT_ID, HubApps.DEFAULT.id)
        assertEquals("https://www.facebook.com/messages/", HubApps.MESSENGER.home)
        assertEquals("https://www.facebook.com/", HubApps.FACEBOOK.home)
        assertTrue(HubApps.MESSENGER.note.contains("Facebook's messages page"))
        assertEquals(34, HubApps.ALL.size)
        assertEquals(HubApps.ALL.size, HubApps.ALL.map { it.id }.distinct().size)
        assertTrue(HubApps.ALL.all { it.id == it.id.lowercase() && it.id.none { c -> c == ' ' } })
        assertEquals(HubApps.ALL.size, HubApps.ALL.map { it.label }.distinct().size)
        HubApps.ALL.forEach { app ->
            assertTrue(app.home, app.home.startsWith("https://"))
            assertTrue(app.label, app.label.isNotBlank())
            assertTrue(app.note, app.note.isNotBlank())
            assertTrue(app.id, app.hosts.isNotEmpty() && app.hosts.none { it.startsWith(".") || it.contains('/') })
            assertTrue(app.id, WebSessionPolicy.allowedFor(app, app.home))
        }
        assertNotNull(HubApps.byId("instagram"))
        assertNotNull(HubApps.byId("telegram"))
        assertNull(HubApps.byId("not-an-app"))
        assertNull(HubApps.byId(null))
    }

    @Test fun onlyAppsWithARealListenerAreClaimedAsObserved() {
        // Facebook is web-only on purpose because its notifications mix likes, comments and page posts
        // with messages. The three AI assistants are web-only too: their providers ship no phone app
        // whose notifications this build can attribute to a space.
        // The six mailboxes are web-only as well: a mailbox raises cards from its own tab title only.
        assertEquals(listOf(HubApps.FACEBOOK, HubApps.SLACK, HubApps.TEAMS, HubApps.GOOGLE_MESSAGES,
            HubApps.PINTEREST, HubApps.TUMBLR, HubApps.WEIBO, HubApps.GMAIL, HubApps.OUTLOOK, HubApps.YAHOO_MAIL,
            HubApps.ICLOUD_MAIL, HubApps.PROTON_MAIL, HubApps.ZOHO_MAIL,
            HubApps.CHATGPT, HubApps.CLAUDE, HubApps.GEMINI), HubApps.webOnly())
        assertEquals(HubApps.ALL.size - 16, HubApps.observingCount())
        assertEquals(HubApps.observingCount(), HubApps.observingLabels().split(", ").size)
        assertTrue(HubApps.observingLabels().contains("WhatsApp"))
        assertTrue(HubApps.observingLabels().contains("Discord"))
        assertFalse(HubApps.FACEBOOK.observed)
        assertTrue(HubApps.WHATSAPP.observed)
        assertTrue(HubApps.ZALO.observed)
        assertTrue(HubApps.DISCORD.observed)
        assertTrue(HubApps.GOOGLE_CHAT.observed)
    }

    @Test fun everyCatalogEntryOwnsItsHostsAndRejectsTheOthers() {
        HubApps.ALL.forEach { app -> assertTrue(app.id, WebSessionPolicy.allowedFor(app, app.home)) }
        // Unrelated apps never open each other's sites. The Meta family is excluded because it
        // deliberately shares facebook.com/messenger.com login hosts.
        val meta = setOf("messenger", "facebook", "instagram")
        val others = listOf(HubApps.TIKTOK, HubApps.TELEGRAM, HubApps.WHATSAPP, HubApps.ZALO, HubApps.X, HubApps.THREADS,
            HubApps.REDDIT, HubApps.DISCORD, HubApps.SNAPCHAT, HubApps.LINKEDIN, HubApps.VIBER, HubApps.SKYPE,
            HubApps.GOOGLE_CHAT, HubApps.VK, HubApps.BLUESKY, HubApps.WECHAT,
            HubApps.CHATGPT, HubApps.CLAUDE, HubApps.GEMINI)
        HubApps.ALL.filterNot { it.id in meta }.forEach { app ->
            others.filter { it.id != app.id }.forEach { other ->
                assertFalse("${app.id} must not open ${other.id}", WebSessionPolicy.allowedFor(app, other.home))
            }
        }
        // Lookalike domains, cleartext and odd ports stay blocked for every entry, not just Messenger.
        HubApps.ALL.forEach { app ->
            assertFalse(app.id, WebSessionPolicy.allowedFor(app, "https://${app.hosts.first()}.evil.example/"))
            assertFalse(app.id, WebSessionPolicy.allowedFor(app, "http://${app.hosts.first()}/"))
            assertFalse(app.id, WebSessionPolicy.allowedFor(app, "https://evil.example@${app.hosts.first()}/"))
            assertFalse(app.id, WebSessionPolicy.allowedFor(app, "https://${app.hosts.first()}:8443/"))
        }
    }

    @Test fun everyObservedPackageBelongsToExactlyOneCatalogApp() {
        val packages = HubApps.ALL.flatMap { it.packages }
        assertTrue(packages.isNotEmpty())
        assertEquals(packages.size, packages.distinct().size)
        assertTrue(HubApps.MESSENGER.packages.contains(MESSENGER_PACKAGE))
        assertEquals(HubApps.INSTAGRAM, HubApps.byPackage("com.instagram.android"))
        assertEquals(HubApps.TIKTOK, HubApps.byPackage("com.zhiliaoapp.musically"))
        assertEquals(HubApps.TIKTOK, HubApps.byPackage("com.ss.android.ugc.trill"))
        assertEquals(HubApps.TELEGRAM, HubApps.byPackage("org.telegram.messenger"))
        assertEquals(HubApps.TELEGRAM, HubApps.byPackage("org.thunderdog.challegram"))
        assertEquals(HubApps.WHATSAPP, HubApps.byPackage("com.whatsapp"))
        assertEquals(HubApps.WHATSAPP, HubApps.byPackage("com.whatsapp.w4b"))
        assertEquals(HubApps.ZALO, HubApps.byPackage("com.zing.zalo"))
        assertEquals(HubApps.X, HubApps.byPackage("com.twitter.android"))
        assertEquals(HubApps.THREADS, HubApps.byPackage("com.instagram.barcelona"))
        assertEquals(HubApps.DISCORD, HubApps.byPackage("com.discord"))
        assertEquals(HubApps.SKYPE, HubApps.byPackage("com.skype.raider"))
        assertEquals(HubApps.GOOGLE_CHAT, HubApps.byPackage("com.google.android.apps.dynamite"))
        assertEquals(HubApps.WECHAT, HubApps.byPackage("com.tencent.mm"))
        // Every declared package maps back to the app that declared it: no package is shared or guessed.
        HubApps.observing().forEach { app -> app.packages.forEach { pkg -> assertEquals(app, HubApps.byPackage(pkg)) } }
        // Unknown packages fail closed instead of being guessed into a slot.
        assertNull(HubApps.byPackage("com.example.evil"))
        assertNull(HubApps.byPackage(""))
        assertNull(HubApps.byPackage(null))
        // Web-only apps must never own a package: that would claim alerts they cannot raise.
        assertTrue(HubApps.observing().all { it.packages.isNotEmpty() })
        assertTrue(HubApps.ALL.filterNot { it.observed }.all { it.packages.isEmpty() })
    }

    @Test fun catalogMarksTheAppsThatStartOnTheDesktopSite() {
        // The flag lives on the catalog entry, and the entry's own note has to say so, because the About
        // dialog is where the user learns why this one space does not look like the others. Messenger,
        // Instagram, TikTok, Zalo and WhatsApp need it because their phone layout has no reachable
        // messages view; AI providers reject embedded browsers and therefore use the separate
        // system-browser fallback.
        // The rule and its measurements are pinned in [WebSessionPolicyTest]; a new app needs a reason
        // before it is added here, not a guess.
        // Mailboxes are on this list for the same reason the messaging apps are: their phone build is a
        // different, older client, so the modern web app is the desktop one.
        assertEquals(setOf("messenger", "instagram", "tiktok", "zalo", "whatsapp", "slack", "teams",
            "gmail", "outlook", "yahoomail", "icloudmail", "protonmail", "zohomail"),
            HubApps.ALL.filter { it.desktopSite }.map { it.id }.toSet())
        HubApps.ALL.filter { it.desktopSite }.forEach { app ->
            assertTrue(app.id, app.note.contains("desktop site"))
        }
        assertTrue(HubApps.ALL.filterNot { it.desktopSite }.all { !it.note.contains("desktop site") })
    }

    @Test fun aiAccountsKeepTheirSignInProvidersAndRejectLookalikes() {
        assertEquals(listOf("chatgpt", "claude", "gemini"), HubApps.ai().map { it.id })
        HubApps.ai().forEach { app ->
            assertEquals(HubApps.KIND_AI, app.kind)
            assertFalse(app.observed)
            assertFalse(app.desktopSite)
        }
        listOf(
            HubApps.CHATGPT to listOf("https://chatgpt.com/", "https://auth.openai.com/", "https://accounts.google.com/o/oauth2/v2/auth",
                "https://appleid.apple.com/auth/authorize", "https://idmsa.apple.com/appleauth/auth/signin",
                "https://login.microsoftonline.com/common/oauth2/v2.0/authorize", "https://account.live.com/"),
            HubApps.CLAUDE to listOf("https://claude.ai/", "https://accounts.google.com/signin"),
            HubApps.GEMINI to listOf("https://gemini.google.com/app", "https://accounts.google.com/signin", "https://myaccount.google.com/"),
        ).forEach { (app, urls) ->
            urls.forEach { assertTrue("${app.id} must allow $it", WebSessionPolicy.allowedFor(app, it)) }
        }
        listOf("https://chatgpt.com.evil.example/", "https://claude.ai@evil.example/",
            "https://gemini.google.com.evil.example/", "http://chatgpt.com/", "https://claude.ai:8443/").forEach { url ->
            HubApps.ai().forEach { app -> assertFalse("${app.id} must reject $url", WebSessionPolicy.allowedFor(app, url)) }
        }
    }

    @Test fun storedAppIdsFallBackInsteadOfHidingASlot() {
        assertEquals("messenger", HubApps.orDefault(null).id)
        assertEquals("messenger", HubApps.orDefault("").id)
        assertEquals("telegram", HubApps.orDefault("telegram").id)
        assertEquals("tiktok", HubApps.orDefault("tiktok").id)
        assertEquals("Zalo", HubApps.label("zalo"))
        assertEquals("Messenger", HubApps.label("unknown-app"))
    }

    @Test fun instagramSessionAcceptsItsOwnHostsAndRejectsLookalikes() {
        val app = HubApps.INSTAGRAM
        listOf(app.home, "https://www.instagram.com/", "https://instagram.com/accounts/login/",
            "https://i.instagram.com/api/", "https://www.facebook.com/login/").forEach {
            assertTrue(it, WebSessionPolicy.allowedFor(app, it))
        }
        listOf("https://instagram.com.evil.example/", "https://evilinstagram.com/", "https://instagram.com@evil.example/",
            "http://instagram.com/", "https://instagram.com:8443/", "https://tiktok.com/", "not a URL").forEach {
            assertFalse(it, WebSessionPolicy.allowedFor(app, it))
        }
    }

    @Test fun telegramSessionAcceptsItsOwnHostsAndRejectsLookalikes() {
        val app = HubApps.TELEGRAM
        listOf(app.home, "https://web.telegram.org/a/", "https://web.telegram.org/k/", "https://t.me/someone",
            "https://telegram.org/faq").forEach {
            assertTrue(it, WebSessionPolicy.allowedFor(app, it))
        }
        listOf("https://telegram.org.evil.example/", "https://eviltelegram.org/", "https://t.me@evil.example/",
            "http://web.telegram.org/", "https://web.telegram.org:8443/", "tg://resolve?domain=x", "not a URL").forEach {
            assertFalse(it, WebSessionPolicy.allowedFor(app, it))
        }
    }

    @Test fun tiktokSessionAllowsItsOwnLoginPagesAndRejectsLookalikes() {
        val app = HubApps.TIKTOK
        listOf(app.home, "https://www.tiktok.com/", "https://www.tiktok.com/login",
            "https://www.tiktok.com/login/phone-or-email/email", "https://www.tiktok.com/@someone/video/1",
            "https://vm.tiktok.com/abc").forEach {
            assertTrue(it, WebSessionPolicy.allowedFor(app, it))
        }
        listOf("https://tiktok.com.evil.example/", "https://eviltiktok.com/", "https://www.tiktok.com@evil.example/",
            "http://www.tiktok.com/", "https://www.tiktok.com:8443/", "https://www.instagram.com/", "not a URL").forEach {
            assertFalse(it, WebSessionPolicy.allowedFor(app, it))
        }
    }

    @Test fun eachAppKeepsItsOwnNeighboursOut() {
        assertTrue(WebSessionPolicy.allowedFor(HubApps.TIKTOK, "https://www.tiktok.com/messages"))
        assertFalse(WebSessionPolicy.allowedFor(HubApps.TIKTOK, "https://www.instagram.com/"))
        assertFalse(WebSessionPolicy.allowedFor(HubApps.TELEGRAM, "https://www.instagram.com/"))
        assertFalse(WebSessionPolicy.allowedFor(HubApps.INSTAGRAM, "https://web.telegram.org/"))
        assertTrue(WebSessionPolicy.allowedFor(HubApps.WHATSAPP, "https://web.whatsapp.com/"))
        assertTrue(WebSessionPolicy.allowedFor(HubApps.WHATSAPP, "https://pps.whatsapp.net/v/t62"))
        assertFalse(WebSessionPolicy.allowedFor(HubApps.WHATSAPP, "https://whatsapp.com.evil.example/"))
        assertTrue(WebSessionPolicy.allowedFor(HubApps.ZALO, "https://id.zalo.me/account"))
        assertFalse(WebSessionPolicy.allowedFor(HubApps.ZALO, "https://zalo.me.evil.example/"))
        // Messenger's own policy must stay exactly what it was before the catalog existed.
        assertTrue(WebSessionPolicy.allowedNavigation(WebSessionPolicy.HOME))
        assertFalse(WebSessionPolicy.allowedNavigation("https://www.instagram.com/"))
    }

    @Test fun ownSiteAcceptsOnlyAnHttpsPageOnARealHost() {
        assertEquals("https://app.example.com/studies", HubApps.normalizedCustomUrl(" https://app.example.com/studies "))
        assertEquals("https://app.example.com:443/", HubApps.normalizedCustomUrl("https://app.example.com:443/"))
        assertNull(HubApps.normalizedCustomUrl("http://app.example.com/"))
        assertNull(HubApps.normalizedCustomUrl("app.example.com/studies"))
        assertNull(HubApps.normalizedCustomUrl("https://user@app.example.com/"))
        assertNull(HubApps.normalizedCustomUrl("https://app.example.com:8443/"))
        assertNull(HubApps.normalizedCustomUrl("https://localhost/"))
        assertNull(HubApps.normalizedCustomUrl("https://exa mple.com/"))
        assertNull(HubApps.normalizedCustomUrl("javascript:alert(1)"))
        assertNull(HubApps.normalizedCustomUrl(""))
        assertNull(HubApps.normalizedCustomUrl(null))
    }

    @Test fun ownSiteSpaceKeepsItsAddressInTheIdAndAllowsOnlyItsHost() {
        val app = HubApps.customApp("https://App.Example.com/studies")!!
        assertEquals("custom:https://App.Example.com/studies", app.id)
        assertEquals("https://App.Example.com/studies", app.home)
        assertEquals(listOf("app.example.com"), app.hosts)
        assertTrue(HubApps.isCustom(app))
        assertFalse(HubApps.isCustom(HubApps.MESSENGER))
        // The id alone is enough to restore the same space after a restart or a session hand-over.
        assertEquals(app, HubApps.byId(app.id))
        assertEquals(app, HubApps.orDefault(app.id))
        assertNull(HubApps.byId("custom:http://app.example.com/"))
        assertEquals(HubApps.DEFAULT, HubApps.orDefault("custom:http://app.example.com/"))
        assertNull(HubApps.customApp("http://app.example.com/"))
        assertTrue(WebSessionPolicy.allowedFor(app, app.home))
        assertTrue(WebSessionPolicy.allowedFor(app, "https://files.app.example.com/x"))
        assertFalse(WebSessionPolicy.allowedFor(app, "https://example.com/"))
        assertFalse(WebSessionPolicy.allowedFor(app, "https://evil-app.example.com/"))
        assertFalse(WebSessionPolicy.allowedFor(app, "http://app.example.com/"))
    }

    @Test fun ownSiteIsNotPartOfTheCatalogOrItsCounts() {
        assertFalse(HubApps.ALL.any { HubApps.isCustom(it) })
        assertEquals(34, HubApps.ALL.size)
    }
}
