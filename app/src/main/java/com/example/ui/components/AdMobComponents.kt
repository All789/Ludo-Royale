package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.TabletopMidnight
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

private const val TAG = "LudoAds"
private const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
private const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

object AdMobIds {
    fun bannerUnitId(context: Context): String =
        if (BuildConfig.DEBUG) TEST_BANNER_UNIT_ID else context.getString(R.string.admob_banner_id)

    fun interstitialUnitId(context: Context): String =
        if (BuildConfig.DEBUG) TEST_INTERSTITIAL_UNIT_ID else context.getString(R.string.admob_interstitial_id)
}

tailrec fun Context?.findActivityForAd(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityForAd()
    else -> null
}

@Composable
fun AdMobBannerBar(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var adLoadFailed by remember { mutableStateOf(false) }

    if (adLoadFailed) return

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .background(TabletopMidnight)
            .navigationBarsPadding()
            .testTag("admob_banner_container")
    ) {
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            val adWidthDp = maxWidth.value.toInt().coerceIn(300, 728)
            val adUnitId = remember(context) { AdMobIds.bannerUnitId(context) }
            val adView = remember(context, adUnitId, adWidthDp) {
                runCatching {
                    val adSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp)
                    AdView(context).apply {
                        setAdSize(adSize)
                        this.adUnitId = adUnitId
                        adListener = object : AdListener() {
                            override fun onAdLoaded() {
                                adLoadFailed = false
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                Log.w(TAG, "Banner failed to load (${error.code}): ${error.message}")
                                adLoadFailed = true
                            }
                        }
                        loadAd(AdRequest.Builder().build())
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Banner initialization failed: ${err.message}")
                    adLoadFailed = true
                }.getOrNull()
            }

            if (adView != null) {
                DisposableEffect(lifecycleOwner, adView) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> runCatching { adView.resume() }
                            Lifecycle.Event.ON_PAUSE -> runCatching { adView.pause() }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        runCatching { adView.destroy() }
                    }
                }

                AndroidView(
                    factory = { adView },
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                )
            }
        }
    }
}

@Composable
fun AdMobExitDialogAd(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var adLoadFailed by remember { mutableStateOf(false) }

    if (adLoadFailed) return

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .testTag("exit_dialog_ad_container")
    ) {
        val innerWidthDp = (maxWidth.value.toInt() - 16).coerceAtLeast(240)
        val adSize = remember(context, innerWidthDp) {
            if (innerWidthDp >= 304) {
                AdSize.MEDIUM_RECTANGLE
            } else {
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, innerWidthDp)
            }
        }
        val adUnitId = remember(context) { AdMobIds.bannerUnitId(context) }
        val adView = remember(context, adUnitId, adSize) {
            runCatching {
                AdView(context).apply {
                    setAdSize(adSize)
                    this.adUnitId = adUnitId
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            adLoadFailed = false
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            Log.w(TAG, "Exit dialog ad failed to load (${error.code}): ${error.message}")
                            adLoadFailed = true
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            }.onFailure { err ->
                Log.w(TAG, "Exit dialog ad init failed: ${err.message}")
                adLoadFailed = true
            }.getOrNull()
        }

        if (adView != null) {
            DisposableEffect(lifecycleOwner, adView) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> runCatching { adView.resume() }
                        Lifecycle.Event.ON_PAUSE -> runCatching { adView.pause() }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    runCatching { adView.destroy() }
                }
            }

            Surface(
                color = TabletopMidnight.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.exit_dialog_ad_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AndroidView(
                            factory = { adView },
                            modifier = Modifier.wrapContentHeight()
                        )
                    }
                }
            }
        }
    }
}

object InterstitialAdController {
    private const val MIN_COOLDOWN_MS = 60_000L

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var lastShownElapsedMs = 0L

    fun preload(context: Context) {
        val appContext = context.applicationContext
        if (interstitialAd != null || isLoading) return
        isLoading = true

        val adRequest = AdRequest.Builder().build()
        val unitId = AdMobIds.interstitialUnitId(appContext)
        InterstitialAd.load(
            appContext,
            unitId,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Interstitial failed to load (${error.code}): ${error.message}")
                    interstitialAd = null
                    isLoading = false
                }
            }
        )
    }

    fun showIfReady(
        activity: Activity?,
        onContinue: () -> Unit
    ) {
        val ad = interstitialAd
        val now = SystemClock.elapsedRealtime()
        val cooldownReady = lastShownElapsedMs == 0L || (now - lastShownElapsedMs) >= MIN_COOLDOWN_MS

        if (activity == null || activity.isFinishing || activity.isDestroyed || ad == null || !cooldownReady) {
            if (activity != null && !activity.isFinishing && !activity.isDestroyed && ad == null) {
                preload(activity)
            }
            onContinue()
            return
        }

        var continued = false
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        fun finishOnce() {
            if (!continued) {
                continued = true
                if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                    onContinue()
                } else {
                    mainHandler.post { onContinue() }
                }
            }
        }

        val appContext = activity.applicationContext
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                lastShownElapsedMs = SystemClock.elapsedRealtime()
                preload(appContext)
                finishOnce()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${adError.message}")
                interstitialAd = null
                preload(appContext)
                finishOnce()
            }
        }

        try {
            interstitialAd = null
            lastShownElapsedMs = now
            ad.show(activity)
        } catch (t: Throwable) {
            Log.w(TAG, "Exception showing interstitial: ${t.message}")
            interstitialAd = null
            preload(appContext)
            finishOnce()
        }
    }
}
