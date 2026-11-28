package dev.chevrier.terminus.gtfs

import java.io.BufferedReader

/** Lecteur CSV en flux (RFC 4180 : guillemets, guillemets doublés, virgules dans les champs). */
class CsvReader(private val reader: BufferedReader) {
    val header: List<String> = readRecord()?.map { it.removePrefix("﻿").trim() } ?: emptyList()
    private val index = header.withIndex().associate { it.value to it.index }

    fun col(name: String): Int = index[name] ?: -1

    fun records(): Sequence<List<String>> = generateSequence { readRecord() }

    private fun readRecord(): List<String>? {
        val first = reader.readLine() ?: return null
        val fields = mutableListOf<String>()
        val sb = StringBuilder()
        var line: String = first
        var i = 0
        var quoted = false
        while (true) {
            if (i >= line.length) {
                if (quoted) {
                    // Saut de ligne à l'intérieur d'un champ entre guillemets.
                    sb.append('\n')
                    line = reader.readLine() ?: break
                    i = 0
                    continue
                }
                break
            }
            val c = line[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"'); i++
                    } else {
                        quoted = false
                    }
                } else {
                    sb.append(c)
                }
            } else {
                when (c) {
                    '"' -> quoted = true
                    ',' -> { fields += sb.toString(); sb.clear() }
                    else -> sb.append(c)
                }
            }
            i++
        }
        fields += sb.toString()
        return fields
    }
}

fun List<String>.at(i: Int): String = if (i in indices) this[i].trim() else ""
