package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.delay

private const val TAG = "LudoAds"
private const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
private const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
private const val MAX_BANNER_RETRIES = 3

object AdMobIds {
    fun bannerUnitId(context: Context): String =
        if (BuildConfig.DEBUG) TEST_BANNER_UNIT_ID else context.getString(R.string.admob_banner_id)

    fun interstitialUnitId(context: Context): String =
        if (BuildConfig.DEBUG) TEST_INTERSTITIAL_UNIT_ID else context.getString(R.string.admob_interstitial_id)
}

object AdMobInitManager {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var initStarted = false

    @Volatile
    var isInitialized: Boolean = false
        private set

    fun initialize(context: Context, onReady: () -> Unit = {}) {
        if (isInitialized) {
            runOnMain(onReady)
            return
        }
        val appContext = context.applicationContext
        if (initStarted) {
            mainHandler.postDelayed({
                if (isInitialized) onReady()
            }, 600L)
            return
        }
        initStarted = true

        // Fallback so UI never stays stuck waiting on a slow/offline adapter callback
        val fallbackRunnable = Runnable {
            if (!isInitialized) {
                isInitialized = true
                Log.w(TAG, "MobileAds init timeout fallback triggered")
                onReady()
            }
        }
        mainHandler.postDelayed(fallbackRunnable, 4000L)

        runOnMain {
            runCatching {
                MobileAds.initialize(appContext) { status ->
                    mainHandler.removeCallbacks(fallbackRunnable)
                    mainHandler.post {
                        isInitialized = true
                        Log.d(TAG, "MobileAds initialized: ${status.adapterStatusMap.keys}")
                        onReady()
                    }
                }
            }.onFailure { err ->
                mainHandler.removeCallbacks(fallbackRunnable)
                Log.w(TAG, "MobileAds.initialize failed: ${err.message}")
                isInitialized = true
                onReady()
            }
        }
    }

    internal fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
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
    val density = LocalDensity.current
    val adContext = remember(context) { context.findActivityForAd() ?: context }
    val lifecycleOwner = LocalLifecycleOwner.current
    var sdkReady by remember { mutableStateOf(AdMobInitManager.isInitialized) }
    var adLoadFailed by remember { mutableStateOf(false) }
    var isAdLoaded by remember { mutableStateOf(false) }
    var retryAttempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(adContext) {
        if (!AdMobInitManager.isInitialized) {
            AdMobInitManager.initialize(adContext) {
                sdkReady = true
            }
        } else {
            sdkReady = true
        }
    }

    LaunchedEffect(adLoadFailed, retryAttempt) {
        if (adLoadFailed && retryAttempt < MAX_BANNER_RETRIES) {
            delay((retryAttempt + 1) * 15_000L)
            adLoadFailed = false
            retryAttempt += 1
        }
    }

    if (!sdkReady || adLoadFailed) return

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .background(TabletopMidnight)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
            )
            .testTag("admob_banner_container")
    ) {
        if (isAdLoaded) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        }
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = if (isAdLoaded) 8.dp else 0.dp,
                    bottom = if (isAdLoaded) 20.dp else 12.dp
                )
        ) {
            if (maxWidth.value < 1f) return@BoxWithConstraints

            val adWidthDp = maxWidth.value.toInt().coerceIn(300, 728)
            val adUnitId = remember(adContext) { AdMobIds.bannerUnitId(adContext) }
            val adSize = remember(adContext, adWidthDp) {
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(adContext, adWidthDp)
            }
            val bannerHeightPx = remember(adContext, adSize) {
                adSize.getHeightInPixels(adContext).coerceAtLeast(1)
            }
            val bannerHeightDp = remember(adSize, bannerHeightPx, density) {
                val fromPixels = with(density) { bannerHeightPx.toDp() }
                val minDp = adSize.height.coerceAtLeast(50).dp
                if (fromPixels > minDp) fromPixels else minDp
            }

            val adView = remember(adContext, adUnitId, adSize, retryAttempt) {
                runCatching {
                    AdView(adContext).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            bannerHeightPx
                        )
                        setAdSize(adSize)
                        this.adUnitId = adUnitId
                        adListener = object : AdListener() {
                            override fun onAdLoaded() {
                                Log.d(TAG, "Banner loaded successfully ($adUnitId)")
                                adLoadFailed = false
                                isAdLoaded = true
                                retryAttempt = 0
                                requestLayout()
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                Log.w(
                                    TAG,
                                    "Banner failed to load (code=${error.code}, domain=${error.domain}): ${error.message}"
                                )
                                isAdLoaded = false
                                adLoadFailed = true
                            }
                        }
                        loadAd(AdRequest.Builder().build())
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Banner initialization failed: ${err.message}")
                    isAdLoaded = false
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

                // Key on adView so Compose replaces the AndroidView whenever width/retry creates a new instance.
                // Keep real adaptive banner height while loading so AdMob/WebView completes layout and viewability checks.
                key(adView) {
                    AndroidView(
                        factory = { adView },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bannerHeightDp)
                    )
                }
            }
        }
    }
}

@Composable
fun AdMobExitDialogAd(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val adContext = remember(context) { context.findActivityForAd() ?: context }
    val lifecycleOwner = LocalLifecycleOwner.current
    var sdkReady by remember { mutableStateOf(AdMobInitManager.isInitialized) }
    var adLoadFailed by remember { mutableStateOf(false) }
    var isAdLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(adContext) {
        if (!AdMobInitManager.isInitialized) {
            AdMobInitManager.initialize(adContext) {
                sdkReady = true
            }
        } else {
            sdkReady = true
        }
    }

    if (!sdkReady || adLoadFailed) return

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .testTag("exit_dialog_ad_container")
    ) {
        if (maxWidth.value < 1f) return@BoxWithConstraints

        val innerWidthDp = (maxWidth.value.toInt() - 16).coerceAtLeast(240)
        val adSize = remember(adContext, innerWidthDp) {
            if (innerWidthDp >= 304) {
                AdSize.MEDIUM_RECTANGLE
            } else {
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(adContext, innerWidthDp)
            }
        }
        val adUnitId = remember(adContext) { AdMobIds.bannerUnitId(adContext) }
        val adHeightPx = remember(adContext, adSize) {
            adSize.getHeightInPixels(adContext).coerceAtLeast(1)
        }
        val adHeightDp = remember(adSize, adHeightPx, density) {
            val fromPixels = with(density) { adHeightPx.toDp() }
            val minDp = adSize.height.coerceAtLeast(50).dp
            if (fromPixels > minDp) fromPixels else minDp
        }
        val adWidthPx = remember(adContext, adSize) {
            adSize.getWidthInPixels(adContext).coerceAtLeast(1)
        }
        val adView = remember(adContext, adUnitId, adSize) {
            runCatching {
                AdView(adContext).apply {
                    layoutParams = ViewGroup.LayoutParams(adWidthPx, adHeightPx)
                    setAdSize(adSize)
                    this.adUnitId = adUnitId
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            Log.d(TAG, "Exit dialog ad loaded successfully")
                            adLoadFailed = false
                            isAdLoaded = true
                            requestLayout()
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            Log.w(
                                TAG,
                                "Exit dialog ad failed to load (code=${error.code}, domain=${error.domain}): ${error.message}"
                            )
                            isAdLoaded = false
                            adLoadFailed = true
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            }.onFailure { err ->
                Log.w(TAG, "Exit dialog ad init failed: ${err.message}")
                isAdLoaded = false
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
                color = TabletopMidnight.copy(alpha = if (isAdLoaded) 0.85f else 0f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isAdLoaded) {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                        } else {
                            Modifier
                        }
                    )
                    .clip(RoundedCornerShape(14.dp))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = if (isAdLoaded) 8.dp else 0.dp)
                ) {
                    if (isAdLoaded) {
                        Text(
                            text = stringResource(R.string.exit_dialog_ad_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.55f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        key(adView) {
                            AndroidView(
                                factory = { adView },
                                modifier = Modifier
                                    .width(adSize.width.coerceAtLeast(1).dp)
                                    .height(adHeightDp)
                            )
                        }
                    }
                }
            }
        }
    }
}

object InterstitialAdController {
    private const val MIN_COOLDOWN_MS = 60_000L
    private const val MIN_RETRY_DELAY_MS = 15_000L

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var lastShownElapsedMs = 0L
    private var lastFailedElapsedMs = 0L

    fun preload(context: Context) {
        val appContext = context.applicationContext
        AdMobInitManager.runOnMain {
            val now = SystemClock.elapsedRealtime()
            if (interstitialAd != null || isLoading) return@runOnMain
            if (lastFailedElapsedMs != 0L && (now - lastFailedElapsedMs) < MIN_RETRY_DELAY_MS) {
                return@runOnMain
            }
            isLoading = true

            val adRequest = AdRequest.Builder().build()
            val unitId = AdMobIds.interstitialUnitId(appContext)
            runCatching {
                InterstitialAd.load(
                    appContext,
                    unitId,
                    adRequest,
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            Log.d(TAG, "Interstitial loaded successfully ($unitId)")
                            interstitialAd = ad
                            isLoading = false
                            lastFailedElapsedMs = 0L
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            Log.w(
                                TAG,
                                "Interstitial failed to load (code=${error.code}, domain=${error.domain}): ${error.message}"
                            )
                            interstitialAd = null
                            isLoading = false
                            lastFailedElapsedMs = SystemClock.elapsedRealtime()
                        }
                    }
                )
            }.onFailure { err ->
                Log.w(TAG, "InterstitialAd.load threw: ${err.message}")
                interstitialAd = null
                isLoading = false
                lastFailedElapsedMs = SystemClock.elapsedRealtime()
            }
        }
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
        val mainHandler = Handler(Looper.getMainLooper())
        fun finishOnce() {
            if (!continued) {
                continued = true
                if (Looper.myLooper() == Looper.getMainLooper()) {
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
