package com.noshare.keyboard

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** Only the single Rime worker may enter this object. */
internal object NativeRime {
    private external fun open(dir: String): Boolean
    private external fun query(input: String): ByteArray

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    fun prepare(home: File, asset: (String) -> InputStream): Boolean {
        val manifest = asset("manifest.txt").bufferedReader().use { it.readText() }
        val version = MessageDigest.getInstance("SHA-256").digest(manifest.toByteArray()).hex().take(16)
        val dir = File(home, "pure-$version")
        check(dir.isDirectory || dir.mkdirs())
        val buffer = ByteArray(128 * 1024)
        val names = mutableSetOf<String>()
        for (line in manifest.lineSequence().filter { it.isNotBlank() }) {
            val (hash, length, name) = line.split(" ")
            require(name.matches(Regex("[a-z0-9_.-]+")) && name != "..")
            names.add(name)
            val target = File(dir, name)
            val temp = File(dir, "$name.part")
            val digest = MessageDigest.getInstance("SHA-256")
            fun read(source: InputStream, sink: java.io.OutputStream? = null): Boolean {
                digest.reset()
                source.use {
                    while (true) {
                        val n = it.read(buffer)
                        if (n < 0) break
                        digest.update(buffer, 0, n)
                        sink?.write(buffer, 0, n)
                    }
                }
                return digest.digest().hex() == hash
            }
            if (target.isFile && target.length() == length.toLong() && read(target.inputStream())) continue
            try {
                temp.outputStream().use { check(read(asset(name), it)) }
                check(temp.length() == length.toLong() && temp.renameTo(target))
            } finally {
                if (temp.exists()) temp.delete()
            }
        }
        check(names == setOf("default.yaml", "wanxiang_pure.schema.yaml", "wanxiang_pure.prism.bin",
            "wanxiang_pure.table.bin", "wanxiang_pure.reverse.bin", "wanxiang-lts-zh-hans.gram"))
        System.loadLibrary("noshare_rime")
        return open(dir.absolutePath) && candidates("nihao").contains("你好")
    }

    fun candidates(code: String): List<String> =
        query(code).decodeToString().lineSequence().filter { it.isNotBlank() }.distinct().toList()
}
