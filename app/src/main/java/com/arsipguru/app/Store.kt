package com.arsipguru.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.app.ShareCompat
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

data class Imported(val name: String, val stored: String, val mime: String, val size: Long)

/** Semua file disimpan di penyimpanan internal aplikasi (privat, offline). */
object Store {
    fun dir(c: Context): File = File(c.filesDir, "arsip").apply { mkdirs() }

    private fun guessMime(name: String): String? =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())

    /** Tipe file yang benar untuk dibagikan/dibuka (tidak pernah "octet-stream" bila ekstensinya dikenal). */
    fun mimeOf(d: Doc): String {
        if (d.mime.isNotBlank() && d.mime != "application/octet-stream") return d.mime
        return guessMime(d.fileName) ?: "application/octet-stream"
    }

    fun import(c: Context, uri: Uri, forcedName: String? = null, forcedMime: String? = null): Imported {
        var name: String? = forcedName
        if (name == null) {
            c.contentResolver.query(uri, null, null, null, null)?.use { cur ->
                if (cur.moveToFirst()) {
                    val i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0) name = cur.getString(i)
                }
            }
        }
        val display = name ?: "Dokumen"
        val ext = display.substringAfterLast('.', "")
        val reported = c.contentResolver.getType(uri)
        val mime = forcedMime
            ?: reported?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: guessMime(display)
            ?: "application/octet-stream"
        val stored = UUID.randomUUID().toString() + if (ext.isNotEmpty()) ".$ext" else ""
        val out = File(dir(c), stored)
        c.contentResolver.openInputStream(uri)!!.use { input ->
            out.outputStream().use { input.copyTo(it) }
        }
        return Imported(display, stored, mime, out.length())
    }

    /** Salinan sementara dengan nama yang rapi, supaya penerima melihat judul asli. */
    fun shareUri(c: Context, d: Doc): Uri {
        val folder = File(c.cacheDir, "share/${d.id}").apply { mkdirs() }
        val ext = d.fileName.substringAfterLast('.', "")
        val safe = d.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(80).ifBlank { "dokumen" }
        val f = File(folder, if (ext.isEmpty()) safe else "$safe.$ext")
        File(dir(c), d.fileName).copyTo(f, overwrite = true)
        return FileProvider.getUriForFile(c, "${c.packageName}.fileprovider", f)
    }

    fun clearShare(c: Context) {
        File(c.cacheDir, "share").deleteRecursively()
    }

    fun sendShare(c: Context, docs: List<Doc>, uris: List<Uri>) {
        if (uris.isEmpty()) return
        try {
            val types = docs.map { mimeOf(it) }.distinct()
            val b = ShareCompat.IntentBuilder(c)
                .setType(if (types.size == 1) types[0] else "*/*")
                .setChooserTitle("Bagikan dokumen")
            if (docs.size == 1) b.setSubject(docs[0].title)
            uris.forEach { b.addStream(it) }
            b.startChooser()
        } catch (e: Exception) {
            Toast.makeText(c, "Gagal membagikan: ${e.message ?: e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
        }
    }

    fun sendView(c: Context, d: Doc, uri: Uri) {
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeOf(d))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            c.startActivity(i)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(c, "Tidak ada aplikasi untuk membuka berkas ini", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(c, "Gagal membuka: ${e.message ?: e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
        }
    }
}
