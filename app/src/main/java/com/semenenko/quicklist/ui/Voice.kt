package com.semenenko.quicklist.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import com.semenenko.quicklist.R

/**
 * Silences the system beeps while the Google voice dialog is shown. The muted streams are stored,
 * so they are restored even if the app is killed in the meantime ([restore] runs at app start).
 */
class BeepMuter(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val unmuteRunnable = Runnable { restore(context) }

    fun mute() {
        handler.removeCallbacks(unmuteRunnable)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY, "").orEmpty().isNotEmpty()) return
        val muted = mutableListOf<Int>()
        for (s in STREAMS) {
            try {
                if (!audio.isStreamMute(s)) {
                    audio.adjustStreamVolume(s, AudioManager.ADJUST_MUTE, 0)
                    muted.add(s)
                }
            } catch (_: SecurityException) {
            }
        }
        prefs.edit { putString(KEY, muted.joinToString(",")) }
    }

    /** Unmute shortly after the dialog closes, so the "end of speech" beep is silenced too. */
    fun scheduleUnmute() {
        handler.removeCallbacks(unmuteRunnable)
        handler.postDelayed(unmuteRunnable, 700)
    }

    fun release() {
        handler.removeCallbacks(unmuteRunnable)
        restore(context)
    }

    companion object {
        private const val PREFS = "beep_muter"
        private const val KEY = "streams"
        private val STREAMS = listOf(AudioManager.STREAM_MUSIC, AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM)

        fun restore(context: Context) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY, "").orEmpty()
            if (saved.isEmpty()) return
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            saved.split(",").mapNotNull { it.toIntOrNull() }.forEach {
                try {
                    audio.adjustStreamVolume(it, AudioManager.ADJUST_UNMUTE, 0)
                } catch (_: SecurityException) {
                }
            }
            prefs.edit { putString(KEY, "") }
        }
    }
}

/** Capitalizes the first letter and every letter that follows . ! ? (used for dictated text only). */
fun capitalizeSentences(text: String, startNew: Boolean): String {
    val sb = StringBuilder(text.length)
    var capitalizeNext = startNew
    for (ch in text) {
        if (capitalizeNext && ch.isLetter()) {
            sb.append(ch.uppercaseChar())
            capitalizeNext = false
        } else {
            sb.append(ch)
            if (ch.isLetter() || ch.isDigit()) capitalizeNext = false
        }
        if (ch == '.' || ch == '!' || ch == '?') capitalizeNext = true
    }
    return sb.toString()
}

/** Appends dictated text to what is already typed (never replaces it). */
fun appendSpoken(existing: String, spoken: String, separator: String = " "): String {
    val s = spoken.trim()
    if (s.isEmpty()) return existing
    val trimmed = existing.trimEnd()
    val startNew = trimmed.isEmpty() || trimmed.last() in ".!?" || separator.contains('\n')
    val text = capitalizeSentences(s, startNew)
    if (trimmed.isEmpty()) return text
    val sep = when {
        existing.last().isWhitespace() -> ""
        trimmed.last() in ".!?,;" -> " "
        else -> separator
    }
    return existing + sep + text
}

/**
 * Trailing actions for a text field: a clear (x) button while there is text, and a microphone
 * that opens the Google voice input dialog. Dictated text is added to the existing text.
 */
@Composable
fun VoiceFieldActions(
    text: String,
    onTextChange: (String) -> Unit,
    muteBeep: () -> Boolean,
    separator: String = " ",
    showMic: Boolean = true
) {
    val context = LocalContext.current
    val currentText by rememberUpdatedState(text)
    val currentOnChange by rememberUpdatedState(onTextChange)
    val muter = remember { BeepMuter(context) }
    DisposableEffect(Unit) { onDispose { muter.release() } }

    val unavailable = stringResource(R.string.voice_unavailable)
    val prompt = stringResource(R.string.voice_prompt)

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        muter.scheduleUnmute()
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) currentOnChange(appendSpoken(currentText, spoken, separator))
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (text.isNotEmpty()) {
            IconButton(onClick = { onTextChange("") }) {
                Icon(
                    Icons.Default.Clear,
                    contentDescription = stringResource(R.string.clear),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showMic) {
            IconButton(onClick = {
                if (muteBeep()) muter.mute()
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, context.resources.configuration.locales[0].toLanguageTag())
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
                try {
                    launcher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                    muter.scheduleUnmute()
                    Toast.makeText(context, unavailable, Toast.LENGTH_SHORT).show()
                }
            }) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = stringResource(R.string.voice),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
