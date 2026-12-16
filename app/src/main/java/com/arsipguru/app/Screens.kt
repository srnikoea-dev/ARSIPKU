@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.arsipguru.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ---------------------------------------------------------------- Beranda */

@Composable
fun HomeScreen(
    folders: List<Folder>, docs: List<Doc>, lockedIds: Set<Long>,
    onFolder: (Folder) -> Unit, onAll: () -> Unit, onSettings: () -> Unit,
    onScan: () -> Unit, onImport: () -> Unit,
    onDocClick: (Doc) -> Unit, onAction: (Doc, DocAction) -> Unit
) {
    var q by remember { mutableStateOf("") }
    val folderMap = remember(folders) { folders.associateBy { it.id } }
    val counts = remember(folders, docs) { docCounts(folders, docs) }
    val roots = remember(folders) { childrenOf(folders, null) }
    val results = remember(q, docs) { if (q.isBlank()) emptyList() else docs.filter { it.title.contains(q, true) } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        // Merek
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp, 16.dp, 20.dp, 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_berkasku),
                    contentDescription = "Logo BerkasKu",
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("BerkasKu", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                    Text("Berkas rapi, kerja jadi sat set", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onSettings, shape = CircleShape, color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Settings, "Pengaturan", Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Ringkasan + aksi cepat
        item {
            Box(
                Modifier.fillMaxWidth().padding(20.dp, 14.dp, 20.dp, 0.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(BrandDark, Brand, BrandSky)))
                    .padding(20.dp)
            ) {
                Column {
                    Text("Total dokumen", color = Color.White.copy(alpha = .8f), fontSize = 13.sp)
                    Text("${docs.size}", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "${folders.size} folder  •  ${fmtSize(docs.sumOf { it.sizeBytes })} terpakai",
                        color = Color.White.copy(alpha = .85f), fontSize = 13.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HeroButton("📷", "Scan", Modifier.weight(1f), onScan)
                        HeroButton("📂", "Impor", Modifier.weight(1f), onImport)
                    }
                }
            }
        }

        // Cari
        item { Box(Modifier.padding(20.dp, 16.dp, 20.dp, 0.dp)) { SearchField(q) { q = it } } }

        // Kredit
        item {
            Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Dikembangkan oleh Niko EA, M.Pd",
                    fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (q.isBlank()) {
            item { SectionTitle("Folder", "Lihat semua", onAll) }
            items(roots.chunked(2)) { pair ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { f ->
                        val sub = if (f.id in lockedIds) "Terkunci" else "${counts[f.id] ?: 0} dokumen"
                        FolderCard(f, sub, Modifier.weight(1f), onClick = { onFolder(f) })
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item { Spacer(Modifier.height(8.dp)); SectionTitle("Terbaru", null, {}) }
            if (docs.isEmpty()) {
                item { EmptyState("Belum ada dokumen", "Ketuk Scan, Impor, atau tombol + untuk menambah dokumen pertama Anda.") }
            } else {
                items(docs.take(8), key = { it.id }) { d ->
                    Box(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                        DocItem(d, folderMap[d.folderId], false, false, { onDocClick(d) }, {}, { onAction(d, it) })
                    }
                }
            }
        } else {
            item { SectionTitle("Hasil pencarian (${results.size})", null, {}) }
            if (results.isEmpty()) item { EmptyState("Tidak ditemukan", "Coba kata kunci lain.") }
            items(results, key = { it.id }) { d ->
                Box(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    DocItem(d, folderMap[d.folderId], false, false, { onDocClick(d) }, {}, { onAction(d, it) })
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- Folder (bertingkat) */

@Composable
fun FolderScreen(
    folders: List<Folder>, docs: List<Doc>, lockedIds: Set<Long>, current: Long,
    onNavigate: (Long) -> Unit, onOpenFolder: (Folder) -> Unit, onNewFolder: (Long?) -> Unit,
    onFolderAction: (Folder, FolderAction) -> Unit, onUnlock: (Folder) -> Unit,
    onDocClick: (Doc) -> Unit, onAction: (Doc, DocAction) -> Unit,
    onShareMany: (List<Doc>) -> Unit, onDeleteMany: (List<Doc>) -> Unit
) {
    var q by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var curMenu by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

    val folderMap = remember(folders) { folders.associateBy { it.id } }
    val cur = folders.find { it.id == current }
    val isLocked = cur != null && cur.id in lockedIds
    val path = pathOf(folders, current)
    val visibleDocs = docs.filter { it.folderId !in lockedIds }
    val counts = docCounts(folders, visibleDocs)
    val subs = childrenOf(folders, cur?.id)
    val docsHere = if (cur == null) emptyList() else visibleDocs.filter { it.folderId == cur.id }

    fun toggle(id: Long) { selected = if (id in selected) selected - id else selected + id }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        // Header
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, top = 16.dp, end = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selecting) {
                    IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Default.Close, "Batal pilih") }
                    Text("${selected.size} dipilih", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        onShareMany(visibleDocs.filter { it.id in selected }); selected = emptySet()
                    }) { Icon(Icons.Default.Share, "Bagikan") }
                    IconButton(onClick = {
                        onDeleteMany(visibleDocs.filter { it.id in selected }); selected = emptySet()
                    }) { Icon(Icons.Default.Delete, "Hapus", tint = Danger) }
                } else {
                    if (cur != null) {
                        IconButton(onClick = { onNavigate(cur.parentId ?: -1L) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                        }
                    } else Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (cur != null) "${cur.emoji} ${cur.name}" else "Folder",
                            fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (cur == null) "${subs.size} folder • ${visibleDocs.size} dokumen"
                            else if (isLocked) "Terkunci"
                            else "${subs.size} subfolder • ${docsHere.size} dokumen",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (cur != null) {
                        Box {
                            IconButton(onClick = { curMenu = true }) { Icon(Icons.Default.MoreVert, "Menu folder") }
                            DropdownMenu(expanded = curMenu, onDismissRequest = { curMenu = false }) {
                                DropdownMenuItem(text = { Text("Ubah folder") }, onClick = { curMenu = false; onFolderAction(cur, FolderAction.EDIT) })
                                DropdownMenuItem(
                                    text = { Text(if (cur.locked) "Hapus kunci" else "Kunci folder") },
                                    onClick = { curMenu = false; onFolderAction(cur, FolderAction.TOGGLE_LOCK) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hapus folder", color = Danger) },
                                    onClick = { curMenu = false; onFolderAction(cur, FolderAction.DELETE) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Jalur folder (breadcrumb)
        if (path.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Folder", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onNavigate(-1L) }
                    )
                    path.forEachIndexed { i, f ->
                        Text("  ›  ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            f.name, fontSize = 12.sp, maxLines = 1,
                            fontWeight = if (i == path.lastIndex) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (i == path.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onNavigate(f.id) }
                        )
                    }
                }
            }
        }

        // Opsi folder yang terlihat jelas: subfolder & kunci
        if (!selecting && !(cur != null && isLocked)) {
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = { onNewFolder(cur?.id) },
                        label = { Text(if (cur == null) "Folder baru" else "Subfolder baru") },
                        leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(12.dp)
                    )
                    if (cur != null) {
                        AssistChip(
                            onClick = { onFolderAction(cur, FolderAction.TOGGLE_LOCK) },
                            label = { Text(if (cur.locked) "Hapus kunci" else "Kunci folder") },
                            leadingIcon = { Icon(Icons.Default.Lock, null, Modifier.size(18.dp)) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        }

        // Cari
        item { Box(Modifier.padding(20.dp, 6.dp, 20.dp, 4.dp)) { SearchField(q) { q = it } } }

        if (cur != null && isLocked) {
            item { LockedPlaceholder(cur.name) { onUnlock(cur) } }
        } else if (q.isNotBlank()) {
            val results = visibleDocs.filter { it.title.contains(q, true) }
            item { SectionTitle("Hasil pencarian (${results.size})", null, {}) }
            if (results.isEmpty()) item { EmptyState("Tidak ditemukan", "Coba kata kunci lain.") }
            items(results, key = { it.id }) { d ->
                Box(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    DocItem(d, folderMap[d.folderId], false, false, { onDocClick(d) }, {}, { onAction(d, it) })
                }
            }
        } else {
            if (subs.isNotEmpty()) {
                item { SectionTitle(if (cur == null) "Folder" else "Subfolder", null, {}) }
                items(subs.chunked(2)) { pair ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { f ->
                            val sub = if (f.id in lockedIds) "Terkunci" else "${counts[f.id] ?: 0} dokumen"
                            FolderCard(
                                f, sub, Modifier.weight(1f),
                                onClick = { onOpenFolder(f) },
                                onAction = { a -> onFolderAction(f, a) }
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (docsHere.isNotEmpty()) {
                item { SectionTitle("Dokumen", null, {}) }
                items(docsHere, key = { it.id }) { d ->
                    Box(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                        DocItem(
                            d, folderMap[d.folderId], d.id in selected, selecting,
                            onClick = { if (selecting) toggle(d.id) else onDocClick(d) },
                            onLong = { toggle(d.id) },
                            onAction = { onAction(d, it) }
                        )
                    }
                }
            }
            if (subs.isEmpty() && docsHere.isEmpty()) {
                item {
                    if (cur == null) EmptyState("Belum ada folder", "Ketuk tombol Folder untuk membuat folder pertama.")
                    else EmptyState("Folder masih kosong", "Tambahkan dokumen dengan tombol + atau buat subfolder.")
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- Pengaturan */

@Composable
fun SettingsScreen(
    hasPin: Boolean, lockedCount: Int,
    onCreatePin: () -> Unit, onChangePin: () -> Unit, onRemovePin: () -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 16.dp)) {
                Text("Pengaturan", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text("Keamanan folder dan informasi aplikasi", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(18.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🔒  Kata sandi folder", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        if (hasPin) "Kata sandi sudah dibuat. $lockedCount folder sedang dikunci. Kunci folder lewat tombol \"Kunci folder\" di dalam folder."
                        else "Buat kata sandi untuk melindungi folder tertentu. Isi folder terkunci disembunyikan sampai kata sandi dimasukkan.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!hasPin) {
                        Button(onClick = onCreatePin, shape = RoundedCornerShape(14.dp)) { Text("Buat kata sandi") }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onChangePin, shape = RoundedCornerShape(14.dp)) { Text("Ubah kata sandi") }
                            OutlinedButton(onClick = onRemovePin, shape = RoundedCornerShape(14.dp)) {
                                Text("Hapus kata sandi", color = Danger)
                            }
                        }
                    }
                    Text(
                        "Catatan: kunci ini melindungi akses di dalam aplikasi. Menghapus kata sandi akan membuka kunci semua folder.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(18.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(R.drawable.logo_berkasku),
                        contentDescription = "Logo BerkasKu",
                        modifier = Modifier.size(84.dp).clip(RoundedCornerShape(22.dp))
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("BerkasKu", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    Text("Versi 1.0 • 100% offline", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Berkas Rapi pekerjaan Jadi Sat Set Jos Jis",
                        fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Dikembangkan oleh Niko EA, M.Pd",
                        fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
