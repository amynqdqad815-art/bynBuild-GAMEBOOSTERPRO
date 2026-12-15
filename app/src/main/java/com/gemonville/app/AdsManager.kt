package com.gemonville.app

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.ViewGroup
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

/**
 * Unity Ads — App: Gémonville | Platform: Android
 * COPPA = No (التطبيق غير موجه للأطفال)
 * Organization Core ID: 11270696668839
 */
object AdsManager {

    private const val TAG = "AdsManager"

    // ===== بيانات Unity Dashboard =====
    const val GAME_ID = "800532520"
    const val REWARDED_ID = "BP_Rewarded_Android"
    const val INTERSTITIAL_ID = "BP_Interstitial_Android"
    const val BANNER_ID = "BP_Banner_Android"

    // اجعلها false قبل النشر الرسمي
    const val TEST_MODE = false

    // مدة بقاء التسريع مفتوحاً بعد مشاهدة إعلان المكافأة (بالدقائق)
    const val UNLOCK_MINUTES = 10

    @Volatile var isInitialized = false
        private set

    private var rewardedLoaded = false
    private var interstitialLoaded = false
    private var bannerView: BannerView? = null

    // ===== 1) التهيئة =====
    fun initialize(
        context: Context,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (isInitialized) {
            onSuccess()
            return
        }
        UnityAds.initialize(
            context.applicationContext, GAME_ID, TEST_MODE,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {
                    Log.d(TAG, "Unity Ads initialized")
                    isInitialized = true
                    onSuccess()
                }

                override fun onInitializationFailed(
                    error: UnityAds.UnityAdsInitializationError?, message: String?
                ) {
                    Log.e(TAG, "Init failed: $error - $message")
                    onError("$error: $message")
                }
            })
    }

    // ===== 2) Rewarded =====
    fun loadRewarded(onLoaded: () -> Unit = {}, onError: (String) -> Unit = {}) {
        UnityAds.load(REWARDED_ID, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String?) {
                rewardedLoaded = true
                onLoaded()
            }

            override fun onUnityAdsFailedToLoad(
                placementId: String?, error: UnityAds.UnityAdsLoadError?, message: String?
            ) {
                rewardedLoaded = false
                onError("$error: $message")
            }
        })
    }

    fun showRewarded(
        activity: Activity,
        onReward: () -> Unit,
        onClose: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (!rewardedLoaded) {
            onError("Rewarded غير جاهز بعد")
            loadRewarded()
            return
        }
        rewardedLoaded = false
        UnityAds.show(activity, REWARDED_ID, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(
                placementId: String?, error: UnityAds.UnityAdsShowError?, message: String?
            ) {
                onError("$error: $message")
                loadRewarded()
            }

            override fun onUnityAdsShowStart(placementId: String?) {}
            override fun onUnityAdsShowClick(placementId: String?) {}

            override fun onUnityAdsShowComplete(
                placementId: String?, state: UnityAds.UnityAdsShowCompletionState?
            ) {
                if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) onReward()
                onClose()
                loadRewarded()
            }
        })
    }

    // ===== 3) Interstitial =====
    fun loadInterstitial(onLoaded: () -> Unit = {}, onError: (String) -> Unit = {}) {
        UnityAds.load(INTERSTITIAL_ID, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String?) {
                interstitialLoaded = true
                onLoaded()
            }

            override fun onUnityAdsFailedToLoad(
                placementId: String?, error: UnityAds.UnityAdsLoadError?, message: String?
            ) {
                interstitialLoaded = false
                onError("$error: $message")
            }
        })
    }

    fun showInterstitial(
        activity: Activity,
        onClose: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (!interstitialLoaded) {
            onError("Interstitial غير جاهز بعد")
            loadInterstitial()
            onClose()
            return
        }
        interstitialLoaded = false
        UnityAds.show(activity, INTERSTITIAL_ID, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(
                placementId: String?, error: UnityAds.UnityAdsShowError?, message: String?
            ) {
                onError("$error: $message")
                loadInterstitial()
                onClose()
            }

            override fun onUnityAdsShowStart(placementId: String?) {}
            override fun onUnityAdsShowClick(placementId: String?) {}

            override fun onUnityAdsShowComplete(
                placementId: String?, state: UnityAds.UnityAdsShowCompletionState?
            ) {
                onClose()
                loadInterstitial()
            }
        })
    }

    // ===== 4) Banner =====
    fun showBanner(
        activity: Activity,
        container: ViewGroup,
        onError: (String) -> Unit = {}
    ) {
        destroyBanner()
        val banner = BannerView(activity, BANNER_ID, UnityBannerSize(320, 50))
        banner.listener = object : BannerView.Listener() {
            override fun onBannerLoaded(bannerAdView: BannerView?) {
                Log.d(TAG, "Banner loaded")
            }

            override fun onBannerFailedToLoad(bannerAdView: BannerView?, errorInfo: BannerErrorInfo?) {
                onError("Banner: ${errorInfo?.errorMessage}")
            }

            override fun onBannerClick(bannerAdView: BannerView?) {}
            override fun onBannerLeftApplication(bannerAdView: BannerView?) {}
        }
        container.removeAllViews()
        container.addView(banner)
        banner.load()
        bannerView = banner
    }

    fun destroyBanner() {
        bannerView?.destroy()
        bannerView = null
    }
}
