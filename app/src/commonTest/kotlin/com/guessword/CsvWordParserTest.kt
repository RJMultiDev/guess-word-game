package com.guessword

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CsvWordParserTest {
    @Test
    fun parsesStandardTwoColumnCsvWithOptionalHeader() {
        val csv = """
            表演要求,猜词内容
            只能说英语,老乐子韩奕
            捏着鼻子说话,郭老师数学组最帅
        """.trimIndent()

        val parsed = CsvWordParser.parse(csv).getOrThrow()
        assertEquals(listOf("只能说英语", "捏着鼻子说话"), parsed.acts)
        assertEquals(listOf("老乐子韩奕", "郭老师数学组最帅"), parsed.guesses)
    }

    @Test
    fun parsesHeaderlessCsvWithEnglishHeaderSkippedToo() {
        val noHeader = "动作A,词语A\n动作B,词语B"
        val parsedNoHeader = CsvWordParser.parse(noHeader).getOrThrow()
        assertEquals(listOf("动作A", "动作B"), parsedNoHeader.acts)
        assertEquals(listOf("词语A", "词语B"), parsedNoHeader.guesses)

        val engHeader = "Act List,Guess List\nRun,Apple"
        val parsedEngHeader = CsvWordParser.parse(engHeader).getOrThrow()
        assertEquals(listOf("Run"), parsedEngHeader.acts)
        assertEquals(listOf("Apple"), parsedEngHeader.guesses)
    }

    @Test
    fun handlesUtf8BomCrlfQuotedFieldsAndEscapedQuotes() {
        val csv = "\uFEFF\"表演行为\",\"代表含义\"\r\n\"说话，但不发声\",\"她说\"\"你好\"\"\"\r\n\r\n\"转三圈\",\"A,B,C\"\r\n"
        val parsed = CsvWordParser.parse(csv).getOrThrow()
        assertEquals(listOf("说话，但不发声", "转三圈"), parsed.acts)
        assertEquals(listOf("她说\"你好\"", "A,B,C"), parsed.guesses)
    }

    @Test
    fun handlesUnequalColumnLengths() {
        val csv = """
            表演要求,猜词内容
            只能说英语,词1
            ,词2
            ,词3
        """.trimIndent()

        val parsed = CsvWordParser.parse(csv).getOrThrow()
        assertEquals(listOf("只能说英语"), parsed.acts)
        assertEquals(listOf("词1", "词2", "词3"), parsed.guesses)
    }

    @Test
    fun rejectsEmptyCsvOrMissingColumn() {
        assertTrue(CsvWordParser.parse("").isFailure)
        assertTrue(CsvWordParser.parse("表演要求,猜词内容\n").isFailure)
        assertTrue(CsvWordParser.parse("只有表演,\n").isFailure)
        assertTrue(CsvWordParser.parse(",只有猜词\n").isFailure)
    }

    @Test
    fun readsSampleWordsCsvFromDisk() {
        val content = readTextFile("../words.csv")
            .recoverCatching { readTextFile("words.csv").getOrThrow() }
            .getOrThrow()
        val parsed = CsvWordParser.parse(content).getOrThrow()
        assertEquals(13, parsed.acts.size)
        assertEquals(15, parsed.guesses.size)
    }
}
