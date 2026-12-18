# Puregram

**Puregram** — rasmiy Telegram **TDLib / MTProto** asosida qurilgan yengil, xavfsiz, maxfiylikka yo'naltirilgan va keng sozlanadigan Android Telegram klienti (Kotlin + Jetpack Compose + Material 3).

---

## Asosiy imkoniyatlar

### Haqiqiy Telegram API (TDLib)
- Telefon raqami, tasdiqlash kodi, **2FA parol** va **QR-kod** orqali haqiqiy Telegram hisobiga ulanish.
- Shaxsiy chatlar, guruhlar, kanallar va **Secret Chat** bilan ishlash.
- Matnli xabarlar, rasm yuborish (Photo Picker), javob berish (Reply), tahrirlash, o'chirish va real vaqtda sinxronizatsiya.

### Privacy Engine (`custom/privacy`)
- **Ghost Mode:** Onlayn statusni yashirish (`online = false`), xabarlarni o'qilgan deb belgilamaslik (`OpenChat`/`ViewMessages` bloklash), "yozmoqda..." (`SendChatAction`) signalini o'chirish va javob bergandagina o'qildi deb belgilash.
- **Hide ID:** Interfeysda raqamli Telegram ID larni yashirish.
- **PIN Lock va Biometrik himoya:** PBKDF2-HMAC-SHA256 tuzlangan PIN xesh (Android Keystore himoyasida) va `BiometricPrompt`.
- **Hidden Chats Vault:** PIN/biometrika bilan himoyalangan yashirin chatlar bo'limi.
- **Screenshot Protection:** `WindowManager.LayoutParams.FLAG_SECURE` (butun ilovada yoki faqat yashirin/Secret chatlarda).
- **Xabarlar tarixi:** Tahrirlangan va o'chirilgan xabarlar arxivini mahalliy Room bazasida saqlash.

### Lightweight Engine (`custom/performance`)
- Animatsiya tezligini boshqarish (`To'liq`, `Kamaytirilgan`, `O'chirilgan`).
- GIF va videolarni avtomatik ijro etish siyosati (`Har doim`, `Faqat Wi-Fi`, `Hech qachon`).
- Wi-Fi va mobil tarmoq bo'yicha avtomatik yuklab olish nazorati.
- Media kesh limitini belgilash va TDLib/ilova keshini tozalash (`OptimizeStorage`).

### Theme Engine (`custom/themes`)
- 6 ta tayyor bepul mavzu (`Pure Midnight`, `Arctic Slate`, `Emerald Ghost`, `Obsidian Mono`, `Solar Sand`, `Rose Quartz`).
- Light / Dark / System rejimlari.
- HEX ranglarni qo'lda sozlash va jonli ko'rib chiqish (`ThemePreviewCard`).
- 5 ta lokal shrift (`Plus Jakarta Sans`, `Inter`, `Space Grotesk`, `JetBrains Mono`, `Playfair Display`).
- Telegram `.attheme` va Puregram `.json` formatlarida mavzularni import/eksport qilish.
- Har bir chat uchun alohida mavzu tayinlash.

### Advanced Settings (`custom/settings`)
8 ta to'liq ishlaydigan bo'lim:
1. Umumiy
2. Maxfiylik
3. Ishlash tezligi
4. Tashqi ko'rinish
5. Chatlar
6. Media
7. Bildirishnomalar
8. Eksperimental funksiyalar

---

## Arxitektura

```text
app/src/main/java/com/example/
├── custom/
│   ├── core/          # TDLib boshqaruvi, modellar, Application container, MainViewModel
│   ├── privacy/       # Ghost Mode, Hide ID, BiometricPrompt, FLAG_SECURE
│   ├── performance/   # Animatsiya, auto-play, kesh nazorati va tozalash
│   ├── themes/        # ThemeEngine (.attheme / JSON), shriftlar va M3 qo'llanishi
│   ├── settings/      # 8 bo'limli sozlamalar markazi va Theme Customizer
│   ├── components/    # PIN ekrani, avatarlar, badge va qayta ishlatiluvchi UI bloklar
│   └── storage/       # Room (Entity/DAO), DataStore, Android Keystore SecureVault
└── ui/
    └── screens/       # Auth (Phone/QR/2FA), ChatsList, ChatDetail, HiddenVault
```

---

## Telegram API kalitlarini ulash

1. [my.telegram.org](https://my.telegram.org) saytiga kiring va **API development tools** bo'limidan `api_id` va `api_hash` oling.
2. Kalitlarni quyidagi usullardan biri bilan kiriting:
   - **Ilova ichida:** Birinchi ochilishda chiqadigan ekranga bevosita `API ID` va `API Hash` ni kiriting (shifrlangan holda qurilmada saqlanadi).
   - **Lokal build uchun:** Loyiha ildizida `.env` fayl yarating:
     ```properties
     TELEGRAM_API_ID=12345678
     TELEGRAM_API_HASH=your_api_hash_here
     ```
   - **GitHub Actions uchun:** Repository **Settings → Secrets and variables → Actions** bo'limiga `TELEGRAM_API_ID` va `TELEGRAM_API_HASH` qo'shing (ixtiyoriy — qo'shilmasa ham ilova ichidan kiritish mumkin).

---

## Build qilish

### Lokal muhitda (JDK 21 + Android SDK 37.0)
```bash
base64 -d debug.keystore.base64 > debug.keystore
cp .env.example .env
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
Tayyor APK manzili: `app/build/outputs/apk/debug/app-debug.apk`

### GitHub Actions orqali
`.github/workflows/android-build.yml` fayli `main` yoki `master` branch'ga push qilinganda avtomatik ravishda testlarni ishga tushiradi va tayyor **`puregram-debug-apk`** faylini **Actions → Artifacts** bo'limida yuklab olish uchun yaratadi.
