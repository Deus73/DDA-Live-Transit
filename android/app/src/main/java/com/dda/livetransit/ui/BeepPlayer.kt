package com.dda.livetransit.ui

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper

object BeepPlayer {
    data class Beep(val name: String, val tones: List<Pair<Int, Int>>) // (toneType, durationMs)

    val beeps: List<Beep> = listOf(
        Beep("OV", listOf(ToneGenerator.TONE_PROP_ACK to 150, ToneGenerator.TONE_PROP_BEEP to 120)),
        Beep("Kort", listOf(ToneGenerator.TONE_PROP_BEEP to 120)),
        Beep("Dubbel", listOf(ToneGenerator.TONE_PROP_BEEP to 90, ToneGenerator.TONE_PROP_BEEP to 90)),
        Beep("Check-in", listOf(ToneGenerator.TONE_SUP_DIAL to 120, ToneGenerator.TONE_PROP_ACK to 180)),
        Beep("Zacht", listOf(ToneGenerator.TONE_PROP_BEEP2 to 180)),
        Beep("Tripel", listOf(ToneGenerator.TONE_PROP_BEEP to 70, ToneGenerator.TONE_PROP_BEEP to 70, ToneGenerator.TONE_PROP_BEEP to 70)),
        Beep("Hoog", listOf(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD to 140)),
        Beep("Laag-Hoog", listOf(ToneGenerator.TONE_PROP_BEEP2 to 120, ToneGenerator.TONE_PROP_ACK to 140)),
        Beep("Gate", listOf(ToneGenerator.TONE_SUP_CONFIRM to 200)),
        Beep("DDA", listOf(ToneGenerator.TONE_PROP_ACK to 100, ToneGenerator.TONE_PROP_BEEP to 80, ToneGenerator.TONE_PROP_ACK to 140)),
    )

    fun play(index: Int, volume: Int = 80) {
        val beep = beeps[index.coerceIn(0, beeps.lastIndex)]
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, volume.coerceIn(0, 100))
            val h = Handler(Looper.getMainLooper())
            var delay = 0L
            beep.tones.forEachIndexed { i, (tone, dur) ->
                h.postDelayed({ runCatching { tg.startTone(tone, dur) } }, delay)
                delay += dur.toLong() + 40L
            }
            h.postDelayed({ runCatching { tg.release() } }, delay + 120L)
        }
    }
}
