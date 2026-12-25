package io.github.spockets906.iweather.ui.md3e

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 1:1 body of AOSP material3 1.5.0 PullToRefreshDefaults.LoadingIndicator.
 */
@Composable
public fun OfficialMd3ePullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
    containerColor: Color = LoadingIndicatorDefaults.containedContainerColor,
    color: Color = LoadingIndicatorDefaults.containedIndicatorColor,
    elevation: Dp = 0.dp,
    maxDistance: Dp = PullToRefreshDefaults.IndicatorMaxDistance,
) {
    PullToRefreshDefaults.IndicatorBox(
        modifier = modifier.size(
            width = LoadingIndicatorDefaults.ContainerWidth,
            height = LoadingIndicatorDefaults.ContainerHeight,
        ),
        state = state,
        isRefreshing = isRefreshing,
        containerColor = containerColor,
        elevation = elevation,
        maxDistance = maxDistance,
    ) {
        Crossfade(
            targetState = isRefreshing,
            animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600.0f),
        ) { refreshing ->
            if (refreshing) {
                ContainedLoadingIndicator(
                    modifier = Modifier.requiredSize(
                        width = LoadingIndicatorDefaults.ContainerWidth,
                        height = LoadingIndicatorDefaults.ContainerHeight,
                    ),
                    containerColor = containerColor,
                    indicatorColor = color,
                )
            } else {
                ContainedLoadingIndicator(
                    progress = { state.distanceFraction },
                    modifier = Modifier.requiredSize(
                        width = LoadingIndicatorDefaults.ContainerWidth,
                        height = LoadingIndicatorDefaults.ContainerHeight,
                    )
                        .drawWithContent {
                            val progress = state.distanceFraction
                            if (progress > 1f) {
                                rotate(-(progress - 1) * 180) {
                                    this@drawWithContent.drawContent()
                                }
                            } else {
                                drawContent()
                            }
                        },
                    containerColor = containerColor,
                    indicatorColor = color,
                )
            }
        }
    }
}
