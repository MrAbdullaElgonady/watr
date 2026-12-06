# وتر

مشغّل صوت وفيديو عربي للأندرويد والويندوز، بنفس هوية نور الجنيدي البصرية: أخضر، خط نسخ، واجهة عربية من اليمين للشمال.

## التحميل

- أندرويد: [Watr.apk](https://github.com/MrAbdullaElgonady/watr/releases/latest/download/Watr.apk)
- ويندوز: مثبّت ونسخة محمولة في صفحة [آخر إصدار](https://github.com/MrAbdullaElgonady/watr/releases/latest)

## المميزات

- تشغيل الصوت (mp3, m4a, aac, wav, ogg, flac) والفيديو (mp4, mkv, webm)
- مكتبة مقسّمة بالمجلدات والألبومات، بحث، قوائم تشغيل وطابور
- تشغيل في الخلفية مع تحكم من الإشعار وشاشة القفل
- مؤقّت نوم، سرعة تشغيل، تذكّر آخر موضع لكل ملف مع بطاقة «كمّل من حيث وقفت»
- شاشة تشغيل مع غلاف ومؤثر بصري بسيط، ومشغّل فيديو بإيماءات التقديم والصوت وملء الشاشة
- تنقّل سفلي، درج، تحديد متعدد بالضغط المطوّل، ترتيب وفلترة، متصفح ملفات ومجلدات، و«الفتح باستخدام»

## البناء

- أندرويد: `android/build.sh` (aapt2 + javac + d8 + apksigner، من غير Gradle)
- ويندوز: `desktop/` (Electron + electron-builder)
- آيفون: `ios/` مشروع XcodeGen جاهز، محتاج Mac وشهادة توقيع

التوقيع: مفتاح الإصدار موجود في GitHub Actions secrets فقط (KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD).
