package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

private val SAFE_VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")

private class PlayerBridge(
    private val mainHandler: Handler,
    private val onReady: () -> Unit,
    private val onStateChanged: (Int) -> Unit,
    private val onTimeUpdate: (Float, Float) -> Unit,
    private val onError: (Int) -> Unit
) {
    @JavascriptInterface
    fun notifyReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun notifyState(state: Int) {
        mainHandler.post { onStateChanged(state) }
    }

    @JavascriptInterface
    fun notifyTime(currentSec: Double, durationSec: Double) {
        mainHandler.post {
            onTimeUpdate(
                FormatUtils.sanitizeSeconds(currentSec),
                FormatUtils.sanitizeSeconds(durationSec)
            )
        }
    }

    @JavascriptInterface
    fun notifyError(code: Int) {
        mainHandler.post { onError(code) }
    }
}

/**
 * Fast-boot embed HTML that starts buffering the video iframe immediately at t=0
 * (skipping the extra iframe_api JS download round-trip) and communicates via
 * lightweight postMessage events with native Compose controls.
 */
private fun buildFastEmbedHtml(videoId: String, autoPlay: Boolean, loop: Boolean): String {
    val safeId = if (SAFE_VIDEO_ID.matches(videoId)) videoId else ""
    val autoVal = if (autoPlay) 1 else 0
    val loopVal = if (loop) 1 else 0
    val playlistParam = if (loop && safeId.isNotEmpty()) "&playlist=$safeId" else ""
    val embedSrc =
        "https://www.youtube-nocookie.com/embed/$safeId" +
            "?enablejsapi=1&autoplay=$autoVal&controls=0&rel=0&fs=0" +
            "&iv_load_policy=3&modestbranding=1&playsinline=1&disablekb=1" +
            "&cc_load_policy=0&loop=$loopVal$playlistParam" +
            "&origin=https://www.youtube-nocookie.com&widget_referrer=https://youtubems.app"

    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <link rel="preconnect" href="https://www.youtube-nocookie.com" crossorigin>
          <link rel="preconnect" href="https://www.googlevideo.com" crossorigin>
          <link rel="preconnect" href="https://i.ytimg.com" crossorigin>
          <link rel="dns-prefetch" href="https://www.youtube-nocookie.com">
          <link rel="dns-prefetch" href="https://www.googlevideo.com">
          <style>
            * { margin: 0; padding: 0; box-sizing: border-box; }
            html, body {
              width: 100%; height: 100%;
              background: #000000;
              overflow: hidden;
              user-select: none;
              -webkit-user-select: none;
            }
            #stage {
              position: relative;
              width: 100%;
              height: 100%;
              overflow: hidden;
              background: #000;
            }
            #player {
              position: absolute;
              top: 50%;
              left: 50%;
              width: 104%;
              height: 104%;
              transform: translate(-50%, -50%);
              border: 0;
              pointer-events: none;
            }
            #touch-shield {
              position: absolute;
              inset: 0;
              z-index: 10;
              background: transparent;
            }
          </style>
        </head>
        <body>
          <div id="stage">
            <iframe
              id="player"
              src="$embedSrc"
              allow="autoplay; encrypted-media; picture-in-picture"
              allowfullscreen="false"
              frameborder="0"
              referrerpolicy="strict-origin-when-cross-origin">
            </iframe>
            <div id="touch-shield"></div>
          </div>
          <script>
            var frame = document.getElementById('player');
            var readyAck = false;
            var lastDur = 0;
            var lastCur = 0;
            var TARGET = 'https://www.youtube-nocookie.com';

            function sendCmd(func, args) {
              if (!frame || !frame.contentWindow) return;
              frame.contentWindow.postMessage(JSON.stringify({
                event: 'command',
                func: func,
                args: args || []
              }), TARGET);
            }

            function subscribe() {
              if (readyAck || !frame || !frame.contentWindow) return;
              frame.contentWindow.postMessage(JSON.stringify({
                event: 'listening',
                id: 1,
                channel: 'widget'
              }), TARGET);
            }

            window.addEventListener('message', function(e) {
              if (!e.data || typeof e.data !== 'string') return;
              var data;
              try { data = JSON.parse(e.data); } catch (_) { return; }
              if (data.event === 'onReady') {
                readyAck = true;
                if (window.MsPlayer) MsPlayer.notifyReady();
                if ($autoVal === 1) sendCmd('playVideo');
              } else if (data.event === 'onError') {
                if (window.MsPlayer) MsPlayer.notifyError(data.info || 100);
              } else if (data.event === 'onStateChange') {
                if (!readyAck) {
                  readyAck = true;
                  if (window.MsPlayer) MsPlayer.notifyReady();
                }
                if (window.MsPlayer) MsPlayer.notifyState(data.info);
                if (data.info === 0 && $loopVal === 1) {
                  sendCmd('seekTo', [0, true]);
                  sendCmd('playVideo');
                }
              } else if (data.event === 'infoDelivery' && data.info) {
                var info = data.info;
                if (!readyAck) {
                  readyAck = true;
                  if (window.MsPlayer) MsPlayer.notifyReady();
                }
                if (typeof info.playerState === 'number' && window.MsPlayer) {
                  MsPlayer.notifyState(info.playerState);
                }
                if (typeof info.duration === 'number' && info.duration > 0) {
                  lastDur = info.duration;
                }
                if (typeof info.currentTime === 'number') {
                  lastCur = info.currentTime;
                }
                if ((typeof info.currentTime === 'number' || typeof info.duration === 'number') && window.MsPlayer) {
                  MsPlayer.notifyTime(lastCur, lastDur);
                }
              }
            });

            frame.addEventListener('load', function() {
              subscribe();
              var tries = 0;
              var iv = setInterval(function() {
                if (readyAck || tries > 25) { clearInterval(iv); return; }
                tries++;
                subscribe();
              }, 200);
            });

            // Start subscribing immediately in parallel
            setTimeout(subscribe, 80);

            function msPlay() { sendCmd('playVideo'); }
            function msPause() { sendCmd('pauseVideo'); }
            function msSeek(sec) { sendCmd('seekTo', [sec, true]); }
            function msMute(flag) { sendCmd(flag ? 'mute' : 'unMute'); }
            function msRate(rate) { sendCmd('setPlaybackRate', [rate]); }
          </script>
        </body>
        </html>
    """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SeamlessVideoPlayer(
    youtubeId: String,
    thumbnailUrl: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    loop: Boolean = false,
    isShortMode: Boolean = false,
    isFullscreen: Boolean = false,
    isActive: Boolean = true,
    onToggleFullscreen: () -> Unit = {},
    onTogglePlayCallback: ((Boolean) -> Unit)? = null
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember(youtubeId) { mutableStateOf<WebView?>(null) }
    var isReady by remember(youtubeId) { mutableStateOf(false) }
    var isPlaying by remember(youtubeId) { mutableStateOf(false) }
    var isBuffering by remember(youtubeId) { mutableStateOf(true) }
    var hasStartedOnce by remember(youtubeId) { mutableStateOf(false) }
    var hasError by remember(youtubeId) { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var currentSec by remember(youtubeId) { mutableFloatStateOf(0f) }
    var durationSec by remember(youtubeId) { mutableFloatStateOf(0f) }
    var controlsVisible by remember { mutableStateOf(false) }
    var shortTapIconVisible by remember { mutableStateOf(false) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var currentSpeed by remember { mutableFloatStateOf(1f) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragSec by remember { mutableFloatStateOf(0f) }

    fun sendJs(command: String) {
        webViewRef?.evaluateJavascript(command, null)
    }

    LaunchedEffect(isActive, isReady) {
        if (!isReady) return@LaunchedEffect
        if (isActive && autoPlay) {
            sendJs("msPlay();")
        } else if (!isActive) {
            sendJs("msPause();")
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isDraggingSlider, speedMenuOpen) {
        if (!isShortMode && controlsVisible && isPlaying && !isDraggingSlider && !speedMenuOpen) {
            delay(2800)
            controlsVisible = false
        }
    }

    LaunchedEffect(shortTapIconVisible) {
        if (shortTapIconVisible) {
            delay(650)
            shortTapIconVisible = false
        }
    }

    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(600)
            seekFeedbackText = null
        }
    }

    // Stop infinite spinner if a network glitch delays initial load
    LaunchedEffect(youtubeId, isActive) {
        if (isActive && isBuffering && !hasStartedOnce) {
            delay(10000)
            if (isBuffering && !hasStartedOnce) {
                isBuffering = false
                if (!isShortMode) controlsVisible = true
            }
        }
    }

    DisposableEffect(youtubeId, isActive, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    webViewRef?.evaluateJavascript("msPause();", null)
                    webViewRef?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isActive) {
                        webViewRef?.onResume()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewRef?.apply {
                stopLoading()
                onPause()
                loadUrl("about:blank")
                removeJavascriptInterface("MsPlayer")
                destroy()
            }
            webViewRef = null
        }
    }

    val safeIdValid = SAFE_VIDEO_ID.matches(youtubeId)

    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(isShortMode, isReady, isPlaying, currentSec, durationSec) {
                detectTapGestures(
                    onTap = {
                        if (isShortMode) {
                            if (isPlaying) {
                                sendJs("msPause();")
                                isPlaying = false
                                onTogglePlayCallback?.invoke(false)
                            } else {
                                sendJs("msPlay();")
                                isPlaying = true
                                hasStartedOnce = true
                                onTogglePlayCallback?.invoke(true)
                            }
                            shortTapIconVisible = true
                        } else {
                            controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (!isShortMode && isReady && durationSec > 0f) {
                            val forward = offset.x > size.width / 2f
                            val next = (currentSec + if (forward) 10f else -10f).coerceIn(0f, durationSec)
                            currentSec = next
                            sendJs("msSeek($next);")
                            seekFeedbackText = if (forward) "+১০ সেকেন্ড" else "-১০ সেকেন্ড"
                        }
                    }
                )
            }
    ) {
        if (safeIdValid && isActive) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            allowFileAccess = false
                            allowContentAccess = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                            userAgentString = "$userAgentString YoutubeMS/2.0"
                        }
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val host = request?.url?.host?.lowercase().orEmpty()
                                val allowed = host.endsWith("youtube-nocookie.com") ||
                                    host.endsWith("youtube.com") ||
                                    host.endsWith("googlevideo.com") ||
                                    host.endsWith("ytimg.com")
                                return !allowed
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                mainHandler.post {
                                    hasError = true
                                    isBuffering = false
                                    webViewRef = null
                                }
                                return true
                            }
                        }
                        val bridge = PlayerBridge(
                            mainHandler = mainHandler,
                            onReady = {
                                isReady = true
                                isBuffering = false
                                if (isMuted) sendJs("msMute(true);")
                                if (currentSpeed != 1f) sendJs("msRate($currentSpeed);")
                                if (autoPlay && isActive) sendJs("msPlay();")
                            },
                            onStateChanged = { state ->
                                when (state) {
                                    1 -> { // playing
                                        isPlaying = true
                                        hasStartedOnce = true
                                        isBuffering = false
                                        hasError = false
                                    }
                                    2 -> { // paused
                                        isPlaying = false
                                        isBuffering = false
                                    }
                                    3 -> { // buffering
                                        isBuffering = true
                                    }
                                    0 -> { // ended
                                        isPlaying = false
                                        isBuffering = false
                                        if (!loop) controlsVisible = true
                                    }
                                }
                            },
                            onTimeUpdate = { cur, dur ->
                                if (!isDraggingSlider) currentSec = cur
                                if (dur > 0f) durationSec = dur
                            },
                            onError = {
                                hasError = true
                                isBuffering = false
                            }
                        )
                        addJavascriptInterface(bridge, "MsPlayer")
                        loadDataWithBaseURL(
                            "https://www.youtube-nocookie.com",
                            buildFastEmbedHtml(youtubeId, autoPlay, loop),
                            "text/html",
                            "UTF-8",
                            null
                        )
                        webViewRef = this
                    }
                }
            )
        }

        // Smoothly fade out thumbnail the instant playback starts so there is zero flash.
        AnimatedVisibility(
            visible = !hasStartedOnce || !isActive || hasError,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = "ভিডিও থাম্বনেইল",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (hasError) 0.65f else 0.18f))
                )
            }
        }

        // Minimal buffering indicator
        if (isBuffering && isActive && !hasError) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(40.dp)
                    .align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp
            )
        }

        // Error overlay with instant retry
        if (hasError) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "ভিডিওটি এই মুহূর্তে লোড করা যায়নি",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable {
                        hasError = false
                        isBuffering = true
                        webViewRef?.loadDataWithBaseURL(
                            "https://www.youtube-nocookie.com",
                            buildFastEmbedHtml(youtubeId, true, loop),
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                ) {
                    Text(
                        text = "আবার চেষ্টা করুন",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Double-tap seek feedback pill
        AnimatedVisibility(
            visible = seekFeedbackText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Shorts mode tap feedback & bottom slim progress bar
        if (isShortMode) {
            AnimatedVisibility(
                visible = shortTapIconVisible || (!isPlaying && hasStartedOnce && !isBuffering),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "চালান বা থামান",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            if (durationSec > 0f) {
                LinearProgressIndicator(
                    progress = { (currentSec / durationSec).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .align(Alignment.BottomCenter),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.25f)
                )
            }
        } else {
            // Full Watch mode native Jetpack Compose player controls overlay
            AnimatedVisibility(
                visible = controlsVisible && !hasError,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.48f),
                                    Color.Black.copy(alpha = 0.12f),
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                ) {
                    // Center transport controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val next = (currentSec - 10f).coerceAtLeast(0f)
                                currentSec = next
                                sendJs("msSeek($next);")
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("player_rewind_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = "১০ সেকেন্ড পিছনে",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (isPlaying) {
                                    sendJs("msPause();")
                                    isPlaying = false
                                } else {
                                    hasStartedOnce = true
                                    sendJs("msPlay();")
                                    isPlaying = true
                                }
                            },
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("player_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "চালান বা থামান",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val next = (currentSec + 10f).coerceAtMost(durationSec.coerceAtLeast(10f))
                                currentSec = next
                                sendJs("msSeek($next);")
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("player_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = "১০ সেকেন্ড সামনে",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    // Bottom scrub bar & utility controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        val sliderValue = if (isDraggingSlider) dragSec else currentSec
                        val maxVal = durationSec.coerceAtLeast(1f)
                        Slider(
                            value = sliderValue.coerceIn(0f, maxVal),
                            onValueChange = {
                                isDraggingSlider = true
                                dragSec = it
                            },
                            onValueChangeFinished = {
                                isDraggingSlider = false
                                currentSec = dragSec
                                sendJs("msSeek($dragSec);")
                            },
                            valueRange = 0f..maxVal,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .testTag("player_seek_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${FormatUtils.formatClock(sliderValue)} / ${FormatUtils.formatClock(durationSec)}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 4.dp)
                            )

                            Spacer(modifier = Modifier.weight(1f))

                            Box {
                                Surface(
                                    color = Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { speedMenuOpen = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Speed,
                                            contentDescription = "গতি",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${currentSpeed}x",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = speedMenuOpen,
                                    onDismissRequest = { speedMenuOpen = false }
                                ) {
                                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (speed == 1f) "স্বাভাবিক (1x)" else "${speed}x",
                                                    fontWeight = if (speed == currentSpeed) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                currentSpeed = speed
                                                sendJs("msRate($speed);")
                                                speedMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    sendJs("msMute($isMuted);")
                                },
                                modifier = Modifier.testTag("player_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "শব্দ বন্ধ বা চালু করুন",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            IconButton(
                                onClick = onToggleFullscreen,
                                modifier = Modifier.testTag("player_fullscreen_button")
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = "ফুলস্ক্রিন টগল করুন",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
