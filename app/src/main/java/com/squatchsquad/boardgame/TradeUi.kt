package com.squatchsquad.boardgame

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.delay

private val PANEL = Color(0xE61B1F2A)
private val GOLD = Color(0xFFE8C547)
private val CREAM = Color(0xFFF4F1E8)

// Stand-in for the real banner. A standard banner is 320x50 dp. It rotates every 30 seconds.
@Composable
fun BannerPlaceholder() {
    var slot by remember { mutableStateOf(1) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            slot += 1
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PANEL)
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .background(Color(0xFF2E3446), RoundedCornerShape(4.dp))
                .border(BorderStroke(1.dp, Color(0xFF555B6B)), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Banner ad placeholder (320x50) - slot ${((slot - 1) % 3) + 1}",
                color = Color(0xFF8A90A3),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ResChip(label: String, color: Color, count: Int, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .border(2.dp, if (selected) GOLD else Color(0xFF555B6B), shape)
            .background(if (selected) Color(0x33E8C547) else Color.Transparent, shape)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(10.dp).background(color))
        Text(" $label $count", color = CREAM, fontSize = 12.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TradeDialog(game: GameState, onDismiss: () -> Unit) {
    var give by remember { mutableStateOf(-1) }
    var get by remember { mutableStateOf(-1) }
    val mine = game.players[0].res
    val all = Resource.values()

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("Trade") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Offers", fontWeight = FontWeight.Bold)
                if (game.offers.isEmpty()) {
                    Text("No offers right now.", fontSize = 13.sp)
                }
                for (o in game.offers) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${game.players[o.from].name}: you get 1 ${all[o.give].label}, they get 1 ${all[o.want].label}",
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(enabled = game.canAccept(o), onClick = { game.acceptOffer(o) }) {
                            Text("Accept")
                        }
                    }
                }

                Text("Bank", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                Text("You give", fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in all) {
                        val color = Terrain.values().first { it.resource == r }.top
                        ResChip("${r.label} ${game.bankRate(r.ordinal)}:1", color, mine[r.ordinal], give == r.ordinal) {
                            give = r.ordinal
                        }
                    }
                }
                Text("You get 1", fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in all) {
                        val color = Terrain.values().first { it.resource == r }.top
                        ResChip(r.label, color, mine[r.ordinal], get == r.ordinal) { get = r.ordinal }
                    }
                }
                val ready = give >= 0 && get >= 0 && game.canBankTrade(give, get)
                TextButton(enabled = ready, onClick = { game.bankTrade(give, get) }) {
                    Text(
                        if (give >= 0 && get >= 0 && give != get)
                            "Trade ${game.bankRate(give)} ${all[give].label} for 1 ${all[get].label}"
                        else "Pick what to give and get"
                    )
                }
            }
        }
    )
}
