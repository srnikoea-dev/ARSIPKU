@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.arsipguru.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DocAction { OPEN, SHARE, RENAME, MOVE, DELETE }
enum class FolderAction { OPEN, NEW_SUB, EDIT, TOGGLE_LOCK, DELETE }
data class FolderEditorState(val existing: Folder?, val parentId: Long?)

/* ---------------------------------------------------------------- helpers */

fun fmtSize(b: Long): String = when {
    b >= 1_048_576 -> "%.1f MB".format(b / 1_048_576.0)
    b >= 1024 -> "${b / 1024} KB"
    else -> "$b B"
}

fun fmtDate(t: Long): String = SimpleDateFormat("d MMM yyyy", Locale("id", "ID")).format(Date(t))

fun extColor(ext: String): Color = when (ext.lowercase()) {
    "pdf" -> Color(0xFFEF4444)
    "doc", "docx" -> Color(0xFF2563EB)
    "xls", "xlsx", "csv" -> Color(0xFF16A34A)
    "ppt", "pptx" -> Color(0xFFEA580C)
    "jpg", "jpeg", "png", "webp" -> Color(0xFF8B5CF6)
    else -> Color(0xFF64748B)
}

/** Ikon folder (path Material "folder"). */
val FolderIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Folder", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).path(fill = SolidColor(Color.Black)) {
        moveTo(10f, 4f)
        horizontalLineTo(4f)
        curveTo(2.9f, 4f, 2f, 4.9f, 2f, 6f)
        verticalLineTo(18f)
        curveTo(2f, 19.1f, 2.9f, 20f, 4f, 20f)
        horizontalLineTo(20f)
        curveTo(21.1f, 20f, 22f, 19.1f, 22f, 18f)
        verticalLineTo(8f)
        curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f)
        horizontalLineTo(12f)
        lineTo(10f, 4f)
        close()
    }.build()
}

/* ---------------------------------------------------------------- navigasi bawah */

@Composable
fun BottomBar(page: Int, onSelect: (Int) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            val items = listOf(
                Triple("Beranda", Icons.Default.Home, 0),
                Triple("Folder", FolderIcon, 1),
                Triple("Pengaturan", Icons.Default.Settings, 2)
            )
            items.forEach { (label, icon, idx) ->
                NavigationBarItem(
                    selected = page == idx,
                    onClick = { onSelect(idx) },
                    icon = { Icon(icon, label) },
                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

/* ---------------------------------------------------------------- komponen umum */

@Composable
fun HeroButton(emoji: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = .18f)) {
        Row(
            Modifier.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 18.sp)
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun SearchField(q: String, onChange: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        TextField(
            value = q, onValueChange = onChange, modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Cari dokumen…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Close, "Hapus") } },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
    }
}

@Composable
fun SectionTitle(title: String, action: String?, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(20.dp, 18.dp, 12.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun EmptyState(title: String, sub: String) {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🗂️", fontSize = 48.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun ActionCard(emoji: String, title: String, sub: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 26.sp) }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/* ---------------------------------------------------------------- kartu folder & dokumen */

@Composable
fun FolderCard(
    f: Folder, subtitle: String, modifier: Modifier,
    onClick: () -> Unit, onAction: ((FolderAction) -> Unit)? = null
) {
    val col = Color(f.color)
    var menu by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 6.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(col.copy(alpha = .16f)),
                    contentAlignment = Alignment.Center
                ) { Text(f.emoji, fontSize = 22.sp) }
                Spacer(Modifier.weight(1f))
                if (f.locked) {
                    Icon(Icons.Default.Lock, "Terkunci", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onAction != null) {
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.MoreVert, "Menu")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Buka") }, onClick = { menu = false; onAction(FolderAction.OPEN) })
                            DropdownMenuItem(text = { Text("Subfolder baru") }, onClick = { menu = false; onAction(FolderAction.NEW_SUB) })
                            DropdownMenuItem(text = { Text("Ubah") }, onClick = { menu = false; onAction(FolderAction.EDIT) })
                            DropdownMenuItem(
                                text = { Text(if (f.locked) "Hapus kunci" else "Kunci folder") },
                                onClick = { menu = false; onAction(FolderAction.TOGGLE_LOCK) }
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus", color = Danger) },
                                onClick = { menu = false; onAction(FolderAction.DELETE) }
                            )
                        }
                    }
                } else Spacer(Modifier.width(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(f.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DocItem(
    doc: Doc, folder: Folder?, selected: Boolean, selecting: Boolean,
    onClick: () -> Unit, onLong: () -> Unit, onAction: (DocAction) -> Unit
) {
    val ext = doc.fileName.substringAfterLast('.', "file").take(4).uppercase()
    val tint = extColor(ext)
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)

    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) Brand else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(shape).combinedClickable(onClick = onClick, onLongClick = onLong)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = .14f)),
                contentAlignment = Alignment.Center
            ) { Text(ext, color = tint, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${folder?.emoji ?: ""} ${folder?.name ?: ""} • ${fmtSize(doc.sizeBytes)} • ${fmtDate(doc.createdAt)}",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (selecting) {
                Checkbox(checked = selected, onCheckedChange = null)
            } else {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Buka") }, onClick = { menu = false; onAction(DocAction.OPEN) })
                        DropdownMenuItem(text = { Text("Bagikan") }, onClick = { menu = false; onAction(DocAction.SHARE) })
                        DropdownMenuItem(text = { Text("Ganti nama") }, onClick = { menu = false; onAction(DocAction.RENAME) })
                        DropdownMenuItem(text = { Text("Pindah folder") }, onClick = { menu = false; onAction(DocAction.MOVE) })
                        DropdownMenuItem(
                            text = { Text("Hapus", color = Danger) },
                            onClick = { menu = false; onAction(DocAction.DELETE) }
                        )
                    }
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- pemilih folder & dialog */

@Composable
fun FolderPicker(tree: List<Pair<Folder, Int>>, selected: Long, onSelect: (Long) -> Unit) {
    Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
        tree.forEach { (f, depth) ->
            val isSel = f.id == selected
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable { onSelect(f.id) }
                    .padding(start = (12 + depth * 18).dp, top = 10.dp, bottom = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(f.emoji, fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text(f.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (isSel) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun SaveDialog(
    items: List<Imported>, tree: List<Pair<Folder, Int>>, defaultFolder: Long,
    onCancel: () -> Unit, onSave: (String, Long) -> Unit
) {
    var title by remember { mutableStateOf(items.first().name.substringBeforeLast('.')) }
    var sel by remember {
        mutableLongStateOf(
            if (tree.any { it.first.id == defaultFolder }) defaultFolder else tree.firstOrNull()?.first?.id ?: 0L
        )
    }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Simpan ke arsip") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (items.size == 1) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul dokumen") }, singleLine = true)
                } else Text("${items.size} berkas akan disimpan")
                Text("Simpan di folder", fontWeight = FontWeight.SemiBold)
                if (tree.isEmpty()) Text("Belum ada folder yang bisa dipakai. Buat folder dulu.")
                else FolderPicker(tree, sel) { sel = it }
            }
        },
        confirmButton = { TextButton(enabled = tree.isNotEmpty(), onClick = { onSave(title, sel) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Batal") } }
    )
}

@Composable
fun TextDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var t by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = t, onValueChange = { t = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (t.isNotBlank()) onOk(t.trim()) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun FolderEditor(initial: Folder?, parentLabel: String?, onDismiss: () -> Unit, onSave: (String, String, Long) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: EMOJIS[0]) }
    var color by remember { mutableLongStateOf(initial?.color ?: PALETTE[0]) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Folder baru" else "Ubah folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (initial == null && parentLabel != null) {
                    Text("Di dalam: $parentLabel", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama folder") }, singleLine = true)
                Text("Ikon", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EMOJIS.forEach { e ->
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(if (e == emoji) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center
                        ) { Text(e, fontSize = 22.sp) }
                    }
                }
                Text("Warna", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PALETTE.forEach { c ->
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(Color(c)).clickable { color = c },
                            contentAlignment = Alignment.Center
                        ) { if (c == color) Icon(Icons.Default.Check, null, tint = Color.White) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name.trim(), emoji, color) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

/* ---------------------------------------------------------------- PIN */

@Composable
fun PinDialog(
    title: String, onDismiss: () -> Unit, onForgot: (() -> Unit)?,
    verify: (String) -> Boolean, onSuccess: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6); error = false },
                    label = { Text("PIN") },
                    singleLine = true,
                    isError = error,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    supportingText = { if (error) Text("PIN salah, coba lagi") }
                )
                if (onForgot != null) TextButton(onClick = onForgot) { Text("Lupa PIN?") }
            }
        },
        confirmButton = {
            TextButton(enabled = pin.length >= 4, onClick = {
                if (verify(pin)) onSuccess() else { error = true; pin = "" }
            }) { Text("Buka") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun CreatePinDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val mismatch = again.isNotEmpty() && again != pin
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat PIN folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "PIN 4–6 angka dipakai untuk membuka semua folder terkunci. Catat PIN Anda: bila lupa, folder terkunci hanya bisa dibuka dengan menghapus isinya.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin, onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("PIN baru") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
                OutlinedTextField(
                    value = again, onValueChange = { again = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Ulangi PIN") }, singleLine = true, isError = mismatch,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    supportingText = { if (mismatch) Text("PIN tidak sama") }
                )
            }
        },
        confirmButton = {
            TextButton(enabled = pin.length >= 4 && pin == again, onClick = { onCreate(pin) }) { Text("Simpan PIN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun LockedPlaceholder(name: String, onUnlock: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Lock, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
        Spacer(Modifier.height(14.dp))
        Text("Folder terkunci", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(
            "\"$name\" dilindungi PIN. Masukkan PIN untuk melihat isinya.",
            fontSize = 13.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onUnlock, shape = RoundedCornerShape(14.dp)) { Text("Buka dengan PIN") }
    }
}
