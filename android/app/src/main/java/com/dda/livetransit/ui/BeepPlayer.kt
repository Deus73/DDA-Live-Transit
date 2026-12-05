package com.dda.livetransit.ui

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import com.dda.livetransit.R

object BeepPlayer {
    data class Beep(
        val name: String,
        val tones: List<Pair<Int, Int>> = emptyList(), // (toneType, durationMs)
        val rawRes: Int? = null,
    )

    val beeps: List<Beep> = listOf(
        Beep("OV Piep", rawRes = R.raw.ov_piep),
        Beep("OV Piep Luid", rawRes = R.raw.ov_piep_luid),
        Beep("OV", listOf(ToneGenerator.TONE_PROP_ACK to 150, ToneGenerator.TONE_PROP_BEEP to 120)),
        Beep("Kort", listOf(ToneGenerator.TONE_PROP_BEEP to 120)),
        Beep("Dubbel", listOf(ToneGenerator.TONE_PROP_BEEP to 90, ToneGenerator.TONE_PROP_BEEP to 90)),
        Beep("Check-in", listOf(ToneGenerator.TONE_SUP_DIAL to 120, ToneGenerator.TONE_PROP_ACK to 180)),
        Beep("Zacht", listOf(ToneGenerator.TONE_PROP_BEEP2 to 180)),
        Beep("Tripel", listOf(ToneGenerator.TONE_PROP_BEEP to 70, ToneGenerator.TONE_PROP_BEEP to 70, ToneGenerator.TONE_PROP_BEEP to 70)),
        Beep("Hoog", listOf(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD to 140)),
        Beep("Laag-Hoog", listOf(ToneGenerator.TONE_PROP_BEEP2 to 120, ToneGenerator.TONE_PROP_ACK to 140)),
    )

    fun play(context: Context?, index: Int, volume: Int = 100) {
        val beep = beeps[index.coerceIn(0, beeps.lastIndex)]
        runCatching {
            val am = context?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.let {
                val max = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val target = (max * (volume.coerceIn(0, 100) / 100f)).toInt().coerceIn(0, max)
                it.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
            val raw = beep.rawRes
            if (raw != null && context != null) {
                val mp = MediaPlayer.create(context, raw) ?: return@runCatching
                mp.setAudioStreamType(AudioManager.STREAM_MUSIC)
                mp.setVolume(1f, 1f)
                mp.setOnCompletionListener { runCatching { it.release() } }
                mp.start()
                return@runCatching
            }
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, volume.coerceIn(0, 100))
            val h = Handler(Looper.getMainLooper())
            var delay = 0L
            beep.tones.forEach { (tone, dur) ->
                h.postDelayed({ runCatching { tg.startTone(tone, dur) } }, delay)
                delay += dur.toLong() + 40L
            }
            h.postDelayed({ runCatching { tg.release() } }, delay + 120L)
        }
    }
}
