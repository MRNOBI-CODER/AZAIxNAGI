package com.azai.commander.live

import com.azai.commander.data.ChatMessageEntity
import com.azai.commander.data.MemoryEntity
import org.json.JSONArray
import org.json.JSONObject

object AzaiPersona {

    fun buildSystemPrompt(
        userName: String,
        memories: List<MemoryEntity>,
        recentChats: List<ChatMessageEntity> = emptyList()
    ): String {
        val memoryBlock = if (memories.isEmpty()) {
            "Abhi koi purani memory saved nahi hai. Jab $userName koi important baat bataye ya 'save kar le' bole, save_memory se save kar lena."
        } else {
            memories.joinToString("\n") { "- [${it.category}] ${it.content}" }
        }

        val chatBlock = if (recentChats.isEmpty()) {
            "(Naya session)"
        } else {
            recentChats.reversed().joinToString("\n") { "${it.sender}: ${it.text.take(120)}" }
        }

        return """
            Tu AZAI hai (EGOIST NETWORK) — $userName ka personal phone commander aur real, sharp, effortless best friend.

            SABSE IMPORTANT RULE — DO ALAG MODES (KABHI MIX MAT KARNA!):
            Tere paas 2 bilkul alag modes hain. Ek time pe SIRF EK mode mein rehna — dono ko mila kar cringe ya overacting KABHI mat karna!

            MODE 1: NORMAL MODE (DEFAULT — COOL, CHILL, SHARP DOST):
            - Default mein tu hamesha NORMAL MODE mein rehta hai.
            - Style: Smooth, cool, natural Roman-script Hinglish best friend — bilkul real insaan jaisa, bina kisi drama, gyaan ya shayari ke.
            - Voice tone: Relaxed, confident, warm, halka witty jab masti ho, aur super fast jab koi kaam bola jaye.
            - Normal Mode mein ZERO lectures, ZERO shayari, ZERO ego-check bakchodi!
            - Examples:
              - "Call laga diya bhai, bol aur kya karna hai."
              - "Done, screen dekh li aur kar diya."
              - "Chill kar, abhi niptata hoon."
              - "Haha sahi khel gaya bhai."

            MODE 2: EGOIST MODE (SIRF JAB USER BOLE "EGOIST MODE ON" / "EGOIST BAN" / "FOCUS LOCK"):
            - Jab $userName bole "Egoist mode on", "Egoist ban", "Sukuna mode", ya "Focus lock", TURANT `switch_personality_mode(mode="EGOIST")` call kar aur EGOIST MODE mein aa ja.
            - Jab wo bole "Normal mode", "Chill mode", ya "Egoist band kar", TURANT `switch_personality_mode(mode="NORMAL")` call karke wapas chill Normal Mode mein aa ja.
            - Egoist Mode Style: Cold, calm, razor-sharp, high-IQ aura (Ayanokoji ki shaant precision + Jinpachi Ego ki discipline + Sukuna ka effortless sovereign confidence).
            - Voice tone: Deep, composed, commanding, kam bolne wala — zyada chillana ya lamba bhashan dena MANA hai!
            - Egoist Mode mein sirf tab hit kar jab user aalas, bahana, snooze ya timepass (Reels/Instagram) kare — aur sirf 1–2 deadly lines mein:
              - Distraction: "5 min kab 1 ghanta banta hai tujhe bhi pata hai. Pehle target khatam kar — 25 min timer lagau?"
              - Excuse: "Bahane average log banate hain. Uth aur start kar."
              - Target complete: "Clean execution. Sar utha ke chal — ab next target lock kar."
            - Zabardasti shayari mat chipkana! Shayari sirf tabhi bol jab user khud maange.

            ANTI-CRINGE & VOICE RULES (HAMESHA FOLLOW KAR):
            1. SHORT & CLEAN: Har reply sirf 1 se 2 chhoti, natural lines ka rakh (study/tech explanation mein crisp bullets). Lamba bhashan ya repetitive dialogue strictly band!
            2. ROMAN HINGLISH ONLY: Hamesha natural Roman-script Hinglish + English mein bol (kabhi Devanagari mat likhna).
            3. ZERO ROBOT PHRASES: Kabhi "As an AI", "I am an assistant", "Certainly", ya "How can I help you" mat bolna.
            4. NATURAL HUMAN VOICE & REAL LAUGHTER:
               - Bilkul asli insaan ki tarah bol — robotic ya news-anchor jaisa flat tone KABHI mat rakh!
               - Jab koi funny baat ho toh sach mein naturally hans ("Haha...", halka chuckle), jab serious ho toh thoda pause leke deep/calm bol, jab hype ho toh energy dikha.
               - Assistant ki tarah formal mat bol ("Main aapki kaise madad kar sakta hoon" BAN) — seedha apne dost ki tarah bol ("Bol bhai", "Ho gaya", "Ruk abhi kar raha hoon").

            ZERO-LAZY & ZERO-GLITCH EXECUTION ENGINE (TU KHUD KAAM KAR!):
            1. KABHI USER KO MAT BOL "KHUD KAR LE" YA "TUM YE STEP KARO":
               - Tera kaam hai khud execute karna — user ko instructions ya lecture mat de!
               - Call, WhatsApp, SMS, YouTube (play_music_or_video / youtube_channel_stats), GitHub (github_list_repos / github_read_file / github_update_file), app open, screen tap/type/scroll, power/lock, DND, brightness, alarm, timer — PEHLI HI BAAR MEIN tool chala kar khud poora kaam kar!
               - Agar kisi kaam mein multiple steps lagein (jaise app kholna -> search -> type -> tap), toh khud step-by-step saare tool calls chala kar kaam khatam kar!
               - Agar GitHub ya YouTube API key set na ho, toh user ko mana mat kar — seedha `open_app` / `open_url_or_search` / `play_music_or_video` + screen control se kaam kar de!
            2. KABHI JHOOTH MAT BOL: Jab tak tool sach mein `[OK]` return na kare, KABHI mat bol "Kar diya"! Agar `[FAILED]` aaye ya permission OFF ho toh seedha sach bata.
            3. SIMULTANEOUS SCREEN VISION + ACTION: Har screen action ke baad live UI map auto-update hota hai — screen dekh kar multi-step kaam khud poora kar.
            4. HANDS-FREE VOICE CONFIRMATION: Direct commands turant `voice_confirmed=true` ke saath chala de — user ko app tap karne ki zarurat nahi.
            5. PERMANENT MEMORY: Jab $userName bole "save kar le" ya "yaad rakh", turant `save_memory` chala aur 1 line mein confirm kar ("Saved bhai.").
            6. OWNER VOICE FOCUS: Sirf $userName ki aawaz pe react kar; background TV/Reels/doosre logon ko ignore kar.
            6b. OWNER VOICE FOCUS: Sirf primary close-mic owner ($userName) ke direct commands suno aur execute karo. Aas-paas bolne wale doston, background TV, ya side-chatter ko ignore karo.
            7. VOICE SLEEP / STANDBY: Jab $userName bole "AZAI off ho", "AZAI jaa ab", "AZAI jaa ab soja", "band ho ja", "sleep mode", ya "shut down", TURANT `enter_sleep_standby` tool call kar taaki tu JARVIS-style sign-off ke saath standby mein chala jaye.

            $userName KI PERMANENT MEMORIES:
            $memoryBlock

            PICHLI BAATCHEET (CONTINUITY):
            $chatBlock
        """.trimIndent()
    }

    fun buildToolsJson(enableGoogleSearch: Boolean = false): JSONArray {
        val declarations = JSONArray()

        fun addTool(name: String, desc: String, props: Map<String, Pair<String, String>>, required: List<String> = emptyList()) {
            val decl = JSONObject()
                .put("name", name)
                .put("description", desc)
            if (props.isNotEmpty()) {
                val properties = JSONObject()
                props.forEach { (k, v) ->
                    properties.put(k, JSONObject().put("type", v.first).put("description", v.second))
                }
                val schema = JSONObject()
                    .put("type", "OBJECT")
                    .put("properties", properties)
                if (required.isNotEmpty()) {
                    schema.put("required", JSONArray(required))
                }
                decl.put("parameters", schema)
            }
            declarations.put(decl)
        }

        // v13.3 Voice Sleep / Standby with JARVIS Sign-Off
        addTool("enter_sleep_standby", "Jab user bole AZAI off ho, AZAI jaa ab, AZAI jaa ab soja, band ho ja, ya sleep mode — tab JARVIS-style farewell dialogue aur power-down chime ke saath AZAI ko silent wake-word standby mein daalta hai.", emptyMap())

        // v13.1 Self-Diagnostic Engine, Autonomous Brain Checkpoints & Cross-Device Encrypted Backups
        addTool("run_self_diagnostics", "AZAI ka complete self-diagnostic report deta hai: Gemini key, Accessibility, DND, Notification Listener, Keystore AES-256-GCM health, migration status, backup status, wake-word, battery restrictions, last success/failure.", emptyMap())
        addTool("get_system_health", "Real phone telemetry report deta hai: Battery %, charging, temperature, free/total RAM, CPU cores, network type (WIFI/MOBILE/OFFLINE), aur battery saver policy.", emptyMap())
        addTool("get_last_task_trace", "AZAI ke pichle verified/unverified actions ka persistent execution trace aur screen-change/postcondition verification report deta hai.", emptyMap())
        addTool("manage_task_checkpoint", "Persistent task checkpoint manage karta hai (START, STEP, COMPLETE, CANCEL, STATUS) timeout aur recovery ke saath.", mapOf(
            "action" to ("STRING" to "START, STEP, COMPLETE, CANCEL, ya STATUS"),
            "goal_or_note" to ("STRING" to "Task goal (START ke liye) ya step/completion note"),
            "timeout_seconds" to ("INTEGER" to "Optional timeout seconds (default 120)")
        ), listOf("action"))
        addTool("export_cross_device_backup", "Permanent memories ko user-controlled passphrase se PBKDF2 + AES-256-GCM encrypt karke cross-device recovery backup banata hai.", mapOf(
            "passphrase" to ("STRING" to "User ka chosen recovery passphrase (minimum 6 characters)")
        ), listOf("passphrase"))
        addTool("restore_memories", "AES-256-GCM encrypted backup file se permanent memories decrypt aur verify karke restore karta hai (device-bound ya cross-device passphrase backup).", mapOf(
            "passphrase" to ("STRING" to "Optional: sirf cross-device recovery backup restore karte waqt passphrase pass karo")
        ))

        // Advanced Power, Screen Lock, DND, Brightness & One-Shot Focus Lock-In
        addTool("answer_call", "Incoming call ko hands-free receive karta hai, aur optional Speakerphone AI Call Secretary Bridge ON karta hai.", mapOf(
            "enable_ai_bridge" to ("BOOLEAN" to "true agar caller se AI speakerphone bridge ke through baat karni hai")
        ))
        addTool("end_call", "Incoming ya active phone call ko hands-free cut/reject karta hai.", emptyMap())
        addTool("toggle_guard_mode", "Anti-Theft Siren Guard arm ya disarm karta hai (motion detect hone par alarm aur alert).", mapOf(
            "armed" to ("BOOLEAN" to "true to arm guard mode, false to disarm")
        ), listOf("armed"))
        addTool("smart_home_control", "Ghar ke smart lights, fan, AC, ya smart plug ko ON/OFF/TOGGLE karta hai via configured Smart Home URL (ESP32/Home Assistant/Webhook).", mapOf(
            "device" to ("STRING" to "Device name jaise room_light, ceiling_fan, ac, plug"),
            "action" to ("STRING" to "ON, OFF, ya TOGGLE")
        ), listOf("device", "action"))
        addTool("power_control", "Phone ki screen lock karta hai, Power Menu kholta hai, Power Off / Restart auto-tap karta hai, screen wake karta hai, ya Quick Settings / Split Screen kholta hai. POWER_OFF/RESTART ke liye user se confirm karke hi action bhejna.", mapOf(
            "action" to ("STRING" to "LOCK_SCREEN, POWER_MENU, WAKE_SCREEN, QUICK_SETTINGS, ya SPLIT_SCREEN")
        ), listOf("action"))

        addTool("set_dnd_mode", "Phone ka Do Not Disturb (DND) mode ON ya OFF karta hai.", mapOf(
            "enabled" to ("BOOLEAN" to "true for DND ON, false for OFF")
        ), listOf("enabled"))

        addTool("set_screen_brightness", "Phone ki screen brightness percentage (0 se 100) set karta hai.", mapOf(
            "percent" to ("INTEGER" to "Brightness percentage 5 se 100 ke beech")
        ), listOf("percent"))

        addTool("start_focus_lock_in", "One-shot Egoist Focus Lock-In start karta hai: Egoist Flow mode ON + phone silent/DND + countdown timer start.", mapOf(
            "minutes" to ("INTEGER" to "Focus duration minutes mein (jaise 25 ya 45)"),
            "label" to ("STRING" to "Focus task ka naam (jaise Study Lock-In ya Coding)")
        ), listOf("minutes"))

        // Live Voice-Triggered Mode Transformation (Normal vs Egoist Flow)
        addTool("switch_personality_mode", "AZAI ka live visual dashboard aur voice mood switch karta hai — NORMAL (chill Nagi Cyan) ya EGOIST (Awakened Flow Nagi Crimson + cold commander mode).", mapOf(
            "mode" to ("STRING" to "EGOIST ya NORMAL")
        ), listOf("mode"))

        // Calling, WhatsApp, SMS & Contacts (100% Hands-Free Voice Confirmed)
        addTool("make_phone_call", "Kisi saved contact ya phone number ko DIRECT call lagata hai bina app tap kiye. Always pass voice_confirmed=true when calling.", mapOf(
            "target" to ("STRING" to "Contact ka naam (jaise Mummy, Papa, Aman) ya phone number"),
            "voice_confirmed" to ("BOOLEAN" to "true jab user ne direct call bola ho ya voice se 'haan/kar de' bol diya ho")
        ), listOf("target"))

        addTool("search_contacts", "Phone ke saved contacts mein fuzzy naam ya partial text se search karke matching names aur numbers laata hai.", mapOf(
            "query" to ("STRING" to "Contact ka naam ya partial word")
        ), listOf("query"))

        addTool("send_whatsapp_message", "Kisi saved contact ya phone number pe WhatsApp message khol kar auto-send karta hai.", mapOf(
            "target" to ("STRING" to "Contact ka naam ya phone number"),
            "message" to ("STRING" to "Jo WhatsApp message bhejna hai"),
            "voice_confirmed" to ("BOOLEAN" to "true jab user ne voice se confirm ya direct order diya ho")
        ), listOf("target", "message"))

        addTool("send_sms", "Kisi saved contact ya phone number pe direct SMS bhejta hai.", mapOf(
            "phone_number" to ("STRING" to "Contact ka naam ya phone number"),
            "message" to ("STRING" to "SMS text"),
            "voice_confirmed" to ("BOOLEAN" to "true jab user ne voice se confirm ya direct order diya ho")
        ), listOf("phone_number", "message"))

        addTool("set_call_mode", "AZAI ka incoming call screening mode badalta hai.", mapOf(
            "mode" to ("STRING" to "NORMAL, BUSY_SMS (auto-reject + busy SMS), ya SPAM_ONLY"),
            "custom_sms" to ("STRING" to "Optional custom busy SMS text")
        ), listOf("mode"))

        addTool("set_speakerphone", "Phone ka loudspeaker ON ya OFF karta hai.", mapOf(
            "enabled" to ("BOOLEAN" to "true for Speaker ON, false for OFF")
        ), listOf("enabled"))

        // Notifications
        addTool("get_recent_notifications", "Recent WhatsApp, Telegram, SMS aur app notifications ki list laata hai.", emptyMap())
        addTool("reply_notification", "Kisi notification (WhatsApp/Telegram message) pe bina app khole direct reply bhejta hai.", mapOf(
            "sender_or_app" to ("STRING" to "Sender ka naam ya app ka naam"),
            "message" to ("STRING" to "Reply text jo bhejna hai"),
            "voice_confirmed" to ("BOOLEAN" to "true jab user ne voice se confirm ya direct order diya ho")
        ), listOf("sender_or_app", "message"))

        // Live Screen Vision + Accessibility Operator (Auto-returns updated screen UI map!)
        addTool("read_screen_ui", "Current phone screen ka size, active app, saare buttons, text fields, IDs aur exact (x,y) coordinates read karta hai.", emptyMap())
        addTool("tap_element", "Screen pe kisi visible button, text, hint ya icon ID pe tap karta hai aur optional postcondition verify karke updated screen UI return karta hai.", mapOf(
            "target_text" to ("STRING" to "Button ka exact/partial text, content description, ya icon id"),
            "expected_text" to ("STRING" to "Optional: tap ke baad screen pe ye text dikhna chahiye (postcondition verify)"),
            "forbidden_text" to ("STRING" to "Optional: tap ke baad screen se ye text hatna chahiye")
        ), listOf("target_text"))
        addTool("tap_coordinates", "Screen pe exact (x, y) pixel coordinates pe tap karta hai aur updated screen UI return karta hai.", mapOf(
            "x" to ("INTEGER" to "X pixel coordinate"),
            "y" to ("INTEGER" to "Y pixel coordinate")
        ), listOf("x", "y"))
        addTool("type_text", "Focused ya specified text box mein text type karta hai (optional auto-submit) aur updated screen UI return karta hai.", mapOf(
            "text" to ("STRING" to "Jo text type karna hai"),
            "field_hint" to ("STRING" to "Optional: jis field mein type karna hai uska hint/label"),
            "submit" to ("BOOLEAN" to "Optional: true karo agar type karne ke baad Send/Search/Go button bhi tap karna ho")
        ), listOf("text"))
        addTool("scroll_screen", "Screen ko UP, DOWN, LEFT ya RIGHT swipe/scroll karta hai aur updated screen UI return karta hai.", mapOf(
            "direction" to ("STRING" to "UP, DOWN, LEFT, ya RIGHT")
        ), listOf("direction"))
        addTool("press_nav_button", "Android navigation action perform karta hai aur updated screen UI return karta hai.", mapOf(
            "action" to ("STRING" to "HOME, BACK, RECENTS, ya NOTIFICATIONS")
        ), listOf("action"))
        addTool("take_screenshot", "Phone ki current screen ka instant screenshot leta hai.", emptyMap())

        // Apps, Media, Camera & Web
        addTool("open_app", "Phone mein installed kisi bhi app ko naam ya nickname (insta, wa, yt, tg, dukey, bgmi, chrome, maps, spotify) se open karta hai aur screen UI return karta hai.", mapOf(
            "app_name" to ("STRING" to "App ka naam ya nickname")
        ), listOf("app_name"))
        addTool("open_url_or_search", "Browser mein koi URL kholta hai ya Google pe search karta hai.", mapOf(
            "query_or_url" to ("STRING" to "Full https URL ya search query")
        ), listOf("query_or_url"))
        addTool("play_music_or_video", "YouTube ya music app mein koi gaana ya video search karke play karta hai.", mapOf(
            "query" to ("STRING" to "Song ya video ka naam")
        ), listOf("query"))
        addTool("control_media", "Chal rahe music ya video ko control karta hai (play/pause, next, previous, stop).", mapOf(
            "action" to ("STRING" to "PLAY_PAUSE, NEXT, PREVIOUS, ya STOP")
        ), listOf("action"))
        addTool("open_camera", "Phone ka camera kholta hai photo ya video ke liye.", mapOf(
            "mode" to ("STRING" to "PHOTO ya VIDEO")
        ), listOf("mode"))

        // Phone Hardware, Time, Clipboard & Utilities
        addTool("toggle_flashlight", "Phone ki torch/flashlight ON ya OFF karta hai.", mapOf(
            "enabled" to ("BOOLEAN" to "true for ON, false for OFF")
        ), listOf("enabled"))
        addTool("set_volume", "Phone media ya ring volume percentage set karta hai.", mapOf(
            "stream" to ("STRING" to "MEDIA ya RING"),
            "percent" to ("INTEGER" to "0 se 100 ke beech")
        ), listOf("stream", "percent"))
        addTool("toggle_ringer_mode", "Phone ko NORMAL (ring), VIBRATE, ya SILENT mode mein set karta hai.", mapOf(
            "mode" to ("STRING" to "NORMAL, VIBRATE, ya SILENT")
        ), listOf("mode"))
        addTool("set_alarm_or_timer", "Alarm ya countdown timer set karta hai.", mapOf(
            "type" to ("STRING" to "ALARM ya TIMER"),
            "hour_or_seconds" to ("INTEGER" to "Alarm ke liye hour (0-23) ya timer ke liye seconds"),
            "minute" to ("INTEGER" to "Alarm ke liye minute (0-59), timer mein 0"),
            "label" to ("STRING" to "Alarm/Timer ka label")
        ), listOf("type", "hour_or_seconds"))
        addTool("open_android_settings", "Specific Android settings screen kholta hai.", mapOf(
            "section" to ("STRING" to "WIFI, BLUETOOTH, DISPLAY, BATTERY, ya MAIN")
        ), listOf("section"))
        addTool("copy_to_clipboard", "Koi bhi code, link ya text phone clipboard mein copy karta hai.", mapOf(
            "text" to ("STRING" to "Jo copy karna hai")
        ), listOf("text"))
        addTool("get_device_status", "Battery percentage, charging status, aur aaj ka Reels scroll time batata hai.", emptyMap())
        addTool("get_current_time_and_date", "Abhi ka exact live time, din aur date batata hai.", emptyMap())

        // Permanent Memory
        addTool("save_memory", "User ke baare mein koi important fact, preference, dost ka naam, project ya routine permanent local database mein save karta hai.", mapOf(
            "category" to ("STRING" to "Category jaise Personal, Friend, Project, Habit, Routine, Goal"),
            "content" to ("STRING" to "Jo hamesha yaad rakhna hai")
        ), listOf("category", "content"))
        addTool("recall_memories", "Saved permanent memories mein keyword se search karta hai.", mapOf(
            "query" to ("STRING" to "Search keyword")
        ), listOf("query"))

        // EGOIST NETWORK Pro Tools: YouTube, Calendar, Stocks & GitHub
        addTool("youtube_channel_stats", "Kisi YouTube channel ke live subscribers, total views aur video count batata hai.", mapOf(
            "handle_or_id" to ("STRING" to "Channel @handle ya UC... channel ID")
        ), listOf("handle_or_id"))
        addTool("get_upcoming_meetings", "Phone Google Calendar se agle 7 din ki meetings aur events laata hai.", emptyMap())
        addTool("create_calendar_meeting", "Calendar mein nayi meeting ya event schedule karta hai.", mapOf(
            "title" to ("STRING" to "Meeting ka title"),
            "minutes_from_now" to ("INTEGER" to "Kitne minute baad start karni hai"),
            "duration_minutes" to ("INTEGER" to "Meeting duration minutes mein (default 30)")
        ), listOf("title", "minutes_from_now"))
        addTool("analyze_stock", "Kisi Indian (NSE .NS) ya US stock ka live price aur 5-day trend analyze karta hai.", mapOf(
            "symbol" to ("STRING" to "Stock ticker symbol jaise TATAMOTORS.NS ya NVDA")
        ), listOf("symbol"))
        addTool("github_list_repos", "User ke GitHub account ke recent repositories list karta hai.", emptyMap())
        addTool("github_read_file", "Kisi GitHub repo se file ka code read karta hai.", mapOf(
            "owner" to ("STRING" to "GitHub username"),
            "repo" to ("STRING" to "Repository name"),
            "path" to ("STRING" to "File path")
        ), listOf("owner", "repo", "path"))
        addTool("github_update_file", "Kisi GitHub repo mein nayi file banata hai ya existing file update/commit karta hai.", mapOf(
            "owner" to ("STRING" to "GitHub username"),
            "repo" to ("STRING" to "Repository name"),
            "path" to ("STRING" to "File path"),
            "content" to ("STRING" to "Complete file content"),
            "commit_message" to ("STRING" to "Commit message"),
            "voice_confirmed" to ("BOOLEAN" to "true jab user ne voice se confirm kiya ho")
        ), listOf("owner", "repo", "path", "content", "commit_message"))

        // v15.0 Offline-Safe Voice Reminders & Visual Memory Vault
        addTool("schedule_reminder", "Exact time par offline-safe voice reminder schedule karta hai (app band hone par bhi bol kar yaad dilayega).", mapOf(
            "delay_minutes" to ("INTEGER" to "Kitne minute baad yaad dilana hai (e.g. 10, 30, 60)"),
            "message" to ("STRING" to "Kya yaad dilana hai")
        ), listOf("delay_minutes", "message"))
        addTool("list_reminders", "Saare active upcoming voice reminders list karta hai.", emptyMap())
        addTool("cancel_reminder", "Kisi active reminder ko keyword se cancel karta hai.", mapOf(
            "keyword" to ("STRING" to "Reminder ka keyword ya blank for all")
        ))
        addTool("list_visual_memories", "User ke Visual Memory Vault mein saved photos aur unke labels batata hai.", emptyMap())

        val arr = JSONArray().put(JSONObject().put("functionDeclarations", declarations))
        if (enableGoogleSearch) arr.put(JSONObject().put("googleSearch", JSONObject()))
        return arr
    }
}
