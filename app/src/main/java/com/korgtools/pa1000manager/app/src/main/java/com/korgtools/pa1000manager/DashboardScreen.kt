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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile

private data class SetEntry(
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val styleTitle: String? = null
)

@Composable
fun DashboardScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val engine = remember { Pa1000Engine() }

    var rootUri by remember { mutableStateOf<Uri?>(null) }
    var rootName by remember { mutableStateOf("Belum ada folder .SET dipilih") }
    var entries by remember { mutableStateOf<List<SetEntry>>(emptyList()) }
    var filterMode by remember { mutableStateOf("ALL") }
    var statusText by remember { mutableStateOf("Pilih folder .SET untuk melihat daftar isinya.") }

    fun scanFolder(uri: Uri) {
        val root = DocumentFile.fromTreeUri(context, uri)
        if (root == null || !root.exists()) {
            statusText = "Folder tidak dapat diakses."
            return
        }

        val collected = mutableListOf<SetEntry>()
        fun walk(dir: DocumentFile, prefix: String) {
            for (child in dir.listFiles()) {
                val name = child.name ?: "(tanpa nama)"
                val path = if (prefix.isEmpty()) name else "$prefix/$name"
                if (child.isDirectory) {
                    collected.add(SetEntry(path, isDirectory = true, sizeBytes = 0L))
                    walk(child, path)
                } else {
                    val isSty = name.endsWith(".STY", ignoreCase = true)
                    val titlePreview = if (isSty) {
                        runCatching {
                            context.contentResolver.openInputStream(child.uri)?.use { stream ->
                                val buf = ByteArray(2048)
                                val read = stream.read(buf)
                                if (read > 0) engine.extractStyleTitlePreview(buf.copyOf(read)) else null
                            }
                        }.getOrNull()
                    } else {
                        null
                    }
                    collected.add(
                        SetEntry(
                            relativePath = path,
                            isDirectory = false,
                            sizeBytes = child.length(),
                            styleTitle = titlePreview
                        )
                    )
                }
            }
        }

        walk(root, "")
        rootUri = uri
        rootName = root.name ?: (uri.lastPathSegment ?: "Folder .SET")
        entries = collected.sortedBy { it.relativePath.lowercase() }

        val folderCount = collected.count { it.isDirectory }
        val fileCount = collected.count { !it.isDirectory }
        statusText = "Ditemukan $folderCount folder dan $fileCount file."
    }

    val openTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            scanFolder(uri)
        }
    }

    val displayedEntries = remember(entries, filterMode) {
        when (filterMode) {
            "STY" -> entries.filter { !it.isDirectory && it.relativePath.endsWith(".STY", ignoreCase = true) }
            "DIRS" -> entries.filter { it.isDirectory }
            else -> entries
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Dashboard .SET", style = MaterialTheme.typography.headlineSmall)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Folder Aktif", style = MaterialTheme.typography.titleMedium)
                Text(rootName, style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = { openTreeLauncher.launch(rootUri) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Pilih Folder .SET")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { filterMode = "ALL" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Semua")
                    }
                    OutlinedButton(
                        onClick = { filterMode = "DIRS" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Folder")
                    }
                    OutlinedButton(
                        onClick = { filterMode = "STY" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(".STY")
                    }
                }
            }
        }

        Text(statusText, style = MaterialTheme.typography.bodyMedium)

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(displayedEntries, key = { it.relativePath }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (item.isDirectory) "[DIR] ${item.relativePath}" else item.relativePath,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!item.isDirectory) {
                            Text(
                                text = "${item.sizeBytes} byte",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (!item.styleTitle.isNullOrBlank()) {
                                Text(
                                    text = "Judul: ${item.styleTitle}",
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
