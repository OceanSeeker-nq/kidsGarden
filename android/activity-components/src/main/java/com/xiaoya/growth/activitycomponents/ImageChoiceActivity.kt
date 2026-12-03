package com.xiaoya.growth.activitycomponents

import androidx.compose.runtime.Composable

/**
 * image_choice（看图/读题选图）活动组件。
 * 与 audio_recognition 共用 rounds 结构与作答引擎，差别只在题干以 prompt_text 呈现、
 * prompt_audio 可选；因此直接复用同一套 UI，仅换标题文案。
 */
@Composable
fun ImageChoiceActivity(
    rounds: List<AudioRound>,
    onPlayAudio: (String) -> Unit,
    onFinished: (correct: Int, total: Int, accuracy: Double, wrongAttempts: Int) -> Unit = { _, _, _, _ -> },
    onExit: () -> Unit = {},
) = AudioRecognitionActivity(
    rounds = rounds,
    onPlayAudio = onPlayAudio,
    onFinished = onFinished,
    onExit = onExit,
    title = "读一读，选出正确的图片",
)
