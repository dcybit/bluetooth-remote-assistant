package com.bluetooth.carremote.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 全局 UI 状态：遥控器横屏沉浸时隐藏底部导航栏 */
object AppUiState {
    var immersive by mutableStateOf(false)
}
