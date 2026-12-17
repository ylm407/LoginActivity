package com.example.loginactivity

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate

class ThemeManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**拿到的全局上下文，去执行getSharedPreferences 这个方法，让它返回一个本地存储对象。  */
    fun isDark(): Boolean {
        val mode = prefs.getInt(KEY_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        return when (mode) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> (appContext.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES//判断当前设备是否处于深色模式，是true否false
        }
    }

    /** 判断系统现在的模式 */
    fun setDark(enabled: Boolean) {
        val mode = if (enabled) AppCompatDelegate.MODE_NIGHT_YES
        else AppCompatDelegate.MODE_NIGHT_NO
        prefs.edit().putInt(KEY_MODE, mode).apply()
        AppCompatDelegate.setDefaultNightMode(mode)   // 调用后所有 Activity 重建，界面闪一下
    }
    /**点击开关时调用，并把选择保存*/
    companion object {
        private const val PREFS_NAME = "theme"
        private const val KEY_MODE = "night_mode"


        fun applySaved(context: Context) {
            val mode = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            AppCompatDelegate.setDefaultNightMode(mode)
        }
    }
} /**
 * App 启动时调用，把上次的选择应用上。
 * 必须在任何 Activity 创建之前调用，否则会白闪一次。
 */
