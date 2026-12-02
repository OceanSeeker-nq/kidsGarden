package com.xiaoya.growth.tablet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 骨架占位：P1 替换为 孩子选择 → Today 导航（feature-tablet）
        setContent { MaterialTheme { Text("小芽成长 · 平板工程骨架就绪") } }
    }
}