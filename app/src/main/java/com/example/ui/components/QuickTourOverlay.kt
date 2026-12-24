package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalEditorialColors
import kotlin.math.roundToInt

private enum class TourGestureKind {
    SWIPE_HORIZONTAL,
    PULL_DOWN,
    TAP_PULSE
}

private data class TourStep(
    val title: String,
    val description: String,
    val gestureHint: String,
    val icon: ImageVector,
    val gestureIcon: ImageVector,
    val gestureKind: TourGestureKind,
    val anchorAlignment: Alignment
)

private val tourSteps = listOf(
    TourStep(
        title = "Live Currency Rates",
        description = "Track USD, GBP, EUR, and NGN rates live right beneath the NaijaPulse logo. Tap any rate anytime to open the currency converter.",
        gestureHint = "Swipe sideways across the FX bar",
        icon = Icons.Rounded.CurrencyExchange,
        gestureIcon = Icons.Rounded.Swipe,
        gestureKind = TourGestureKind.SWIPE_HORIZONTAL,
        anchorAlignment = Alignment.TopCenter
    ),
    TourStep(
        title = "Nigeria & World Desk",
        description = "Switch between Nigeria Focus, Global, and All News tabs to browse live dispatches from 15 trusted newsrooms.",
        gestureHint = "Pull down on the feed to refresh",
        icon = Icons.Rounded.Newspaper,
        gestureIcon = Icons.Rounded.SwipeDown,
        gestureKind = TourGestureKind.PULL_DOWN,
        anchorAlignment = Alignment.Center
    ),
    TourStep(
        title = "Ask AI Anything",
        description = "Tap the floating Ask AI button for Nigerian, African, or world news answers—and open any article for an instant AI summary and follow-up Q&A.",
        gestureHint = "Tap Ask AI at the bottom-right",
        icon = Icons.Rounded.AutoAwesome,
        gestureIcon = Icons.Rounded.TouchApp,
        gestureKind = TourGestureKind.TAP_PULSE,
        anchorAlignment = Alignment.BottomCenter
    ),
    TourStep(
        title = "Trends & Offline Mode",
        description = "Use the bottom tabs to spot rising stories in Trends or download full articles to your Offline shelf to read with zero internet.",
        gestureHint = "Swipe left or right to preview steps",
        icon = Icons.Rounded.BookmarkAdded,
        gestureIcon = Icons.Rounded.Swipe,
        gestureKind = TourGestureKind.SWIPE_HORIZONTAL,
        anchorAlignment = Alignment.Center
    ),
    TourStep(
        title = "Alerts, Backup & Control",
        description = "Set custom breaking news keywords, check cloud bookmark backup status, or delete your account anytime inside the Alerts tab.",
        gestureHint = "You're all set — enjoy NaijaPulse!",
        icon = Icons.Rounded.NotificationsActive,
        gestureIcon = Icons.Rounded.TouchApp,
        gestureKind = TourGestureKind.TAP_PULSE,
        anchorAlignment = Alignment.BottomCenter
    )
)

@Composable
fun QuickTourOverlay(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    val step = tourSteps[stepIndex]
    val isFirst = stepIndex == 0
    val isLast = stepIndex == tourSteps.lastIndex
    val extended = LocalEditorialColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.64f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {} // Swallow background taps while tour is active
            )
            .pointerInput(stepIndex) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulated = 0f },
                    onDragEnd = {
                        if (dragAccumulated < -90f && stepIndex < tourSteps.lastIndex) {
                            stepIndex++
                        } else if (dragAccumulated > 90f && stepIndex > 0) {
                            stepIndex--
                        }
                        dragAccumulated = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumulated += dragAmount
                    }
                )
            }
            .padding(horizontal = 20.dp, vertical = 28.dp)
            .testTag("quick_tour_overlay"),
        contentAlignment = step.anchorAlignment
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(
                    top = if (step.anchorAlignment == Alignment.TopCenter) 84.dp else 0.dp,
                    bottom = if (step.anchorAlignment == Alignment.BottomCenter) 76.dp else 0.dp
                )
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header row: Step counter + Skip button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "STEP ${stepIndex + 1} OF ${tourSteps.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.testTag("tour_skip_button")
                    ) {
                        Text("Skip")
                    }
                }

                // Animated step content
                AnimatedContent(
                    targetState = stepIndex,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(180)))
                            .togetherWith(
                                slideOutHorizontally(tween(160)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(140))
                            )
                    },
                    label = "tour_step_transition"
                ) { targetIdx ->
                    val current = tourSteps[targetIdx]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Animated gesture cue badge
                        AnimatedGestureCue(
                            featureIcon = current.icon,
                            gestureIcon = current.gestureIcon,
                            kind = current.gestureKind
                        )

                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = current.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = current.gestureIcon,
                                    contentDescription = null,
                                    tint = extended.goldAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = current.gestureHint,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Animated step progress dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    tourSteps.indices.forEach { idx ->
                        val active = idx == stepIndex
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 24.dp else 8.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "tour_dot_width"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                // Navigation buttons (min 48.dp touch targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isFirst) {
                        OutlinedButton(
                            onClick = { stepIndex-- },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("tour_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back")
                        }
                    }
                    Button(
                        onClick = {
                            if (isLast) onFinish() else stepIndex++
                        },
                        modifier = Modifier
                            .weight(if (isFirst) 1f else 1.4f)
                            .height(48.dp)
                            .testTag(if (isLast) "tour_finish_button" else "tour_next_button")
                    ) {
                        Text(if (isLast) "Start Reading" else "Next")
                        if (!isLast) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedGestureCue(
    featureIcon: ImageVector,
    gestureIcon: ImageVector,
    kind: TourGestureKind
) {
    val transition = rememberInfiniteTransition(label = "gesture_cue")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gesture_progress"
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gesture_pulse"
    )

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center
    ) {
        val offsetX = if (kind == TourGestureKind.SWIPE_HORIZONTAL) (progress * 10f).roundToInt() else 0
        val offsetY = if (kind == TourGestureKind.PULL_DOWN) (progress * 8f).roundToInt() else 0

        Icon(
            imageVector = featureIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(34.dp)
                .offset { IntOffset(offsetX, offsetY) }
                .alpha(if (kind == TourGestureKind.TAP_PULSE) pulseAlpha else 1f)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = gestureIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
