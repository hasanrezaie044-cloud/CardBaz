package com.cardbaz.app.game

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.cardbaz.app.R

/** Card and table sound effects; every asset is synthesized in-repo. */
enum class CardBazSfx(val resId: Int) {
    Deal(R.raw.sfx_deal),
    Pickup(R.raw.sfx_pickup),
    Place(R.raw.sfx_place),
    Collect(R.raw.sfx_collect),
    Steal(R.raw.sfx_steal),
    Lock(R.raw.sfx_lock),
    RoundWin(R.raw.sfx_round_win),
    RoundLose(R.raw.sfx_round_lose),
    Click(R.raw.sfx_click)
}

/**
 * Tiny audio service: SoundPool for effects, looping MediaPlayer for the piano
 * track. Preferences (volumes + mutes) persist between sessions.
 */
object GameAudio {
    private const val PREFS = "cardbaz_audio_prefs"
    private const val KEY_MUSIC_VOL = "music_volume"
    private const val KEY_SFX_VOL = "sfx_volume"
    private const val KEY_MUSIC_MUTE = "music_muted"
    private const val KEY_SFX_MUTE = "sfx_muted"

    /** The soundtrack always sits below the effects. */
    private const val MUSIC_GAIN = 0.8f

    private var prefs: SharedPreferences? = null
    private var pool: SoundPool? = null
    private val poolIds = mutableMapOf<CardBazSfx, Int>()
    private var player: MediaPlayer? = null

    var musicVolume: Float = 0.45f
        private set
    var sfxVolume: Float = 0.8f
        private set
    var musicMuted: Boolean = false
        private set
    var sfxMuted: Boolean = false
        private set

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val stored = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = stored
        musicVolume = stored.getFloat(KEY_MUSIC_VOL, musicVolume)
        sfxVolume = stored.getFloat(KEY_SFX_VOL, sfxVolume)
        musicMuted = stored.getBoolean(KEY_MUSIC_MUTE, false)
        sfxMuted = stored.getBoolean(KEY_SFX_MUTE, false)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attributes)
            .build()
        CardBazSfx.entries.forEach { sfx -> poolIds[sfx] = pool!!.load(context, sfx.resId, 1) }
    }

    fun play(sfx: CardBazSfx) {
        if (sfxMuted) return
        val soundPool = pool ?: return
        val id = poolIds[sfx] ?: return
        soundPool.play(id, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    @Synchronized
    fun startMusic(context: Context) {
        init(context)
        if (player != null || musicMuted) return
        player = MediaPlayer.create(context.applicationContext, R.raw.music_piano_loop)?.apply {
            isLooping = true
            setVolume(musicGain(), musicGain())
            start()
        }
    }

    @Synchronized
    fun stopMusic() {
        player?.run {
            if (isPlaying) stop()
            release()
        }
        player = null
    }

    fun setMusicVolume(value: Float, context: Context) {
        musicVolume = value.coerceIn(0f, 1f)
        prefs?.edit()?.putFloat(KEY_MUSIC_VOL, musicVolume)?.apply()
        player?.setVolume(musicGain(), musicGain())
        ensureMusicState(context)
    }

    fun setSfxVolume(value: Float, context: Context) {
        sfxVolume = value.coerceIn(0f, 1f)
        prefs?.edit()?.putFloat(KEY_SFX_VOL, sfxVolume)?.apply()
    }

    fun setMusicMuted(muted: Boolean, context: Context) {
        musicMuted = muted
        prefs?.edit()?.putBoolean(KEY_MUSIC_MUTE, muted)?.apply()
        if (muted) stopMusic() else ensureMusicState(context)
    }

    fun setSfxMuted(muted: Boolean, context: Context) {
        sfxMuted = muted
        prefs?.edit()?.putBoolean(KEY_SFX_MUTE, muted)?.apply()
    }

    private fun ensureMusicState(context: Context) {
        if (!musicMuted && player == null) startMusic(context)
    }

    private fun musicGain(): Float = musicVolume * MUSIC_GAIN
}
