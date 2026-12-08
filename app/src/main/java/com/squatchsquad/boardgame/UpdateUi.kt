package com.squatchsquad.boardgame

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val BG = Color(0xFF1B1F2A)
private val GOLD = Color(0xFFE8C547)
private val CREAM = Color(0xFFF4F1E8)
private val TRACK = Color(0xFF3A4156)

fun buildLabel(): String = "v${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA})"

@Composable
fun LoadingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BG)
            .padding(40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Board Game", color = GOLD, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text("Squatch Squad Studios", color = CREAM, fontSize = 14.sp)
        LinearProgressIndicator(
            modifier = Modifier
                .padding(top = 32.dp)
                .fillMaxWidth()
                .height(6.dp),
            color = GOLD,
            trackColor = TRACK
        )
        Text(
            "Checking for updates...",
            color = CREAM,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(buildLabel(), color = Color(0xFF8A90A3), fontSize = 11.sp, modifier = Modifier.padding(top = 24.dp))
    }
}

private enum class UpdateStatus { IDLE, DOWNLOADING, INSTALLING, NEEDS_PERMISSION, FAILED }

@Composable
fun UpdateScreen(required: Boolean, release: ReleaseInfo?, fallbackUrl: String, onSkip: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(UpdateStatus.IDLE) }
    var progress by remember { mutableStateOf(0f) }
    var error by remember { mutableStateOf("") }

    val busy = status == UpdateStatus.DOWNLOADING || status == UpdateStatus.INSTALLING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BG)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (required) "Update required" else "Update available",
            color = GOLD,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            if (required) "This version is out of date. Install the new build to keep playing."
            else "A newer build is ready.",
            color = CREAM,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        if (status == UpdateStatus.DOWNLOADING) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                color = GOLD,
                trackColor = TRACK
            )
            Text(
                "Downloading ${(progress * 100).toInt()}%",
                color = CREAM,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
            )
        }
        if (status == UpdateStatus.INSTALLING) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                color = GOLD,
                trackColor = TRACK
            )
            Text(
                "Installing. Confirm in the Android prompt.",
                color = CREAM,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
            )
        }
        if (status == UpdateStatus.NEEDS_PERMISSION) {
            Text(
                "Allow Board Game to install apps on the settings page that just opened, then come back and tap Update again.",
                color = CREAM,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
        if (status == UpdateStatus.FAILED) {
            Text(
                "Update failed: $error",
                color = Color(0xFFE08A84),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

        Button(
            enabled = !busy,
            onClick = {
                if (release == null) {
                    // No direct download info (offline check), so fall back to the release page.
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } else {
                    scope.launch {
                        try {
                            progress = 0f
                            status = UpdateStatus.DOWNLOADING
                            val file = downloadApk(context, release.apkUrl, release.size) { progress = it }
                            status = UpdateStatus.INSTALLING
                            val launched = launchInstaller(context, file)
                            if (!launched) status = UpdateStatus.NEEDS_PERMISSION
                        } catch (e: Exception) {
                            error = e.message ?: "unknown error"
                            status = UpdateStatus.FAILED
                        }
                    }
                }
            }
        ) {
            Text(if (status == UpdateStatus.FAILED) "Try again" else "Update now")
        }

        if (!required) {
            TextButton(enabled = !busy, onClick = onSkip) {
                Text("Not now", color = CREAM)
            }
        }
        Text(buildLabel(), color = Color(0xFF8A90A3), fontSize = 11.sp, modifier = Modifier.padding(top = 24.dp))
    }
}
