package com.tomatotimer.app.data

import java.time.LocalDate

/**
 * 수확 기록 ↔ CSV 파일. (기록 백업·불러오기)
 * 형식: 첫 줄 머리글 `date,minutes,label`, 다음 줄부터 `2026-12-04,25,공부`.
 * 엑셀·구글 시트에서도 바로 열려요.
 */
object RecordsCsv {
    const val HEADER = "date,minutes,label"

    fun write(sessions: List<Session>): String = buildString {
        append(HEADER).append("\n")
        sessions.sortedBy { it.epochDay }.forEach { s ->
            append(LocalDate.ofEpochDay(s.epochDay)).append(',')
            append(s.minutes).append(',')
            append(quote(s.label.orEmpty())).append("\n")
        }
    }

    /** CSV를 읽어 기록 목록으로. 읽을 수 없는 줄은 건너뛰어요. 형식이 아예 다르면 null. */
    fun read(text: String): List<Session>? {
        val lines = text.removePrefix("﻿").lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return null
        val body = if (lines.first().trim().lowercase().startsWith("date")) lines.drop(1) else lines
        val out = body.mapNotNull { line ->
            val cells = split(line)
            if (cells.size < 2) return@mapNotNull null
            val day = runCatching { LocalDate.parse(cells[0].trim()).toEpochDay() }.getOrNull() ?: return@mapNotNull null
            val minutes = cells[1].trim().toIntOrNull()?.takeIf { it in 1..600 } ?: return@mapNotNull null
            val label = cells.getOrNull(2)?.let { Prefs.cleanLabel(it) }?.ifEmpty { null }
            Session(day, minutes, label)
        }
        // 기록이 한 줄도 없는데 머리글도 아니면 다른 파일로 봐요.
        if (out.isEmpty() && !lines.first().trim().lowercase().startsWith("date")) return null
        return out
    }

    private fun quote(v: String): String =
        if (v.any { it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    /** 따옴표를 지원하는 간단한 CSV 한 줄 나누기 */
    private fun split(line: String): List<String> {
        val cells = mutableListOf<String>()
        val cur = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                quoted && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { cells.add(cur.toString()); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        cells.add(cur.toString())
        return cells
    }
}
