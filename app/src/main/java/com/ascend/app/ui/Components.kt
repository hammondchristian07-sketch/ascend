package com.ascend.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ascend.app.game.SysEvent
import kotlinx.coroutines.delay

fun cut(size: Dp = 10.dp) = CutCornerShape(topStart = size, bottomEnd = size)

/** The glowing "System window" panel used everywhere. */
@Composable
fun SysWindow(
    modifier: Modifier = Modifier,
    border: Color = C.Line,
    fill: Brush = C.WindowFill,
    cutSize: Dp = 10.dp,
    padding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = cut(cutSize)
    Column(
        modifier
            .clip(shape)
            .background(fill, shape)
            .border(BorderStroke(1.dp, border), shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun Hd(text: String, size: TextUnit = 15.sp, color: Color = C.Text, modifier: Modifier = Modifier, spacing: Float = 0.04f, align: TextAlign? = null) {
    Text(
        text, modifier = modifier, color = color, fontFamily = Rajdhani, fontWeight = FontWeight.Bold,
        fontSize = size, letterSpacing = (size.value * spacing).sp, lineHeight = (size.value * 1.1f).sp, textAlign = align,
    )
}

@Composable
fun Body(text: String, size: TextUnit = 13.sp, color: Color = C.Text, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal, align: TextAlign? = null) {
    Text(text, modifier = modifier, color = color, fontSize = size, fontWeight = weight, lineHeight = (size.value * 1.4f).sp, textAlign = align)
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier = modifier, color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)

@Composable
fun ScreenTitle(text: String) = Hd("[ $text ]", 13.sp, C.Cyan, spacing = 0.18f)

@Composable
fun Bar(fraction: Float, brush: Brush, height: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height).background(C.Track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(brush))
    }
}

/** Square outlined button with a label, filled when [selected]. */
@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, color: Color = C.Cyan, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 40.dp)
            .border(1.dp, if (selected) color else color.copy(alpha = 0.35f))
            .background(if (selected) color.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) color else C.Soft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SysButton(text: String, modifier: Modifier = Modifier, color: Color = C.Cyan, filled: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = cut(8.dp)
    val c = if (enabled) color else C.Muted
    Box(
        modifier
            .heightIn(min = 46.dp)
            .clip(shape)
            .then(if (filled) Modifier.background(c, shape) else Modifier.border(1.dp, c, shape).background(c.copy(alpha = 0.1f), shape))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Hd(text, 15.sp, if (filled) Color(0xFF04121F) else c, spacing = 0.1f)
    }
}

@Composable
fun SmallButton(text: String, color: Color = C.Cyan, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 36.dp).border(1.dp, color).background(color.copy(alpha = 0.12f)).clickable(onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Hd(text, 13.sp, color, spacing = 0.08f) }
}

/** Big square tap target, used for + / − and the stat buttons. */
@Composable
fun SquareButton(text: String, color: Color, size: Dp = 44.dp, enabled: Boolean = true, onClick: () -> Unit) {
    val c = if (enabled) color else C.Muted.copy(alpha = 0.5f)
    Box(
        Modifier.size(size).border(1.dp, c).background(c.copy(alpha = 0.1f)).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Hd(text, 22.sp, c) }
}

@Composable
fun CheckSquare(checked: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(30.dp).border(1.5.dp, C.Cyan).background(if (checked) C.Cyan else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) { if (checked) Hd("✓", 18.sp, C.Ink) }
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, number: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        shape = cut(6.dp),
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = C.Cyan,
            unfocusedBorderColor = C.Line,
            focusedLabelColor = C.Cyan,
            unfocusedLabelColor = C.Muted,
            focusedTextColor = C.Text,
            unfocusedTextColor = C.Text,
            cursorColor = C.Cyan,
            focusedContainerColor = C.Field,
            unfocusedContainerColor = C.Field,
        ),
    )
}

/** Dialog framed as a System window. */
@Composable
fun SysDialog(title: String, onDismiss: () -> Unit, tone: Color = C.Cyan, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        SysWindow(
            Modifier.fillMaxWidth(),
            border = tone,
            fill = Brush.verticalGradient(listOf(Color(0xFF0E2238), Color(0xFF070D19))),
            cutSize = 14.dp,
            padding = PaddingValues(18.dp),
        ) {
            Hd(title, 18.sp, tone, spacing = 0.1f)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/** The big centred pop-up: LEVEL UP, PENALTY QUEST, RANK TRIAL… */
@Composable
fun SystemPopup(e: SysEvent, onConfirm: () -> Unit) {
    val c = C.tone(e.tone)
    val fill = when (e.tone) {
        com.ascend.app.game.Tone.INFO -> Brush.verticalGradient(listOf(Color(0x591C8FB8), Color(0xF2060E1C)))
        com.ascend.app.game.Tone.GOLD -> Brush.verticalGradient(listOf(Color(0x59966E14), Color(0xF20E0C06)))
        com.ascend.app.game.Tone.DANGER -> Brush.verticalGradient(listOf(Color(0x7396182C), Color(0xF20E060A)))
    }
    Dialog(onDismissRequest = {}) {
        SysWindow(Modifier.fillMaxWidth(), border = c, fill = Brush.verticalGradient(listOf(C.Ink, C.Ink)), cutSize = 14.dp, padding = PaddingValues(0.dp)) {
            Column(
                Modifier.fillMaxWidth().background(fill).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Hd("[ ${e.tag} ]", 12.sp, c, spacing = 0.3f)
                Hd(e.title, 34.sp, if (e.tone == com.ascend.app.game.Tone.INFO) Color.White else c, align = TextAlign.Center)
                if (e.body.isNotBlank()) Body(e.body, 13.sp, C.Soft, align = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                SysButton(if (e.tone == com.ascend.app.game.Tone.DANGER) "ACCEPT" else "CONFIRM", Modifier.widthIn(min = 150.dp), c, onClick = onConfirm)
            }
        }
    }
}

/** Small top-of-screen System toasts that fade away. */
@Composable
fun ToastHost(toasts: List<Pair<Long, SysEvent>>, onDone: (Long) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        toasts.forEach { (id, e) ->
            key(id) {
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(id) {
                    shown = true
                    delay(2600)
                    shown = false
                    delay(300)
                    onDone(id)
                }
                AnimatedVisibility(shown, enter = slideInVertically { -it } + fadeIn(), exit = fadeOut() + slideOutVertically { -it }) {
                    val c = C.tone(e.tone)
                    SysWindow(Modifier.fillMaxWidth(), border = c, fill = Brush.verticalGradient(listOf(Color(0xF20B1628), Color(0xF2070D19))), padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Hd(e.tag, 11.sp, c, spacing = 0.2f)
                                if (e.body.isNotBlank()) Body(e.body, 12.sp, C.Soft)
                            }
                            Hd(e.title, 17.sp, c)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HairLine() = Box(Modifier.fillMaxWidth().height(1.dp).background(C.Hair))

val NoBrush = SolidColor(Color.Transparent)
