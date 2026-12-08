package com.squatchsquad.boardgame

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

private val BG = Color(0xFF1B1F2A)
private val GOLD = Color(0xFFE8C547)
private val CREAM = Color(0xFFF4F1E8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                AppRoot()
            }
        }
    }
}

private enum class BootStage { CHECKING, REQUIRED, OPTIONAL, READY }

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val installed = remember { installedVersionCode(context) }
    var gate by remember { mutableStateOf(cachedGate(context)) }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var stage by remember { mutableStateOf(BootStage.CHECKING) }

    // Loading screen: check the minimum version and the latest build together.
    LaunchedEffect(Unit) {
        val start = SystemClock.elapsedRealtime()
        val freshGate = coroutineScope {
            val g = async { refreshGate(context) }
            val r = async { fetchLatestRelease() }
            release = r.await()
            g.await()
        }
        if (freshGate != null) gate = freshGate
        val spent = SystemClock.elapsedRealtime() - start
        if (spent < 1500) delay(1500 - spent)

        val latest = release
        stage = when {
            installed < gate.minVersionCode -> BootStage.REQUIRED
            latest != null && BuildConfig.GIT_SHA != "dev" && latest.sha != BuildConfig.GIT_SHA -> BootStage.OPTIONAL
            else -> BootStage.READY
        }
    }

    when (stage) {
        BootStage.CHECKING -> LoadingScreen()
        BootStage.REQUIRED -> UpdateScreen(true, release, gate.updateUrl, onSkip = {})
        BootStage.OPTIONAL -> UpdateScreen(false, release, gate.updateUrl, onSkip = { stage = BootStage.READY })
        BootStage.READY -> GameFlow()
    }
}

@Composable
fun GameFlow() {
    // -1 means no civilization picked yet.
    var chosen by rememberSaveable { mutableStateOf(-1) }
    if (chosen < 0) {
        CivilizationScreen(onPick = { chosen = it })
    } else {
        BoardScreen(civName = CIVILIZATIONS[chosen].name, onBack = { chosen = -1 })
    }
}

@Composable
fun CivilizationScreen(onPick: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BG)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Board Game", color = GOLD, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("Pick your people", color = CREAM, fontSize = 16.sp)
        Text(buildLabel(), color = Color(0xFF8A90A3), fontSize = 11.sp)

        CIVILIZATIONS.forEachIndexed { i, civ ->
            val shape = RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (civ.unlocked) 1f else 0.5f)
                    .border(2.dp, if (civ.unlocked) GOLD else Color(0xFF555B6B), shape)
                    .background(Color(0xFF252A38), shape)
                    .clickable(enabled = civ.unlocked) { onPick(i) }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    if (civ.unlocked) civ.name else "${civ.name} (locked)",
                    color = GOLD,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("+ ${civ.advantage}", color = Color(0xFF8FD18A), fontSize = 13.sp)
                Text("- ${civ.drawback}", color = Color(0xFFE08A84), fontSize = 13.sp)
            }
        }
    }
}
