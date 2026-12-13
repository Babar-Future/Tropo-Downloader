package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RewardedAdManager(context: Context) {

    private val appContext = context.applicationContext
    private val adUnitId: String = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID
        .trim()
        .ifBlank { appContext.getString(R.string.admob_rewarded_video_ad_unit_id) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initialized = AtomicBoolean(false)

    private var rewardedAd: RewardedAd? = null
    private var isCurrentlyLoading = false
    private var pendingLoadWaiter: ((RewardedAd?) -> Unit)? = null
    private var pendingTimeoutJob: Job? = null

    private val _isAdReady = MutableStateFlow(false)
    val isAdReady: StateFlow<Boolean> = _isAdReady.asStateFlow()

    private val _isPreparingAd = MutableStateFlow(false)
    val isPreparingAd: StateFlow<Boolean> = _isPreparingAd.asStateFlow()

    private val _adProgressLabel = MutableStateFlow<String?>(null)
    val adProgressLabel: StateFlow<String?> = _adProgressLabel.asStateFlow()

    fun initializeAndPreload() {
        if (initialized.compareAndSet(false, true)) {
            scope.launch {
                runCatching {
                    MobileAds.initialize(appContext) {
                        scope.launch(Dispatchers.Main) {
                            preloadAd()
                        }
                    }
                }.onFailure { err ->
                    Log.w(TAG, "MobileAds initialization failed gracefully", err)
                }
            }
        } else if (rewardedAd == null) {
            preloadAd()
        }
    }

    fun preloadAd() {
        if (rewardedAd != null || isCurrentlyLoading) return
        isCurrentlyLoading = true

        try {
            RewardedAd.load(
                appContext,
                adUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        isCurrentlyLoading = false
                        pendingTimeoutJob?.cancel()
                        pendingTimeoutJob = null
                        val waiter = pendingLoadWaiter
                        pendingLoadWaiter = null
                        if (waiter != null) {
                            waiter(ad)
                        } else {
                            rewardedAd = ad
                            _isAdReady.value = true
                        }
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        isCurrentlyLoading = false
                        pendingTimeoutJob?.cancel()
                        pendingTimeoutJob = null
                        rewardedAd = null
                        _isAdReady.value = false
                        Log.w(TAG, "Rewarded ad load failed: ${loadAdError.message}")
                        val waiter = pendingLoadWaiter
                        pendingLoadWaiter = null
                        waiter?.invoke(null)
                    }
                }
            )
        } catch (t: Throwable) {
            isCurrentlyLoading = false
            pendingTimeoutJob?.cancel()
            pendingTimeoutJob = null
            Log.w(TAG, "RewardedAd.load threw exception", t)
            val waiter = pendingLoadWaiter
            pendingLoadWaiter = null
            waiter?.invoke(null)
        }
    }

    fun showVideoAdsBeforeDownload(
        activity: Activity,
        requiredAdCount: Int,
        onAllAdsCompleted: () -> Unit,
        onAdDismissedEarly: (completedCount: Int, requiredCount: Int) -> Unit,
        onAdUnavailableFallback: () -> Unit
    ) {
        val targetCount = requiredAdCount.coerceAtLeast(1)
        if (_isPreparingAd.value) return

        runNextAdStep(
            activity = activity,
            completedCount = 0,
            requiredCount = targetCount,
            onAllAdsCompleted = onAllAdsCompleted,
            onAdDismissedEarly = onAdDismissedEarly,
            onAdUnavailableFallback = onAdUnavailableFallback
        )
    }

    private fun runNextAdStep(
        activity: Activity,
        completedCount: Int,
        requiredCount: Int,
        onAllAdsCompleted: () -> Unit,
        onAdDismissedEarly: (completedCount: Int, requiredCount: Int) -> Unit,
        onAdUnavailableFallback: () -> Unit
    ) {
        if (completedCount >= requiredCount) {
            _isPreparingAd.value = false
            _adProgressLabel.value = null
            onAllAdsCompleted()
            return
        }

        if (activity.isFinishing || activity.isDestroyed) {
            _isPreparingAd.value = false
            _adProgressLabel.value = null
            onAdUnavailableFallback()
            return
        }

        val readyAd = rewardedAd
        if (readyAd != null) {
            rewardedAd = null
            _isAdReady.value = false
            _isPreparingAd.value = false
            _adProgressLabel.value = null
            presentSingleAd(
                activity = activity,
                ad = readyAd,
                completedCount = completedCount,
                requiredCount = requiredCount,
                onAllAdsCompleted = onAllAdsCompleted,
                onAdDismissedEarly = onAdDismissedEarly,
                onAdUnavailableFallback = onAdUnavailableFallback
            )
            return
        }

        _isPreparingAd.value = true
        _adProgressLabel.value = if (requiredCount > 1) {
            "Loading Video Ad ${completedCount + 1} of $requiredCount…"
        } else {
            "Loading Video Ad…"
        }

        pendingLoadWaiter = { loadedAd ->
            pendingTimeoutJob?.cancel()
            pendingTimeoutJob = null
            _isPreparingAd.value = false
            _adProgressLabel.value = null
            if (loadedAd != null && !activity.isFinishing && !activity.isDestroyed) {
                presentSingleAd(
                    activity = activity,
                    ad = loadedAd,
                    completedCount = completedCount,
                    requiredCount = requiredCount,
                    onAllAdsCompleted = onAllAdsCompleted,
                    onAdDismissedEarly = onAdDismissedEarly,
                    onAdUnavailableFallback = onAdUnavailableFallback
                )
            } else {
                onAdUnavailableFallback()
            }
        }

        pendingTimeoutJob?.cancel()
        pendingTimeoutJob = scope.launch(Dispatchers.Main) {
            delay(AD_LOAD_TIMEOUT_MS)
            val waiter = pendingLoadWaiter
            if (waiter != null) {
                pendingLoadWaiter = null
                waiter(null)
            }
        }

        if (!isCurrentlyLoading) {
            preloadAd()
        }
    }

    private fun presentSingleAd(
        activity: Activity,
        ad: RewardedAd,
        completedCount: Int,
        requiredCount: Int,
        onAllAdsCompleted: () -> Unit,
        onAdDismissedEarly: (completedCount: Int, requiredCount: Int) -> Unit,
        onAdUnavailableFallback: () -> Unit
    ) {
        var rewardEarned = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                preloadAd()
            }

            override fun onAdDismissedFullScreenContent() {
                if (rewardEarned) {
                    runNextAdStep(
                        activity = activity,
                        completedCount = completedCount + 1,
                        requiredCount = requiredCount,
                        onAllAdsCompleted = onAllAdsCompleted,
                        onAdDismissedEarly = onAdDismissedEarly,
                        onAdUnavailableFallback = onAdUnavailableFallback
                    )
                } else {
                    preloadAd()
                    onAdDismissedEarly(completedCount, requiredCount)
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Rewarded ad failed to show: ${adError.message}")
                preloadAd()
                onAdUnavailableFallback()
            }
        }

        try {
            ad.show(activity) { _ ->
                rewardEarned = true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "ad.show failed", t)
            preloadAd()
            onAdUnavailableFallback()
        }
    }

    companion object {
        private const val TAG = "RewardedAdManager"
        private const val AD_LOAD_TIMEOUT_MS = 6000L
    }
}
