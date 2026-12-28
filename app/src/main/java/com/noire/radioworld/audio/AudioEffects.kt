package com.noire.radioworld.audio

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import kotlin.math.abs
import kotlin.math.pow

object AudioEffects {
    val bandFrequencies = floatArrayOf(
        31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
    )

    private var sessionId = 0
    private var dynamics: DynamicsProcessing? = null
    private var legacyEq: Equalizer? = null
    private var loudness: LoudnessEnhancer? = null
    private val gains = FloatArray(10)
    private var preampDb = 0f
    private var limiterOn = true

    fun attach(id: Int) {
        if (id == 0 || id == sessionId) return
        release()
        sessionId = id
        if (Build.VERSION.SDK_INT >= 28) {
            runCatching { setupDynamics(id) }
        } else {
            runCatching { setupLegacy(id) }
        }
    }

    private fun buildConfig(): DynamicsProcessing.Config {
        val preEq = DynamicsProcessing.Eq(true, true, 10)
        val postEq = DynamicsProcessing.Eq(true, true, 10)
        bandFrequencies.forEachIndexed { i, f ->
            preEq.setBand(i, DynamicsProcessing.EqBand(true, f, 0f))
            postEq.setBand(i, DynamicsProcessing.EqBand(true, f, 0f))
        }
        val limiter = limiterStage()
        return DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            true, 10,
            false, 0,
            true, 10,
            true
        )
            .setPreEqAllChannelsTo(preEq)
            .setPostEqAllChannelsTo(postEq)
            .setLimiterAllChannelsTo(limiter)
            .build()
    }

    private fun limiterStage() = DynamicsProcessing.Limiter(
        true, limiterOn, 0, 1f, 10f, 80f, 10f, -3f
    )

    private fun setupDynamics(id: Int) {
        dynamics = DynamicsProcessing(0, id, buildConfig()).apply {
            enabled = true
            applyGains()
        }
        // DynamicsProcessing already applies input gain + limiter.
        // Stacking LoudnessEnhancer on top causes clipping on Bluetooth output.
        loudness = null
    }

    private fun setupLegacy(id: Int) {
        val eq = Equalizer(0, id)
        eq.enabled = true
        legacyEq = eq
        runCatching {
            loudness = LoudnessEnhancer(id).apply {
                enabled = true
                setTargetGain((preampDb.coerceAtLeast(0f) * 100f).toInt())
            }
        }
        applyGains()
    }

    fun setBand(index: Int, gainDb: Float) {
        if (index !in gains.indices) return
        gains[index] = gainDb.coerceIn(-12f, 12f)
        applyGains()
    }

    fun getBand(index: Int): Float = gains.getOrElse(index) { 0f }

    fun setPreamp(db: Float) {
        preampDb = db.coerceIn(-12f, 12f)
        runCatching {
            loudness?.setTargetGain((preampDb.coerceAtLeast(0f) * 100f).toInt())
        }
        applyGains()
    }

    fun getPreamp(): Float = preampDb

    fun setLimiter(enabled: Boolean) {
        limiterOn = enabled
        dynamics?.let { dp ->
            runCatching {
                dp.setLimiterAllChannelsTo(limiterStage())
            }
        }
    }

    private fun applyGains() {
        dynamics?.let { dp ->
            runCatching {
                bandFrequencies.forEachIndexed { i, f ->
                    dp.setPostEqBandAllChannelsTo(
                        i, DynamicsProcessing.EqBand(true, f, gains[i])
                    )
                }
                val peak = gains.maxOrNull() ?: 0f
                val headroom = if (peak > 0f) -peak else 0f
                val totalDb = (preampDb + headroom).coerceIn(-24f, 0f)
                dp.setInputGainAllChannelsTo(10f.pow(totalDb / 20f))
            }
        }
        legacyEq?.let { eq ->
            runCatching {
                val count = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                for (b in 0 until count) {
                    val center = eq.getCenterFreq(b.toShort()) / 1000f
                    val nearest = bandFrequencies.indices.minByOrNull {
                        abs(bandFrequencies[it] - center)
                    } ?: b
                    val level = (gains[nearest] / 12f * (range[1] - range[0]) / 2f)
                        .toInt().toShort()
                    eq.setBandLevel(b.toShort(), level)
                }
                eq.enabled = true
            }
        }
    }

    fun release() {
        runCatching { dynamics?.release() }
        runCatching { legacyEq?.release() }
        runCatching { loudness?.release() }
        dynamics = null
        legacyEq = null
        loudness = null
        sessionId = 0
    }
}
