package com.offlinechess.review.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.offlinechess.review.ui.SoundPack
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicInteger

/**
 * Zero-latency multi-pack SoundPool audio engine backed by [ChessSoundSynthesizer].
 *
 * Manages an LRU budget of up to 2 loaded sound packs in SoundPool memory (staying comfortably
 * under Android's 1MB uncompressed SoundPool heap limit across all 7 audible profiles) while
 * caching synthesized WAV clips on disk for instantaneous pack switching and live previews.
 */
class ChessSoundPlayer(context: Context) {

    private data class ClipKey(val pack: SoundPack, val effect: ChessSoundEffect, val variant: Int = 0)

    private val sampleRate = ChessSoundSynthesizer.SAMPLE_RATE
    private val cacheDir = File(context.cacheDir, "chess_sfx_v4")
    private val preloadExecutor = Executors.newSingleThreadExecutor()
    private val soundIds = ConcurrentHashMap<ClipKey, Int>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()
    private val pendingPlayIds = ConcurrentHashMap<Int, Float>()
    private val loadedPackOrder = ArrayDeque<SoundPack>()
    private val packLock = Any()
    private val loadLock = Any()
    private val moveCounter = AtomicInteger(0)

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
        .apply {
            setOnLoadCompleteListener { pool, sampleId, status ->
                var volumeToPlay: Float? = null
                synchronized(loadLock) {
                    if (status == 0) {
                        loadedIds.add(sampleId)
                        val pendingVol = pendingPlayIds.remove(sampleId)
                        if (pendingVol != null && !released && isEnabled && !activePack.isSilent) {
                            volumeToPlay = pendingVol
                        }
                    } else {
                        pendingPlayIds.remove(sampleId)
                    }
                    Unit
                }
                val pendingVol = volumeToPlay
                if (pendingVol != null) {
                    val vol = (pendingVol * masterVolume).coerceIn(0f, 1f)
                    if (vol > 0.005f) {
                        try {
                            pool.play(sampleId, vol, vol, 1, 0, 1.0f)
                        } catch (_: Throwable) {
                        }
                    }
                }
            }
        }

    @Volatile
    var isEnabled: Boolean = true

    @Volatile
    var masterVolume: Float = 0.90f

    @Volatile
    var activePack: SoundPack = SoundPack.DEFAULT
        set(value) {
            field = value
            if (!value.isSilent) {
                ensurePackLoadedAsync(value, playPreviewOnReady = false)
            }
        }

    @Volatile
    private var released: Boolean = false

    init {
        if (!activePack.isSilent) {
            ensurePackLoadedAsync(activePack, playPreviewOnReady = false)
        }
    }

    private fun ensurePackLoadedAsync(pack: SoundPack, playPreviewOnReady: Boolean) {
        if (pack.isSilent || released) return
        try {
            preloadExecutor.execute {
                try {
                    if (released) return@execute
                    if (!cacheDir.exists()) cacheDir.mkdirs()

                    synchronized(packLock) {
                        loadedPackOrder.remove(pack)
                        loadedPackOrder.addLast(pack)
                        while (loadedPackOrder.size > 2) {
                            val evicted = loadedPackOrder.removeFirst()
                            if (evicted != pack && evicted != activePack) {
                                unloadPackLocked(evicted)
                            } else {
                                loadedPackOrder.addFirst(evicted)
                                break
                            }
                        }
                    }

                    // Load preview effect (CAPTURE) FIRST so live audition responds in ~15ms!
                    val priorityOrder = listOf(ChessSoundEffect.CAPTURE, ChessSoundEffect.MOVE) +
                        ChessSoundEffect.values().filter { it != ChessSoundEffect.CAPTURE && it != ChessSoundEffect.MOVE }

                    for (effect in priorityOrder) {
                        if (released) break
                        val variants = if (effect == ChessSoundEffect.MOVE) 3 else 1
                        for (v in 0 until variants) {
                            if (released) break
                            val key = ClipKey(pack, effect, v)
                            val isPreviewClip = playPreviewOnReady && effect == ChessSoundEffect.CAPTURE && v == 0
                            var immediatePreviewId: Int? = null
                            val alreadyPresent = synchronized(loadLock) {
                                val existingId = soundIds[key]
                                if (existingId != null) {
                                    if (isPreviewClip) {
                                        if (loadedIds.contains(existingId)) {
                                            immediatePreviewId = existingId
                                        } else {
                                            pendingPlayIds[existingId] = 0.96f
                                        }
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            if (immediatePreviewId != null) {
                                playLoadedId(immediatePreviewId!!, 0.96f, 1.0f)
                            }
                            if (alreadyPresent) continue

                            val wavFile = File(cacheDir, "${pack.name.lowercase()}_${effect.name.lowercase()}_$v.wav")
                            if (!wavFile.exists() || wavFile.length() < 64L) {
                                val pcm = ChessSoundSynthesizer.synthesize(pack, effect, v)
                                if (pcm.isEmpty()) continue
                                writeWavFile(wavFile, pcm, sampleRate)
                            }
                            var playAfterLoadId: Int? = null
                            synchronized(loadLock) {
                                if (released) return@synchronized
                                val id = soundPool.load(wavFile.absolutePath, 1)
                                if (id > 0) {
                                    soundIds[key] = id
                                    if (isPreviewClip) {
                                        if (loadedIds.contains(id)) {
                                            playAfterLoadId = id
                                        } else {
                                            pendingPlayIds[id] = 0.96f
                                        }
                                    }
                                }
                            }
                            if (playAfterLoadId != null) {
                                playLoadedId(playAfterLoadId!!, 0.96f, 1.0f)
                            }
                        }
                    }
                } catch (_: Throwable) {
                }
            }
        } catch (_: RejectedExecutionException) {
            // Player was already released concurrently; ignore safely.
        }
    }

    private fun unloadPackLocked(pack: SoundPack) {
        val idsToUnload = mutableListOf<Int>()
        synchronized(loadLock) {
            val iter = soundIds.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                if (entry.key.pack == pack) {
                    val id = entry.value
                    iter.remove()
                    loadedIds.remove(id)
                    pendingPlayIds.remove(id)
                    idsToUnload += id
                }
            }
        }
        for (id in idsToUnload) {
            try {
                soundPool.unload(id)
            } catch (_: Throwable) {
            }
        }
    }

    fun play(effect: ChessSoundEffect, packOverride: SoundPack? = null) {
        if (!isEnabled || released) return
        val pack = packOverride ?: activePack
        if (pack.isSilent) return
        if (masterVolume <= 0.005f) return

        val seq = moveCounter.getAndIncrement()
        val variant = if (effect == ChessSoundEffect.MOVE) seq % 3 else 0
        val id = soundIds[ClipKey(pack, effect, variant)]
            ?: soundIds[ClipKey(pack, effect, 0)]
        if (id == null) {
            ensurePackLoadedAsync(pack, playPreviewOnReady = false)
            return
        }

        val isImpact = effect == ChessSoundEffect.MOVE ||
            effect == ChessSoundEffect.CAPTURE ||
            effect == ChessSoundEffect.CASTLE
        val rate = if (isImpact) {
            val jitter = ((seq * 37) % 11 - 5) * 0.0055f
            (1.0f + jitter).coerceIn(0.95f, 1.05f)
        } else {
            1.0f
        }
        val baseVol = when (effect) {
            ChessSoundEffect.CAPTURE -> 0.96f
            ChessSoundEffect.MOVE -> 0.90f + ((seq * 19) % 5) * 0.015f
            ChessSoundEffect.ILLEGAL_MOVE -> 0.80f
            else -> 0.92f
        }
        playLoadedId(id, baseVol, rate)
    }

    private fun playLoadedId(id: Int, baseVol: Float, rate: Float) {
        if (!loadedIds.contains(id)) return
        val vol = (baseVol * masterVolume).coerceIn(0f, 1f)
        if (vol <= 0.005f) return
        try {
            soundPool.play(id, vol, vol, 1, 0, rate)
        } catch (_: Throwable) {
        }
    }

    /** Plays a crisp realistic sample of [pack] immediately (even if loading on demand). */
    fun previewPack(pack: SoundPack) {
        if (!isEnabled || released || pack.isSilent || masterVolume <= 0.005f) return
        var readyId: Int? = null
        var pendingExisting = false
        synchronized(loadLock) {
            val existing = soundIds[ClipKey(pack, ChessSoundEffect.CAPTURE, 0)]
            if (existing != null) {
                if (loadedIds.contains(existing)) {
                    readyId = existing
                } else {
                    pendingPlayIds[existing] = 0.96f
                    pendingExisting = true
                }
            }
        }
        when {
            readyId != null -> playLoadedId(readyId!!, 0.96f, 1.0f)
            !pendingExisting -> ensurePackLoadedAsync(pack, playPreviewOnReady = true)
        }
    }

    fun release() {
        released = true
        preloadExecutor.shutdownNow()
        try {
            soundPool.release()
        } catch (_: Throwable) {
        }
    }

    private fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val byteStream = ByteArrayOutputStream(44 + dataSize)

        fun writeStr(s: String) {
            for (ch in s) byteStream.write(ch.code)
        }
        fun writeIntLe(v: Int) {
            byteStream.write(v and 0xFF)
            byteStream.write((v shr 8) and 0xFF)
            byteStream.write((v shr 16) and 0xFF)
            byteStream.write((v shr 24) and 0xFF)
        }
        fun writeShortLe(v: Int) {
            byteStream.write(v and 0xFF)
            byteStream.write((v shr 8) and 0xFF)
        }

        writeStr("RIFF")
        writeIntLe(36 + dataSize)
        writeStr("WAVE")
        writeStr("fmt ")
        writeIntLe(16)
        writeShortLe(1) // PCM
        writeShortLe(1) // Mono
        writeIntLe(sampleRate)
        writeIntLe(sampleRate * 2)
        writeShortLe(2)
        writeShortLe(16)
        writeStr("data")
        writeIntLe(dataSize)
        for (s in samples) {
            writeShortLe(s.toInt())
        }

        FileOutputStream(file).use { fos ->
            fos.write(byteStream.toByteArray())
        }
    }
}
