package com.example.loginactivity

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate

/**
 * 深色 / 浅色模式的开关与持久化。
 *
 * 存的是 AppCompatDelegate 的 mode 值：
 * - MODE_NIGHT_FOLLOW_SYSTEM：还没选过，跟随系统
 * - MODE_NIGHT_NO：用户明确选了浅色
 * - MODE_NIGHT_YES：用户明确选了深色
 */
class ThemeManager(context: Context) {

    private val appContext = context.applicationContext
    // 独立一个 SharedPreferences 文件，与登录会话（session）分开
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**拿到的全局上下文，去执行getSharedPreferences 这个方法，让它返回一个本地存储对象。  */
    fun isDark(): Boolean {
        val mode = prefs.getInt(KEY_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        return when (mode) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> (appContext.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    /** 根据状态选择深浅模式，没选解释默认模式 */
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
