package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object SafeDateFormat {
    private val formatters = ThreadLocal<MutableMap<String, SimpleDateFormat>>()

    fun format(pattern: String, date: Date = Date(), locale: Locale = Locale.getDefault(), timeZone: TimeZone? = null): String {
        val map = formatters.get() ?: mutableMapOf<String, SimpleDateFormat>().also { formatters.set(it) }
        val key = "${pattern}_${locale.toLanguageTag()}_${timeZone?.id ?: "default"}"
        val sdf = map.getOrPut(key) {
            SimpleDateFormat(pattern, locale).apply {
                if (timeZone != null) {
                    this.timeZone = timeZone
                }
            }
        }
        return synchronized(sdf) {
            sdf.format(date)
        }
    }

    fun parse(pattern: String, source: String, locale: Locale = Locale.getDefault()): Date? {
        val map = formatters.get() ?: mutableMapOf<String, SimpleDateFormat>().also { formatters.set(it) }
        val key = "${pattern}_${locale.toLanguageTag()}"
        val sdf = map.getOrPut(key) {
            SimpleDateFormat(pattern, locale)
        }
        return try {
            synchronized(sdf) {
                sdf.parse(source)
            }
        } catch (_: Exception) {
            null
        }
    }
}
