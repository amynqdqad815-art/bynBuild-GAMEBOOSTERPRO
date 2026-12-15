package com.gameboosterpro.app;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.unity3d.ads.IUnityAdsInitializationListener;
import com.unity3d.ads.IUnityAdsLoadListener;
import com.unity3d.ads.IUnityAdsShowListener;
import com.unity3d.ads.UnityAds;
import com.unity3d.ads.UnityAdsShowOptions;
import com.unity3d.ads.UnityAdsLoadOptions;
import com.unity3d.services.banners.BannerErrorInfo;
import com.unity3d.services.banners.BannerView;
import com.unity3d.services.banners.UnityBannerSize;

public class UnityAdsManager {
    private static final String TAG = "UnityAdsManager";
    private static final String GAME_ID = "800532520";
    private static final boolean TEST_MODE = true;

    private static final String REWARDED = "BP_Rewarded_Android";
    private static final String INTERSTITIAL = "BP_Interstitial_Android";
    private static final String BANNER = "BP_Banner_Android";

    private final Context appContext;
    private final StatusCallback callback;
    private boolean initialized = false;
    private BannerView bannerView;

    public interface StatusCallback { void onStatus(String message); }

    public UnityAdsManager(Context context, StatusCallback callback) {
        this.appContext = context.getApplicationContext();
        this.callback = callback;
    }

    public void initialize() {
        UnityAds.initialize(appContext, GAME_ID, TEST_MODE, new IUnityAdsInitializationListener() {
            @Override public void onInitializationComplete() {
                initialized = true;
                callback.onStatus("تم الاتصال بنجاح (وضع الاختبار)");
                loadInterstitial();
                loadRewarded();
            }
            @Override public void onInitializationFailed(UnityAds.UnityAdsInitializationError error, String message) {
                callback.onStatus("فشل التهيئة: " + message);
                Log.e(TAG, "Initialization failed: " + error + " " + message);
            }
        });
    }

    private void loadInterstitial() {
        UnityAds.load(INTERSTITIAL, new IUnityAdsLoadListener() {
            @Override public void onUnityAdsAdLoaded(String placementId) {
                Log.d(TAG, "Interstitial loaded");
            }
            @Override public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {
                Log.e(TAG, "Interstitial load failed: " + message);
            }
        });
    }

    private void loadRewarded() {
        UnityAds.load(REWARDED, new IUnityAdsLoadListener() {
            @Override public void onUnityAdsAdLoaded(String placementId) { Log.d(TAG, "Rewarded loaded"); }
            @Override public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {
                Log.e(TAG, "Rewarded load failed: " + message);
            }
        });
    }

    public void showInterstitial(Activity activity) {
        if (!initialized || UnityAds.getPlacementState(INTERSTITIAL) != UnityAds.PlacementState.READY) {
            callback.onStatus("الإعلان البيني غير جاهز حالياً");
            loadInterstitial();
            return;
        }
        UnityAds.show(activity, INTERSTITIAL, new UnityAdsShowOptions(), new IUnityAdsShowListener() {
            @Override public void onUnityAdsShowFailure(String placementId, UnityAds.UnityAdsShowError error, String message) {
                callback.onStatus("تعذر عرض الإعلان");
                loadInterstitial();
            }
            @Override public void onUnityAdsShowStart(String placementId) { callback.onStatus("الإعلان يعمل"); }
            @Override public void onUnityAdsShowClick(String placementId) { }
            @Override public void onUnityAdsShowComplete(String placementId, UnityAds.UnityAdsShowCompletionState state) {
                callback.onStatus("انتهى الإعلان");
                loadInterstitial();
            }
        });
    }

    public void showRewarded(Activity activity, Runnable onReward) {
        if (!initialized || UnityAds.getPlacementState(REWARDED) != UnityAds.PlacementState.READY) {
            callback.onStatus("إعلان المكافأة غير جاهز حالياً");
            loadRewarded();
            return;
        }
        UnityAds.show(activity, REWARDED, new UnityAdsShowOptions(), new IUnityAdsShowListener() {
            @Override public void onUnityAdsShowFailure(String placementId, UnityAds.UnityAdsShowError error, String message) {
                callback.onStatus("تعذر عرض إعلان المكافأة");
                loadRewarded();
            }
            @Override public void onUnityAdsShowStart(String placementId) { callback.onStatus("إعلان المكافأة يعمل"); }
            @Override public void onUnityAdsShowClick(String placementId) { }
            @Override public void onUnityAdsShowComplete(String placementId, UnityAds.UnityAdsShowCompletionState state) {
                if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED && onReward != null) onReward.run();
                callback.onStatus(state == UnityAds.UnityAdsShowCompletionState.COMPLETED ? "تم إكمال المكافأة" : "لم تكتمل المشاهدة");
                loadRewarded();
            }
        });
    }

    // Call this after initialization and attach the returned view to your layout.
    public BannerView createBanner(Activity activity) {
        if (!initialized) return null;
        bannerView = new BannerView(activity, BANNER, new UnityBannerSize(320, 50));
        bannerView.setListener(new IListener() {
            @Override public void onBannerLoaded(BannerView view) { callback.onStatus("تم تحميل Banner"); }
            @Override public void onBannerClick(BannerView view) { }
            @Override public void onBannerFailedToLoad(BannerView view, BannerErrorInfo errorInfo) {
                Log.e(TAG, "Banner failed: " + errorInfo.errorMessage);
            }
            @Override public void onBannerLeftApplication(BannerView view) { }
            @Override public void onBannerShown(BannerView view) { }
        });
        bannerView.load();
        return bannerView;
    }

    public void destroy() {
        if (bannerView != null) {
            bannerView.destroy();
            bannerView = null;
        }
    }
}
