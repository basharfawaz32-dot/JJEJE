package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.BlasterSoundType
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * محرك أصوات أسلحة باليستية واقعية (رصاص، بارود، تلقيم، انفجار صواريخ).
 * بدون أي ملفات صوتية خارجية وبزمن استجابة منخفض جداً.
 */
class SoundEngine(context: Context) {

    private val sampleRate = 22050
    private val executor = Executors.newCachedThreadPool()
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    private val audioAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val audioFormat = AudioFormat.Builder()
        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setSampleRate(sampleRate)
        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
        .build()

    // أصوات الأسلحة النارية الواقعية
    private val pistolShot = synthGunshot(durationSec = 0.14f, crackBrightness = 0.72f, bassFreq = 190f, decay = 22.0, volume = 0.72f)
    private val smgShot = synthGunshot(durationSec = 0.095f, crackBrightness = 0.80f, bassFreq = 240f, decay = 28.0, volume = 0.62f)
    private val rifleShot = synthGunshot(durationSec = 0.19f, crackBrightness = 0.68f, bassFreq = 155f, decay = 16.5, volume = 0.78f)
    private val shotgunShot = synthShotgunBoom()
    private val sniperShot = synthSniperCrack()
    private val heavyShot = synthGunshot(durationSec = 0.22f, crackBrightness = 0.55f, bassFreq = 120f, decay = 14.0, volume = 0.82f)
    private val rocketLaunch = synthRocketLaunch()
    private val rocketExplosion = synthExplosion()

    private val reloadSound = synthReloadClick()
    private val emptyClick = synthDryFire()
    private val hitConfirm = synthChirp(1250f, 1950f, 0.065f, 0.42f)
    private val elimination = synthKillChime()
    private val takeDamage = synthDamageThud()
    private val overheat = synthNoiseHiss(0.32f, 0.35f)
    private val cooldown = synthChirp(340f, 980f, 0.20f, 0.38f)
    private val flashBang = synthFlashBang()
    private val countdownBeep = synthTone(660f, 0.11f, 0.42f)
    private val countdownGo = synthChirp(660f, 1320f, 0.28f, 0.52f)
    private val crateOpen = synthFanfare(victory = true)
    private val matchWin = synthFanfare(victory = true)
    private val matchLose = synthFanfare(victory = false)
    private val uiClicks = arrayOf(
        synthMechanicalTick(freq = 2850f, bodyFreq = 620f, vol = 0.24f),
        synthMechanicalTick(freq = 3040f, bodyFreq = 680f, vol = 0.23f),
        synthMechanicalTick(freq = 2680f, bodyFreq = 580f, vol = 0.25f)
    )
    private var uiClickIdx = 0
    private val uiConfirm = synthTacticalConfirm()
    private val uiDenied = synthDeniedBuzz()
    private val physicalRoomBeacon = synthRoomHitBeacon()

    fun playShot(type: BlasterSoundType) {
        val pcm = when (type) {
            BlasterSoundType.PISTOL -> pistolShot
            BlasterSoundType.SMG -> smgShot
            BlasterSoundType.RIFLE -> rifleShot
            BlasterSoundType.SHOTGUN -> shotgunShot
            BlasterSoundType.SNIPER -> sniperShot
            BlasterSoundType.HEAVY -> heavyShot
            BlasterSoundType.ROCKET -> rocketLaunch
        }
        playBuffer(pcm)
        vibrate(
            when (type) {
                BlasterSoundType.ROCKET -> 85L
                BlasterSoundType.SHOTGUN, BlasterSoundType.SNIPER -> 52L
                BlasterSoundType.HEAVY -> 34L
                BlasterSoundType.RIFLE -> 26L
                BlasterSoundType.PISTOL -> 20L
                BlasterSoundType.SMG -> 14L
            },
            when (type) {
                BlasterSoundType.ROCKET, BlasterSoundType.SHOTGUN, BlasterSoundType.SNIPER -> 240
                else -> 175
            }
        )
    }

    fun playExplosion() {
        playBuffer(rocketExplosion)
        vibrate(110L, 255)
    }

    fun playReload() {
        playBuffer(reloadSound)
        vibratePattern(longArrayOf(0, 18, 120, 26), intArrayOf(0, 120, 0, 180))
    }

    fun playEmptyClick() {
        playBuffer(emptyClick)
        vibrate(10L, 90)
    }

    fun playHitConfirm() {
        playBuffer(hitConfirm)
        vibrate(16L, 120)
    }

    fun playElimination() {
        playBuffer(elimination)
        vibratePattern(longArrayOf(0, 35, 30, 55), intArrayOf(0, 220, 0, 255))
    }

    fun playTakeDamage() {
        playBuffer(takeDamage)
        vibrate(95L, 255)
    }

    fun playOverheat() {
        playBuffer(overheat)
        vibratePattern(longArrayOf(0, 60, 40, 60), intArrayOf(0, 200, 0, 200))
    }

    fun playCooldown() {
        playBuffer(cooldown)
        vibrate(28L, 130)
    }

    fun playFlashBang() {
        playBuffer(flashBang)
        vibrate(180L, 255)
    }

    fun playCountdown(isGo: Boolean) {
        playBuffer(if (isGo) countdownGo else countdownBeep)
        vibrate(if (isGo) 70L else 25L, if (isGo) 230 else 140)
    }

    fun playCrateOpen() {
        playBuffer(crateOpen)
        vibratePattern(longArrayOf(0, 40, 40, 40, 40, 80), intArrayOf(0, 140, 0, 180, 0, 255))
    }

    fun playMatchEnd(victory: Boolean) {
        playBuffer(if (victory) matchWin else matchLose)
    }

    fun playUiClick() {
        val pcm = uiClicks[uiClickIdx % uiClicks.size]
        uiClickIdx = (uiClickIdx + 1) and 0x7FFF
        playBuffer(pcm)
        vibrate(10L, 75)
    }

    fun playUiConfirm() {
        playBuffer(uiConfirm)
        vibratePattern(longArrayOf(0, 14, 24, 26), intArrayOf(0, 150, 0, 210))
    }

    fun playUiDenied() {
        playBuffer(uiDenied)
        vibratePattern(longArrayOf(0, 28, 35, 34), intArrayOf(0, 190, 0, 160))
    }

    /**
     * نبضة صوتية حادة ومختصرة يسمعها الخصم في الغرفة لتأكيد الإصابة حتى على الأجهزة التي لا تحتوي مصباحاً!
     */
    fun playPhysicalRoomBeacon() {
        playBuffer(physicalRoomBeacon)
        vibratePattern(longArrayOf(0, 45, 35, 70), intArrayOf(0, 240, 0, 255))
    }

    private fun playBuffer(data: ShortArray) {
        if (!soundEnabled) return
        executor.execute {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(audioAttrs)
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(data.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(data, 0, data.size)
                track.play()
                val durationMs = (data.size * 1000L) / sampleRate + 60L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled || vibrator == null || !vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    private fun vibratePattern(timings: LongArray, amplitudes: IntArray) {
        if (!hapticsEnabled || vibrator == null || !vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        } catch (_: Throwable) {
        }
    }

    private fun synthGunshot(
        durationSec: Float,
        crackBrightness: Float,
        bassFreq: Float,
        decay: Double,
        volume: Float
    ): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val buf = ShortArray(count)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val raw = Random.nextDouble() * 2.0 - 1.0
            lp += (raw - lp) * (0.28 + crackBrightness * 0.45)
            val hpCrack = raw - lp * 0.55

            val freq = bassFreq * exp(-6.5 * t).toFloat() + 45f
            phase += 2.0 * PI * freq / sampleRate
            val punch = sin(phase) * exp(-14.0 * t)

            val snapEnv = exp(-decay * t * 1.6)
            val bodyEnv = exp(-decay * t * 0.7)
            val sample = (hpCrack * snapEnv * 0.78 + lp * bodyEnv * 0.55 + punch * 0.75) *
                (1.0 - exp(-220.0 * t))
            buf[i] = (sample * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthShotgunBoom(): ShortArray {
        val count = (sampleRate * 0.34f).toInt()
        val buf = ShortArray(count)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val raw = Random.nextDouble() * 2.0 - 1.0
            lp += (raw - lp) * 0.36
            val freq = 180f * exp(-5.0 * t).toFloat() + 38f
            phase += 2.0 * PI * freq / sampleRate
            val bass = sin(phase) * exp(-7.5 * t) * 0.85
            val blast = raw * exp(-11.0 * t) * 0.75 + lp * exp(-5.0 * t) * 0.65
            val tail = if (t > 0.45f) sin(2.0 * PI * 320.0 * t) * 0.05 * exp(-10.0 * (t - 0.45)) else 0.0
            buf[i] = ((bass + blast + tail) * 0.62 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthSniperCrack(): ShortArray {
        val count = (sampleRate * 0.42f).toInt()
        val buf = ShortArray(count)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val raw = Random.nextDouble() * 2.0 - 1.0
            lp += (raw - lp) * 0.25
            val freq = 260f * exp(-7.0 * t).toFloat() + 42f
            phase += 2.0 * PI * freq / sampleRate
            val crack = raw * exp(-20.0 * t) * 0.95
            val boom = sin(phase) * exp(-6.0 * t) * 0.75
            val echo = lp * exp(-4.0 * t) * 0.55
            buf[i] = ((crack + boom + echo) * 0.68 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthRocketLaunch(): ShortArray {
        val count = (sampleRate * 0.48f).toInt()
        val buf = ShortArray(count)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val raw = Random.nextDouble() * 2.0 - 1.0
            lp += (raw - lp) * (0.15 + t * 0.25)
            val freq = 95f + 50f * (1f - t)
            phase += 2.0 * PI * freq / sampleRate
            val env = (1.0 - exp(-18.0 * t)) * exp(-2.8 * t)
            val sample = (lp * 0.85 + sin(phase) * 0.55 + raw * 0.25) * env
            buf[i] = (sample * 0.72 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthExplosion(): ShortArray {
        val count = (sampleRate * 0.62f).toInt()
        val buf = ShortArray(count)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val raw = Random.nextDouble() * 2.0 - 1.0
            lp += (raw - lp) * 0.14
            val freq = 110f * exp(-3.5 * t).toFloat() + 28f
            phase += 2.0 * PI * freq / sampleRate
            val sample = (lp * 1.15 + sin(phase) * 0.85 + raw * 0.22 * exp(-8.0 * t)) * exp(-3.2 * t)
            buf[i] = (sample * 0.82 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthReloadClick(): ShortArray {
        val count = (sampleRate * 0.36f).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val click1 = if (t in 0.04f..0.10f) {
                val lt = (t - 0.04f) / 0.06f
                (Random.nextDouble() * 2.0 - 1.0) * 0.45 * exp(-18.0 * lt) + sin(2.0 * PI * 1450.0 * t) * 0.4 * exp(-25.0 * lt)
            } else 0.0
            val click2 = if (t in 0.56f..0.72f) {
                val lt = (t - 0.56f) / 0.16f
                (Random.nextDouble() * 2.0 - 1.0) * 0.55 * exp(-12.0 * lt) + sin(2.0 * PI * 980.0 * t) * 0.55 * exp(-16.0 * lt)
            } else 0.0
            buf[i] = ((click1 + click2) * 0.65 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthDryFire(): ShortArray {
        val count = (sampleRate * 0.06f).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val s = (Random.nextDouble() * 2.0 - 1.0) * 0.4 + sin(2.0 * PI * 2100.0 * t) * 0.4
            buf[i] = (s * exp(-28.0 * t) * 0.5 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthChirp(f1: Float, f2: Float, durationSec: Float, vol: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val buf = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = f1 + (f2 - f1) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * t)
            buf[i] = (sin(phase) * env * vol * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthTone(freq: Float, durationSec: Float, vol: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = sin(PI * t)
            val s = sin(2.0 * PI * freq * i / sampleRate)
            buf[i] = (s * env * vol * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthKillChime(): ShortArray {
        val notes = floatArrayOf(880f, 1175f, 1568f)
        val noteLen = (sampleRate * 0.065f).toInt()
        val buf = ShortArray(noteLen * notes.size)
        notes.forEachIndexed { idx, freq ->
            for (i in 0 until noteLen) {
                val t = i.toFloat() / noteLen
                val env = exp(-2.8 * t)
                buf[idx * noteLen + i] = (sin(2.0 * PI * freq * i / sampleRate) * env * 0.48 * Short.MAX_VALUE)
                    .toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return buf
    }

    private fun synthDamageThud(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        val buf = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 180f * exp(-4.5 * t).toFloat() + 45f
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-5.0 * t)
            val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.25
            buf[i] = ((sin(phase) * 0.85 + noise) * env * 0.72 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthNoiseHiss(durationSec: Float, vol: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val buf = ShortArray(count)
        var prev = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val raw = Random.nextDouble() * 2.0 - 1.0
            val filtered = raw - 0.65 * prev
            prev = raw
            val env = (1.0 - t) * (1.0 - exp(-40.0 * t))
            buf[i] = (filtered * env * vol * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthFlashBang(): ShortArray {
        val count = (sampleRate * 0.65f).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val ring = sin(2.0 * PI * 3200.0 * i / sampleRate) * 0.35 * exp(-2.2 * t)
            val boom = if (t < 0.25f) {
                ((Random.nextDouble() * 2.0 - 1.0) * 0.65 + sin(2.0 * PI * 90.0 * i / sampleRate) * 0.5) * exp(-8.0 * t)
            } else 0.0
            buf[i] = ((ring + boom) * 0.65 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthFanfare(victory: Boolean): ShortArray {
        val notes = if (victory) {
            floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f)
        } else {
            floatArrayOf(440f, 392f, 329.63f, 261.63f)
        }
        val noteLen = (sampleRate * 0.13f).toInt()
        val buf = ShortArray(noteLen * notes.size)
        notes.forEachIndexed { idx, freq ->
            for (i in 0 until noteLen) {
                val t = i.toFloat() / noteLen
                val env = (1.0 - exp(-20.0 * t)) * exp(-2.3 * t)
                val s = 0.7 * sin(2.0 * PI * freq * i / sampleRate) +
                    0.3 * sin(4.0 * PI * freq * i / sampleRate)
                buf[idx * noteLen + i] = (s * env * 0.45 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return buf
    }

    private fun synthMechanicalTick(freq: Float, bodyFreq: Float, vol: Float): ShortArray {
        val count = (sampleRate * 0.036f).toInt()
        val buf = ShortArray(count)
        var prev = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val raw = Random.nextDouble() * 2.0 - 1.0
            val hp = raw - 0.72 * prev
            prev = raw
            val snap = hp * exp(-42.0 * t) * 0.72
            val metal = sin(2.0 * PI * freq * i / sampleRate) * exp(-36.0 * t) * 0.34
            val body = sin(2.0 * PI * bodyFreq * i / sampleRate) * exp(-28.0 * t) * 0.30
            val env = 1.0 - exp(-260.0 * t)
            buf[i] = ((snap + metal + body) * env * vol * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthTacticalConfirm(): ShortArray {
        val count = (sampleRate * 0.145f).toInt()
        val buf = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            // طبقة أولى: نقرة قفل معدني ثقيل
            val f = 135f * exp(-8.0 * t).toFloat() + 68f
            phase += 2.0 * PI * f / sampleRate
            val thump = sin(phase) * exp(-12.0 * t) * 0.62
            val latch = if (t < 0.22f) (Random.nextDouble() * 2.0 - 1.0) * exp(-28.0 * t) * 0.40 else 0.0
            // طبقة ثانية: رنة تثبيت دقيقة بعد 40ms
            val ring = if (t >= 0.28f) {
                val lt = (t - 0.28f) / 0.72f
                (sin(2.0 * PI * 1480.0 * i / sampleRate) * 0.35 + sin(2.0 * PI * 2220.0 * i / sampleRate) * 0.18) *
                    exp(-9.0 * lt)
            } else 0.0
            buf[i] = ((thump + latch + ring) * 0.56 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthDeniedBuzz(): ShortArray {
        val count = (sampleRate * 0.16f).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val gate = if (t in 0.0f..0.38f || t in 0.50f..0.95f) 1.0 else 0.0
            val tone = sin(2.0 * PI * 195.0 * i / sampleRate) * 0.55 +
                sin(2.0 * PI * 148.0 * i / sampleRate) * 0.35
            buf[i] = (tone * gate * exp(-3.5 * t) * 0.38 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }

    private fun synthRoomHitBeacon(): ShortArray {
        val count = (sampleRate * 0.17f).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val s = when {
                t < 0.34f -> {
                    val lt = t / 0.34f
                    sin(2.0 * PI * 2760.0 * i / sampleRate) * sin(PI * lt)
                }
                t in 0.44f..0.88f -> {
                    val lt = (t - 0.44f) / 0.44f
                    sin(2.0 * PI * 3380.0 * i / sampleRate) * sin(PI * lt)
                }
                else -> 0.0
            }
            buf[i] = (s * 0.68 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buf
    }
}
