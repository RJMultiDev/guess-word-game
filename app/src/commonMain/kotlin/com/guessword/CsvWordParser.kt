package com.guessword

data class ParsedWordLists(
    val acts: List<String>,
    val guesses: List<String>,
)

object CsvWordParser {
    private val actHeaders = setOf("act", "acts", "act list", "表演", "表演要求", "表演行为")
    private val guessHeaders = setOf("guess", "guesses", "guess list", "猜词", "猜词内容", "代表含义")

    fun parse(content: String): Result<ParsedWordLists> {
        val cleaned = content.removePrefix("\uFEFF")
        val rows = parseRows(cleaned).filter { row -> row.any { it.isNotBlank() } }
        if (rows.isEmpty()) {
            return Result.failure(IllegalArgumentException("CSV 文件为空，请按“表演要求,猜词内容”每行一组填写"))
        }

        val dataRows = if (isHeaderRow(rows.first())) rows.drop(1) else rows
        val acts = mutableListOf<String>()
        val guesses = mutableListOf<String>()

        for (row in dataRows) {
            val act = row.getOrNull(0)?.trim().orEmpty()
            val guess = row.getOrNull(1)?.trim().orEmpty()
            if (act.isNotEmpty()) acts.add(act)
            if (guess.isNotEmpty()) guesses.add(guess)
        }

        if (acts.isEmpty()) {
            return Result.failure(IllegalArgumentException("未读取到任何“表演要求”（第 1 列为空）"))
        }
        if (guesses.isEmpty()) {
            return Result.failure(IllegalArgumentException("未读取到任何“猜词内容”（第 2 列为空）"))
        }

        return Result.success(ParsedWordLists(acts = acts, guesses = guesses))
    }

    private fun isHeaderRow(row: List<String>): Boolean {
        val col0 = row.getOrNull(0)?.trim()?.lowercase().orEmpty()
        val col1 = row.getOrNull(1)?.trim()?.lowercase().orEmpty()
        return col0 in actHeaders && col1 in guessHeaders
    }

    private fun parseRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            currentField.append('"')
                            i += 1
                        } else {
                            inQuotes = false
                        }
                    } else {
                        currentField.append(c)
                    }
                }
                c == '"' -> {
                    inQuotes = true
                }
                c == ',' -> {
                    currentRow.add(currentField.toString())
                    currentField.setLength(0)
                }
                c == '\r' -> {
                    currentRow.add(currentField.toString())
                    currentField.setLength(0)
                    rows.add(currentRow.toList())
                    currentRow.clear()
                    if (i + 1 < text.length && text[i + 1] == '\n') {
                        i += 1
                    }
                }
                c == '\n' -> {
                    currentRow.add(currentField.toString())
                    currentField.setLength(0)
                    rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> {
                    currentField.append(c)
                }
            }
            i += 1
        }

        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            rows.add(currentRow.toList())
        }

        return rows
    }
}
