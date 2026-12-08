package com.acme.nimbus.domain.text

fun interface TextTransliterator {
    fun transliterate(value: String): String
}
