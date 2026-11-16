package com.tgdrive.app.auth

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.common.BitMatrix

private fun encodeQr(payload: String): ImageBitmap {
    val hints = mutableMapOf(EncodeHintType.CHARACTER_SET to "utf-8")
    try {
        val writer = QRCodeWriter()
        val matrix: BitMatrix = writer.encode(payload, BarcodeFormat.QR_CODE, 300, 300, hints)
        val w = matrix.width
        val h = matrix.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                bmp.setPixel(x, y,
                    if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
            }
        }
        return bmp.asImageBitmap()
    } catch (e: Exception) {
        // Fallback placeholder instead of crashing.
        return ImageBitmap(1, 1)
    }
}

@Composable
fun QrLoginScreen(host: String, port: Int, onToken: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val qrLogin = remember { QrLogin(host, port) }
    val state by qrLogin.state.collectAsState()
    val bitmap = remember(state) {
        when (val s = state) {
            is QrLogin.State.QrReady -> encodeQr(s.payload)
            else -> null
        }
    }

    LaunchedEffect(Unit) { qrLogin.run(scope) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(24.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ── Brand panel (hidden on small screens) ───────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(Color(0xFFFAFAFA)),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "TD",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8A3819),
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = "Teldrive",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF262626),
                        )
                        Text(
                            text = "Your Telegram-backed cloud drive.",
                            fontSize = 11.sp,
                            color = Color(0xFF999999),
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))

            // ── Login card (teldrive right panel) ───────────────────────
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 280.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD4D4D4)),
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Sign in",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF262626),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Scan with Telegram to continue.",
                        fontSize = 13.sp,
                        color = Color(0xFF999999),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))

                    when (val s = state) {
                        QrLogin.State.Idle -> CircularProgressIndicator()
                        QrLogin.State.Connecting -> {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(8.dp))
                            Text("Connecting…", style = MaterialTheme.typography.bodyMedium)
                        }
                        is QrLogin.State.QrReady -> {
                            if (bitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .size(220.dp)
                                        .background(Color.White, shape = RoundedCornerShape(12.dp))
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(bitmap = bitmap, contentDescription = "QR code",
                                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                        modifier = Modifier.size(204.dp))
                                }
                            } else {
                                CircularProgressIndicator()
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Settings → Devices → Link Desktop Device",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB8730A),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Wait for the 'Link device' prompt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF999999),
                            )
                        }
                        QrLogin.State.Scanning -> {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Waiting for Telegram confirmation…\nScan the QR with the Telegram app on your phone.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                        }
                        is QrLogin.State.Authenticated -> Unit
                        is QrLogin.State.Failed -> {
                            Text(
                                "Failed: ${s.reason}",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { qrLogin.run(scope) }) { Text("Retry") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Free · Self-hosted · No account",
                fontSize = 11.sp,
                color = Color(0xFF999999),
            )
        }
    }
}
