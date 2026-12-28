package com.tomatotimer.app.ui

import android.app.Activity
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.tomatotimer.app.BuildConfig
import kotlin.concurrent.thread

/** 진짜 배너 광고 단위 ID (AdMob → 도마도로 → 광고 단위). 출시용(release) 빌드에서만 써요. */
private const val AD_UNIT_REAL = "ca-app-pub-2486517051650098/3599381229"

/** 구글 테스트 배너 ID. ▶로 실행할 때 써서, 내 광고를 내가 누르는 사고를 막아요. */
private const val AD_UNIT_TEST = "ca-app-pub-3940256099942544/9214589741"

/** 배너 칸만 만들어요. 광고는 [startBanner]를 부를 때 처음 불러와요. */
@Suppress("DEPRECATION")
fun createBanner(activity: Activity): AdView {
    val width = activity.resources.configuration.smallestScreenWidthDp.coerceAtLeast(320)
    return AdView(activity).apply {
        adUnitId = if (BuildConfig.DEBUG) AD_UNIT_TEST else AD_UNIT_REAL
        setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, width))
    }
}

/** 광고 준비를 뒤에서 하고, 끝나면 불러와요. 화면은 기다리지 않아요. */
fun startBanner(activity: Activity, ad: AdView) {
    thread {
        MobileAds.initialize(activity) {
            activity.runOnUiThread { if (!activity.isDestroyed) ad.loadAd(AdRequest.Builder().build()) }
        }
    }
}

/**
 * 위: 앱 화면 / 아래: 배너. 광고가 늦게 떠도 화면이 들썩이지 않게 자리를 먼저 잡아 둬요.
 * 타이머 화면에서는 show = false: 작은 폰에서 토마토가 작아지고 집중에도 방해돼서 광고를 빼요.
 */
@Composable
fun WithBottomBanner(show: Boolean, height: Dp, banner: @Composable () -> Unit, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.sheet)) {
        // 내비게이션 바 여백은 맨 아래 광고 칸이 챙기니, 위쪽 화면에서는 빼요.
        Box(if (show) Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars) else Modifier.weight(1f)) { content() }
        if (show) Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                // 하단 탭을 누르려다 광고를 누르지 않게 띄워요.
                .padding(top = 8.dp)
                .height(height),
            contentAlignment = Alignment.Center,
        ) { banner() }
    }
}

@Composable
fun AdBanner(ad: AdView) = AndroidView(factory = {
    // 작은 창(PIP)에 다녀오면 같은 배너를 다시 붙여요.
    (ad.parent as? ViewGroup)?.removeView(ad)
    ad
})
