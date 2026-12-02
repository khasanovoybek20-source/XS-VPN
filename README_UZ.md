# XS Android — loyiha manbasi

Bu Android Studio uchun Kotlin loyihasi. Ilova quyidagilarni o'z ichiga oladi:
- qizil XS interfeysi va XS launcher belgisi;
- Android fayl tanlagichidan WireGuard `.conf` import qilish;
- tunnel ro'yxati, tanlash va o'chirish;
- WireGuard Android tunnel kutubxonasi orqali Connect / Disconnect.

## APK chiqarish
1. Android Studio o'rnating: https://developer.android.com/studio
2. ZIP faylni oching.
3. Android Studio → Open → `XS_Android_Project` papkasini tanlang.
4. Gradle Sync tugashini kuting (internet kerak bo'ladi).
5. Build → Build Bundle(s) / APK(s) → Build APK(s).
6. APK `app/build/outputs/apk/debug/app-debug.apk` ichida hosil bo'ladi.

## Muhim
- VPN ulanishi ishlashi uchun haqiqiy, to'g'ri WireGuard `.conf` konfiguratsiyasi kerak.
- Bir vaqtning o'zida bitta tunnel faol bo'ladi.
- Birinchi ulanishda Android VPN ruxsat oynasini ko'rsatadi.
- Bu loyiha ushbu muhitda Android SDK bilan kompilyatsiya qilinmadi; telefoningizga o'rnatishdan oldin Android Studio'da build va test qilish kerak.
- Konfiguratsiya ichida maxfiy PrivateKey bo'ladi. `.conf` faylni hech kimga yubormang; ilova ichida saqlanadi.
