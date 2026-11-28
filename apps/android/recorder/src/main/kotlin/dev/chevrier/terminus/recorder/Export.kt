package dev.chevrier.terminus.recorder

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Zippe un enregistrement (dossier racine compris, comme sur iPhone) et ouvre la feuille de partage. */
object Export {
    fun share(context: Context, folder: File) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val zip = File(dir, folder.name + ".zip")
        ZipOutputStream(zip.outputStream().buffered()).use { out ->
            folder.listFiles().orEmpty().filter { it.isFile }.sortedBy { it.name }.forEach { f ->
                out.putNextEntry(ZipEntry("${folder.name}/${f.name}"))
                f.inputStream().use { it.copyTo(out) }
                out.closeEntry()
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", zip)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Exporter ${folder.name}"))
    }
}
