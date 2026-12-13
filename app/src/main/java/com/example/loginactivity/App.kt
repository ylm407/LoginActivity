package com.example.loginactivity

import android.app.Application
import com.example.loginactivity.notify.NotificationHelper

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        ThemeManager.applySaved(this)
        // 先应用用户选择的深浅色，必须早于任何 Activity 创建，否则会白闪一下
        NotificationHelper.createChannels(this)
        //创建 Android 8.0（API 26）引入的通知渠道
        SessionManager(this).clearRemembered()
        // 调用会话管理器，清除旧版本 App 遗留的、以明文形式保存的账号密码
    }
}
/**App 类继承自 Application，是 Android 应用的全局入口。
它的主要作用是在 App 启动时，统一处理全局的、一次性的初始化任务*/