package com.layfate.tinybit.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.layfate.tinybit.engine.Rarity
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Short 8-bit sound effects, synthesised in code (square waves and noise) at the phone's native
 * sample rate and played through one always-open low-latency stream with a small software mixer.
 * A sound starts within one audio buffer (a few milliseconds) of [play], so it lands on the frame
 * that triggered it, and several sounds can overlap without cutting each other off.
 */
class Sfx(context: Context, private val enabled: () -> Boolean) {
    enum class Sound { TAP, TICK, FLIP, COIN, KEEP, ERROR, REVEAL_LOW, REVEAL_MID, REVEAL_HIGH, REVEAL_UR }

    private val audio = context.getSystemService(AudioManager::class.java)
    private val rate = audio?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48_000
    private val burst = (audio?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 256)
        .coerceIn(64, 1024)

    /** Clips are rendered once, off the main thread, as soon as the mixer starts. */
    @Volatile private var clips: Map<Sound, FloatArray> = emptyMap()

    private class Voice(val data: FloatArray, val step: Float, val gain: Float) {
        var pos = 0f
    }

    private val incoming = ConcurrentLinkedQueue<Voice>()
    @Volatile private var running = false

    /** Bumped on every start/stop, so a mixer thread from an older start always exits. */
    @Volatile private var generation = 0

    /** Opens the stream (call when the app comes to the foreground). */
    @Synchronized
    fun start() {
        if (running) return
        running = true
        val gen = ++generation
        Thread({ mixLoop(gen) }, "tinybit-sfx").apply { isDaemon = true; start() }
    }

    /** Closes the stream so nothing plays or uses the CPU in the background. */
    @Synchronized
    fun stop() {
        running = false
        generation++
        incoming.clear()
    }

    /** Plays [sound] now; [pitch] 1 is normal, 2 is an octave up. */
    fun play(sound: Sound, pitch: Float = 1f, gain: Float = 1f) {
        if (!enabled() || !running) return
        val clip = clips[sound] ?: return
        incoming.add(Voice(clip, pitch.coerceIn(0.25f, 4f), gain))
    }

    fun reveal(rarity: Rarity) = play(
        when (rarity) {
            Rarity.C, Rarity.UC -> Sound.REVEAL_LOW
            Rarity.R, Rarity.SR -> Sound.REVEAL_MID
            Rarity.SSR, Rarity.LR -> Sound.REVEAL_HIGH
            Rarity.UR -> Sound.REVEAL_UR
        },
    )

    private fun mixLoop(gen: Int) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        if (clips.isEmpty()) clips = Sound.entries.associateWith { synth(it) }
        val track = runCatching { openTrack() }.getOrNull() ?: return
        val mix = FloatArray(burst)
        val out = ShortArray(burst)
        val active = ArrayList<Voice>()
        track.play()
        try {
            while (gen == generation) {
                while (true) active.add(incoming.poll() ?: break)
                mix.fill(0f)
                val it = active.iterator()
                while (it.hasNext()) {
                    val v = it.next()
                    var i = 0
                    while (i < burst) {
                        val p = v.pos.toInt()
                        if (p >= v.data.size - 1) break
                        // Linear interpolation, so pitched-up ticks stay clean.
                        val f = v.pos - p
                        mix[i] += (v.data[p] * (1 - f) + v.data[p + 1] * f) * v.gain
                        v.pos += v.step
                        i++
                    }
                    if (v.pos.toInt() >= v.data.size - 1) it.remove()
                }
                for (i in 0 until burst) {
                    // Soft limiter: overlapping sounds never hard-clip.
                    val s = mix[i]
                    val limited = s / (1f + abs(s) * 0.6f)
                    out[i] = (limited * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                }
                track.write(out, 0, burst, AudioTrack.WRITE_BLOCKING)
            }
        } finally {
            runCatching { track.pause(); track.flush(); track.release() }
        }
    }

    private fun openTrack(): AudioTrack {
        val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(maxOf(min, burst * 2 * 2))
            .build()
    }

    // ------------------------------------------------------------------ synthesis

    private fun synth(sound: Sound): FloatArray = when (sound) {
        Sound.TAP -> notes(listOf(1046f to 28), vol = 0.18f)
        Sound.TICK -> notes(listOf(1568f to 16), vol = 0.08f, duty = 0.25f)
        Sound.FLIP -> sweep(220f, 880f, 140, vol = 0.14f)
        Sound.COIN -> notes(listOf(988f to 55, 1319f to 190), vol = 0.2f)
        Sound.KEEP -> notes(listOf(523f to 50, 659f to 50, 784f to 50, 1046f to 140), vol = 0.18f)
        Sound.ERROR -> notes(listOf(233f to 90, 185f to 160), vol = 0.18f)
        Sound.REVEAL_LOW -> notes(listOf(523f to 70, 659f to 70, 784f to 160), vol = 0.18f)
        Sound.REVEAL_MID -> notes(listOf(523f to 60, 659f to 60, 784f to 60, 1046f to 60, 1319f to 220), vol = 0.19f)
        Sound.REVEAL_HIGH -> notes(
            listOf(392f to 70, 523f to 70, 659f to 70, 784f to 70, 1046f to 90, 784f to 70, 1046f to 120, 1568f to 420),
            vol = 0.2f, vibrato = true,
        )
        Sound.REVEAL_UR -> notes(
            listOf(
                523f to 55, 659f to 55, 784f to 55, 1046f to 55, 1319f to 55, 1568f to 55, 2093f to 55,
                1568f to 55, 2093f to 55, 2637f to 650,
            ),
            vol = 0.2f, vibrato = true, duty = 0.25f,
        )
    }

    /**
     * Square-wave notes (frequency to milliseconds). Each note has a 2 ms attack, a decay, and a
     * 3 ms release, so note changes never click; the phase carries over for a smooth legato.
     */
    private fun notes(seq: List<Pair<Float, Int>>, vol: Float, duty: Float = 0.5f, vibrato: Boolean = false): FloatArray {
        val total = seq.sumOf { it.second * rate / 1000 }
        val out = FloatArray(total + 1)
        val attack = rate * 0.002f
        val release = rate * 0.003f
        var pos = 0
        var phase = 0.0
        for ((freq, ms) in seq) {
            val n = ms * rate / 1000
            for (i in 0 until n) {
                val t = i.toFloat() / n
                val f = if (vibrato && ms > 200) freq * (1f + 0.012f * sin(2 * PI * 6 * i / rate).toFloat()) else freq
                phase = (phase + f / rate) % 1.0
                val wave = if (phase < duty) 1f else -1f
                val env = minOf(1f, i / attack, (n - i) / release) * (1f - t * 0.7f)
                out[pos + i] = wave * env * vol
            }
            pos += n
        }
        return out
    }

    /** A noise-and-square swoosh for the card flip. */
    private fun sweep(from: Float, to: Float, ms: Int, vol: Float): FloatArray {
        val n = ms * rate / 1000
        val out = FloatArray(n + 1)
        val attack = rate * 0.002f
        var phase = 0.0
        var seed = 12345
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val f = from + (to - from) * t
            phase = (phase + f / rate) % 1.0
            seed = seed * 1103515245 + 12345
            val noise = ((seed ushr 16) and 0x7FFF) / 16384f - 1f
            val wave = (if (phase < 0.5) 0.6f else -0.6f) + noise * 0.4f
            out[i] = wave * minOf(1f, i / attack) * (1f - t) * vol
        }
        return out
    }
}
