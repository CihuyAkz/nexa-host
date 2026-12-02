package com.nexahost.app.storage

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

object SafeFiles {
    fun deleteRecursivelyNoFollow(target: File): Boolean {
        val path = target.toPath()
        if (!Files.exists(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return true
        return runCatching {
            Files.walkFileTree(path, object : SimpleFileVisitor<Path>() {
                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    Files.delete(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                    if (exc != null) throw exc
                    Files.delete(dir)
                    return FileVisitResult.CONTINUE
                }
            })
            true
        }.getOrDefault(false)
    }

    fun writeTextAtomically(target: File, text: String) {
        val directory = target.parentFile ?: throw IOException("Missing parent directory.")
        val temporary = File(directory, ".${target.name}.nexahost-saving")
        try {
            temporary.writeText(text, Charsets.UTF_8)
            if (!temporary.renameTo(target)) {
                target.writeText(text, Charsets.UTF_8)
            }
        } finally {
            temporary.delete()
        }
    }
}
