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

    fun write(output: OutputStream, metadata: String, attachments: Map<String, File>) {
        val payload = metadata.toByteArray(Charsets.UTF_8)
        require(payload.size <= MAX_METADATA_BYTES)
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(METADATA))
            zip.write(payload)
            zip.closeEntry()
            for ((name, file) in attachments) {
                require(MemoStore.isLocalAttachmentName(name))
                zip.putNextEntry(ZipEntry(ATTACHMENTS + name))
                file.inputStream().use { copyBounded(it, zip, MemoLogic.MAX_ATTACHMENT_BYTES) }
                zip.closeEntry()
            }
        }
    }

    fun read(input: InputStream, staging: File, readManifest: (String) -> Map<String, Long>): Map<String, File> {
        val buffered = BufferedInputStream(input)
        buffered.mark(4)
        val isZip = buffered.read() == 0x50 && buffered.read() == 0x4b
        buffered.reset()
        if (!isZip) {
            require(readManifest(readMetadata(buffered)).isEmpty()) { "This JSON backup has no attachment files" }
            return emptyMap()
        }

        val files = mutableMapOf<String, File>()
        ZipInputStream(buffered).use { zip ->
            require(zip.nextEntry?.name == METADATA) { "The backup does not start with its metadata" }
            val expectedFiles = readManifest(readMetadata(zip))
            zip.closeEntry()
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory && entry.name.startsWith(ATTACHMENTS))
                val name = entry.name.removePrefix(ATTACHMENTS)
                require(MemoStore.isLocalAttachmentName(name) && name !in files)
                val size = requireNotNull(expectedFiles[name]) { "Unexpected attachment in the backup" }
                require(size in 0..MemoLogic.MAX_ATTACHMENT_BYTES)
                val file = File(staging, name)
                FileOutputStream(file).use { out ->
                    copyBounded(zip, out, size)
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

    private fun readMetadata(input: InputStream): String {
        val out = ByteArrayOutputStream()
        copyBounded(input, out, MAX_METADATA_BYTES)
        return out.toString(Charsets.UTF_8.name())
    }

    private fun copyBounded(input: InputStream, output: OutputStream, limit: Long) {
        val buffer = ByteArray(64 * 1024)
        var size = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            size += count
            require(size <= limit) { "The backup entry exceeds its size limit" }
            output.write(buffer, 0, count)
        }
    }
}
