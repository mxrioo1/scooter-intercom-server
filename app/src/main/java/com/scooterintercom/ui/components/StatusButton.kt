package com.scooterintercom.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.scooterintercom.webrtc.WebRTCManager

@Composable
fun StatusButton(state: WebRTCManager.ConnectionState, onClick: () -> Unit) {
    val color = when (state) {
        WebRTCManager.ConnectionState.DISCONNECTED -> Color(0xFFFF0033)
        WebRTCManager.ConnectionState.CONNECTING   -> Color(0xFFFFAA00)
        WebRTCManager.ConnectionState.CONNECTED    -> Color(0xFF00FF41)
    }
    val label = when (state) {
        WebRTCManager.ConnectionState.DISCONNECTED -> "⬤  DESCONECTADO"
        WebRTCManager.ConnectionState.CONNECTING   -> "◎  CONECTANDO..."
        WebRTCManager.ConnectionState.CONNECTED    -> "⬤  CONECTADO"
    }
    CyberButton(text = label, onClick = onClick, color = color)
}
