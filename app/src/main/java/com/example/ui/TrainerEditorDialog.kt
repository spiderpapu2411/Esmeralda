package com.example.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.Creature
import com.example.model.GameMap
import com.example.model.Trainer
import com.example.model.TrainerPartyMember
import com.example.model.TrainerRole

@Composable
fun TrainerEditorDialog(
    initial: Trainer,
    maps: List<GameMap>,
    creatures: List<Creature>,
    onDismiss: () -> Unit,
    onSave: (Trainer) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var role by remember { mutableStateOf(TrainerRole.fromKey(initial.role)) }
    var mapId by remember { mutableStateOf(initial.mapId.ifBlank { maps.firstOrNull()?.id.orEmpty() }) }
    var posX by remember { mutableIntStateOf(initial.posX) }
    var posY by remember { mutableIntStateOf(initial.posY) }
    var spriteStyle by remember { mutableIntStateOf(initial.spriteStyle) }
    var dialogIntro by remember { mutableStateOf(initial.dialogIntro) }
    var dialogAfter by remember { mutableStateOf(initial.dialogAfter) }
    val party = remember { mutableStateListOf<TrainerPartyMember>().apply { addAll(initial.party) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Nuevo personaje" else "Editar personaje") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Rol", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TrainerRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.label) }
                        )
                    }
                }
                if (maps.isNotEmpty()) {
                    Text("Mapa", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        maps.forEach { m ->
                            FilterChip(
                                selected = mapId == m.id,
                                onClick = { mapId = m.id },
                                label = { Text(m.name) }
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepperField("X", posX, 0..39) { posX = it }
                    StepperField("Y", posY, 0..39) { posY = it }
                    StepperField("Estilo", spriteStyle, 0..5) { spriteStyle = it }
                }
                OutlinedTextField(
                    value = dialogIntro,
                    onValueChange = { dialogIntro = it.take(300) },
                    label = { Text("Diálogo inicial") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dialogAfter,
                    onValueChange = { dialogAfter = it.take(300) },
                    label = { Text("Diálogo posterior") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (role == TrainerRole.TRAINER) {
                    Spacer(Modifier.height(4.dp))
                    Text("Equipo rival (${party.size}/6)", style = MaterialTheme.typography.labelLarge)
                    party.forEachIndexed { idx, member ->
                        val crName = creatures.firstOrNull { it.id == member.creatureId }?.name ?: "Criatura"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("$crName · Nv.${member.level}", modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                if (creatures.isNotEmpty()) {
                                    val curIdx = creatures.indexOfFirst { it.id == member.creatureId }
                                    val next = creatures[(curIdx + 1) % creatures.size]
                                    party[idx] = member.copy(creatureId = next.id)
                                }
                            }) { Text("Cambiar") }
                            TextButton(onClick = {
                                party[idx] = member.copy(level = (member.level % 20) + 1)
                            }) { Text("Nv+") }
                            IconButton(onClick = { party.removeAt(idx) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar")
                            }
                        }
                    }
                    if (party.size < 6 && creatures.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { party.add(TrainerPartyMember(creatures.first().id, 4)) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Agregar criatura al rival")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.ifBlank { "NPC" },
                            role = role.key,
                            mapId = mapId.ifBlank { maps.firstOrNull()?.id.orEmpty() },
                            posX = posX,
                            posY = posY,
                            spriteStyle = spriteStyle,
                            dialogIntro = dialogIntro,
                            dialogAfter = dialogAfter,
                            party = if (role == TrainerRole.TRAINER) party.toList() else emptyList()
                        )
                    )
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun StepperField(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onChange((value - 1).coerceIn(range)) }) { Text("-") }
            Text("$value", style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { onChange((value + 1).coerceIn(range)) }) { Text("+") }
        }
    }
}
