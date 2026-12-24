package app.liftbook.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.liftbook.LiftbookApp
import app.liftbook.R
import app.liftbook.data.AllPlatesGrams
import app.liftbook.ui.components.GlassHeader
import app.liftbook.ui.components.HeaderIconButton
import app.liftbook.ui.components.LiftbookIcons
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.backdropSource
import app.liftbook.ui.components.screenContentPadding
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import app.liftbook.ui.workout.DefaultPlatesGrams
import app.liftbook.ui.workout.formatKg
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onPickBackupFolder: () -> Unit, onBack: () -> Unit) {
    val container = (LocalContext.current.applicationContext as LiftbookApp).container
    val settings = container.settings
    val health = container.health
    val scope = rememberCoroutineScope()
    val healthOn by settings.healthConnect.collectAsStateWithLifecycle(false)
    val folder by settings.backupFolder.collectAsStateWithLifecycle(null)
    val plates by settings.plates.collectAsStateWithLifecycle(DefaultPlatesGrams)
    val healthAvailable = remember { health.available() }
    val requestHealth = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        scope.launch {
            settings.setHealthConnect(granted.isNotEmpty())
            if (granted.isNotEmpty()) container.appScope.launch { health.sync() }
        }
    }
    val backdrop = LocalBackdrop.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().backdropSource(backdrop),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.Gutter),
        ) {
            item(key = "health") {
                Card {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.health_connect), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(
                            checked = healthOn && healthAvailable,
                            enabled = healthAvailable,
                            onCheckedChange = { on ->
                                if (on) requestHealth.launch(health.permissions) else scope.launch { settings.setHealthConnect(false) }
                            },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = LiftbookColors.Primary,
                                checkedThumbColor = LiftbookColors.OnPrimary,
                                uncheckedTrackColor = LiftbookColors.Surface3,
                                uncheckedThumbColor = LiftbookColors.TextSecondary,
                                uncheckedBorderColor = LiftbookColors.Outline,
                            ),
                        )
                    }
                    Text(
                        stringResource(if (healthAvailable) R.string.health_connect_caption else R.string.health_connect_missing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiftbookColors.TextSecondary,
                    )
                }
            }
            item(key = "backup") {
                Card(Modifier.clickable(role = Role.Button, onClick = onPickBackupFolder)) {
                    Text(stringResource(R.string.menu_backup), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        folder?.let(::folderName) ?: stringResource(R.string.backup_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiftbookColors.TextSecondary,
                    )
                }
            }
            item(key = "plates") {
                Card {
                    Text(stringResource(R.string.plates), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.plates_caption), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        maxItemsInEachRow = 4,
                    ) {
                        for (p in AllPlatesGrams) {
                            val on = p in plates
                            Box(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(if (on) Modifier.background(LiftbookColors.Tonal) else Modifier.border(1.dp, LiftbookColors.OutlineVariant, RoundedCornerShape(12.dp)))
                                    .clickable(role = Role.Checkbox) {
                                        val next = if (on) plates - p else plates + p
                                        // The hint needs at least one plate to work with.
                                        if (next.isNotEmpty()) scope.launch { settings.setPlates(next) }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(formatKg(p), style = MaterialTheme.typography.labelLarge, color = if (on) LiftbookColors.Text else LiftbookColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
        // The back glyph sits on the text keyline: 8 dp padding + 12 dp inside the 48 dp button.
        GlassHeader(backdrop, startPadding = 8.dp) {
            HeaderIconButton(LiftbookIcons.Back, stringResource(R.string.back), LiftbookColors.Text, onBack)
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
        }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CardRadius))
            .background(LiftbookColors.Surface1)
            .then(modifier)
            .padding(Dimens.Inset),
    ) { content() }
}

/** "content://…/tree/primary%3ADocuments%2FLiftbook" -> "Documents/Liftbook". */
private fun folderName(uri: String): String =
    Uri.parse(uri).lastPathSegment?.substringAfter(':')?.ifEmpty { null } ?: uri
