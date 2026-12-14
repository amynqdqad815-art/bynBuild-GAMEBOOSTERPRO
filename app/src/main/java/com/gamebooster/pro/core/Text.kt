package com.gamebooster.pro.core

/** Wraps a value in LRM marks so numbers/percent signs keep their order inside Arabic (RTL) text. */
fun ltr(s: String): String = "\u200E$s\u200E"
