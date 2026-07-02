package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * A beautiful, interactive abacus displaying 5 columns (rods):
 * Rod 4 (Left) -> Rod 3 -> Rod 2 -> Rod 1 -> Rod 0 (Right, Units Column)
 */
@Composable
fun InteractiveAbacus(
    abacusState: List<Int>, // 5 integers, indices 0..4 (ones, tens, hundreds, thousands, ten_thousands)
    onStateChanged: (List<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    val rodCount = 5

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Digital display row above abacus columns
        Row(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            for (i in (rodCount - 1) downTo 0) {
                val value = abacusState.getOrElse(i) { 0 }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                    Text(
                        text = when (i) {
                            4 -> "10K"
                            3 -> "1K"
                            2 -> "100"
                            1 -> "10"
                            else -> "1"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }

        // The Abacus Canvas
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF4E342E), // Rich Dark Mahogany Wood
                            Color(0xFF3E2723)
                        )
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(12.dp)
        ) {
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()

            val paddingX = 20f
            val paddingY = 20f
            val abacusWidth = width - (paddingX * 2)
            val abacusHeight = height - (paddingY * 2)

            val spacing = abacusWidth / rodCount
            val beamY = paddingY + (abacusHeight * 0.3f) // Divider beam at 30% height
            val beadHeight = abacusHeight * 0.08f
            val beadWidth = spacing * 0.82f

            // Theme colors
            val primaryBeadColor = MaterialTheme.colorScheme.primary
            val secondaryBeadColor = MaterialTheme.colorScheme.secondary
            val beamColor = Color(0xFF2D1510)
            val rodColor = Color(0xFFB0BEC5)
            val activeInnerColor = Color.White.copy(alpha = 0.4f)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(abacusState) {
                        detectTapGestures { offset ->
                            val clickX = offset.x
                            val clickY = offset.y

                            // 1. Determine rod clicked (ordered from right to left)
                            if (clickX >= paddingX && clickX <= width - paddingX) {
                                val relativeX = clickX - paddingX
                                val colIndex = (relativeX / spacing).toInt().coerceIn(0, rodCount - 1)
                                val rodId = (rodCount - 1) - colIndex // Rod 0 is far right

                                val currentVal = abacusState.getOrElse(rodId) { 0 }
                                var upperActive = currentVal >= 5
                                var lowerActiveCount = currentVal % 5

                                // 2. Check if clicked above or below the beam
                                if (clickY >= paddingY && clickY <= height - paddingY) {
                                    if (clickY < beamY) {
                                        // UPPER DECK: Toggle the 5-bead
                                        upperActive = !upperActive
                                    } else {
                                        // LOWER DECK: Determine which lower bead was tapped
                                        // We have 4 lower beads, index b = 1, 2, 3, 4
                                        val bottomY = height - paddingY
                                        var closestBead = 1
                                        var minDiff = Float.MAX_VALUE

                                        for (b in 1..4) {
                                            val beadY = if (b <= lowerActiveCount) {
                                                // Active stack (slides UP to the beam)
                                                beamY + (b - 0.5f) * beadHeight + 8f
                                            } else {
                                                // Inactive stack (slides DOWN to the bottom)
                                                bottomY - (5 - b - 0.5f) * beadHeight - 8f
                                            }

                                            val diff = abs(clickY - beadY)
                                            if (diff < minDiff) {
                                                minDiff = diff
                                                closestBead = b
                                            }
                                        }

                                        // Toggle or set lower bead count
                                        lowerActiveCount = if (closestBead <= lowerActiveCount) {
                                            // Clicked on an active bead -> slide it and all below it down
                                            closestBead - 1
                                        } else {
                                            // Clicked on an inactive bead -> slide it and all above it up
                                            closestBead
                                        }
                                    }

                                    // Update the abacus state
                                    val newValue = (if (upperActive) 5 else 0) + lowerActiveCount
                                    val newState = abacusState.toMutableList()
                                    if (rodId < newState.size) {
                                        newState[rodId] = newValue
                                        onStateChanged(newState)
                                    }
                                }
                            }
                        }
                    }
            ) {
                // 1. Draw Background Inner Frame Accent
                drawRect(
                    color = Color(0xFF1E0F0C),
                    topLeft = Offset(paddingX, paddingY),
                    size = Size(abacusWidth, abacusHeight)
                )

                // 2. Draw Rods (Vertical lines)
                for (col in 0 until rodCount) {
                    val rx = paddingX + (col * spacing) + (spacing / 2)
                    drawLine(
                        color = rodColor,
                        start = Offset(rx, paddingY),
                        end = Offset(rx, height - paddingY),
                        strokeWidth = 6f
                    )
                }

                // 3. Draw Divider Beam (Horizontal thick line)
                drawRect(
                    color = beamColor,
                    topLeft = Offset(paddingX - 4f, beamY - 10f),
                    size = Size(abacusWidth + 8f, 20f)
                )
                // Draw beam highlight center line
                drawLine(
                    color = Color(0xFFD7CCC8),
                    start = Offset(paddingX, beamY),
                    end = Offset(width - paddingX, beamY),
                    strokeWidth = 2f
                )

                // 4. Draw Unit Alignment Markers (dots on beam)
                // Traditionally, dots are marked on specific columns (like the Ones column and thousands column)
                // We'll draw dots on Ones (far right, col 4) and Hundreds (col 2)
                val dotCols = listOf(2, 4)
                for (c in dotCols) {
                    val dotX = paddingX + (c * spacing) + (spacing / 2)
                    drawCircle(
                        color = Color.White,
                        radius = 4f,
                        center = Offset(dotX, beamY)
                    )
                }

                // 5. Draw Beads
                for (col in 0 until rodCount) {
                    val rodId = (rodCount - 1) - col
                    val value = abacusState.getOrElse(rodId) { 0 }
                    val upperActive = value >= 5
                    val lowerActiveCount = value % 5

                    val rx = paddingX + (col * spacing) + (spacing / 2)
                    val beadX = rx - (beadWidth / 2)

                    // Draw Upper Deck Bead (Value 5)
                    val upperBeadY = if (upperActive) {
                        // Slid DOWN touching the beam
                        beamY - beadHeight - 6f
                    } else {
                        // Slid UP touching the top frame
                        paddingY + 6f
                    }

                    drawBead(
                        x = beadX,
                        y = upperBeadY,
                        width = beadWidth,
                        height = beadHeight,
                        color = if (upperActive) primaryBeadColor else secondaryBeadColor,
                        highlightColor = activeInnerColor
                    )

                    // Draw Lower Deck Beads (4 beads, value 1 each)
                    val bottomY = height - paddingY
                    for (b in 1..4) {
                        val lowerBeadY = if (b <= lowerActiveCount) {
                            // Slid UP touching the beam or preceding active beads
                            beamY + (b - 1) * beadHeight + 6f
                        } else {
                            // Slid DOWN touching the bottom frame or preceding inactive beads
                            bottomY - (5 - b) * beadHeight - 6f
                        }

                        drawBead(
                            x = beadX,
                            y = lowerBeadY,
                            width = beadWidth,
                            height = beadHeight,
                            color = if (b <= lowerActiveCount) primaryBeadColor else secondaryBeadColor,
                            highlightColor = activeInnerColor
                        )
                    }
                }
            }
        }

        // Display current sum
        val totalSum = abacusState.foldIndexed(0) { index, acc, value ->
            var multiplier = 1
            repeat(index) { multiplier *= 10 }
            acc + (value * multiplier)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Total Value: ",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = String.format("%,d", totalSum),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

// Draw a beautiful 3D-looking rounded abacus bead
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBead(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    color: Color,
    highlightColor: Color
) {
    val cornerRadiusX = width * 0.25f
    val cornerRadiusY = height * 0.5f

    // Main Bead Body
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = 0.9f),
                color
            ),
            center = Offset(x + width * 0.5f, y + height * 0.3f),
            radius = width * 0.6f
        ),
        topLeft = Offset(x, y),
        size = Size(width, height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadiusX, cornerRadiusY)
    )

    // Inner horizontal highlight line
    drawRoundRect(
        color = highlightColor,
        topLeft = Offset(x + width * 0.15f, y + height * 0.2f),
        size = Size(width * 0.7f, height * 0.15f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadiusX * 0.5f, cornerRadiusY * 0.5f)
    )

    // Outer dark bead border
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.4f),
        topLeft = Offset(x, y),
        size = Size(width, height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadiusX, cornerRadiusY),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f)
    )
}
