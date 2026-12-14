package com.personal.camtwin.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.personal.camtwin.R
import com.personal.camtwin.ui.theme.CamTwinTheme
import com.personal.camtwin.ui.theme.SimilarityCounting
import com.personal.camtwin.ui.theme.SimilarityLow
import com.personal.camtwin.ui.theme.SimilarityStabilizing

enum class SimilarityState { Low, Stabilizing, Counting }

@Composable
fun BubbleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(120), label = "bubblePress")
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .heightIn(min = 56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        content = content,
    )
}

@Composable
fun SimilarityBubble(percent: Int, state: SimilarityState, modifier: Modifier = Modifier) {
    val target = when (state) {
        SimilarityState.Low -> SimilarityLow
        SimilarityState.Stabilizing -> SimilarityStabilizing
        SimilarityState.Counting -> SimilarityCounting
    }
    val color by animateColorAsState(target, tween(200), label = "similarityColor")
    // Glifo por estado para no depender solo del color
    val glyph = when (state) {
        SimilarityState.Low -> "✕"
        SimilarityState.Stabilizing -> "…"
        SimilarityState.Counting -> "✓"
    }
    val stateLabel = stringResource(
        when (state) {
            SimilarityState.Low -> R.string.similarity_low
            SimilarityState.Stabilizing -> R.string.similarity_stabilizing
            SimilarityState.Counting -> R.string.similarity_counting
        }
    )
    val description = stringResource(R.string.similarity_description, percent, stateLabel)
    Surface(
        shape = CircleShape,
        color = color,
        contentColor = Color(0xFF101114),
        shadowElevation = 4.dp,
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(glyph, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text("$percent %", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CountdownBubble(seconds: Int, modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "countdownPulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        // Medio segundo de ida y medio de vuelta: un latido por segundo de cuenta
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
        label = "countdownScale",
    )
    val description = stringResource(R.string.countdown_description, seconds)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(128.dp)
            .graphicsLayer { scaleX = pulse; scaleY = pulse }
            .clearAndSetSemantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        Surface(shape = CircleShape, color = SimilarityCounting.copy(alpha = 0.9f), modifier = Modifier.size(128.dp)) {}
        Text(
            "$seconds",
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Black,
            color = Color(0xFF101114),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0F13)
@Composable
private fun BubblesPreview() {
    CamTwinTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BubbleButton(onClick = {}) { Text("Continuar") }
            BubbleButton(onClick = {}, enabled = false) { Text("Continuar") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SimilarityBubble(62, SimilarityState.Low)
                SimilarityBubble(81, SimilarityState.Stabilizing)
                SimilarityBubble(88, SimilarityState.Counting)
            }
            CountdownBubble(3)
        }
    }
}
