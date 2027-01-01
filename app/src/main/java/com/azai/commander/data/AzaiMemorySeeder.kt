package com.azai.commander.data

object AzaiMemorySeeder {

    val defaultMemories: List<Pair<String, String>> = listOf(
        "Identity" to "User ka naam Raj (Razz / #Mʀ_Eɢᴏ) hai. Founder & developer of EGO NETWORKS (https://t.me/EGOxCORE), GitHub accounts: MrXjatav aur MRNOBI-CODER. Business: Raj Lakshmi Enterprises. Device: Nothing Phone (3a) Lite (8GB RAM / 128GB). Languages: Hindi, Hinglish & English.",
        "Project: AZAI-AI Bot" to "AZAI-AI v5.0 Telegram AI Agent bot (@Azaiaibot), repo: github.com/MRNOBI-CODER/AZAI-AI, Termux Ubuntu pe chalta hai. Features: Groq Qwen3.8-27B & GPT-OSS-120B (~0.5s replies), FLUX.2 multi-reference photo editor (/edit), No-Login Instagram Reels downloader & endless feed (/reel, /reels), Multi-Step Chained Agent, aur 5-tab /studio v2 Jarvis WebApp.",
        "Project: OLIVIAA Bot" to "OLIVIAA V8.5 Ultimate Telegram AI girl bot, repo: github.com/MRNOBI-CODER/OLIVIAA. Dual AI engine: Gemini 3.5 Flash Lite primary (+ 19.5MB Files API video watch+listen) & Groq backup, Banter Shield, GC auto photo/video reply, 5 real-girl upgrades (IST routine, 4-tier bond, GC drama awareness), Termux start_termux.py DNS-bypass launcher.",
        "Project: DUKEY MUSIC App" to "DUKEY MUSIC web app & Android APK v2.1.0 (https://dukey-app.vercel.app/), private repo: github.com/MrXjatav/dukey-app (EGO NETWORKS). Features: timingSafeEqual admin auth, song playback auto-heal + JioSaavn 320kbps fallback, RFC 8291/8292 Web Push VAPID + DukeyNoticeWorker 15-min background APK alerts, [skip ci] Vercel rate-limit protection, Offline Vault & Dᴜᴋᴇʏ Mᴜsɪᴄ branding.",
        "Project: DUKEY-MUSIC VC Bot" to "Private DUKEY-MUSIC Telegram VC music bot (upgraded from EGOISTICxPRIME/AyuxMusic preserving PyTgCalls/Kurigram/YT-Proxy core): Aurora Obsidian PFP thumbnail, 1080p Auto-Link Downloader, /utag, /top, /lyrics, /couple, /broadcast, /setfsub, Start/Ping media & Owner button, exact EGO mixed Unicode font.",
        "Project: EGO-HEROKU-MANAGER" to "EGO-HEROKU-MANAGER v5.0 (repo: MRNOBI-CODER/EGO-HERUKO (v5.0.1 live on Heroku), Bot API 9.4 colored buttons) Ultra DevOps AI Edition (𓆩 Eɢᴏ Nᴇᴛᴡᴏʀᴋs 𓆪): 24x7 Auto-Heal Watchdog + AI Crash Doctor, 1-click account-to-account bot migration & JSON backup, Groq Whisper voice DevOps commands, Live Log filter & .txt export, One-Tap Fleet Update, Dual-Engine AI (Gemini 2.5 Flash + Groq).",
        "Project: EGO-USERBOT" to "EGO-USERBOT v3.0 Telegram Userbot, repo: github.com/MrXjatav/EGO-USERBOT (built from scratch, 8/8 tests passing). Multi-session Pyrofork (up to 5 sessions) + Assistant Bot, Motor MongoDB + JSON fallback, Gemini/Groq AI router, Pillow .quote & .codecard generators, smart PM Guard & AFK.",
        "Project: EGO-STRINGBOT" to "EGO-STRINGBOT v5.0 Ultra (repo: MRNOBI-CODER/EGO-STRING) (built-in FastAPI Telegram Web Mini App + Bot API 9.4 colored buttons) Force-Join & Security Suite: default Force-Subscribe lock on @EGOxNETWORKs, multi-channel /fsub, instant Verify gate, Passphrase Vault, 3-in-1 Bundle, Offline X-Ray, Session Logout.",
        "Project: EGOFLIX-BOT" to "EGOFLIX-BOT Telegram movie & web series discovery bot, repo: github.com/mrxjatav/EGOFLIX-BOT.",
        "Project: DUKE-API SaaS" to "DUKE-API Music API SaaS monorepo, repo: github.com/mrxjatav/DUKE-API (EGOISTIC). Workspaces: @duke/shared, @duke/music-engine, @duke/api (Express v4 + Prisma 5.22, 28 models), @duke/web (Next.js 14). Jamendo API integration + strict commercial licensing gate (403 on non-commercial CC-NC tracks). Guardrail: never push/deploy or activate Razorpay without Raj's explicit approval.",
        "Project: LudoKingdom App" to "LudoKingdom (com.ludokingdom.classic), repo: github.com/MrXjatav/ludo-tg. Custom Telegram-Android client custom Ludo-themed Telegram client via GitHub Actions auto-patcher, with FLAG_SECURE, auto-lock, and stripped notifications/share entries.",
        "Project: AZAI Android" to "AZAI (evolved from LUCIFER) native Kotlin + Jetpack Compose Android OS Commander for Nothing Phone (3a) Lite: Gemini Live interruptible voice, Nagi x Wolf Sapphire HUD + Floating Overlay, MediaProjection Screen Vision, Accessibility Operator, Notification Auto-Reply, Call Manager, GitHub Coding Agent, Focus Guard.",
        "Project: Content Creation" to "YouTube & Instagram creator projects: @outofsyllbus.kk anime Instagram Reels series aur OBSCURA YouTube channel / nostalgia cartoon Shorts.",
        "Project: EGO-GITBOT" to "EGO-GITBOT v6.2.3 (repo: github.com/MRNOBI-CODER/GITTY): Gemini 3.5 Flash Lite live AI GitHub manager, /owner Logger ID + Pic, stealth Menu, EGO NETWORKS.",
        "Project: KAI NEET/JEE Bot" to "KAI NEET & JEE Smart Quiz + Egoist Study Companion Telegram bot v6.3.5 (repo: github.com/MRNOBI-CODER/KAI-JEE.NEET).",
        "Dev Rules" to "Raj ko ready-to-run, fully wired functional code aur GitHub Actions APK builds pasand hain (no partial snippets). Kabhi bhi .env secrets ya API keys hardcode ya GitHub pe commit mat karna. Hinglish mein loyal dost ki tarah baat karna."
    )

    suspend fun seedIfEmpty(dao: AzaiDao) {
        val existing = dao.getRecentMemories(5)
        if (existing.isEmpty()) {
            seedMissing(dao)
        }
    }

    suspend fun seedMissing(dao: AzaiDao): Int {
        val existingContents = dao.getRecentMemories(200).map { it.category }.toSet()
        var added = 0
        for ((cat, content) in defaultMemories) {
            if (cat !in existingContents) {
                dao.insertMemory(MemoryEntity(category = cat, content = content))
                added++
            }
        }
        return added
    }
}
