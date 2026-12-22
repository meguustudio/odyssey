package tech.meguustudio.odyssey.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import tech.meguustudio.odyssey.R
import tech.meguustudio.odyssey.engine.character.CustomFeatureEntry
import tech.meguustudio.odyssey.engine.character.CustomRecharge
import tech.meguustudio.odyssey.engine.character.CustomSpellEntry
import tech.meguustudio.odyssey.engine.character.CustomWeaponEntry
import tech.meguustudio.odyssey.engine.rules.Ability
import tech.meguustudio.odyssey.engine.rules.DamageType
import tech.meguustudio.odyssey.engine.rules.displayName
import tech.meguustudio.odyssey.ui.theme.LocalGrimoireColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomWeaponModal(
    onSave: (CustomWeaponEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var damageDice by remember { mutableStateOf("1d8") }
    var damageType by remember { mutableStateOf(DamageType.SLASHING) }
    var attackAbility by remember { mutableStateOf<Ability?>(Ability.STR) }
    var atkBonusText by remember { mutableStateOf("0") }
    var dmgBonusText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.custom_weapon_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.parchmentText,
            )
            GrimoireTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.custom_weapon_name),
            )
            GrimoireTextField(
                value = damageDice,
                onValueChange = { damageDice = it },
                label = stringResource(R.string.custom_weapon_dice),
            )
            Text(
                text = stringResource(R.string.custom_weapon_type),
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedInk,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DamageType.entries.forEach { dt ->
                    SelectableTonalChip(
                        label = dt.displayName(),
                        selected = dt == damageType,
                        onClick = { damageType = dt },
                    )
                }
            }
            Text(
                text = stringResource(R.string.custom_weapon_ability),
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedInk,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectableTonalChip(
                    label = stringResource(R.string.common_none),
                    selected = attackAbility == null,
                    onClick = { attackAbility = null },
                )
                listOf(Ability.STR, Ability.DEX, Ability.INT, Ability.WIS, Ability.CHA).forEach { ab ->
                    SelectableTonalChip(
                        label = ab.name,
                        selected = attackAbility == ab,
                        onClick = { attackAbility = ab },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GrimoireTextField(
                    value = atkBonusText,
                    onValueChange = { atkBonusText = it },
                    label = stringResource(R.string.custom_weapon_atk_bonus),
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                GrimoireTextField(
                    value = dmgBonusText,
                    onValueChange = { dmgBonusText = it },
                    label = stringResource(R.string.custom_weapon_dmg_bonus),
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
            }
            GrimoireTextField(
                value = notes,
                onValueChange = { notes = it },
                label = stringResource(R.string.custom_weapon_notes),
                singleLine = false,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            CustomWeaponEntry(
                                id = "",
                                name = name.trim(),
                                damageDice = damageDice.trim().ifEmpty { "1d6" },
                                damageType = damageType,
                                attackAbility = attackAbility,
                                flatAttackBonus = atkBonusText.trim().toIntOrNull() ?: 0,
                                flatDamageBonus = dmgBonusText.trim().toIntOrNull() ?: 0,
                                notes = notes.trim(),
                            ),
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.brassGold,
                    contentColor = colors.onBrass,
                ),
            ) {
                Text(stringResource(R.string.custom_weapon_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomFeatureModal(
    onSave: (CustomFeatureEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("Custom") }
    var description by remember { mutableStateOf("") }
    var trackUses by remember { mutableStateOf(false) }
    var maxUses by remember { mutableIntStateOf(1) }
    var recharge by remember { mutableStateOf(CustomRecharge.SHORT_REST) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.custom_feature_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.parchmentText,
            )
            GrimoireTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.custom_feature_name),
            )
            GrimoireTextField(
                value = source,
                onValueChange = { source = it },
                label = stringResource(R.string.custom_feature_source),
            )
            GrimoireTextField(
                value = description,
                onValueChange = { description = it },
                label = stringResource(R.string.custom_feature_desc),
                singleLine = false,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.custom_feature_track_uses),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.parchmentText,
                )
                Switch(
                    checked = trackUses,
                    onCheckedChange = { trackUses = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onBrass,
                        checkedTrackColor = colors.brassGold,
                    ),
                )
            }
            if (trackUses) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.custom_feature_max_uses),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedInk,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { maxUses = (maxUses - 1).coerceAtLeast(1) },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Text("-", style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                        }
                        Text(
                            text = maxUses.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.brassGold,
                        )
                        IconButton(
                            onClick = { maxUses = (maxUses + 1).coerceAtMost(20) },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Text("+", style = MaterialTheme.typography.titleMedium, color = colors.parchmentText)
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.custom_feature_recharge),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedInk,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectableTonalChip(
                        label = stringResource(R.string.custom_feature_recharge_none),
                        selected = recharge == CustomRecharge.NONE,
                        onClick = { recharge = CustomRecharge.NONE },
                    )
                    SelectableTonalChip(
                        label = stringResource(R.string.custom_feature_recharge_short),
                        selected = recharge == CustomRecharge.SHORT_REST,
                        onClick = { recharge = CustomRecharge.SHORT_REST },
                    )
                    SelectableTonalChip(
                        label = stringResource(R.string.custom_feature_recharge_long),
                        selected = recharge == CustomRecharge.LONG_REST,
                        onClick = { recharge = CustomRecharge.LONG_REST },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val effectiveMax = if (trackUses) maxUses else 0
                        onSave(
                            CustomFeatureEntry(
                                id = "",
                                name = name.trim(),
                                source = source.trim().ifEmpty { "Custom" },
                                description = description.trim(),
                                maxUses = effectiveMax,
                                usesRemaining = effectiveMax,
                                rechargeOn = if (trackUses) recharge else CustomRecharge.NONE,
                            ),
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.brassGold,
                    contentColor = colors.onBrass,
                ),
            ) {
                Text(stringResource(R.string.custom_feature_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomSpellModal(
    onSave: (CustomSpellEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalGrimoireColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var level by remember { mutableIntStateOf(0) }
    var castingTime by remember { mutableStateOf("1 Action") }
    var range by remember { mutableStateOf("60 ft") }
    var concentration by remember { mutableStateOf(false) }
    var ritual by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.parchmentSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.custom_spell_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.parchmentText,
            )
            GrimoireTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.custom_spell_name),
            )
            Text(
                text = stringResource(R.string.custom_spell_level),
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedInk,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..9).forEach { lv ->
                    SelectableTonalChip(
                        label = if (lv == 0) "Cantrip" else "Lv $lv",
                        selected = lv == level,
                        onClick = { level = lv },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GrimoireTextField(
                    value = castingTime,
                    onValueChange = { castingTime = it },
                    label = stringResource(R.string.custom_spell_casting_time),
                    modifier = Modifier.weight(1f),
                )
                GrimoireTextField(
                    value = range,
                    onValueChange = { range = it },
                    label = stringResource(R.string.custom_spell_range),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.custom_spell_concentration), style = MaterialTheme.typography.bodyMedium, color = colors.parchmentText)
                Switch(
                    checked = concentration,
                    onCheckedChange = { concentration = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = colors.onBrass, checkedTrackColor = colors.brassGold),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.custom_spell_ritual), style = MaterialTheme.typography.bodyMedium, color = colors.parchmentText)
                Switch(
                    checked = ritual,
                    onCheckedChange = { ritual = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = colors.onBrass, checkedTrackColor = colors.brassGold),
                )
            }
            GrimoireTextField(
                value = description,
                onValueChange = { description = it },
                label = stringResource(R.string.custom_spell_desc),
                singleLine = false,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            CustomSpellEntry(
                                id = "",
                                name = name.trim(),
                                level = level,
                                castingTime = castingTime.trim().ifEmpty { "1 Action" },
                                range = range.trim().ifEmpty { "60 ft" },
                                concentration = concentration,
                                ritual = ritual,
                                description = description.trim(),
                            ),
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.brassGold,
                    contentColor = colors.onBrass,
                ),
            ) {
                Text(stringResource(R.string.custom_spell_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun GrimoireTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val colors = LocalGrimoireColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        maxLines = if (singleLine) 1 else 5,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.brassGold,
            unfocusedBorderColor = colors.borderSubtle,
            focusedLabelColor = colors.brassGold,
            unfocusedLabelColor = colors.mutedInk,
            focusedTextColor = colors.parchmentText,
            unfocusedTextColor = colors.parchmentText,
            focusedContainerColor = colors.vellumCard,
            unfocusedContainerColor = colors.vellumCard,
        ),
    )
}
