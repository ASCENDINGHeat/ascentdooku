package com.ascentdooku.sudoku.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundEvent {
    PLACE,
    NOTE,
    MISTAKE,
    HOUSE_COMPLETE,
    PUZZLE_COMPLETE
}

/**
 * Lightweight zero-asset PCM synthesizer for subtle tactile Sudoku audio cues.
 */
class SoundEffectsPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050
    private val pcmCache = ConcurrentHashMap<SoundEvent, ShortArray>()
    private val channel = Channel<SoundEvent>(capacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val released = AtomicBoolean(false)

    init {
        scope.launch {
            for (event in channel) {
                runCatching {
                    val pcm = pcmCache.computeIfAbsent(event) { synthesizeEvent(it) }
                    playPcm(pcm)
                }.onFailure { err ->
                    if (err !is CancellationException) {
                        Log.w("SoundEffectsPlayer", "Playback failed for $event", err)
                    }
                }
            }
        }
    }

    fun play(event: SoundEvent) {
        if (released.get()) return
        channel.trySend(event)
    }

    fun release() {
        if (released.compareAndSet(false, true)) {
            channel.close()
            scope.cancel()
        }
    }

    private fun synthesizeEvent(event: SoundEvent): ShortArray = when (event) {
        SoundEvent.PLACE -> synthesizeTone(freqHz = 460.0, durationMs = 30, volume = 0.22f, decay = 8.0)
        SoundEvent.NOTE -> synthesizeTone(freqHz = 860.0, durationMs = 18, volume = 0.14f, decay = 12.0)
        SoundEvent.MISTAKE -> synthesizeTone(freqHz = 155.0, durationMs = 85, volume = 0.28f, decay = 5.0)
        SoundEvent.HOUSE_COMPLETE -> synthesizeChord(doubleArrayOf(523.25, 659.25), durationMs = 140, volume = 0.20f)
        SoundEvent.PUZZLE_COMPLETE -> synthesizeArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.50), noteMs = 75, volume = 0.24f)
    }

    private fun synthesizeTone(
        freqHz: Double,
        durationMs: Int,
        volume: Float,
        decay: Double
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val env = exp(-decay * progress) * (1.0 - progress)
            val raw = sin(2.0 * PI * freqHz * t) * env * volume
            samples[i] = (raw * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return samples
    }

    private fun synthesizeChord(
        freqs: DoubleArray,
        durationMs: Int,
        volume: Float
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val env = exp(-4.5 * progress) * (1.0 - progress)
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * t)
            }
            val raw = (sum / freqs.size) * env * volume
            samples[i] = (raw * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return samples
    }

    private fun synthesizeArpeggio(
        freqs: DoubleArray,
        noteMs: Int,
        volume: Float
    ): ShortArray {
        val perNote = (sampleRate * noteMs) / 1000
        val total = perNote * freqs.size
        val samples = ShortArray(total)
        for (nIdx in freqs.indices) {
            val f = freqs[nIdx]
            val offset = nIdx * perNote
            for (i in 0 until perNote) {
                val t = i.toDouble() / sampleRate
                val progress = i.toDouble() / perNote
                val env = exp(-3.5 * progress) * (1.0 - progress * 0.6)
                val raw = sin(2.0 * PI * f * t) * env * volume
                samples[offset + i] = (raw * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return samples
    }

    private suspend fun playPcm(samples: ShortArray) {
        val byteLen = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteLen.coerceAtLeast(2048))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = ((samples.size * 1000L) / sampleRate) + 40L
            delay(sleepMs)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}
