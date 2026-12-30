package app.gymtracker

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.PowerManager

/** Through the media volume, as a silenced phone would otherwise swallow them; there is a setting to turn them off. */
class Sounds(private val context: Context, private val enabled: () -> Boolean) {
    // Android can cut off a player that nothing refers to.
    private val playing = mutableMapOf<Int, MediaPlayer>()

    fun play(sound: Int) {
        if (!enabled()) return
        stop(sound)
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val player = MediaPlayer.create(context, sound, attributes, 0) ?: return
        playing[sound] = player
        player.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
        player.setOnCompletionListener { if (playing[sound] === it) stop(sound) }
        player.start()
    }

    fun stop(sound: Int) {
        playing.remove(sound)?.release()
    }
}
