package com.nexahost.app.runtime

import com.nexahost.app.data.ServerConfig
import java.io.File

object ServerPropertiesWriter {
    fun apply(directory: File, server: ServerConfig) {
        val file = File(directory, "server.properties")
        val values = linkedMapOf<String, String>()
        if (file.isFile) {
            file.readLines().forEach { line ->
                val separator = line.indexOf('=')
                if (separator > 0 && !line.trimStart().startsWith("#")) {
                    values[line.substring(0, separator).trim()] = line.substring(separator + 1)
                }
            }
        }
        values["server-port"] = server.port.toString()
        values["max-players"] = server.maxPlayers.toString()
        if (!values.containsKey("motd")) values["motd"] = server.name.replace('\n', ' ').replace('\r', ' ')
        if (!values.containsKey("online-mode")) values["online-mode"] = "true"
        if (!values.containsKey("enable-rcon")) values["enable-rcon"] = "false"
        val temporary = File(directory, "server.properties.tmp")
        temporary.writeText(values.entries.joinToString("\n") { "${it.key}=${it.value}" } + "\n")
        if (!temporary.renameTo(file)) {
            file.writeText(temporary.readText())
            temporary.delete()
        }
    }
}
