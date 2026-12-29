package com.milu.music.playback.vocalsep

import android.util.Log

/** 人声分离诊断桥接：复刻 PEACE-MUSIC 的诊断日志签名，落到 Android Log。 */
internal object VocalSepDiag {
    private const val TAG = "VocalSep"

    fun log(tag: String, vararg pairs: Pair<String, Any?>) {
        val msg = pairs.joinToString(" ") { (k, v) -> "$k=$v" }
        Log.d(TAG, "$tag: $msg")
    }
}
