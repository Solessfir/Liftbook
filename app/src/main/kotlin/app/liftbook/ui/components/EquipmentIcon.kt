package app.liftbook.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.liftbook.data.model.Equipment
import app.liftbook.ui.theme.LiftbookColors

/** Leads an exercise row; the name already says the equipment, so it is decorative for TalkBack. */
@Composable
fun EquipmentIcon(equipment: Equipment, modifier: Modifier = Modifier) {
    Icon(
        imageVector = LiftbookIcons.of(equipment),
        contentDescription = null,
        tint = LiftbookColors.Text,
        modifier = modifier.padding(end = 12.dp).size(24.dp),
    )
}
