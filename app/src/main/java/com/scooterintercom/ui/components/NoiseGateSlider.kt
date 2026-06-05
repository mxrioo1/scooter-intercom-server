package com.scooterintercom.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NoiseGateSlider(threshold: Double, onThresholdChange: (Double) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Text(
            "NOISE GATE: ${threshold.toInt()} dB",
            color = Color(0xFF00FFFF),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Slider(
            value = threshold.toFloat(),
            onValueChange = { onThresholdChange(it.toDouble()) },
            valueRange = -70f..0f,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFF00FFFF),
                activeTrackColor = Color(0xFF00FFFF),
                inactiveTrackColor = Color(0xFF003333)
            )
        )
    }
}
