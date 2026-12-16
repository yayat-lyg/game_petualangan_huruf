package com.petualanganhuruf.audio

import java.security.MessageDigest

/** Nama berkas rekaman suara untuk sebuah kalimat (sama dengan tools/gen_voice.py). */
object PhraseKey {
    fun of(text: String): String {
        val d = MessageDigest.getInstance("MD5").digest(text.trim().toByteArray(Charsets.UTF_8))
        return d.joinToString("") { "%02x".format(it) }.substring(0, 16)
    }
}
