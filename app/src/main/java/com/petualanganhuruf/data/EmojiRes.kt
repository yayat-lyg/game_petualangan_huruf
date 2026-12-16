package com.petualanganhuruf.data

/** Nama sumber daya gambar untuk sebuah emoji (sama dengan tools/get_emoji.py). */
object EmojiRes {
    fun name(emoji: String): String {
        val cps = emoji.codePoints().toArray().filter { it != 0xFE0F }
        return "emoji_" + cps.joinToString("_") { Integer.toHexString(it) }
    }
}
