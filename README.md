# Gémonville — Unity Ads (SDK مباشر)

## البيانات المستعملة
- Game ID: 800532520
- Organization Core ID: 11270696668839
- Rewarded: BP_Rewarded_Android
- Interstitial: BP_Interstitial_Android
- Banner: BP_Banner_Android
- COPPA = No

## أين كل تعديل؟
| الملف | المحتوى |
|---|---|
| app/build.gradle.kts | تبعية com.unity3d.ads:unity-ads:4.12.2 |
| settings.gradle.kts | google() + mavenCentral() |
| app/src/main/AndroidManifest.xml | INTERNET + AD_ID |
| .../AdsManager.kt | التهيئة + Rewarded + Interstitial + Banner |
| .../MainActivity.kt | مثال استعمال |
| .github/workflows/android.yml | بناء APK |

## دمجه في مشروعك الحالي
انسخ AdsManager.kt وسطر التبعية وتصريحي AD_ID/INTERNET، ثم استدعِ AdsManager.initialize من MainActivity.

## Checklist قبل الإطلاق
- [ ] TEST_MODE = false في AdsManager.kt
- [ ] التأكد أن Placement IDs مطابقة للوحة Unity
- [ ] تصريح AD_ID موجود في Manifest
- [ ] في Google Play Console: Advertising ID = Yes، وتعبئة Data Safety
- [ ] COPPA = No في لوحة Unity وفي Play Console
- [ ] اختبار على جهاز حقيقي (Rewarded/Interstitial/Banner)
- [ ] عدم الضغط على إعلاناتك الحقيقية
- [ ] بناء Release موقّع (keystore) بدل Debug
- [ ] مراجعة سياسة الخصوصية لتذكر الإعلانات
