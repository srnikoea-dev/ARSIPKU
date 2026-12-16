@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.arsipguru.app

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val vm: ArchiveViewModel by viewModels()
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ArsipTheme { AppRoot(vm) } }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        // Folder terkunci dikunci lagi bila aplikasi ditinggalkan lebih dari 1 menit
        if (stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > 60_000) vm.relockAll()
    }
}

/* ---------------------------------------------------------------- splash */

@Composable
fun SplashScreen() {
    val dark = isSystemInDarkTheme()
    val bg = if (dark) listOf(Color(0xFF0B1020), Color(0xFF12214A))
    else listOf(Color(0xFFF3F7FF), Color(0xFFDCE9FF))
    val fade = remember { Animatable(0f) }
    val zoom = remember { Animatable(0.85f) }
    LaunchedEffect(Unit) {
        launch { fade.animateTo(1f, tween(700)) }
        launch { zoom.animateTo(1f, tween(800)) }
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(bg))) {
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 36.dp)
                .graphicsLayer { alpha = fade.value; scaleX = zoom.value; scaleY = zoom.value },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.logo_berkasku),
                contentDescription = "Logo BerkasKu",
                modifier = Modifier.size(136.dp).clip(RoundedCornerShape(32.dp))
            )
            Spacer(Modifier.height(26.dp))
            Text(
                "BerkasKu", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Berkas Rapi pekerjaan Jadi Sat Set Jos Jis",
                fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "Dikembangkan oleh Niko EA, M.Pd",
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 36.dp),
            fontSize = 13.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AppRoot(vm: ArchiveViewModel) {
    var splash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (splash) {
            delay(2200)
            splash = false
        }
    }
    Crossfade(targetState = splash, animationSpec = tween(450), label = "splash") { showSplash ->
        if (showSplash) SplashScreen() else MainContent(vm)
    }
}

/* ---------------------------------------------------------------- isi utama */

@Composable
fun MainContent(vm: ArchiveViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val docs by vm.documents.collectAsStateWithLifecycle()
    val lockedIds by vm.lockedIds.collectAsStateWithLifecycle()

    var page by rememberSaveable { mutableIntStateOf(0) }          // 0 beranda, 1 folder, 2 pengaturan
    var current by rememberSaveable { mutableLongStateOf(-1L) }     // folder yang sedang dibuka (-1 = akar)
    var showAdd by remember { mutableStateOf(false) }
    var renameDoc by remember { mutableStateOf<Doc?>(null) }
    var moveDoc by remember { mutableStateOf<Doc?>(null) }
    var deleteList by remember { mutableStateOf<List<Doc>>(emptyList()) }
    var folderEditor by remember { mutableStateOf<FolderEditorState?>(null) }
    var deleteFolder by remember { mutableStateOf<Folder?>(null) }
    var pinPrompt by remember { mutableStateOf<(() -> Unit)?>(null) }   // minta PIN, lalu jalankan aksi
    var createPin by remember { mutableStateOf<(() -> Unit)?>(null) }   // buat PIN, lalu jalankan aksi
    var forgotConfirm by remember { mutableStateOf(false) }

    val curFolder = folders.find { it.id == current }
    val visibleDocs = docs.filter { it.folderId !in lockedIds }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            Toast.makeText(ctx, it, Toast.LENGTH_LONG).show()
            vm.consumeMessage()
        }
    }

    BackHandler(page != 0) { page = 0 }
    BackHandler(page == 1 && current != -1L) { current = curFolder?.parentId ?: -1L }

    // ---- Impor file
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.importUris(uris)
    }

    // ---- Scan dokumen (ML Kit Document Scanner)
    val scanner = remember {
        GmsDocumentScanning.getClient(
            GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(30)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
        )
    }
    val scanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val uri = GmsDocumentScanningResult.fromActivityResultIntent(r.data)?.pdf?.uri
            if (uri != null) {
                // Di dalam folder: PDF langsung tersimpan di folder itu. Di tempat lain: pilih folder.
                val target = if (page == 1 && curFolder != null && curFolder.id !in lockedIds) curFolder.id else null
                vm.importScan(uri, target)
            }
        }
    }
    fun startScan() {
        scanner.getStartScanIntent(ctx as Activity)
            .addOnSuccessListener { scanLauncher.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener {
                Toast.makeText(ctx, "Scanner tidak tersedia. Pastikan Google Play Services aktif.", Toast.LENGTH_LONG).show()
            }
    }
    fun startImport() { picker.launch(arrayOf("*/*")) }

    fun share(list: List<Doc>) {
        scope.launch {
            try {
                val uris = withContext(Dispatchers.IO) { list.map { Store.shareUri(ctx, it) } }
                Store.sendShare(ctx, list, uris)
            } catch (e: Exception) {
                Toast.makeText(ctx, "Gagal membagikan: ${e.message ?: e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun open(d: Doc) {
        scope.launch {
            try {
                val uri = withContext(Dispatchers.IO) { Store.shareUri(ctx, d) }
                Store.sendView(ctx, d, uri)
            } catch (e: Exception) {
                Toast.makeText(ctx, "Gagal membuka: ${e.message ?: e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ---- Kunci folder
    fun requireUnlock(f: Folder, action: () -> Unit) {
        if (f.id in lockedIds) pinPrompt = { vm.unlockChain(f.id); action() } else action()
    }

    fun openFolder(f: Folder) {
        requireUnlock(f) { current = f.id; page = 1 }
    }

    fun toggleLock(f: Folder) {
        if (f.locked) {
            pinPrompt = { vm.setLocked(f, false) }
        } else {
            val doLock: () -> Unit = {
                vm.setLocked(f, true)
                if (f.id in pathOf(folders, current).map { it.id }) {
                    current = f.parentId ?: -1L
                }
            }
            if (vm.hasPin) doLock() else createPin = doLock
        }
    }

    val onDocAction: (Doc, DocAction) -> Unit = { d, a ->
        when (a) {
            DocAction.OPEN -> open(d)
            DocAction.SHARE -> share(listOf(d))
            DocAction.RENAME -> renameDoc = d
            DocAction.MOVE -> moveDoc = d
            DocAction.DELETE -> deleteList = listOf(d)
        }
    }

    val onFolderAction: (Folder, FolderAction) -> Unit = { f, a ->
        when (a) {
            FolderAction.OPEN -> openFolder(f)
            FolderAction.NEW_SUB -> requireUnlock(f) { folderEditor = FolderEditorState(null, f.id) }
            FolderAction.EDIT -> requireUnlock(f) { folderEditor = FolderEditorState(f, f.parentId) }
            FolderAction.TOGGLE_LOCK -> toggleLock(f)
            FolderAction.DELETE -> requireUnlock(f) { deleteFolder = f }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { FloatingNavBar(page, onSelect = { p -> page = p }, onAdd = { showAdd = true }) }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (page) {
                0 -> HomeScreen(
                    folders = folders, docs = visibleDocs, lockedIds = lockedIds,
                    onFolder = { openFolder(it) },
                    onAll = { current = -1L; page = 1 },
                    onSettings = { page = 2 },
                    onScan = { startScan() },
                    onImport = { startImport() },
                    onDocClick = { open(it) },
                    onAction = onDocAction
                )
                1 -> FolderScreen(
                    folders = folders, docs = docs, lockedIds = lockedIds, current = current,
                    onNavigate = { current = it },
                    onOpenFolder = { openFolder(it) },
                    onNewFolder = { parent -> folderEditor = FolderEditorState(null, parent) },
                    onFolderAction = onFolderAction,
                    onUnlock = { f -> requireUnlock(f) {} },
                    onDocClick = { open(it) },
                    onAction = onDocAction,
                    onShareMany = { share(it) },
                    onDeleteMany = { deleteList = it }
                )
                else -> SettingsScreen(
                    hasPin = vm.hasPin,
                    lockedCount = folders.count { it.locked },
                    onCreatePin = { createPin = {} },
                    onChangePin = { pinPrompt = { createPin = {} } },
                    onRemovePin = { pinPrompt = { vm.removePin() } }
                )
            }
        }
    }

    // ---- Sheet "Tambah"
    if (showAdd) {
        ModalBottomSheet(onDismissRequest = { showAdd = false }) {
            Column(
                Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Tambah", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                ActionCard("📷", "Scan dokumen", "Foto kertas jadi PDF rapi, otomatis terpotong") {
                    showAdd = false
                    startScan()
                }
                ActionCard("📂", "Impor dari file", "Pilih PDF, Word, Excel, gambar, dan lainnya") {
                    showAdd = false
                    startImport()
                }
                val parentForNew = if (page == 1 && curFolder != null && curFolder.id !in lockedIds) curFolder.id else null
                ActionCard(
                    "📁",
                    if (parentForNew != null) "Subfolder baru" else "Folder baru",
                    if (parentForNew != null) "Buat folder di dalam \"${curFolder?.name}\"" else "Buat folder utama baru"
                ) {
                    showAdd = false
                    folderEditor = FolderEditorState(null, parentForNew)
                }
            }
        }
    }

    // ---- Pilih folder setelah impor/scan
    if (vm.pending.isNotEmpty()) {
        SaveDialog(
            items = vm.pending,
            tree = flatTree(folders, lockedIds),
            defaultFolder = if (page == 1) current else -1L,
            onCancel = { vm.cancelPending() },
            onSave = { t, f -> vm.savePending(t, f) }
        )
    }

    // ---- Dialog dokumen
    renameDoc?.let { d ->
        TextDialog("Ganti nama dokumen", d.title, { renameDoc = null }) { vm.renameDoc(d, it); renameDoc = null }
    }

    moveDoc?.let { d ->
        AlertDialog(
            onDismissRequest = { moveDoc = null },
            title = { Text("Pindah ke folder") },
            text = { FolderPicker(flatTree(folders, lockedIds), d.folderId) { id -> vm.moveDoc(d, id); moveDoc = null } },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { moveDoc = null }) { Text("Batal") } }
        )
    }

    if (deleteList.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { deleteList = emptyList() },
            title = { Text("Hapus ${deleteList.size} dokumen?") },
            text = { Text("Berkas akan dihapus permanen dari perangkat ini dan tidak bisa dikembalikan.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteDocs(deleteList); deleteList = emptyList() }) {
                    Text("Hapus", color = Danger)
                }
            },
            dismissButton = { TextButton(onClick = { deleteList = emptyList() }) { Text("Batal") } }
        )
    }

    // ---- Dialog folder
    folderEditor?.let { st ->
        FolderEditor(
            initial = st.existing,
            parentLabel = st.parentId?.let { pid -> pathOf(folders, pid).joinToString(" › ") { it.name } },
            onDismiss = { folderEditor = null }
        ) { n, e, c, lock ->
            val doSave: () -> Unit = { vm.saveFolder(st.existing, st.parentId, n, e, c, lock) }
            folderEditor = null
            if (lock && !vm.hasPin) createPin = doSave else doSave()
        }
    }

    deleteFolder?.let { f ->
        val ids = subtreeIds(folders, f.id)
        val nDocs = docs.count { it.folderId in ids }
        val nSub = ids.size - 1
        AlertDialog(
            onDismissRequest = { deleteFolder = null },
            title = { Text("Hapus folder \"${f.name}\"?") },
            text = {
                Text("Folder ini berisi $nSub subfolder dan $nDocs dokumen. Semuanya akan dihapus permanen dan tidak bisa dikembalikan.")
            },
            confirmButton = {
                TextButton(onClick = {
                    if (f.id in pathOf(folders, current).map { it.id }) current = f.parentId ?: -1L
                    vm.deleteFolder(f)
                    deleteFolder = null
                }) { Text("Hapus", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { deleteFolder = null }) { Text("Batal") } }
        )
    }

    // ---- Dialog PIN
    pinPrompt?.let { action ->
        PasswordDialog(
            title = "Masukkan kata sandi",
            onDismiss = { pinPrompt = null },
            onForgot = { forgotConfirm = true },
            verify = { vm.verifyPin(it) },
            onSuccess = { pinPrompt = null; action() }
        )
    }

    createPin?.let { after ->
        CreatePasswordDialog(onDismiss = { createPin = null }) { pin ->
            vm.setPin(pin)
            createPin = null
            after()
        }
    }

    if (forgotConfirm) {
        AlertDialog(
            onDismissRequest = { forgotConfirm = false },
            title = { Text("Lupa kata sandi?") },
            text = {
                Text("Kata sandi akan dihapus dan SEMUA folder terkunci beserta isinya (subfolder dan dokumen) dihapus permanen. Folder yang tidak dikunci tidak terpengaruh.")
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetPin()
                    forgotConfirm = false
                    pinPrompt = null
                    current = -1L
                }) { Text("Hapus & reset", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { forgotConfirm = false }) { Text("Batal") } }
        )
    }
}
