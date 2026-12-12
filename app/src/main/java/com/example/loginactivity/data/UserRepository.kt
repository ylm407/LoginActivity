package com.example.loginactivity.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UserRepository(context: Context) {
    // DbHelper 本身是单例，这里拿到的和其它地方是同一个连接
    private val helper = DbHelper.get(context.applicationContext)//它声明了一个私有只读属性 helper，类型是 DbHelper，值是那个唯一的数据库管家

    suspend fun register(username: String, password: String): Boolean = withContext(Dispatchers.IO)// 切换到 IO 调度器（后台线程）去执行，并把执行结果作为函数返回值。
    {
        val values = ContentValues().apply {
            put("username", username)
            put("password", password)
        }
        helper.writableDatabase.insert(DbHelper.TABLE_USERS, null, values) != -1L
    }//调用 ContentValues.put(列名, 值) 方法,将值存入DbHELPER表， insert 返回新行的 id，失败时返回 -1
    suspend fun login(username: String, password: String): User? = withContext(Dispatchers.IO) {
        helper.readableDatabase.query(
            DbHelper.TABLE_USERS,
            null,
            "username = ? AND password = ?",
            arrayOf(username, password),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toUser() else null
        }
    }
    /**
     * 按 id 查用户。后台线程查数据库校验账号密码，成功返回 User，失败返回 null，他的返回user类型值
     */
    suspend fun findById(id: Long): User? = withContext(Dispatchers.IO) {
        helper.readableDatabase.query(
            DbHelper.TABLE_USERS,
            null,
            "id = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toUser() else null
        }
    }
    suspend fun updateProfile(id: Long, nickname: String, email: String): Int =
        withContext(Dispatchers.IO) {
            val values = ContentValues().apply {
                put("nickname", nickname)
                put("email", email)
            }
            helper.writableDatabase.update(
                DbHelper.TABLE_USERS,
                values,
                "id = ?",
                arrayOf(id.toString())
            )
        }
    /**
     * 更新昵称和邮箱。返回受影响的行数，0表示没找到这个 id。这里的update方法可以直接把更新后的数据写道数据库
     */
    private fun Cursor.toUser(): User = User(
        id = getLong(getColumnIndexOrThrow("id")),
        username = getString(getColumnIndexOrThrow("username")),
        password = getString(getColumnIndexOrThrow("password")),
        nickname = getString(getColumnIndexOrThrow("nickname")),
        email = getString(getColumnIndexOrThrow("email"))
    )
}
/**把kotlin对象转换成数据库形式的对象*/