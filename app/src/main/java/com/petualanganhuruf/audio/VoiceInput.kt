package com.petualanganhuruf.audio

/** Sumber input suara untuk game Balon Huruf. Semua pemanggilan dari thread utama. */
interface VoiceInput {
    /** Nama mode untuk ditampilkan saat uji coba. */
    val label: String
    val onDevice: Boolean
    /** False bila HP tidak punya layanan pengenal suara sama sekali. */
    fun start(): Boolean
    fun stop()
    fun destroy()
}
