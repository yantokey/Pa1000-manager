package com.korgtools.pa1000manager

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private data class BatchFileSummary(
    val relativePath: String,
    val replacedCount: Int
)

private data class BatchExportResult(
    val styUpdated: Int,
    val filesCopied: Int,
    val totalHits: Int,
    val details: List<BatchFileSummary>
)

@Composable
fun AutoLinkScreen(
    modifier: Modifier = Modifier,
    onBackToDashboard: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val engine = remember { Pa1000Engine() }
    val scope = rememberCoroutineScope()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceLabel by remember { mutableStateOf("Belum dipilih") }

    var outputUri by remember { mutableStateOf<Uri?>(null) }
    var outputLabel by remember { mutableStateOf("Belum dipilih (buat folder baru di SAF)") }

    var selectedCategory by remember { mutableStateOf(Pa1000Engine.SoundCategory.DK) }
    var fromMsb by remember { mutableStateOf("0") }
    var fromLsb by remember { mutableStateOf("0") }
    var fromPc by remember { mutableStateOf("0") }
    var toMsb by remember { mutableStateOf("0") }
    var toLsb by remember { mutableStateOf("1") }
    var toPc by remember { mutableStateOf("0") }
    var swapBack by remember { mutableStateOf(false) }

    var moves by remember {
        mutableStateOf(
            listOf(
                Pa1000Engine.AutoLinkMove(
                    id = UUID.randomUUID().toString(),
                    category = Pa1000Engine.SoundCategory.DK,
                    from = ProgramAddress(0, 0, 0),
                    to = ProgramAddress(0, 1, 0),
                    swapBack = false
                ),
                Pa1000Engine.AutoLinkMove(
                    id = UUID.randomUUID().toString(),
                    category = Pa1000Engine.SoundCategory.BASS,
                    from = ProgramAddress(0, 0, 1),
                    to = ProgramAddress(0, 1, 1),
                    swapBack = false
                )
            )
        )
    }

    var isExporting by remember { mutableStateOf(false) }
    var statusText by remember {
        mutableStateOf("Pilih folder .SET sumber dan folder output baru, lalu jalankan Ekspor.")
    }
    var lastReport by remember { mutableStateOf<BatchExportResult?>(null) }

    val pickSourceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            sourceUri = uri
            val doc = DocumentFile.fromTreeUri(context, uri)
            sourceLabel = doc?.name ?: (uri.lastPathSegment ?: "Folder Sumber")
        }
    }

    val pickOutputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            outputUri = uri
            val doc = DocumentFile.fromTreeUri(context, uri)
            outputLabel = doc?.name ?: (uri.lastPathSegment ?: "Folder Output")
        }
    }

    fun parseAddr(msb: String, lsb: String, pc: String) = ProgramAddress(
        msb = msb.toIntOrNull()?.coerceIn(0, 127) ?: 0,
        lsb = lsb.toIntOrNull()?.coerceIn(0, 127) ?: 0,
        pc = pc.toIntOrNull()?.coerceIn(0, 127) ?: 0
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto Link Bank (.SET)", style = MaterialTheme.typography.headlineSmall)
                if (onBackToDashboard != null) {
                    TextButton(onClick = onBackToDashboard) {
                        Text("Kembali")
                    }
                }
            }
        }

        // 1. Folder Sumber & Output Baru
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("1. Folder Sumber & Folder Baru", style = MaterialTheme.typography.titleMedium)

                    Text("Sumber: $sourceLabel", style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = { pickSourceLauncher.launch(sourceUri) },
                        enabled = !isExporting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pilih Folder .SET Sumber")
                    }

                    HorizontalDivider()

                    Text("Output Baru: $outputLabel", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = { pickOutputLauncher.launch(outputUri) },
                        enabled = !isExporting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pilih / Buat Folder Output Baru")
                    }
                }
            }
        }

        // 2. Builder Aturan DK / Bass / Sound
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("2. Tambah Link (Bank 1 -> Bank 2)", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Pa1000Engine.SoundCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }

                    AddressRow(
                        label = "Asal (Bank 1)",
                        msb = fromMsb, onMsb = { fromMsb = it },
                        lsb = fromLsb, onLsb = { fromLsb = it },
                        pc = fromPc, onPc = { fromPc = it }
                    )

                    AddressRow(
                        label = "Tujuan (Bank 2)",
                        msb = toMsb, onMsb = { toMsb = it },
                        lsb = toLsb, onLsb = { toLsb = it },
                        pc = toPc, onPc = { toPc = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { swapBack = !swapBack },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (swapBack) "Tukar 2 Arah: ON" else "Timpa Saja")
                        }

                        Button(
                            onClick = {
                                val newMove = Pa1000Engine.AutoLinkMove(
                                    id = UUID.randomUUID().toString(),
                                    category = selectedCategory,
                                    from = parseAddr(fromMsb, fromLsb, fromPc),
                                    to = parseAddr(toMsb, toLsb, toPc),
                                    swapBack = swapBack
                                )
                                moves = moves + newMove
                                statusText = "Link ${selectedCategory.label} ditambahkan (${moves.size} aktif)."
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+ Tambah Link")
                        }
                    }
                }
            }
        }

        // 3. Daftar Link Aktif
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("3. Daftar Link Aktif (${moves.size})", style = MaterialTheme.typography.titleMedium)
                        if (moves.isNotEmpty()) {
                            TextButton(onClick = { moves = emptyList() }) {
                                Text("Kosongkan")
                            }
                        }
                    }

                    if (moves.isEmpty()) {
                        Text("Belum ada link DK/Bass.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        moves.forEachIndexed { index, move ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${index + 1}. [${move.category.label}] " +
                                            "(${move.from.msb},${move.from.lsb},${move.from.pc}) -> " +
                                            "(${move.to.msb},${move.to.lsb},${move.to.pc})" +
                                            if (move.swapBack) " [2-Arah]" else "",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = {
                                                if (index > 0) {
                                                    val copy = moves.toMutableList()
                                                    val item = copy.removeAt(index)
                                                    copy.add(index - 1, item)
                                                    moves = copy
                                                }
                                            },
                                            enabled = index > 0
                                        ) { Text("Naik") }

                                        TextButton(
                                            onClick = {
                                                if (index < moves.lastIndex) {
                                                    val copy = moves.toMutableList()
                                                    val item = copy.removeAt(index)
                                                    copy.add(index + 1, item)
                                                    moves = copy
                                                }
                                            },
                                            enabled = index < moves.lastIndex
                                        ) { Text("Turun") }

                                        TextButton(
                                            onClick = {
                                                moves = moves.map {
                                                    if (it.id == move.id) it.copy(swapBack = !it.swapBack) else it
                                                }
                                            }
                                        ) { Text("Tukar") }

                                        TextButton(
                                            onClick = { moves = moves.filterNot { it.id == move.id } }
                                        ) { Text("Hapus") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Tombol Ekspor Folder Baru
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("4. Ekspor & Remap Semua .STY", style = MaterialTheme.typography.titleMedium)
                    Text(statusText, style = MaterialTheme.typography.bodySmall)

                    Button(
                        onClick = {
                            val src = sourceUri
                            val dst = outputUri
                            if (src == null || dst == null) {
                                statusText = "Pilih folder sumber dan folder output baru terlebih dahulu."
                                return@Button
                            }
                            if (moves.isEmpty()) {
                                statusText = "Tambahkan minimal 1 link DK/Bass sebelum ekspor."
                                return@Button
                            }
                            isExporting = true
                            statusText = "Sedang memproses folder .SET..."
                            val activeMoves = moves

                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    exportAutoLinkedSet(context, engine, src, dst, activeMoves)
                                }
                                isExporting = false
                                lastReport = result
                                statusText = "Selesai: ${result.styUpdated} .STY di-remap, " +
                                    "${result.filesCopied} file disalin, total ${result.totalHits} titik berubah."
                            }
                        },
                        enabled = !isExporting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isExporting) "Memproses..." else "Ekspor Folder Baru")
                    }
                }
            }
        }

        // 5. Laporan per File
        val report = lastReport
        if (report != null && report.details.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Laporan File .STY", style = MaterialTheme.typography.titleMedium)
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(report.details) { _, item ->
                                Text(
                                    text = "${item.relativePath}: ${item.replacedCount} titik",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddressRow(
    label: String,
    msb: String,
    onMsb: (String) -> Unit,
    lsb: String,
    onLsb: (String) -> Unit,
    pc: String,
    onPc: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = msb,
                onValueChange = onMsb,
                label = { Text("MSB") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = lsb,
                onValueChange = onLsb,
                label = { Text("LSB") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = pc,
                onValueChange = onPc,
                label = { Text("PC") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun exportAutoLinkedSet(
    context: Context,
    engine: Pa1000Engine,
    sourceTreeUri: Uri,
    outputTreeUri: Uri,
    moves: List<Pa1000Engine.AutoLinkMove>
): BatchExportResult {
    val srcRoot = DocumentFile.fromTreeUri(context, sourceTreeUri)
        ?: return BatchExportResult(0, 0, 0, emptyList())
    val dstRoot = DocumentFile.fromTreeUri(context, outputTreeUri)
        ?: return BatchExportResult(0, 0, 0, emptyList())

    var styUpdated = 0
    var filesCopied = 0
    var totalHits = 0
    val details = mutableListOf<BatchFileSummary>()

    fun ensureSubdir(parent: DocumentFile, name: String): DocumentFile {
        return parent.findFile(name)?.takeIf { it.isDirectory }
            ?: parent.createDirectory(name)
            ?: parent
    }

    fun writeBytes(dstDir: DocumentFile, name: String, bytes: ByteArray) {
        dstDir.findFile(name)?.takeIf { it.isFile }?.delete()
        val target = dstDir.createFile("application/octet-stream", name) ?: return
        context.contentResolver.openOutputStream(target.uri)?.use { out ->
            out.write(bytes)
        }
    }

    fun walk(srcDir: DocumentFile, dstDir: DocumentFile, prefix: String) {
        for (child in srcDir.listFiles()) {
            val name = child.name ?: continue
            val relPath = if (prefix.isEmpty()) name else "$prefix/$name"

            if (child.isDirectory) {
                val nextDst = ensureSubdir(dstDir, name)
                walk(child, nextDst, relPath)
            } else if (name.endsWith(".STY", ignoreCase = true)) {
                val raw = context.contentResolver.openInputStream(child.uri)?.use { it.readBytes() } ?: continue
                val report = engine.applyAutoLinkToStyle(raw, moves)
                writeBytes(dstDir, name, report.outputBytes)
                styUpdated++
                totalHits += report.replacedCount
                details.add(BatchFileSummary(relPath, report.replacedCount))
            } else {
                val raw = context.contentResolver.openInputStream(child.uri)?.use { it.readBytes() } ?: continue
                writeBytes(dstDir, name, raw)
                filesCopied++
            }
        }
    }

    walk(srcRoot, dstRoot, "")
    return BatchExportResult(
        styUpdated = styUpdated,
        filesCopied = filesCopied,
        totalHits = totalHits,
        details = details.sortedBy { it.relativePath.lowercase() }
    )
}
