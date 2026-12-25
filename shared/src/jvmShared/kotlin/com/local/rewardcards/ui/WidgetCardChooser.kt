package com.local.rewardcards.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.local.rewardcards.LoyaltyCard

@Composable
fun WidgetCardChooser(cards: List<LoyaltyCard>, preferredId: String?, onOpenApp: () -> Unit, onChoose: (LoyaltyCard) -> Unit) {
    val colors = LocalRewardColors.current
    var chosenId by rememberSaveable { mutableStateOf((cards.find { it.id == preferredId } ?: cards.firstOrNull())?.id) }
    Surface(Modifier.exposeTags(), color = colors.panel) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
            Label("Choose a card", 24, colors.ink, Modifier.id("widget_config_title"), bold = true)
            if (cards.isEmpty()) {
                Label(
                    "Save a card in Reward Cards Offline before adding its widget.",
                    15,
                    colors.inkSoft,
                    Modifier.padding(top = 12.dp, bottom = 16.dp).id("widget_config_message"),
                )
                RewardButton("Open app", colors.buttonPrimary, colors.onButtonPrimary, Modifier.fillMaxWidth(), onClick = onOpenApp)
            } else {
                Label(
                    "The widget renders this barcode directly from local storage.",
                    14,
                    colors.inkSoft,
                    Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
                Column(Modifier.selectableGroup()) {
                    cards.forEach { card ->
                        val selected = card.id == chosenId
                        Row(
                            Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { chosenId = card.id }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected, onClick = null)
                            Label(card.name + "\n" + card.displayValue(), 16, colors.inkBody, Modifier.padding(start = 12.dp))
                        }
                    }
                }
                RewardButton(
                    "Add widget",
                    colors.buttonPrimary,
                    colors.onButtonPrimary,
                    Modifier.fillMaxWidth().padding(top = 18.dp),
                ) { cards.find { it.id == chosenId }?.let(onChoose) }
            }
        }
    }
}
