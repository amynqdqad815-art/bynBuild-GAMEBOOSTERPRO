package com.gemonville.app

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.ViewGroup
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * إدارة إعلانات Google AdMob (Banner / Interstitial / Rewarded).
 * كل الدوال تُستدعى من الخيط الرئيسي (UI Thread).
 */
object AdsManager {

    private const val TAG = "AdsManager"

    // ================== الإعدادات ==================

    /**
     * true  = إعلانات تجريبية من Google (للتطوير والاختبار، آمنة).
     * false = إعلاناتك الحقيقية.
     * تحذير: لا تضغط أبداً على إعلاناتك الحقيقية أثناء التجربة، قد يُحظر حسابك.
     */
    private const val USE_TEST_ADS = false

    /** مدة بقاء التسريع مفتوحاً بعد مشاهدة إعلان المكافأة (بالدقائق). */
    const val UNLOCK_MINUTES = 10

    // معرّفات وحداتك الإعلانية الحقيقية
    private const val BANNER_REAL = "ca-app-pub-6422406501399320/4174926875"
    private const val INTERSTITIAL_REAL = "ca-app-pub-6422406501399320/3654897171"
    private const val REWARDED_REAL = "ca-app-pub-6422406501399320/5703630962"

    // معرّفات الاختبار الرسمية من Google
    private const val BANNER_TEST = "ca-app-pub-3940256099942544/6300978111"
    private const val INTERSTITIAL_TEST = "ca-app-pub-3940256099942544/1033173712"
    private const val REWARDED_TEST = "ca-app-pub-3940256099942544/5224354917"

    private val bannerId get() = if (USE_TEST_ADS) BANNER_TEST else BANNER_REAL
    private val interstitialId get() = if (USE_TEST_ADS) INTERSTITIAL_TEST else INTERSTITIAL_REAL
    private val rewardedId get() = if (USE_TEST_ADS) REWARDED_TEST else REWARDED_REAL

    // ================== الحالة ==================

    @Volatile var isInitialized = false
        private set

    private var appContext: Context? = null
    private var bannerView: AdView? = null

    private var interstitialAd: InterstitialAd? = null
    private var interstitialLoading = false

    private var rewardedAd: RewardedAd? = null
    private var rewardedLoading = false
    // طلبات تنتظر انتهاء تحميل إعلان المكافأة
    private val rewardedWaiters = ArrayList<Pair<() -> Unit, (String) -> Unit>>()

    // ================== 1) التهيئة ==================

    /** تهيئة Google Mobile Ads SDK. تُستدعى مرة واحدة عند فتح التطبيق. */
    fun initialize(
        context: Context,
        onSuccess: () -> Unit = {},
        @Suppress("UNUSED_PARAMETER") onError: (String) -> Unit = {}
    ) {
        appContext = context.applicationContext
        if (isInitialized) {
            onSuccess()
            return
        }
        MobileAds.initialize(context.applicationContext) {
            isInitialized = true
            Log.d(TAG, "AdMob initialized")
            onSuccess()
        }
    }

    // ================== 2) Rewarded (مكافأة) ==================

    /** تحميل إعلان المكافأة. إن كان محملاً مسبقاً يُستدعى onLoaded فوراً. */
    fun loadRewarded(onLoaded: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (rewardedAd != null) {
            onLoaded()
            return
        }
        val ctx = appContext ?: run {
            onError("AdMob غير مهيأ بعد")
            return
        }
        rewardedWaiters.add(onLoaded to onError)
        if (rewardedLoading) return
        rewardedLoading = true

        RewardedAd.load(ctx, rewardedId, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                rewardedAd = ad
                rewardedLoading = false
                val waiters = ArrayList(rewardedWaiters)
                rewardedWaiters.clear()
                waiters.forEach { it.first() }
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.e(TAG, "Rewarded failed: ${error.message}")
                rewardedAd = null
                rewardedLoading = false
                val waiters = ArrayList(rewardedWaiters)
                rewardedWaiters.clear()
                waiters.forEach { it.second("Rewarded: ${error.message} (${error.code})") }
            }
        })
    }

    /**
     * عرض إعلان المكافأة.
     * onReward: عند إكمال المشاهدة (يُستدعى قبل onClose).
     * onClose : عند إغلاق الإعلان.
     */
    fun showRewarded(
        activity: Activity,
        onReward: () -> Unit,
        onClose: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val ad = rewardedAd
        if (ad == null) {
            onError("إعلان المكافأة غير جاهز بعد")
            loadRewarded()
            return
        }
        rewardedAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onClose()
                loadRewarded() // تحميل الإعلان التالي مسبقاً
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                onError("Rewarded show: ${error.message}")
                loadRewarded()
            }
        }
        ad.show(activity) { _ -> onReward() }
    }

    // ================== 3) Interstitial (بيني) ==================

    fun loadInterstitial(onLoaded: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (interstitialAd != null) {
            onLoaded()
            return
        }
        val ctx = appContext ?: run {
            onError("AdMob غير مهيأ بعد")
            return
        }
        if (interstitialLoading) return
        interstitialLoading = true

        InterstitialAd.load(ctx, interstitialId, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                interstitialAd = ad
                interstitialLoading = false
                onLoaded()
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.e(TAG, "Interstitial failed: ${error.message}")
                interstitialAd = null
                interstitialLoading = false
                onError("Interstitial: ${error.message} (${error.code})")
            }
        })
    }

    fun showInterstitial(
        activity: Activity,
        onClose: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val ad = interstitialAd
        if (ad == null) {
            onError("الإعلان البيني غير جاهز بعد")
            loadInterstitial()
            onClose()
            return
        }
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onClose()
                loadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                onError("Interstitial show: ${error.message}")
                loadInterstitial()
                onClose()
            }
        }
        ad.show(activity)
    }

    // ================== 4) Banner (بانر) ==================

    /** عرض بانر متكيّف مع عرض الشاشة داخل container. */
    fun showBanner(
        activity: Activity,
        container: ViewGroup,
        onError: (String) -> Unit = {}
    ) {
        destroyBanner()
        val dm = activity.resources.displayMetrics
        val widthPx = if (container.width > 0) container.width else dm.widthPixels
        val widthDp = (widthPx / dm.density).toInt()

        val adView = AdView(activity)
        adView.adUnitId = bannerId
        adView.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp))
        adView.adListener = object : AdListener() {
            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.e(TAG, "Banner failed: ${error.message}")
                onError("Banner: ${error.message} (${error.code})")
            }
        }
        container.removeAllViews()
        container.addView(adView)
        adView.loadAd(AdRequest.Builder().build())
        bannerView = adView
    }

    fun destroyBanner() {
        bannerView?.destroy()
        bannerView = null
    }
}
