package com.guessword

expect fun pickCsvFilePath(): String?

expect fun readTextFile(path: String): Result<String>
