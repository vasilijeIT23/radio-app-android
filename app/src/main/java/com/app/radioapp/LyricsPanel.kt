package com.app.radioapp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun LyricsPanel(
    lyrics: String?,
    loading: Boolean,
    endsAt: Double?
) {
    var showSheet by remember { mutableStateOf(false) }

    LaunchedEffect(endsAt) {
        if (endsAt != null) {
            val msUntilClose = (endsAt * 1000).toLong() - System.currentTimeMillis() + 15_000
            if (msUntilClose > 0) {
                delay(msUntilClose.milliseconds)
                showSheet = false
            }
        }
    }

    Text(
        text = "▼ LYRICS",
        color = Color(0xFFC4B5FD),
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x1F8B5CF6))
            .clickable { showSheet = true }
            .padding(vertical = 12.dp)
    )

    if (showSheet) {
        LyricsSheetDialog(
            lyrics = lyrics,
            loading = loading,
            onFullyClosed = { showSheet = false }
        )
    }
}

@Composable
private fun LyricsSheetDialog(
    lyrics: String?,
    loading: Boolean,
    onFullyClosed: () -> Unit
) {
    val visibleState = remember { MutableTransitionState(false) }
    var hasOpened by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visibleState.targetState = true
    }

    LaunchedEffect(visibleState.targetState) {
        if (visibleState.targetState) hasOpened = true
    }

    LaunchedEffect(visibleState.isIdle, visibleState.targetState) {
        if (hasOpened && visibleState.isIdle && !visibleState.targetState) {
            onFullyClosed()
        }
    }

    fun requestClose() {
        visibleState.targetState = false
    }

    Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val scrimAlpha by animateFloatAsState(
            targetValue = if (visibleState.targetState) 0.7f else 0f,
            animationSpec = tween(durationMillis = 250),
            label = "lyricsScrimAlpha"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { requestClose() },
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visibleState = visibleState,
                enter = slideInVertically(
                    initialOffsetY = { fullHeight -> fullHeight },
                    animationSpec = tween(300)
                ) + fadeIn(animationSpec = tween(300)),
                exit = slideOutVertically(
                    targetOffsetY = { fullHeight -> fullHeight },
                    animationSpec = tween(250)
                ) + fadeOut(animationSpec = tween(250))
            ) {
                val coroutineScope = rememberCoroutineScope()
                val dragOffset = remember { Animatable(0f) }
                val closeThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.7f)
                        .offset { IntOffset(0, dragOffset.value.roundToInt()) }
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        coroutineScope.launch {
                                            if (dragOffset.value > closeThresholdPx) {
                                                requestClose()
                                            } else {
                                                dragOffset.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessLow
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        val newValue = (dragOffset.value + dragAmount).coerceAtLeast(0f)
                                        coroutineScope.launch { dragOffset.snapTo(newValue) }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF888888))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when {
                            loading -> {
                                Text(
                                    text = "Loading lyrics…",
                                    color = Color(0xFF888888),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                            }
                            lyrics != null -> {
                                lyrics.split("\n").forEach { line ->
                                    val trimmed = line.trim()
                                    val isHeader = trimmed.startsWith("[") && trimmed.endsWith("]")
                                    if (trimmed.isEmpty()) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                    } else {
                                        Text(
                                            text = trimmed,
                                            color = if (isHeader) Color(0xFFE8481C) else Color(0xFFF0F0F0),
                                            fontFamily = if (isHeader) FontFamily.Monospace else FontFamily.Default,
                                            fontSize = if (isHeader) 12.sp else 15.sp,
                                            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 26.sp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                Text(
                                    text = "No lyrics available",
                                    color = Color(0xFF888888),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}