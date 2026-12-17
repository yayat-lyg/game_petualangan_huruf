package com.petualanganhuruf.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "petualangan_huruf")

/** Penyimpanan lokal (di perangkat saja) untuk pengaturan dan progres anak. */
class AppRepository(private val context: Context) {

    private object K {
        val mode = stringPreferencesKey("letter_mode")
        val voice = booleanPreferencesKey("voice_on")
        val sfx = booleanPreferencesKey("sfx_on")
        val music = booleanPreferencesKey("music_on")
        val rate = floatPreferencesKey("speech_rate")
        val minutes = intPreferencesKey("session_minutes")
        val stage = intPreferencesKey("stage")
        val stage4 = booleanPreferencesKey("stage4_unlocked")
        val material = stringPreferencesKey("material_choice")
        val custom = stringPreferencesKey("custom_letters")
        val reminders = booleanPreferencesKey("reminders_on")
        val tapToTalk = booleanPreferencesKey("tap_to_talk")
        val progress = stringPreferencesKey("progress_json")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        val d = Settings()
        Settings(
            letterMode = p[K.mode]?.let { v -> LetterMode.entries.firstOrNull { it.name == v } } ?: d.letterMode,
            voiceOn = p[K.voice] ?: d.voiceOn,
            sfxOn = p[K.sfx] ?: d.sfxOn,
            musicOn = p[K.music] ?: d.musicOn,
            speechRate = p[K.rate] ?: d.speechRate,
            sessionMinutes = p[K.minutes] ?: d.sessionMinutes,
            stage = (p[K.stage] ?: d.stage).coerceIn(1, Curriculum.stages.size),
            stage4Unlocked = p[K.stage4] ?: d.stage4Unlocked,
            materialChoice = p[K.material]?.let { v -> MaterialChoice.entries.firstOrNull { it.name == v } } ?: d.materialChoice,
            customLetters = p[K.custom]?.toSet()?.filter { it.isLetter() }?.toSet() ?: d.customLetters,
            remindersOn = p[K.reminders] ?: d.remindersOn,
            tapToTalk = p[K.tapToTalk] ?: d.tapToTalk,
        )
    }

    val progress: Flow<Progress> = context.dataStore.data.map { Progress.fromJson(it[K.progress]) }

    suspend fun saveSettings(s: Settings) {
        context.dataStore.edit { p ->
            p[K.mode] = s.letterMode.name
            p[K.voice] = s.voiceOn
            p[K.sfx] = s.sfxOn
            p[K.music] = s.musicOn
            p[K.rate] = s.speechRate
            p[K.minutes] = s.sessionMinutes
            p[K.stage] = s.stage
            p[K.stage4] = s.stage4Unlocked
            p[K.material] = s.materialChoice.name
            p[K.custom] = s.customLetters.sorted().joinToString("")
            p[K.reminders] = s.remindersOn
            p[K.tapToTalk] = s.tapToTalk
        }
    }

    /** Perbarui progres secara atomik. */
    suspend fun updateProgress(f: (Progress) -> Progress) {
        context.dataStore.edit { p ->
            p[K.progress] = f(Progress.fromJson(p[K.progress])).toJson()
        }
    }

    suspend fun resetProgress() {
        context.dataStore.edit { it.remove(K.progress) }
    }

    companion object {
        fun currentSessionKey(): String {
            val c = Calendar.getInstance()
            return sessionKeyFor(
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY),
            )
        }
    }
}
