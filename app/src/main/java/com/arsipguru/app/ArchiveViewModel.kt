package com.arsipguru.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val PALETTE = listOf(0xFF2563EB, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B, 0xFFEF4444, 0xFFEC4899, 0xFF8B5CF6, 0xFF14B8A6)
val EMOJIS = listOf("📁", "📝", "🗂️", "📊", "✉️", "🏆", "📚", "🧾", "👨‍🏫", "🎓", "🏫", "📅", "💼", "📄")

class ArchiveViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = ArchiveDb.get(app).dao()

    val folders = dao.folders().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val documents = dao.documents().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Folder terkunci yang sudah dibuka PIN pada sesi ini (hanya di memori). */
    private val unlocked = MutableStateFlow<Set<Long>>(emptySet())
    val lockedIds = combine(folders, unlocked) { f, u -> effectiveLocked(f, u) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    var hasPin by mutableStateOf(PinStore.has(app))
        private set

    /** Pesan singkat untuk ditampilkan sebagai Toast (lalu dikosongkan). */
    var message by mutableStateOf<String?>(null)
        private set

    fun consumeMessage() { message = null }

    /** File yang baru diimpor/discan, menunggu dipilihkan folder. */
    var pending by mutableStateOf<List<Imported>>(emptyList())
        private set

    init {
        viewModelScope.launch(Dispatchers.IO) {
            Store.clearShare(app)
            if (dao.folderCount() == 0) {
                val defaults = listOf(
                    Triple("RPP & Modul Ajar", "📝", PALETTE[0]),
                    Triple("Administrasi", "🗂️", PALETTE[1]),
                    Triple("Nilai & Rapor", "📊", PALETTE[2]),
                    Triple("Surat", "✉️", PALETTE[3]),
                    Triple("Sertifikat", "🏆", PALETTE[5]),
                    Triple("Lainnya", "📁", PALETTE[6])
                )
                defaults.forEachIndexed { i, (n, e, c) ->
                    dao.insertFolder(Folder(name = n, emoji = e, color = c, sortOrder = i))
                }
            }
        }
    }

    // ------------------------------------------------------------ impor & scan

    fun importUris(uris: List<Uri>) {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                uris.mapNotNull { runCatching { Store.import(getApplication<Application>(), it) }.getOrNull() }
            }
            if (r.isNotEmpty()) pending = r
        }
    }

    /**
     * Hasil scan selalu berupa PDF. Jika [directFolder] diberikan, PDF langsung disimpan
     * di folder itu tanpa dialog; jika tidak, menunggu dipilihkan folder.
     */
    fun importScan(uri: Uri, directFolder: Long?) {
        viewModelScope.launch {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH.mm", Locale("id", "ID")).format(Date())
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    Store.import(getApplication<Application>(), uri, "Scan $stamp.pdf", "application/pdf")
                }.getOrNull()
            }
            if (r == null) {
                message = "Scan gagal disimpan. Coba lagi."
            } else if (directFolder != null) {
                dao.insertDoc(
                    Doc(
                        title = "Scan $stamp", fileName = r.stored, mime = r.mime, sizeBytes = r.size,
                        folderId = directFolder, createdAt = System.currentTimeMillis()
                    )
                )
                val name = folders.value.find { it.id == directFolder }?.name ?: "folder"
                message = "Scan tersimpan sebagai PDF di \"$name\""
            } else {
                pending = listOf(r)
            }
        }
    }

    fun savePending(title: String, folderId: Long) {
        val items = pending
        pending = emptyList()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            items.forEachIndexed { i, f ->
                val t = if (items.size == 1 && title.isNotBlank()) title.trim() else f.name.substringBeforeLast('.')
                dao.insertDoc(Doc(title = t, fileName = f.stored, mime = f.mime, sizeBytes = f.size, folderId = folderId, createdAt = now + i))
            }
        }
    }

    fun cancelPending() {
        val items = pending
        pending = emptyList()
        viewModelScope.launch(Dispatchers.IO) {
            items.forEach { File(Store.dir(getApplication<Application>()), it.stored).delete() }
        }
    }

    // ------------------------------------------------------------ dokumen

    fun renameDoc(d: Doc, title: String) { viewModelScope.launch { dao.updateDoc(d.copy(title = title)) } }
    fun moveDoc(d: Doc, folderId: Long) { viewModelScope.launch { dao.updateDoc(d.copy(folderId = folderId)) } }

    fun deleteDocs(list: List<Doc>) {
        viewModelScope.launch(Dispatchers.IO) {
            list.forEach { File(Store.dir(getApplication<Application>()), it.fileName).delete() }
            dao.deleteDocs(list)
        }
    }

    // ------------------------------------------------------------ folder

    fun saveFolder(existing: Folder?, parentId: Long?, name: String, emoji: String, color: Long, locked: Boolean = false) {
        viewModelScope.launch {
            if (existing == null) {
                val id = dao.insertFolder(
                    Folder(parentId = parentId, name = name, emoji = emoji, color = color, locked = locked, sortOrder = folders.value.size)
                )
                // Folder yang baru dibuat & dikunci tetap terbuka pada sesi ini
                if (locked) unlocked.value = unlocked.value + id
            } else {
                dao.updateFolder(existing.copy(name = name, emoji = emoji, color = color))
            }
        }
    }

    /** Menghapus folder beserta seluruh subfolder dan dokumennya (file ikut dihapus). */
    fun deleteFolder(f: Folder) {
        viewModelScope.launch(Dispatchers.IO) {
            val ids = subtreeIds(folders.value, f.id)
            documents.value.filter { it.folderId in ids }
                .forEach { File(Store.dir(getApplication<Application>()), it.fileName).delete() }
            dao.deleteFolder(f)
        }
    }

    // ------------------------------------------------------------ kunci folder

    fun verifyPin(pin: String): Boolean = PinStore.verify(getApplication<Application>(), pin)

    fun setPin(pin: String) {
        PinStore.set(getApplication<Application>(), pin)
        hasPin = true
    }

    fun setLocked(f: Folder, locked: Boolean) {
        viewModelScope.launch {
            dao.updateFolder(f.copy(locked = locked))
            if (locked) unlocked.value = unlocked.value - f.id
        }
    }

    /** Dipanggil setelah PIN benar: buka folder ini dan semua induknya yang terkunci. */
    fun unlockChain(id: Long) {
        val add = pathOf(folders.value, id).filter { it.locked }.map { it.id }
        unlocked.value = unlocked.value + add
    }

    fun relockAll() { unlocked.value = emptySet() }

    /** Hapus PIN: semua kunci folder dilepas. */
    fun removePin() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.unlockAll()
            PinStore.clear(getApplication<Application>())
            unlocked.value = emptySet()
            withContext(Dispatchers.Main) { hasPin = false }
        }
    }

    /** Lupa PIN: PIN dihapus, folder terkunci beserta isinya dihapus permanen. */
    fun resetPin() {
        viewModelScope.launch(Dispatchers.IO) {
            val fs = folders.value
            val lockedFolders = fs.filter { it.locked }
            val ids = lockedFolders.flatMap { subtreeIds(fs, it.id) }.toSet()
            documents.value.filter { it.folderId in ids }
                .forEach { File(Store.dir(getApplication<Application>()), it.fileName).delete() }
            lockedFolders.forEach { dao.deleteFolder(it) }
            PinStore.clear(getApplication<Application>())
            unlocked.value = emptySet()
            withContext(Dispatchers.Main) { hasPin = false }
        }
    }
}
