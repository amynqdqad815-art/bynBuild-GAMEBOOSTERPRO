package com.gameboosterpro.app;

import android.app.ActivityManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Debug;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private TextView deviceInfo, ramUsed, ramFree, gamesCount, boostReport, statusText, adStatus;
    private LinearLayout gamesContainer;
    private FrameLayout bannerContainer;
    private UnityAdsManager adsManager;
    private final List<ApplicationInfo> games = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        deviceInfo = findViewById(R.id.deviceInfo);
        ramUsed = findViewById(R.id.ramUsed);
        ramFree = findViewById(R.id.ramFree);
        gamesCount = findViewById(R.id.gamesCount);
        boostReport = findViewById(R.id.boostReport);
        statusText = findViewById(R.id.statusText);
        adStatus = findViewById(R.id.adStatus);
        gamesContainer = findViewById(R.id.gamesContainer);
        bannerContainer = findViewById(R.id.bannerContainer);

        deviceInfo.setText(Build.MANUFACTURER + " " + Build.MODEL + " • Android " + Build.VERSION.RELEASE);
        refreshMemory();
        loadLaunchableApps();

        findViewById(R.id.boostButton).setOnClickListener(v -> runSafeBoost());
        findViewById(R.id.rewardedButton).setOnClickListener(v ->
                adsManager.showRewarded(this, () -> Toast.makeText(this, "اكتملت مشاهدة الإعلان", Toast.LENGTH_SHORT).show()));
        findViewById(R.id.interstitialButton).setOnClickListener(v -> adsManager.showInterstitial(this));

        adsManager = new UnityAdsManager(this, new UnityAdsManager.StatusCallback() {
            @Override public void onStatus(String message) {
                runOnUiThread(() -> {
                    adStatus.setText("الإعلانات: " + message);
                    if (message.contains("تم الاتصال بنجاح") && bannerContainer.getChildCount() == 0) {
                        com.unity3d.services.banners.BannerView banner = adsManager.createBanner(MainActivity.this);
                        if (banner != null) bannerContainer.addView(banner);
                    }
                });
            }
        });
        adsManager.initialize();
    }

    private void refreshMemory() {
        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(info);
        long total = info.totalMem;
        long available = info.availMem;
        long used = total - available;
        ramUsed.setText(Formatter.formatShortFileSize(this, used));
        ramFree.setText(Formatter.formatShortFileSize(this, available));
    }

    private void loadLaunchableApps() {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN, null);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ApplicationInfo> all = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        for (ApplicationInfo app : all) {
            if (pm.getLaunchIntentForPackage(app.packageName) != null &&
                    !app.packageName.equals(getPackageName())) {
                games.add(app);
            }
        }
        Collections.sort(games, Comparator.comparing(a -> pm.getApplicationLabel(a).toString().toLowerCase()));
        gamesCount.setText("التطبيقات القابلة للتشغيل: " + games.size());
        for (ApplicationInfo app : games) {
            String label = pm.getApplicationLabel(app).toString();
            MaterialButton row = new MaterialButton(this);
            row.setText("▶  " + label);
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setOnClickListener(v -> {
                Intent launch = pm.getLaunchIntentForPackage(app.packageName);
                if (launch != null) startActivity(launch);
            });
            gamesContainer.addView(row);
        }
    }

    private void runSafeBoost() {
        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo beforeInfo = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(beforeInfo);
        long before = beforeInfo.availMem;

        // This app can only trim its own process. Android does not allow ordinary apps
        // to kill other apps' processes or promise system-wide RAM recovery.
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        Runtime.getRuntime().gc();
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT);

        ActivityManager.MemoryInfo afterInfo = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(afterInfo);
        long after = afterInfo.availMem;
        long delta = after - before;

        refreshMemory();
        statusText.setText("الحالة: اكتملت عملية التحسين الآمن");
        boostReport.setText("قبل: " + Formatter.formatShortFileSize(this, before) +
                " متاحة\nبعد: " + Formatter.formatShortFileSize(this, after) +
                " متاحة\nالتغير المرصود: " + (delta >= 0 ? "+" : "") +
                Formatter.formatShortFileSize(this, Math.abs(delta)) +
                "\nملاحظة: هذا تغير في ذاكرة النظام المرصود، وليس ضماناً أن التطبيق حرر هذه الكمية.");
    }

    @Override protected void onDestroy() {
        if (adsManager != null) adsManager.destroy();
        super.onDestroy();
    }
}
