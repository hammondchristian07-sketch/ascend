package com.ascend.app.ui

import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.app.GameViewModel

private enum class Tab(val label: String) { STATUS("Status"), QUESTS("Quests"), TRAIN("Train"), SHOP("Shop"), RECORDS("Records") }

@Composable
fun AppRoot(vm: GameViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val popups by vm.popups.collectAsStateWithLifecycle()
    val toasts by vm.toasts.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.STATUS) }
    var settings by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(C.Ink).background(C.Backdrop).systemBarsPadding().imePadding()) {
        if (!s.onboarded) {
            Onboarding { vm.start(it) }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        Tab.STATUS -> StatusScreen(s, vm) { settings = true }
                        Tab.QUESTS -> QuestsScreen(s, vm)
                        Tab.TRAIN -> TrainScreen(s, vm)
                        Tab.SHOP -> ShopScreen(s, vm)
                        Tab.RECORDS -> RecordsScreen(s)
                    }
                }
                BottomNav(tab) { tab = it }
            }
        }
        ToastHost(toasts, { vm.dismissToast(it) }, Modifier.align(Alignment.TopCenter))
    }

    popups.firstOrNull()?.let { SystemPopup(it) { vm.dismissPopup() } }
    if (settings) SettingsDialog(vm) { settings = false }
}

@Composable
private fun BottomNav(current: Tab, onPick: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.Nav)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line.copy(alpha = 0.3f)))
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceAround) {
            Tab.entries.forEach { t ->
                val c = if (t == current) C.Cyan else C.Muted
                Column(
                    Modifier.weight(1f).heightIn(min = 52.dp).clickable { onPick(t) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(22.dp).drawBehind { drawTabIcon(t, c) })
                    Spacer(Modifier.height(3.dp))
                    androidx.compose.material3.Text(t.label, color = c, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Line icons matching the design: chevrons, quest sheet, barbell, gem, chart. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTabIcon(t: Tab, c: androidx.compose.ui.graphics.Color) {
    val u = size.width / 24f
    fun P(vararg pts: Float, closed: Boolean = false) = Path().apply {
        moveTo(pts[0] * u, pts[1] * u)
        var i = 2
        while (i < pts.size) { lineTo(pts[i] * u, pts[i + 1] * u); i += 2 }
        if (closed) close()
    }
    val st = Stroke(width = 1.8f * u)
    when (t) {
        Tab.STATUS -> { drawPath(P(4f, 18f, 12f, 11f, 20f, 18f), c, style = st); drawPath(P(4f, 12f, 12f, 5f, 20f, 12f), c, style = st) }
        Tab.QUESTS -> { drawPath(P(5f, 4f, 19f, 4f, 19f, 20f, 5f, 20f, closed = true), c, style = st); drawPath(P(9f, 9f, 11f, 11f, 15f, 7f), c, style = st); drawPath(P(9f, 15f, 15f, 15f), c, style = st) }
        Tab.TRAIN -> {
            listOf(3f to 10f, 6f to 7f, 18f to 7f, 21f to 10f).forEach { (x, y) -> drawLine(c, Offset(x * u, y * u), Offset(x * u, (24 - y) * u), 1.8f * u) }
            drawLine(c, Offset(6 * u, 12 * u), Offset(18 * u, 12 * u), 1.8f * u)
        }
        Tab.SHOP -> { drawPath(P(12f, 3f, 20f, 8f, 20f, 16f, 12f, 21f, 4f, 16f, 4f, 8f, closed = true), c, style = st); drawLine(c, Offset(12 * u, 8 * u), Offset(12 * u, 16 * u), 1.8f * u) }
        Tab.RECORDS -> {
            listOf(4f to 10f, 10f to 4f, 16f to 13f).forEach { (x, y) -> drawLine(c, Offset(x * u, 20 * u), Offset(x * u, y * u), 1.8f * u) }
            drawLine(c, Offset(2 * u, 20 * u), Offset(22 * u, 20 * u), 1.8f * u)
        }
    }
}

@Composable
private fun Onboarding(onStart: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Hd("[ SYSTEM ]", 13.sp, C.Cyan, spacing = 0.3f)
        Spacer(Modifier.height(16.dp))
        SysWindow(Modifier.fillMaxWidth(), border = C.Cyan, cutSize = 14.dp, padding = PaddingValues(20.dp)) {
            Hd("You have been chosen to Ascend.", 26.sp, align = TextAlign.Start)
            Spacer(Modifier.height(10.dp))
            Body(
                "Every workout, every glass of water, every early night makes you stronger here. Miss your dailies and you take damage. Fall to zero and you lose a level.\n\nClimb from Rank E to Rank S.",
                14.sp, C.Soft,
            )
            Spacer(Modifier.height(18.dp))
            Field(name, { name = it.take(24) }, "Your name")
            Spacer(Modifier.height(16.dp))
            SysButton("ACCEPT", Modifier.fillMaxWidth()) { onStart(name.trim()) }
            Spacer(Modifier.height(8.dp))
            Body("We'll start you with a few sample quests. Edit or delete them any time.", 11.sp, C.Muted)
        }
    }
}

@Composable
private fun SettingsDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(s.player.name) }
    var importing by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    SysDialog("SETTINGS", onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(name, { name = it.take(24) }, "Name")
            Column {
                Label("EVENING CHECK-IN REMINDER")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(s.eveningReminder?.let { fmtTime(it) } ?: "Off", s.eveningReminder != null, Modifier.weight(1f)) {
                        val m = s.eveningReminder ?: (21 * 60)
                        TimePickerDialog(ctx, { _, h, mi -> vm.setEveningReminder(h * 60 + mi) }, m / 60, m % 60, false).show()
                    }
                    if (s.eveningReminder != null) Chip("Turn off", false) { vm.setEveningReminder(null) }
                }
                Spacer(Modifier.height(4.dp))
                Body("Nudges you if dailies are still open.", 11.sp, C.Muted)
            }
            Column {
                Label("BACKUP")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Copy backup", false, Modifier.weight(1f)) {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Ascend backup", vm.exportText()))
                        Toast.makeText(ctx, "Backup copied. Paste it somewhere safe.", Toast.LENGTH_LONG).show()
                    }
                    Chip("Restore", importing, Modifier.weight(1f)) { importing = !importing }
                }
                if (importing) {
                    Spacer(Modifier.height(8.dp))
                    Field(importText, { importText = it }, "Paste backup text")
                    Spacer(Modifier.height(8.dp))
                    SysButton("RESTORE BACKUP", Modifier.fillMaxWidth(), C.Gold, enabled = importText.isNotBlank()) {
                        val ok = vm.importText(importText.trim())
                        Toast.makeText(ctx, if (ok) "Backup restored." else "That doesn't look like an Ascend backup.", Toast.LENGTH_LONG).show()
                        if (ok) onDismiss()
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.weight(1f))
            SysButton("CLOSE", color = C.Muted, filled = false, onClick = onDismiss)
            SysButton("SAVE") { vm.rename(name); onDismiss() }
        }
    }
}
