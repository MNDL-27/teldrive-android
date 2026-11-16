package com.tgdrive.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tgdrive.app.auth.TokenStore

// teldrive palette — from ui/src/styles/globals.css oklch → hex
private val tdAccent = Color(0xFF8A3819)
private val tdForeground = Color(0xFF0A0A0A)
private val tdMuted = Color(0xFF737373)
private val tdBorder = Color(0xFFD4D4D4)

/**
 * First-run onboarding: brand panel + connect card.
 * Mirrors teldrive's own login page layout — a left brand panel with the
 * TD logo/kicker/hero title and a single centred Card.
 *
 * @param onDone called after the user finishes onboarding so the caller
 *               can transition to [QrLoginScreen] / [FilesScreen].
 */
@Composable
fun OnboardingScreen(
    context: Context,
    onDone: () -> Unit,
) {
    val prefs = remember { context.getSharedPreferences("td_onboard", Context.MODE_PRIVATE) }
    var shown by remember { mutableStateOf(prefs.getBoolean("shown", false)) }

    val dismiss = {
        prefs.edit().putBoolean("shown", true).apply()
        onDone()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9F9F9))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // ── Brand panel (mimics teldrive left column) ────────────────
        Card(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(tdAccent, shape = RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "TD",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.size(16.dp))
                Column {
                    Text(
                        text = "Teldrive",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tdForeground,
                    )
                    Text(
                        text = "Your Telegram-backed cloud drive.",
                        fontSize = 11.sp,
                        color = tdMuted,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // ── Sign-in card ─────────────────────────────────────────────
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = androidx.compose.foundation.BorderStroke(1.dp, tdBorder),
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Welcome to Teldrive",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tdForeground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Files, folders, and photos — synced to your own server.",
                    fontSize = 14.sp,
                    color = tdMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Sign in with your Telegram QR code.",
                    fontSize = 14.sp,
                    color = tdForeground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = dismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = tdAccent,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Let's go", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Free · Self-hosted · No account",
            fontSize = 11.sp,
            color = tdMuted,
        )
    }
}
