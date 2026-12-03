package com.xiaoya.growth.media

import android.content.Context
import android.media.MediaPlayer
import java.io.File

/**
 * 平台基础服务：音频播放。
 *
 * 内容包只提供音频文件路径（单词、句子、题目提示音），播放、打断、重复由平台负责。
 * 同一时刻只保留一路播放（孩子点下一张卡时上一句立刻停），退出页面统一 [release]。
 */
class AudioPlayer {

    private var current: MediaPlayer? = null

    /** 播放一个本地音频文件；重复点击同一句会从头再播。 */
    fun play(path: String, loop: Boolean = false) {
        if (path.isBlank()) return
        stop()
        runCatching {
            MediaPlayer().apply {
                setDataSource(path)
                isLooping = loop
                prepare()
                start()
                setOnCompletionListener {
                    it.release()
                    if (current === it) current = null
                }
                current = this
            }
        }.onFailure { current = null }
    }

    /** 播放入口兼容 `://` 资源（assets 里极少用，留作扩展）。 */
    fun playFrom(context: Context, assetPath: String) {
        stop()
        runCatching {
            val fd = context.assets.openFd(assetPath)
            MediaPlayer().apply {
                setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                fd.close()
                prepare()
                start()
                setOnCompletionListener {
                    it.release()
                    if (current === it) current = null
                }
                current = this
            }
        }.onFailure { current = null }
    }

    fun stop() {
        current?.let { mp -> runCatching { if (mp.isPlaying) mp.stop(); mp.release() } }
        current = null
    }

    fun release() = stop()

    /** 内容包里的音频是否真的存在（导入后路径已解析为绝对路径）。 */
    fun exists(path: String): Boolean = runCatching { File(path).isFile }.getOrDefault(false)
}
