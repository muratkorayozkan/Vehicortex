package com.vehicortex.assistant

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.util.zip.ZipInputStream

/** Import only model data from an explicitly selected or downloaded Vosk ZIP. Never executes archive entries. */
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
        try { installArchive(context, requireNotNull(context.contentResolver.openInputStream(uri))) } finally { importing.set(false) }
    }

    fun interface Progress { fun update(percent: Int) }

    /** Explicit user action only; fixed official HTTPS origin, no redirects, bounded archive. */
    @JvmStatic fun download(context: Context, progress: Progress) {
        check(importing.compareAndSet(false,true))
        var archive: File? = null
        var connection: HttpsURLConnection? = null
        try {
            check(!ready(context))
            val temp = File.createTempFile("cortex-model-", ".zip", context.cacheDir)
            archive = temp
            val request = URL("https://alphacephei.com/vosk/models/$NAME.zip").openConnection() as HttpsURLConnection
            connection = request
            request.instanceFollowRedirects = false
            request.connectTimeout = 15000
            request.readTimeout = 15000
            request.setRequestProperty("Accept-Encoding", "identity")
            check(request.responseCode == 200)
            val limit = 60L * 1024 * 1024
            val length = request.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            check(length == -1L || length in 1..limit)
            var total = 0L
            var previous = -2
            val deadline = android.os.SystemClock.elapsedRealtime()+300000
            progress.update(0)
            request.inputStream.use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(32768)
                    while (true) {
                        check(android.os.SystemClock.elapsedRealtime() < deadline)
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        check(total <= limit)
                        output.write(buffer, 0, n)
                        val percent = if (length > 0) (total * 100 / length).toInt().coerceIn(0, 99) else -1
                        if (percent != previous) { progress.update(percent); previous = percent }
                    }
                }
            }
            check(total > 0 && (length < 0 || total == length))
            progress.update(100)
            installArchive(context, temp.inputStream())
        } finally {
            connection?.disconnect()
            archive?.delete()
            importing.set(false)
        }
    }

    private fun installArchive(context: Context, input: InputStream) = input.use { archive ->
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
            ZipInputStream(archive.buffered()).use { zip ->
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
