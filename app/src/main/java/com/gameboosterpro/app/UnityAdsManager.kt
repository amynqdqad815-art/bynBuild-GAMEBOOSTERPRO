package com.gameboosterpro.app

import android.app.Activity
import android.content.Context
import android.util.Log
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

class UnityAdsManager(context: Context, private val callback: (String) -> Unit) {
    private val appContext = context.applicationContext
    private var initialized = false
    // SDK 4.x reports readiness through IUnityAdsLoadListener; getPlacementState was removed.
    private var interstitialLoaded = false
    private var rewardedLoaded = false
    private var bannerView: BannerView? = null
    private var startupActivity: Activity? = null
    private var startupFinished: (() -> Unit)? = null

    companion object {
        private const val TAG = "UnityAdsManager"
        private const val GAME_ID = "800532520"
        private const val TEST_MODE = true
        private const val REWARDED = "BP_Rewarded_Android"
        private const val INTERSTITIAL = "BP_Interstitial_Android"
        private const val BANNER = "BP_Banner_Android"
    }

    fun initialize() {
        UnityAds.initialize(appContext, GAME_ID, TEST_MODE, object : IUnityAdsInitializationListener {
            override fun onInitializationComplete() {
                initialized = true
                callback("تم الاتصال بنجاح (وضع الاختبار)")
                loadInterstitial()
                loadRewarded()
            }

            override fun onInitializationFailed(error: UnityAds.UnityAdsInitializationError, message: String) {
                callback("فشل التهيئة: $message")
                Log.e(TAG, "Initialization failed: $error $message")
                finishStartup()
            }
        })
    }

    private fun loadInterstitial() {
        interstitialLoaded = false
        UnityAds.load(INTERSTITIAL, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String) {
                interstitialLoaded = true
                Log.d(TAG, "Interstitial loaded")
                val activity = startupActivity
                if (activity != null) showStartupAd(activity)
            }

            override fun onUnityAdsFailedToLoad(
                placementId: String,
                error: UnityAds.UnityAdsLoadError,
                message: String
            ) {
                interstitialLoaded = false
                Log.e(TAG, "Interstitial load failed: $message")
                if (startupFinished != null) finishStartup()
            }
        })
    }

    private fun loadRewarded() {
        rewardedLoaded = false
        UnityAds.load(REWARDED, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String) {
                rewardedLoaded = true
                Log.d(TAG, "Rewarded loaded")
            }

            override fun onUnityAdsFailedToLoad(
                placementId: String,
                error: UnityAds.UnityAdsLoadError,
                message: String
            ) {
                rewardedLoaded = false
                Log.e(TAG, "Rewarded load failed: $message")
            }
        })
    }

    /** Shows one launch interstitial, then continues. Failures never block app access. */
    fun showStartupInterstitial(activity: Activity, onFinished: () -> Unit) {
        startupActivity = activity
        startupFinished = onFinished
        if (initialized) {
            if (interstitialLoaded) showStartupAd(activity) else loadInterstitial()
        }
    }

    private fun showStartupAd(activity: Activity) {
        if (startupFinished == null) return
        if (activity.isFinishing || activity.isDestroyed) { finishStartup(); return }
        interstitialLoaded = false
        UnityAds.show(activity, INTERSTITIAL, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(placementId: String, error: UnityAds.UnityAdsShowError, message: String) {
                Log.e(TAG, "Startup interstitial show failed: $message")
                finishStartup()
                loadInterstitial()
            }
            override fun onUnityAdsShowStart(placementId: String) { callback("إعلان البداية يعمل") }
            override fun onUnityAdsShowClick(placementId: String) = Unit
            override fun onUnityAdsShowComplete(placementId: String, state: UnityAds.UnityAdsShowCompletionState) {
                finishStartup()
                loadInterstitial()
            }
        })
    }

    fun cancelStartupInterstitial() {
        startupFinished = null
        startupActivity = null
    }

    private fun finishStartup() {
        val action = startupFinished
        startupFinished = null
        startupActivity = null
        action?.invoke()
    }

    fun showInterstitial(activity: Activity) {
        if (!initialized || !interstitialLoaded) {
            callback("الإعلان البيني غير جاهز حالياً")
            if (initialized) loadInterstitial()
            return
        }
        interstitialLoaded = false
        UnityAds.show(activity, INTERSTITIAL, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(
                placementId: String,
                error: UnityAds.UnityAdsShowError,
                message: String
            ) {
                callback("تعذر عرض الإعلان")
                loadInterstitial()
            }

            override fun onUnityAdsShowStart(placementId: String) { callback("الإعلان يعمل") }
            override fun onUnityAdsShowClick(placementId: String) = Unit

            override fun onUnityAdsShowComplete(
                placementId: String,
                state: UnityAds.UnityAdsShowCompletionState
            ) {
                callback("انتهى الإعلان")
                loadInterstitial()
            }
        })
    }

    fun showRewarded(activity: Activity, onReward: (() -> Unit)? = null) {
        if (!initialized || !rewardedLoaded) {
            callback("إعلان المكافأة غير جاهز حالياً")
            if (initialized) loadRewarded()
            return
        }
        rewardedLoaded = false
        UnityAds.show(activity, REWARDED, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(
                placementId: String,
                error: UnityAds.UnityAdsShowError,
                message: String
            ) {
                callback("تعذر عرض إعلان المكافأة")
                loadRewarded()
            }

            override fun onUnityAdsShowStart(placementId: String) { callback("إعلان المكافأة يعمل") }
            override fun onUnityAdsShowClick(placementId: String) = Unit

            override fun onUnityAdsShowComplete(
                placementId: String,
                state: UnityAds.UnityAdsShowCompletionState
            ) {
                if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) onReward?.invoke()
                callback(if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) "تم إكمال المكافأة" else "لم تكتمل المشاهدة")
                loadRewarded()
            }
        })
    }

    fun createBanner(activity: Activity): BannerView? {
        if (!initialized) return null
        val banner = BannerView(activity, BANNER, UnityBannerSize(320, 50))
        banner.setListener(object : BannerView.IListener {
            override fun onBannerLoaded(bannerAdView: BannerView) {
                callback("تم تحميل Banner")
            }

            override fun onBannerShown(bannerAdView: BannerView) = Unit
            override fun onBannerClick(bannerAdView: BannerView) = Unit

            override fun onBannerFailedToLoad(bannerAdView: BannerView, errorInfo: BannerErrorInfo) {
                Log.e(TAG, "Banner failed: ${errorInfo.errorMessage}")
            }

            override fun onBannerLeftApplication(bannerView: BannerView) = Unit
        })
        banner.load()
        bannerView = banner
        return banner
    }

    fun destroy() {
        startupFinished = null
        startupActivity = null
        bannerView?.destroy()
        bannerView = null
    }
}
