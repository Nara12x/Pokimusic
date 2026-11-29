package com.pokimusic.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    companion object {
        private var equalizer: Equalizer? = null
        private var bassBoost: BassBoost? = null

        fun attachAudioEffects(audioSessionId: Int) {
            if (audioSessionId == C.AUDIO_SESSION_ID_UNSET) return
            try {
                equalizer?.release()
                bassBoost?.release()
                equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
                bassBoost = BassBoost(0, audioSessionId).apply { enabled = true }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun applySoundPreset(preset: String) {
            val eq = equalizer ?: return
            val bands = eq.numberOfBands.toInt()
            val minLevel = eq.bandLevelRange[0]
            val maxLevel = eq.bandLevelRange[1]

            fun setBand(bandIndex: Int, ratio: Float) {
                if (bandIndex < bands) {
                    val level = (minLevel + (maxLevel - minLevel) * ratio).toInt().toShort()
                    eq.setBandLevel(bandIndex.toShort(), level)
                }
            }

            when (preset) {
                "Bass" -> {
                    setBand(0, 0.95f); setBand(1, 0.80f); setBand(2, 0.50f); setBand(3, 0.45f); setBand(4, 0.50f)
                    bassBoost?.setStrength(850.toShort())
                }
                "Hip-Hop" -> {
                    setBand(0, 0.90f); setBand(1, 0.75f); setBand(2, 0.45f); setBand(3, 0.65f); setBand(4, 0.80f)
                    bassBoost?.setStrength(700.toShort())
                }
                "Rap" -> {
                    setBand(0, 0.85f); setBand(1, 0.60f); setBand(2, 0.75f); setBand(3, 0.80f); setBand(4, 0.75f)
                    bassBoost?.setStrength(650.toShort())
                }
                "Jazz" -> {
                    setBand(0, 0.65f); setBand(1, 0.55f); setBand(2, 0.45f); setBand(3, 0.70f); setBand(4, 0.80f)
                    bassBoost?.setStrength(300.toShort())
                }
                "Voice" -> {
                    setBand(0, 0.30f); setBand(1, 0.45f); setBand(2, 0.85f); setBand(3, 0.90f); setBand(4, 0.65f)
                    bassBoost?.setStrength(0.toShort())
                }
                else -> {
                    for (i in 0 until bands) setBand(i, 0.50f)
                    bassBoost?.setStrength(0.toShort())
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.trackSelectionParameters = TrackSelectionParameters.Builder(this)
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachAudioEffects(audioSessionId)
            }
        })

        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        equalizer?.release()
        bassBoost?.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
