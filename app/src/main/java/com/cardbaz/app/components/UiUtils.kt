package com.cardbaz.app.components

private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

fun Int.fa(): String = toString().map { if (it.isDigit()) persianDigits[it - '0'] else it }.joinToString("")

fun String.faDigits(): String = map { if (it.isDigit()) persianDigits[it - '0'] else it }.joinToString("")

fun formatClock(seconds: Int): String {
    val minutes = seconds / 60
    val remainder = seconds % 60
    return "${minutes.toString().padStart(2, '0')}:${remainder.toString().padStart(2, '0')}".faDigits()
}