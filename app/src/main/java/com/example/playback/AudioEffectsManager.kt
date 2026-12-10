package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.example.data.local.StoredEqPrefs
import com.example.data.model.EqBand
import com.example.data.model.EqPreset
import com.example.data.model.EqualizerState
import com.example.data.model.defaultEqBands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object AudioEffectsManager {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun applyStoredPrefs(prefs: StoredEqPrefs) {
        val currentBands = _state.value.bands
        val updatedBands = currentBands.mapIndexed { idx, band ->
            val targetLevel = prefs.bandLevelsMb.getOrElse(idx) { 0 }
                .coerceIn(band.minLevelMb, band.maxLevelMb)
            band.copy(levelMb = targetLevel)
        }
        _state.update {
            it.copy(
                isEnabled = prefs.enabled,
                selectedPreset = prefs.preset,
                bands = updatedBands,
                bassBoostStrength = prefs.bassBoostStrength.coerceIn(0, 1000)
            )
        }
        syncHardware()
    }

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        releaseEffects()
        attachedSessionId = audioSessionId

        val eq = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        val bass = runCatching { BassBoost(0, audioSessionId) }.getOrNull()

        equalizer = eq
        bassBoost = bass

        if (eq != null) {
            runCatching {
                val range = eq.bandLevelRange
                val minMb = range.getOrElse(0) { (-1500).toShort() }.toInt()
                val maxMb = range.getOrElse(1) { 1500.toShort() }.toInt()
                val bandCount = eq.numberOfBands.toInt().coerceAtMost(5)
                val existingLevels = _state.value.bands.map { it.levelMb }

                val hwBands = (0 until bandCount).map { idx ->
                    val centerHz = eq.getCenterFreq(idx.toShort()) / 1000
                    val label = if (centerHz >= 1000) {
                        val khz = centerHz / 1000f
                        if (khz % 1f == 0f) "${khz.toInt()}kHz" else "${"%.1f".format(khz)}kHz"
                    } else {
                        "${centerHz}Hz"
                    }
                    EqBand(
                        index = idx,
                        centerFreqHz = centerHz,
                        label = label,
                        levelMb = existingLevels.getOrElse(idx) { 0 }.coerceIn(minMb, maxMb),
                        minLevelMb = minMb,
                        maxLevelMb = maxMb
                    )
                }
                _state.update {
                    it.copy(
                        isHardwareAttached = true,
                        bands = if (hwBands.isNotEmpty()) hwBands else defaultEqBands(existingLevels)
                    )
                }
            }
        } else {
            _state.update { it.copy(isHardwareAttached = false) }
        }
        syncHardware()
    }

    fun setEnabled(enabled: Boolean): StoredEqPrefs {
        _state.update { it.copy(isEnabled = enabled) }
        syncHardware()
        return toStoredPrefs()
    }

    fun selectPreset(preset: EqPreset): StoredEqPrefs {
        val updatedBands = _state.value.bands.mapIndexed { idx, band ->
            val level = preset.bandLevelsMb.getOrElse(idx) { 0 }
                .coerceIn(band.minLevelMb, band.maxLevelMb)
            band.copy(levelMb = level)
        }
        _state.update {
            it.copy(
                isEnabled = true,
                selectedPreset = preset,
                bands = updatedBands,
                bassBoostStrength = preset.bassStrength
            )
        }
        syncHardware()
        return toStoredPrefs()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int): StoredEqPrefs {
        val updatedBands = _state.value.bands.map { band ->
            if (band.index == bandIndex) {
                band.copy(levelMb = levelMb.coerceIn(band.minLevelMb, band.maxLevelMb))
            } else {
                band
            }
        }
        _state.update {
            it.copy(
                isEnabled = true,
                selectedPreset = EqPreset.CUSTOM,
                bands = updatedBands
            )
        }
        syncHardware()
        return toStoredPrefs()
    }

    fun setBassBoost(strength: Int): StoredEqPrefs {
        val clamped = strength.coerceIn(0, 1000)
        _state.update {
            it.copy(
                isEnabled = true,
                selectedPreset = EqPreset.CUSTOM,
                bassBoostStrength = clamped
            )
        }
        syncHardware()
        return toStoredPrefs()
    }

    fun toStoredPrefs(): StoredEqPrefs {
        val current = _state.value
        return StoredEqPrefs(
            enabled = current.isEnabled,
            preset = current.selectedPreset,
            bandLevelsMb = current.bands.map { it.levelMb },
            bassBoostStrength = current.bassBoostStrength
        )
    }

    private fun syncHardware() {
        val current = _state.value
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = current.isEnabled
                val count = eq.numberOfBands.toInt()
                current.bands.forEach { band ->
                    if (band.index < count) {
                        eq.setBandLevel(band.index.toShort(), band.levelMb.toShort())
                    }
                }
            }
        }
        runCatching {
            bassBoost?.let { bass ->
                bass.enabled = current.isEnabled && current.bassBoostStrength > 0
                if (bass.strengthSupported) {
                    bass.setStrength(current.bassBoostStrength.toShort())
                }
            }
        }
    }

    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        attachedSessionId = 0
        _state.update { it.copy(isHardwareAttached = false) }
    }
}
