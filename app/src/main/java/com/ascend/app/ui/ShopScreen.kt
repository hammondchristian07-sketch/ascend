package com.ascend.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.app.GameViewModel
import com.ascend.app.data.GameState
import com.ascend.app.data.Reward
import com.ascend.app.game.Engine

private val Gem = GenericShape { size, _ ->
    moveTo(size.width / 2f, 0f)
    lineTo(size.width, size.height * 0.25f)
    lineTo(size.width, size.height * 0.75f)
    lineTo(size.width / 2f, size.height)
    lineTo(0f, size.height * 0.75f)
    lineTo(0f, size.height * 0.25f)
    close()
}

@Composable
private fun BuyButton(price: Int, affordable: Boolean, onClick: () -> Unit) {
    val c = if (affordable) C.Gold else C.Muted
    Box(
        Modifier.widthIn(min = 72.dp).height(40.dp).border(1.dp, c).background(c.copy(alpha = 0.1f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Hd("$price G", 15.sp, c) }
}

@Composable
fun ShopScreen(s: GameState, vm: GameViewModel) {
    var edit by remember { mutableStateOf<Reward?>(null) }
    val gold = s.player.gold

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("SHOP")
            Spacer(Modifier.weight(1f))
            Hd("$gold G", 20.sp, C.Gold)
        }
        Label("SYSTEM ITEMS")
        Engine.Item.entries.forEach { item ->
            val c = when (item) { Engine.Item.POTION -> C.Red; Engine.Item.SHIELD -> C.Cyan; Engine.Item.RESTORE -> C.Gold }
            val glyph = when (item) { Engine.Item.POTION -> "+"; Engine.Item.SHIELD -> "◆"; Engine.Item.RESTORE -> "✚" }
            SysWindow(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(Gem).background(c.copy(alpha = 0.12f)).border(1.dp, c, Gem), contentAlignment = Alignment.Center) {
                        Hd(glyph, 18.sp, c)
                    }
                    Column(Modifier.weight(1f)) {
                        Body(item.label, 14.sp, weight = FontWeight.SemiBold)
                        Body(item.desc + if (item == Engine.Item.SHIELD && s.player.shields > 0) " · own ${s.player.shields}" else "", 11.sp, C.Muted)
                    }
                    BuyButton(item.price, gold >= item.price) { vm.buyItem(item) }
                }
            }
        }

        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Label("YOUR REWARDS")
            Spacer(Modifier.weight(1f))
            SmallButton("+ ADD") { edit = Reward(0, "", 0) }
        }
        if (s.rewards.isEmpty()) Empty("Add rewards you'd like to earn, like an episode of a show or a new game.")
        s.rewards.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(r.name, 14.sp, modifier = Modifier.weight(1f).clickable { edit = r }.padding(vertical = 10.dp))
                BuyButton(r.price, gold >= r.price) { vm.buyReward(r.id) }
            }
            HairLine()
        }
        Body("Tap a reward's name to edit it.", 11.sp, C.Muted)
        Spacer(Modifier.height(8.dp).background(Color.Transparent))
    }

    edit?.let { r ->
        RewardEditor(r, onSave = { vm.saveReward(it); edit = null }, onDelete = { vm.deleteReward(r.id); edit = null }) { edit = null }
    }
}
