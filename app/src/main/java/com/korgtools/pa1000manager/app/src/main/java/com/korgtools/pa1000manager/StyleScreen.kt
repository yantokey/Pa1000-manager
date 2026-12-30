package com.korgtools.pa1000manager

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun StyleScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val engine = remember { Pa1000Engine() }

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf("Belum ada file .STY/.SET dipilih") }
    var sourceBytes by remember { mutableStateOf<ByteArray?>(null) }
    var remappedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var statusMessage by remember { mutableStateOf("Pilih file Style (.STY atau .SET) untuk memulai.") }

    var fromMsb by remember { mutableStateOf("0") }
    var fromLsb by remember { mutableStateOf("0") }
    var fromPc by remember { mutableStateOf("0") }
    var toMsb by remember { mutableStateOf("0") }
    var toLsb by remember { mutableStateOf("0") }
    var toPc by remember { mutableStateOf("0") }

    val openStyleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) {
                sourceUri = uri
                sourceName = uri.lastPathSegment ?: "style_file"
                sourceBytes = bytes
                remappedBytes = null
                statusMessage = "File dimuat (${bytes.size} byte)."
            } else {
                statusMessage = "Gagal membaca isi file."
            }
        }
    }

    val saveStyleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { outUri ->
        val dataToSave = remappedBytes
        if (outUri != null && dataToSave != null) {
            val written = context.contentResolver.openOutputStream(outUri)?.use {
                it.write(dataToSave)
                true
            } ?: false
            statusMessage = if (written) {
                "Hasil remap tersimpan (${dataToSave.size} byte)."
            } else {
                "Gagal menulis file hasil."
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Manajer Style PA1000", style = MaterialTheme.typography.headlineSmall)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("File Sumber", style = MaterialTheme.typography.titleMedium)
                Text(sourceName, style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = { openStyleLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Pilih File .STY / .SET")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Aturan Remap MSB / LSB / PC (0-127)", style = MaterialTheme.typography.titleMedium)
                MidiTripleInputs("Dari", fromMsb, { fromMsb = it }, fromLsb, { fromLsb = it }, fromPc, { fromPc = it })
                MidiTripleInputs("Ke", toMsb, { toMsb = it }, toLsb, { toLsb = it }, toPc, { toPc = it })

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val raw = sourceBytes
                            if (raw == null) {
                                statusMessage = "Pilih file sumber dulu."
                                return@Button
                            }
                            val from = ProgramAddress(
                                msb = fromMsb.toIntOrNull()?.coerceIn(0, 127) ?: 0,
                                lsb = fromLsb.toIntOrNull()?.coerceIn(0, 127) ?: 0,
                                pc = fromPc.toIntOrNull()?.coerceIn(0, 127) ?: 0
                            )
                            val to = ProgramAddress(
                                msb = toMsb.toIntOrNull()?.coerceIn(0, 127) ?: 0,
                                lsb = toLsb.toIntOrNull()?.coerceIn(0, 127) ?: 0,
                                pc = toPc.toIntOrNull()?.coerceIn(0, 127) ?: 0
                            )
                            val result = engine.remapBytes(raw, listOf(RemapRule(from, to)))
                            remappedBytes = result
                            var diffCount = 0
                            for (i in raw.indices) {
                                if (raw[i] != result[i]) diffCount++
                            }
                            statusMessage = "Remap selesai. Byte berubah: $diffCount."
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Proses Remap")
                    }

                    OutlinedButton(
                        onClick = {
                            if (remappedBytes != null) {
                                saveStyleLauncher.launch("remapped_style.sty")
                            } else {
                                statusMessage = "Jalankan Proses Remap dulu."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Simpan .STY")
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Status", style = MaterialTheme.typography.titleMedium)
                Text(statusMessage, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun MidiTripleInputs(
    label: String,
    msb: String,
    onMsb: (String) -> Unit,
    lsb: String,
    onLsb: (String) -> Unit,
    pc: String,
    onPc: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = msb,
            onValueChange = onMsb,
            label = { Text("$label MSB") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = lsb,
            onValueChange = onLsb,
            label = { Text("$label LSB") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = pc,
            onValueChange = onPc,
            label = { Text("$label PC") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )
    }
}
