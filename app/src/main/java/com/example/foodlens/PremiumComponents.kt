package com.example.foodlens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

// --- Colors ---
val GlassWhite = Color(0x66FFFFFF)
val GlassBorder = Color(0x33FFFFFF)
val RavanaLiquidStart = Color(0xFFFF7043)
val RavanaLiquidEnd = Color(0xFFFFB74D)
val DeepIndigo = Color(0xFF1A237E)
val VividViolet = Color(0xFF4A148C)
val PremiumPurple = Color(0xFF7E57C2)
val PremiumTeal = Color(0xFF00BFA5)
val BackgroundSoft = Color(0xFFF8F9FE)

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 24,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(GlassWhite)
            .border(1.dp, GlassBorder, RoundedCornerShape(cornerRadius.dp)),
        content = content
    )
}

@Composable
fun AppBackground(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepIndigo, VividViolet, Color.Black)
                )
            )
    ) {
        // Decorative Blurs
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF00BFA5).copy(alpha = 0.2f), Color.Transparent),
                    center = Offset(size.width * 0.8f, size.height * 0.2f),
                    radius = size.width * 0.6f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF4081).copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.8f),
                    radius = size.width * 0.5f
                )
            )
        }
        content()
    }
}

@Composable
fun LiquidRavanaButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "liquid")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Box(
        modifier = modifier
            .height(56.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .drawBehind {
                val wavePath = Path()
                val width = size.width
                val height = size.height
                
                // Draw multiple liquid layers
                drawRect(
                    brush = Brush.verticalGradient(listOf(RavanaLiquidStart, RavanaLiquidEnd))
                )

                // Liquid Blobs/Waves
                for (i in 1..2) {
                    wavePath.reset()
                    wavePath.moveTo(0f, height)
                    for (x in 0..width.toInt() step 5) {
                        val y = (sin(x * 0.02f + phase + i) * 15f) + (height * 0.4f)
                        wavePath.lineTo(x.toFloat(), y)
                    }
                    wavePath.lineTo(width, height)
                    wavePath.close()
                    
                    drawPath(
                        path = wavePath,
                        color = Color.White.copy(alpha = 0.15f)
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            "ASK RAVANA AI",
            color = Color.White,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            fontSize = 14.sp
        )
    }
}

@Composable
fun NeumorphicNavShell(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val navColor = Color(0xFF1E2671) // Darker base for dark neumorphism
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                spotColor = Color.Black
            )
            .drawBehind {
                // Outer highlight (Subtle top glow)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.08f),
                    topLeft = Offset(0f, -2.dp.toPx()),
                    size = size.copy(height = 4.dp.toPx()),
                    cornerRadius = CornerRadius(32.dp.toPx())
                )
            },
        color = navColor,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
            content = content
        )
    }
}
