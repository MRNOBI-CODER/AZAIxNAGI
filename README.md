# AZAI — Tera Real-Dost Android JARVIS Commander

Native Kotlin + Jetpack Compose Android app built for **Nothing Phone (3a) Lite** (Android 10–15).

## Features Included (100% Wired)
- **Gemini Multimodal Live Voice (`BidiGenerateContent` WebSocket):** Real-time speech-to-speech Hinglish dost voice (`Puck` / `Charon` / `Fenrir` / `Orus`) with instant mid-sentence interruption (barge-in) and hardware echo cancellation.
- **Dual 60fps Animated Core:** Switch anytime between the **Plasma Energy Orb** and the **Expressive Animated Boy Dost Avatar** (blinking eyes + live lip-sync) both inside the HUD and as a draggable **Floating Overlay** over any app.
- **Hands-Free Wake Word + Quick Settings Tile:** Say `"Azai"` to wake him up or tap the Quick Settings tile.
- **Live Screen Vision (`MediaProjection`):** Streams ~1 FPS compressed screen frames into Gemini Live so AZAI can see WhatsApp, YouTube, code, or any app on your screen.
- **Full Phone Operator (`AccessibilityService`):** Reads screen UI trees, taps buttons, types text, scrolls, presses Home/Back/Recents, and opens any installed app.
- **Notification Whisperer (`NotificationListenerService`):** Reads incoming WhatsApp/Telegram/SMS notifications and sends direct replies without opening the app.
- **Smart Call Manager (`CallScreeningService`):** Supports `NORMAL`, `BUSY_SMS` (auto-reject + custom busy SMS), and `SPAM_ONLY`.
- **GitHub Coding Commander:** List repos, read code files, and commit/update files directly via voice.
- **Long-Term Memory Vault (`Room DB`) + Focus Guard:** Remembers your life/projects and roasts you if you scroll Reels/Shorts past your limit.
- **Safety Gate + Offline Fallback:** Confirms sensitive actions (calls, SMS, replies, GitHub pushes) before executing; handles torch/battery/app-open offline too.

## Bina PC ke APK Kaise Banayein (GitHub Actions — 3 Minutes)
1. GitHub pe ek naya **Private Repo** banao (e.g. `AZAI-Android`).
2. Is ZIP ko extract karke saari files (`.github/workflows/build-apk.yml` samet) us repo mein upload/push kar do.
3. GitHub repo ke **Actions** tab mein jao -> **Build AZAI Debug APK** workflow automatically run hoga (ya **Run workflow** click karo).
4. Build complete hone pe neeche **Artifacts -> `AZAI-Commander-APK`** download karo, unzip karke `AZAI-Commander-debug.apk` apne Nothing Phone pe install kar lo.

## First-Time Setup on Phone
1. **Settings tab** mein apna **Gemini API Key** (Google AI Studio se free milta hai) paste karo aur **Save Settings** dabao.
2. **Powers tab** mein jaake permissions on karo: Mic/Calls/SMS, Floating Overlay, Accessibility (`AZAI Phone Operator`), Notification Access, aur Battery Bypass.
3. **HUD tab** pe orb tap karo aur bolo: *"Oye Azai, kya haal hai?"*
