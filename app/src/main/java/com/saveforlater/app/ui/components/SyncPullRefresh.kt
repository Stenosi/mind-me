package com.saveforlater.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.saveforlater.app.ui.theme.Neo
import kotlinx.coroutines.launch

/** How far above its resting place the indicator waits, out of sight (dp). */
private const val HIDDEN_DP = 96f

/**
 * Pulling down anywhere in the app starts a synchronisation. The indicator comes down from the very top of the
 * screen, below the status bar, as a small neo-brutalist tile: an arrow while pulling, a turning refresh sign while
 * [onRefresh] runs. When [enabled] is false (no account connected) the content is shown as it is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncPullRefresh(
    enabled: Boolean,
    onRefresh: suspend () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!enabled) {
        Box(modifier) { content() }
        return
    }
    val scope = rememberCoroutineScope()
    val state = rememberPullToRefreshState()
    var refreshing by remember { mutableStateOf(false) }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            scope.launch {
                refreshing = true
                try {
                    onRefresh()
                } finally {
                    refreshing = false
                }
            }
        },
        modifier = modifier,
        state = state,
        indicator = { SyncIndicator(state, refreshing) },
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoxScope.SyncIndicator(state: PullToRefreshState, refreshing: Boolean) {
    val c = Neo.colors
    val fraction = state.distanceFraction
    if (fraction <= 0f && !refreshing) return
    val spin by rememberInfiniteTransition(label = "sync-spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "sync-spin",
    )
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 8.dp)
            .graphicsLayer { translationY = (fraction.coerceAtMost(1.2f) - 1f) * HIDDEN_DP.dp.toPx() }
            .size(48.dp)
            .neoSurface(fill = c.accent, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (refreshing) {
            Icon(Icons.Filled.Refresh, null, tint = c.ink, modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = spin })
        } else {
            // The arrow turns to point up once the pull is long enough to start the sync.
            Icon(
                Icons.Filled.ArrowDownward,
                null,
                tint = c.ink,
                modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = fraction.coerceIn(0f, 1f) * 180f },
            )
        }
    }
}
