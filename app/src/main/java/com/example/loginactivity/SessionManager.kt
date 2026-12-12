package com.example.loginactivity

import android.content.Context

class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
//生成一个名为session的SharedPreferences文件，用于保存用户登录会话信息
    fun saveLogin(userId: Long) {
        prefs.edit().putLong(KEY_USER_ID, userId).apply()
    //打开编辑器并往里面写入数据的“标签" ，以及用户写入的数据
    }

    fun isLoggedIn(): Boolean = currentUserId() != -1L//判断用户是否登录过

    fun currentUserId(): Long = prefs.getLong(KEY_USER_ID, -1L)//从 session.xml 文件中读取userid

    /**
     * 退出登录：清掉登录态，并把旧版本可能残留的账号密码一起擦掉。
     * 登录页不再自动回填任何信息，避免把上一个用户的信息展示给下一个人。
     */
    fun logout() {
        prefs.edit().remove(KEY_USER_ID).apply()//把 session.xml 里 user_id 那一条删掉，登录态失效
        clearRemembered()                        //顺手清掉历史残留的账号密码
    }

    /**清除本地保存的用户凭证，使应用恢复到未登录状态。*/
   fun clearRemembered() {
        prefs.edit()
            .remove(KEY_REMEMBER)
            .remove(KEY_USERNAME)
            .remove(KEY_PASSWORD)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "session"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_REMEMBER = "remember_password"
        private const val KEY_USERNAME = "remembered_username"
        private const val KEY_PASSWORD = "remembered_password"
    }
}
