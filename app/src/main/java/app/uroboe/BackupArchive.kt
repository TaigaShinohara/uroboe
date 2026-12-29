package app.uroboe

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A portable ZIP with note metadata and the attachment files referenced by it. */
internal object BackupArchive {
    private const val METADATA = "memos.json"
    private const val ATTACHMENTS = "attachments/"
    private const val MAX_METADATA_BYTES = 64L * 1024 * 1024
    /** 写真の多い書き出しを拒まない件数。それ以上は途中で止める。 */
    private const val MAX_FILES = 4000
    private const val FREE_SPACE_MARGIN_BYTES = 32L * 1024 * 1024

    fun write(
        output: OutputStream,
        metadata: String,
        attachments: Map<String, File>,
        isCancelled: () -> Boolean = { false },
    ) {
        val payload = metadata.toByteArray(Charsets.UTF_8)
        require(payload.size <= MAX_METADATA_BYTES)
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(METADATA))
            copyBounded(payload.inputStream(), zip, MAX_METADATA_BYTES, isCancelled)
            zip.closeEntry()
            for ((name, file) in attachments) {
                require(MemoStore.isLocalAttachmentName(name))
                zip.putNextEntry(ZipEntry(ATTACHMENTS + name))
                file.inputStream().use { copyBounded(it, zip, MemoLogic.MAX_ATTACHMENT_BYTES, isCancelled) }
                zip.closeEntry()
            }
        }
    }

    fun read(
        input: InputStream,
        staging: File,
        isCancelled: () -> Boolean = { false },
        readManifest: (String) -> Map<String, Long>,
    ): Map<String, File> {
        val buffered = BufferedInputStream(input)
        buffered.mark(4)
        val isZip = buffered.read() == 0x50 && buffered.read() == 0x4b
        buffered.reset()
        if (!isZip) {
            require(readManifest(readMetadata(buffered, isCancelled)).isEmpty()) { "This JSON backup has no attachment files" }
            return emptyMap()
        }

        val files = mutableMapOf<String, File>()
        ZipInputStream(buffered).use { zip ->
            require(zip.nextEntry?.name == METADATA) { "The backup does not start with its metadata" }
            val expectedFiles = readManifest(readMetadata(zip, isCancelled))
            require(expectedFiles.size <= MAX_FILES) { "The backup has too many files" }
            zip.closeEntry()
            while (true) {
                if (isCancelled()) throw java.util.concurrent.CancellationException("restore cancelled")
                val entry = zip.nextEntry ?: break
                require(files.size < MAX_FILES) { "The backup has too many files" }
                require(!entry.isDirectory && entry.name.startsWith(ATTACHMENTS))
                val name = entry.name.removePrefix(ATTACHMENTS)
                require(MemoStore.isLocalAttachmentName(name) && name !in files)
                val size = requireNotNull(expectedFiles[name]) { "Unexpected attachment in the backup" }
                require(size in 0..MemoLogic.MAX_ATTACHMENT_BYTES)
                // 復元のために他のキャッシュを消さない。現時点で書き込める空き容量だけを使う。
                @Suppress("UsableSpace")
                require(staging.usableSpace > size + FREE_SPACE_MARGIN_BYTES) { "Not enough free space" }
                val file = File(staging, name)
                FileOutputStream(file).use { out ->
                    copyBounded(zip, out, size, isCancelled)
                    out.fd.sync()
                }
                require(file.length() == size) { "The attachment size does not match the backup" }
                files[name] = file
                zip.closeEntry()
            }
            require(expectedFiles.keys == files.keys) { "The backup does not contain all attachment files" }
            return files
        }
    }

    private fun readMetadata(input: InputStream, isCancelled: () -> Boolean): String {
        val out = ByteArrayOutputStream()
        copyBounded(input, out, MAX_METADATA_BYTES, isCancelled)
        return out.toString(Charsets.UTF_8.name())
    }

    private fun copyBounded(input: InputStream, output: OutputStream, limit: Long, isCancelled: () -> Boolean) {
        val buffer = ByteArray(64 * 1024)
        var size = 0L
        while (true) {
            if (isCancelled()) throw java.util.concurrent.CancellationException("transfer cancelled")
            val count = input.read(buffer)
            if (count < 0) break
            size += count
            require(size <= limit) { "The backup entry exceeds its size limit" }
            output.write(buffer, 0, count)
        }
    }
}
