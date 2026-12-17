package com.petualanganhuruf.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.petualanganhuruf.audio.Sfx
import com.petualanganhuruf.audio.SoundEngine
import com.petualanganhuruf.audio.Speaker
import com.petualanganhuruf.audio.VoiceStatus
import com.petualanganhuruf.data.AppRepository
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.data.Progress
import com.petualanganhuruf.data.Settings
import com.petualanganhuruf.game.Phrases
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data object Learn : Screen
    data object PlayMenu : Screen
    data class Game(val type: GameType) : Screen
    data object WordBook : Screen
    data object ChildProgress : Screen
    data object ParentGate : Screen
    data object Parent : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val repo = AppRepository(app)
    val sound = SoundEngine(app)
    @Volatile private var speakingNow = false
    @Volatile private var speechEndedAt = 0L
    val speaker = Speaker(app) { speaking ->
        speakingNow = speaking
        if (!speaking) speechEndedAt = android.os.SystemClock.uptimeMillis()
        sound.duck(speaking)
    }

    /** Mikrofon harus mengabaikan suara saat Kiko berbicara (dan sesaat sesudahnya) agar tidak mendengar dirinya sendiri. */
    fun micShouldIgnore(): Boolean =
        speakingNow || android.os.SystemClock.uptimeMillis() - speechEndedAt < 700

    val settings: StateFlow<Settings> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val progress: StateFlow<Progress> = repo.progress.stateIn(viewModelScope, SharingStarted.Eagerly, Progress())
    val voiceStatus: StateFlow<VoiceStatus> get() = speaker.status

    /** Tumpukan navigasi sederhana. */
    val backStack = mutableStateListOf<Screen>(Screen.Home)
    val current: Screen get() = backStack.last()

    /** Waktu bermain aktif sesi ini (detik). */
    var activeSeconds by mutableStateOf(0)
        private set
    var restDue by mutableStateOf(false)
        private set

    var foreground by mutableStateOf(true)
        private set
    private var ticker: Job? = null

    init {
        viewModelScope.launch {
            // Hitung sesi baru (pagi/siang/malam per hari) — tidak ada hukuman bila tidak bermain.
            val key = AppRepository.currentSessionKey()
            repo.updateProgress { p ->
                if (p.lastSessionKey == key) p else p.copy(lastSessionKey = key, sessionsPlayed = p.sessionsPlayed + 1)
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                speaker.enabled = s.voiceOn
                speaker.rate = s.speechRate
                sound.sfxEnabled = s.sfxOn
                sound.setMusicEnabled(s.musicOn)
            }
        }
        startTicker()
    }

    // ---------- navigasi ----------

    fun navigate(screen: Screen) {
        speaker.stop()
        sound.play(Sfx.TAP)
        backStack.add(screen)
    }

    fun replace(screen: Screen) {
        speaker.stop()
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        backStack.add(screen)
    }

    fun back() {
        speaker.stop()
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun home() {
        speaker.stop()
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    // ---------- audio ----------

    fun speak(vararg parts: String) = speaker.speakAll(parts.toList())
    fun speakList(parts: List<String>) = speaker.speakAll(parts)
    fun sfx(s: Sfx) = sound.play(s)

    // ---------- progres ----------

    fun markIntroduced(vararg keys: String) {
        viewModelScope.launch {
            repo.updateProgress { p ->
                keys.fold(p) { acc, k -> acc.update(k) { it.copy(introduced = true, plays = it.plays + 1) } }
            }
        }
    }

    /** Catat jawaban percobaan pertama saja. */
    fun recordAnswer(key: String, correct: Boolean) {
        val session = AppRepository.currentSessionKey()
        viewModelScope.launch {
            repo.updateProgress { p -> p.update(key) { it.recordAttempt(correct, session) } }
        }
    }

    fun completeGame(type: GameType) {
        viewModelScope.launch {
            repo.updateProgress { p ->
                p.copy(
                    gamesCompleted = p.gamesCompleted + (type to ((p.gamesCompleted[type] ?: 0) + 1)),
                    stickers = p.stickers + 1,
                )
            }
        }
    }

    fun updateSettings(f: (Settings) -> Settings) {
        viewModelScope.launch {
            val now = repo.settings.first()
            repo.saveSettings(f(now))
        }
    }

    fun resetProgress() {
        viewModelScope.launch { repo.resetProgress() }
    }

    // ---------- sesi & istirahat ----------

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val scr = current
                val counts = foreground && scr !is Screen.Parent && scr !is Screen.ParentGate
                if (counts) {
                    activeSeconds++
                    val limit = settings.value.sessionMinutes * 60
                    if (limit > 0 && activeSeconds >= limit && !restDue) {
                        restDue = true
                        speaker.speakAll(Phrases.REST)
                    }
                }
            }
        }
    }

    /** Anak/orang tua menyetujui istirahat: kembali ke menu dan mulai sesi baru. */
    fun acceptRest() {
        restDue = false
        activeSeconds = 0
        home()
    }

    /** Lanjut bermain sebentar (tanpa hukuman). */
    fun continueAfterRest() {
        restDue = false
        activeSeconds = 0
        speaker.stop()
    }

    fun onForeground(fg: Boolean) {
        foreground = fg
        sound.onForeground(fg)
        if (!fg) speaker.stop()
    }

    override fun onCleared() {
        speaker.shutdown()
        sound.release()
        super.onCleared()
    }
}
