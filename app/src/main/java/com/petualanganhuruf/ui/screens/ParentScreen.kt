package com.petualanganhuruf.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.audio.VoiceStatus
import com.petualanganhuruf.data.Curriculum
import com.petualanganhuruf.data.Insights
import com.petualanganhuruf.data.ItemKey
import com.petualanganhuruf.data.LetterMode
import com.petualanganhuruf.data.Mastery
import com.petualanganhuruf.data.MaterialChoice
import com.petualanganhuruf.data.Settings
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.components.RoundButton
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.theme.Palette

private val TABS = listOf("Progres", "Pengaturan", "Jadwal & Saran")

@Composable
fun ParentScreen(vm: AppViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    ScreenFrame(
        background = Palette.lilacGradient,
        title = "Area Orang Tua",
        onBack = vm::back,
        action = { RoundButton("🏠", Palette.White, size = 64.dp, onClick = vm::home) },
    ) {
        Column(Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = tab, containerColor = Color.White.copy(alpha = 0.7f)) {
                TABS.forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, modifier = Modifier.padding(vertical = 10.dp)) {
                        Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Palette.Ink)
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (tab) {
                        0 -> ProgressTab(vm)
                        1 -> SettingsTab(vm)
                        else -> ScheduleTab(vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(22.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ink)
        content()
    }
}

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Ink)

@Composable
private fun Soft(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.InkSoft, fontSize = 14.sp)

// ---------------------------------------------------------------- Progres

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgressTab(vm: AppViewModel) {
    val p by vm.progress.collectAsState()
    val s by vm.settings.collectAsState()
    val all = Curriculum.letters.map { it.upper }
    val counts = Insights.countByMastery(p, all)
    val repeat = Insights.needsRepeat(p, all)
    val pairs = Insights.pairsRecognized(p, all)
    val favL = Insights.favoriteLetters(p)
    val favG = Insights.favoriteGames(p)

    Card("Ringkasan huruf (A–Z)") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Mastery.entries.forEach { m ->
                Row(
                    Modifier.background(Color(m.color), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { Text("${counts[m]} • ${m.label}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.Ink) }
            }
        }
        Soft("Status ditentukan dari beberapa kesempatan di sesi berbeda, bukan dari satu jawaban benar saja.")
    }

    Card("Status per huruf") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            all.forEach { c ->
                val m = Insights.letterMastery(p, c)
                Box(
                    Modifier.background(Color(m.color), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
                ) { Text("$c${c.lowercaseChar()}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Ink) }
            }
        }
    }

    Card("Perlu diulang") {
        if (repeat.isEmpty()) Body("Belum ada huruf yang perlu diulang secara khusus.")
        else Body(repeat.joinToString(", ") { "$it${it.lowercaseChar()}" })
    }

    Card("Pasangan huruf besar–kecil yang sudah dikenali") {
        if (pairs.isEmpty()) Body("Belum ada. Coba permainan \"Cocokkan Huruf\" dan \"Pasangan Huruf\".")
        else Body(pairs.joinToString(", ") { "$it–${it.lowercaseChar()}" })
    }

    Card("Kata & suku kata") {
        val words = Curriculum.words.filter { p.mastery(ItemKey.word(it.word)) >= Mastery.EMERGING }
        val syl = Curriculum.syllablesUpToStage(4).filter { p.mastery(ItemKey.syllable(it)) >= Mastery.EMERGING }
        Body("Kata mulai dikenali: " + if (words.isEmpty()) "belum ada" else words.joinToString(", ") { it.word })
        Body("Suku kata mulai dikenali: " + if (syl.isEmpty()) "belum ada" else syl.joinToString(", "))
        Soft("Mengenali gambar kata belum berarti anak sudah bisa membaca.")
    }

    Card("Aktivitas & materi favorit") {
        Body("Sesi bermain: ${p.sessionsPlayed}  •  Stiker: ${p.stickers}")
        Body("Permainan selesai: " + p.gamesCompleted.entries.filter { it.value > 0 }
            .joinToString(", ") { "${it.key.title} ×${it.value}" }.ifEmpty { "belum ada" })
        Body("Permainan favorit: " + favG.joinToString(", ") { it.title }.ifEmpty { "belum terlihat" })
        Body("Huruf yang sering dibuka: " + favL.joinToString(", ") { "$it${it.lowercaseChar()}" }.ifEmpty { "belum terlihat" })
    }

    Card("Saran latihan berikutnya") {
        Insights.recommendations(p, s).forEach { Body("• $it") }
    }
}

// ---------------------------------------------------------------- Pengaturan

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = Palette.Ink)
        Switch(checked, onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsTab(vm: AppViewModel) {
    val s by vm.settings.collectAsState()
    val voice by vm.voiceStatus.collectAsState()
    var confirmReset by remember { mutableStateOf(false) }
    fun upd(f: (Settings) -> Settings) = vm.updateSettings(f)

    Card("Mode huruf") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LetterMode.entries.forEach { m ->
                FilterChip(selected = s.letterMode == m, onClick = { upd { it.copy(letterMode = m) } }, label = { Text(m.title) })
            }
        }
    }

    Card("Suara & musik") {
        SwitchRow("Suara pemandu (ucapan)", s.voiceOn) { v -> upd { it.copy(voiceOn = v) } }
        SwitchRow("Efek suara", s.sfxOn) { v -> upd { it.copy(sfxOn = v) } }
        SwitchRow("Musik latar", s.musicOn) { v -> upd { it.copy(musicOn = v) } }
        SwitchRow("Balon Huruf: tahan tombol mikrofon untuk bicara (mati = mendengar terus)", s.tapToTalk) { v -> upd { it.copy(tapToTalk = v) } }
        var rate by remember(s.speechRate) { mutableStateOf(s.speechRate) }
        Body("Kecepatan bicara: ${"%.1f".format(rate)}x (lebih pelan lebih mudah diikuti)")
        Slider(
            value = rate, onValueChange = { rate = it }, valueRange = 0.5f..1.2f,
            onValueChangeFinished = { upd { it.copy(speechRate = rate) } },
        )
        if (vm.speaker.clipCount > 0) {
            Soft("Suara pemandu memakai rekaman suara AI bawaan aplikasi (intonasi alami, tanpa internet). Suara bawaan HP hanya dipakai bila ada kalimat tanpa rekaman.")
        }
        Soft(
            "Game Balon Huruf memakai mikrofon agar anak bisa menyebut huruf. Izin mikrofon baru diminta saat game itu dibuka, " +
                "suara tidak direkam atau disimpan oleh aplikasi, dan aplikasi tidak punya akses internet. Pengenalan suara dilakukan oleh " +
                "layanan suara bawaan HP; di Android 13+ dengan model bahasa terpasang, prosesnya sepenuhnya di HP. " +
                "Bila izin ditolak, game tetap bisa dimainkan dengan sentuhan.",
        )
        Soft(
            when (voice) {
                VoiceStatus.INDONESIAN -> "Suara bahasa Indonesia siap dipakai."
                VoiceStatus.FALLBACK -> "Suara bahasa Indonesia belum terpasang di perangkat ini. Buka Pengaturan Android › Text-to-speech, lalu unduh data suara Bahasa Indonesia agar pelafalan benar."
                VoiceStatus.UNAVAILABLE -> "Mesin text-to-speech tidak ditemukan. Pasang Google Text-to-speech dari pengaturan perangkat."
                VoiceStatus.INITIALIZING -> "Menyiapkan suara…"
            },
        )
    }

    Card("Durasi sesi bermain") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3, 5, 10, 15, 0).forEach { m ->
                FilterChip(
                    selected = s.sessionMinutes == m,
                    onClick = { upd { it.copy(sessionMinutes = m) } },
                    label = { Text(if (m == 0) "Tanpa batas" else "$m menit") },
                )
            }
        }
        Soft("Setelah waktu habis, Kiko mengajak istirahat dengan lembut. Anak boleh memilih lanjut sebentar.")
    }

    Card("Tahap belajar (fleksibel, tidak otomatis naik)") {
        Curriculum.stages.forEach { st ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = s.stage == st.number,
                    onClick = { upd { it.copy(stage = st.number, stage4Unlocked = it.stage4Unlocked || st.number == 4) } },
                    label = { Text("Tahap ${st.number}") },
                )
                Column(Modifier.padding(start = 10.dp)) {
                    Body("${st.title} (${st.days})${if (st.optional) " – opsional" else ""}")
                    Soft(st.activities.joinToString(" • "))
                }
            }
        }
        SwitchRow("Buka permainan Gabung Bunyi (tahap 4)", s.stage4Unlocked) { v -> upd { it.copy(stage4Unlocked = v) } }
        Soft("Tahap 4 sebaiknya dibuka hanya jika anak sudah nyaman mengenali huruf.")
    }

    Card("Materi huruf yang dikenalkan") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MaterialChoice.entries.forEach { m ->
                FilterChip(selected = s.materialChoice == m, onClick = { upd { it.copy(materialChoice = m) } }, label = { Text(m.label) })
            }
        }
        if (s.materialChoice == MaterialChoice.CUSTOM) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Curriculum.letters.forEach { info ->
                    val on = info.upper in s.customLetters
                    FilterChip(
                        selected = on,
                        onClick = {
                            upd { cur ->
                                val set = if (on) cur.customLetters - info.upper else cur.customLetters + info.upper
                                cur.copy(customLetters = set)
                            }
                        },
                        label = { Text("${info.upper}${info.lower}") },
                    )
                }
            }
        }
        Soft("Huruf aktif sekarang: " + s.activeLetters().joinToString(" "))
    }

    Card("Pengingat") {
        SwitchRow("Sapaan ajakan bermain di menu utama", s.remindersOn) { v -> upd { it.copy(remindersOn = v) } }
        Soft("Tidak ada notifikasi paksa, tidak ada hukuman atau kehilangan poin jika anak tidak bermain.")
    }

    Card("Reset progres") {
        Soft("Menghapus semua catatan perkembangan dan stiker. Pengaturan tidak berubah.")
        Button(
            onClick = { confirmReset = true },
            colors = ButtonDefaults.buttonColors(containerColor = Palette.PinkDeep),
        ) { Text("Reset progres") }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset semua progres?") },
            text = { Text("Catatan perkembangan dan stiker akan dihapus dan tidak bisa dikembalikan.") },
            confirmButton = { TextButton({ vm.resetProgress(); confirmReset = false }) { Text("Ya, hapus") } },
            dismissButton = { TextButton({ confirmReset = false }) { Text("Batal") } },
        )
    }
}

// ---------------------------------------------------------------- Jadwal & saran

@Composable
private fun ScheduleTab(vm: AppViewModel) {
    val p by vm.progress.collectAsState()
    val s by vm.settings.collectAsState()
    val stage = Curriculum.stage(s.stage)

    Card("Jadwal bermain yang disarankan") {
        Body("🌅 Pagi: 3 menit")
        Body("☀️ Siang: 3 menit")
        Body("🌙 Malam: 5 menit")
        Soft("Pendek lebih baik daripada lama. Hentikan kapan saja jika anak lelah atau tidak tertarik.")
    }

    Card("Tahap saat ini: Tahap ${stage.number} – ${stage.title}") {
        Body(stage.focus)
        stage.activities.forEach { Body("• $it") }
        if (stage.letters.isNotEmpty()) Body("Huruf: " + stage.letters.joinToString(" ") { "$it${it.lowercaseChar()}" })
        if (stage.words.isNotEmpty()) Body("Kata: " + stage.words.joinToString(", "))
        if (stage.syllables.isNotEmpty()) Body("Suku kata: " + stage.syllables.joinToString(", "))
    }

    Card("Rekomendasi latihan berikutnya") {
        Insights.recommendations(p, s).forEach { Body("• $it") }
    }

    Card("Tips untuk orang tua") {
        Body("• Temani anak dan ulangi ucapan huruf bersama-sama.")
        Body("• Rayakan usaha anak, bukan hanya jawaban yang benar.")
        Body("• Jika anak memilih jawaban lain, tidak apa-apa — permainan tidak pernah menghukum.")
        Body("• Kemampuan setiap anak berbeda. Ikuti kecepatan anak.")
    }
}
