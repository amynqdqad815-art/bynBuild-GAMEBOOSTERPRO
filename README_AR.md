# GAMEBOOSTERPRO

مشروع Android أصلي بلغة **Kotlin** وواجهات XML، مع GitHub Actions لبناء APK.

## محتويات المشروع
- شاشة رئيسية بتصميم داكن.
- عرض معلومات الجهاز والذاكرة المتاحة والمستخدمة.
- قائمة بالتطبيقات القابلة للتشغيل من داخل التطبيق.
- زر تحسين آمن محدود بعملية التطبيق نفسه.
- دمج Unity Ads: إعلان مكافأة وإعلان بيني وBanner.
- بناء Debug APK تلقائياً عند Push أو يدوياً من تبويب Actions.

## إعداد الإعلانات
- Unity Game ID: `800532520`
- Rewarded: `BP_Rewarded_Android`
- Interstitial: `BP_Interstitial_Android`
- Banner: `BP_Banner_Android`
- وضع الاختبار مفعّل حالياً (`TEST_MODE = true`).

قبل النشر، تأكد من أن معرفات Ad Units مطابقة تماماً للمعرفات الموجودة في لوحة Unity، واختبر الإعلانات، ثم غيّر وضع الاختبار بعد التأكد من إعداد حسابك.

## بناء APK عبر GitHub
1. ارفع محتويات المجلد إلى مستودع GitHub.
2. افتح تبويب **Actions**.
3. شغّل **Build GAMEBOOSTERPRO APK**.
4. بعد نجاح البناء، نزّل Artifact باسم `GAMEBOOSTERPRO`.

ملف Workflow لا يستعمل `android-actions/setup-android@v3` أو `@v4`. يعتمد على Android SDK المثبت مسبقاً في GitHub-hosted Ubuntu runner لتجنب خطأ الحزمة القديمة `tools`.

## ملاحظة مهمة حول زر BOOST
تطبيق Android عادي لا يملك صلاحية إيقاف تطبيقات المستخدم الأخرى أو ضمان تحرير ذاكرة النظام أو رفع FPS. الزر ينفذ إجراءً محدوداً داخل عملية التطبيق ويعرض قياس الذاكرة قبل وبعد، دون ادعاء تحسين غير مضمون.

## التقنيات
- Kotlin
- XML layouts
- Android Gradle Plugin 8.7.3
- Kotlin Gradle Plugin 2.0.21
- Gradle 8.9
- Java 17 toolchain
- Unity Ads SDK 4.18.1


## إعلان عند فتح التطبيق
عند التشغيل تظهر شاشة تجهيز قصيرة، ثم يحاول التطبيق تحميل إعلان `BP_Interstitial_Android`
وعرضه. بعد إغلاق الإعلان تفتح الواجهة الرئيسية. إذا فشل الاتصال أو لم يتوفر إعلان،
يفتح التطبيق تلقائياً دون تعليق (مع مهلة احتياطية 10 ثوانٍ). وضع الاختبار مفعّل حالياً
(`TEST_MODE = true`)؛ اتركه مفعلاً أثناء التجربة.
