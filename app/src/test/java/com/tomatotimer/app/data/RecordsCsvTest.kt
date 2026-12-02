package com.tomatotimer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RecordsCsvTest {
    private val d = LocalDate.of(2026, 12, 4).toEpochDay()

    @Test
    fun roundTripKeepsLabelsWithCommasAndQuotes() {
        val list = listOf(Session(d, 25, "공부"), Session(d - 1, 50, null), Session(d - 2, 25, "영어, \"회화\""))
        val back = RecordsCsv.read(RecordsCsv.write(list))!!
        assertEquals(list.sortedBy { it.epochDay }, back)
    }

    @Test
    fun headerAndDateFormat() {
        val text = RecordsCsv.write(listOf(Session(d, 25, "업무")))
        assertEquals("date,minutes,label\n2026-12-04,25,업무\n", text)
    }

    @Test
    fun skipsBadLinesAndReadsExcelBom() {
        val text = "﻿date,minutes,label\n2026-12-04,25,공부\nhello,world\n2026-12-03,0,\n2026-12-02,30,\n"
        assertEquals(listOf(Session(d, 25, "공부"), Session(d - 2, 30, null)), RecordsCsv.read(text))
    }

    @Test
    fun rejectsUnrelatedFile() {
        assertNull(RecordsCsv.read("이건 그냥 메모예요\n두 번째 줄"))
        assertNull(RecordsCsv.read(""))
    }
}
