package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.WatermarkColor

@OptIn(ExperimentalTextApi::class)
@Composable
fun SecurityWatermark(
    userName: String,
    userEmail: String,
    userAccountNumber: String,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val watermarkText = "$userName | $userEmail\n$userAccountNumber | ArcMate Capture\nCONFIDENTIAL - DO NOT COPY"

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepX = maxOf(260.dp.toPx(), 10f)
            val stepY = maxOf(200.dp.toPx(), 10f)
            
            val textLayoutResult = textMeasurer.measure(
                text = watermarkText,
                style = TextStyle(
                    color = WatermarkColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            )

            val width = size.width
            val height = size.height

            var x = 40f
            while (x < width) {
                var y = 60f
                while (y < height) {
                    rotate(degrees = -30f, pivot = Offset(x, y)) {
                        drawText(
                            textLayoutResult = textLayoutResult,
                            topLeft = Offset(x, y)
                        )
                    }
                    y += stepY
                }
                x += stepX
            }
        }
    }
}
