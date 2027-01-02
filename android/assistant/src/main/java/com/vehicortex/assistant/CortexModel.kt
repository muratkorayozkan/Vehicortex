package com.vehicortex.assistant

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipInputStream

/** Import only model data from the user's explicitly selected Vosk ZIP. Never executes archive entries. */
object CortexModel {
    const val NAME = "vosk-model-small-tr-0.3"
    private const val MAX_BYTES = 180L * 1024 * 1024
    private val importing = java.util.concurrent.atomic.AtomicBoolean()
    @JvmStatic fun installing(): Boolean = importing.get()
    private fun root(context: Context) = File(context.noBackupFilesDir, "cortex")
    @JvmStatic fun directory(context: Context) = File(root(context), NAME)
    @JvmStatic fun ready(context: Context): Boolean = File(directory(context), ".ready").isFile

    @JvmStatic fun install(context: Context, uri: Uri) {
        check(importing.compareAndSet(false,true))
        try { installArchive(context,uri) } finally { importing.set(false) }
    }

    private fun installArchive(context: Context, uri: Uri) {
        val parent = root(context)
        check(parent.mkdirs() || parent.isDirectory)
        val target = directory(context)
        check(!ready(context)) // Removal/replacement is explicit.
        val staging = File(parent, "$NAME.staging")
        staging.deleteRecursively()
        check(staging.mkdir())
        var bytes = 0L
        var entries = 0
        try {
            val input = requireNotNull(context.contentResolver.openInputStream(uri))
            ZipInputStream(input.buffered()).use { zip ->
                val buffer = ByteArray(32768)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    check(++entries <= 512)
                    val relative = requireNotNull(CortexPolicy.modelEntry(entry.name,NAME))
                    if (relative.isNotEmpty()) {
                        val out = File(staging, relative)
                        check(out.canonicalPath.startsWith(staging.canonicalPath + File.separator))
                        if (entry.isDirectory) { check(out.mkdirs() || out.isDirectory); check(zip.read() == -1) }
                        else {
                            check(!out.exists() && out.parentFile?.let { it.mkdirs() || it.isDirectory } == true)
                            out.outputStream().buffered().use { stream ->
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    bytes += count
                                    check(bytes <= MAX_BYTES)
                                    stream.write(buffer, 0, count)
                                }
                            }
                        }
                    } else { check(entry.isDirectory); check(zip.read() == -1) }
                    zip.closeEntry()
                }
            }
            val modern = File(staging,"am/final.mdl").isFile && File(staging,"conf/model.conf").isFile && File(staging,"graph").isDirectory
            val legacy = File(staging,"final.mdl").isFile && File(staging,"mfcc.conf").isFile
            check(modern || legacy)
            // Check that the native recognizer can actually load the model before exposing it.
            org.vosk.Model(staging.absolutePath).use { model -> org.vosk.Recognizer(model, 16000f).use {} }
            File(staging, ".ready").writeText("1")
            check(!target.exists() && staging.renameTo(target))
        } finally { staging.deleteRecursively() }
    }

    @JvmStatic fun remove(context: Context): Boolean = !installing() && directory(context).deleteRecursively()
}
