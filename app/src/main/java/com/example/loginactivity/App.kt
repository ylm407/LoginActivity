package com.example.loginactivity

import android.app.Application
import com.example.loginactivity.notify.NotificationHelper

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        // 先应用用户选择的深浅色，必须早于任何 Activity 创建，否则会白闪一下
        ThemeManager.applySaved(this)
        // 通知渠道只需建一次，放在 App 启动时最稳
        NotificationHelper.createChannels(this)
        // 登录页不再回填账号密码，这里把旧版本残留的明文账号密码一次性清掉
        SessionManager(this).clearRemembered()
    }
}
