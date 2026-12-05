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
    )

    fun play(context: Context?, index: Int, volume: Int = 100) {
        val beep = beeps.getOrNull(index.coerceIn(0, beeps.lastIndex)) ?: beeps.first()
        runCatching {
            val am = context?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val vol = volume.coerceIn(0, 100)
            am?.let {
                val max = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val target = (max * (vol / 100f)).toInt().coerceIn(0, max)
                it.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
            val raw = beep.rawRes
            if (raw != null && context != null) {
                val mp = MediaPlayer.create(context, raw) ?: return@runCatching
                mp.setAudioStreamType(AudioManager.STREAM_MUSIC)
                val gain = (vol / 100f).coerceIn(0f, 1f)
                mp.setVolume(gain, gain)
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
