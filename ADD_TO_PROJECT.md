# إضافة Unity Ads إلى مشروعك (بدون استبدال أي ملف)

الـ ZIP فيه ملف جديد واحد فقط: app/src/main/java/com/gemonville/app/AdsManager.kt
(إن كان اسم الحزمة عندك مختلفاً، غيّر أول سطر package في الملف.)

## 1) app/build.gradle  (أو build.gradle.kts) — داخل dependencies
Groovy:   implementation 'com.unity3d.ads:unity-ads:4.12.2'
Kotlin:   implementation("com.unity3d.ads:unity-ads:4.12.2")

تأكد أن mavenCentral() موجود في repositories (settings.gradle أو build.gradle).

## 2) AndroidManifest.xml — داخل <manifest> قبل <application>
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="com.google.android.gms.permission.AD_ID" />

(لا تكرر INTERNET إن كان موجوداً.)

## 3) في onCreate من MainActivity
AdsManager.initialize(
    this,
    onSuccess = {
        AdsManager.loadRewarded()
        AdsManager.loadInterstitial()
        // لإظهار Banner: مرّر أي FrameLayout/LinearLayout في واجهتك
        // AdsManager.showBanner(this, findViewById(R.id.bannerContainer))
    },
    onError = { android.util.Log.e("Ads", it) }
)

## 4) عرض الإعلانات
AdsManager.showRewarded(this, onReward = { /* امنح المكافأة */ })
AdsManager.showInterstitial(this, onClose = { /* تابع */ })

## 5) في onDestroy
AdsManager.destroyBanner()

## قبل الإطلاق
- في AdsManager.kt غيّر TEST_MODE إلى false
- تأكد من AGP يحتاج Gradle 8.7+ في الـ workflow
