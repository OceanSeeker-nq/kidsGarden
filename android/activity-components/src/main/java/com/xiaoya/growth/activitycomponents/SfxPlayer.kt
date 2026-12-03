package com.xiaoya.growth.activitycomponents

import android.content.Context
import android.media.MediaPlayer
import java.io.File

/**
 * 反馈音效播放器：播放 activity-components/assets/sfx 下的短音效。
 * 首次播放时把 asset 解到 cacheDir（避免 AAPT 压缩导致 openFd 失败），再缓存 MediaPlayer 复用。
 */
object SfxPlayer {

    const val CORRECT = "correct"
    const val WRONG = "wrong"
    const val DONE = "done"

    private val players = HashMap<String, MediaPlayer>()

    fun play(context: Context, name: String) {
        runCatching {
            var mp = players[name]
            if (mp == null) {
                val file = File(context.cacheDir, "sfx-$name.wav")
                if (!file.exists()) {
                    context.assets.open("sfx/$name.wav").use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                mp = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    prepare()
                }
                players[name] = mp
            }
            mp.seekTo(0)
            mp.start()
        }
    }
}
