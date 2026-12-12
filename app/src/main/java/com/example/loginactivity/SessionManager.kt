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

    fun logout() {
        prefs.edit().remove(KEY_USER_ID).apply()//只清登录状态，记住的账号密码保留，方便下次登录
    }
//把 session.xml 里 user_id 那一条删掉，登录态失效
    fun saveRemembered(username: String, password: String) {
        prefs.edit()//是session变为可以编辑的状态
            .putBoolean(KEY_REMEMBER, true)//勾选保存密码
            .putString(KEY_USERNAME, username)
            .putString(KEY_PASSWORD, password)
            .apply()
    }
//把用户的信息保存在 SharedPreferences文件中
    fun clearRemembered() {
        prefs.edit()
            .putBoolean(KEY_REMEMBER, false)//不保存密码
            .remove(KEY_USERNAME)
            .remove(KEY_PASSWORD)
            .apply()
    }
    //用于取消保存密码
    fun isRemembered(): Boolean = prefs.getBoolean(KEY_REMEMBER, false)
//判断是否记住密码
    fun rememberedUsername(): String = prefs.getString(KEY_USERNAME, "").orEmpty()
//记住的用户名
    fun rememberedPassword(): String = prefs.getString(KEY_PASSWORD, "").orEmpty()
//记住的密码
    companion object {
        private const val PREFS_NAME = "session"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_REMEMBER = "remember_password"
        private const val KEY_USERNAME = "remembered_username"
        private const val KEY_PASSWORD = "remembered_password"
    }
}