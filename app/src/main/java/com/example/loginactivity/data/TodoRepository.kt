package com.example.loginactivity.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


class TodoRepository(context: Context) {

    // 和 UserRepository 拿的是同一个 DbHelper 单例
    private val helper = DbHelper.get(context.applicationContext)//向系统索要整个应用程序Application级别的全局上下文，
    suspend fun listByUser(userId: Long): List<Todo> = withContext(Dispatchers.IO) {
        helper.readableDatabase.query(//拿着只读权限，按照指定条件去数据库里“搜数据”，最后拿到一个“结果集指针”（Cursor）
            DbHelper.TABLE_TODOS,       // ① 表名     → FROM todos
            null,                       // 要哪些列  → null = 全部（）
            "userId = ?",               // 筛选条件  → WHERE userId = ?
            arrayOf(userId.toString()), // 把值填进 ? → 拆开写是为了防 SQL 注入，，，SQL 语句里的筛选条件往往不止一个
            null,                       // 不用分组
            null,                       // 不用分组后过滤
            "isDone ASC, deadline ASC"  // 排序→ 未完成在前，再按截止时间早的在前
        ).use { cursor ->
            buildList {//创建一个可变动态列表作为接收者
                while (cursor.moveToNext()) add(cursor.toTodo())//游标遍历，将每行数据添加到列表中
            }
        }
    }

    suspend fun getById(id: Long): Todo? = withContext(Dispatchers.IO) {
        helper.readableDatabase.query(
            DbHelper.TABLE_TODOS,
            null,
            "id = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        ).use { cursor ->       //花括号执行完毕后自动关闭 Cursor
            if (cursor.moveToFirst())
                cursor.toTodo() else null
        }
    }
/**根据一个 ID，从数据库里精确地"捞出"唯一一条待办事项（Todo）； 并把它变成kotlin对象，如果这个 ID 在数据库里根本不存在，就返回*/
    suspend fun insert(todo: Todo): Long = withContext(Dispatchers.IO) {
        helper.writableDatabase.insert(DbHelper.TABLE_TODOS, null, todo.toValues())
    }
//增加待办
    suspend fun update(todo: Todo): Int = withContext(Dispatchers.IO) {
        helper.writableDatabase.update(
            DbHelper.TABLE_TODOS,
            todo.toValues(),
            "id = ?",
            arrayOf(todo.id.toString())
        )
    }
//更新待办

    suspend fun delete(id: Long): Int = withContext(Dispatchers.IO) {
        helper.writableDatabase.delete(
            DbHelper.TABLE_TODOS,
            "id = ?",
            arrayOf(id.toString())
        )
    }
//删除待办
    suspend fun setDone(id: Long, done: Boolean): Int = withContext(Dispatchers.IO) {//挂起函数，返回 Int
        val values = ContentValues().apply {//Android 提供的一个键值对容器，专门用来存放新的数据库列名和对应的值
            put("isDone", if (done) 1 else 0)//ContentValues 类的一个实例方法，存放要写入库的数据
        }
        helper.writableDatabase.update(
            DbHelper.TABLE_TODOS,
            values,
            "id = ?",
            arrayOf(id.toString())
        )
    }

    /**
     * 开机后重新排提醒用：所有用户、未完成、截止时间还没到的待办。
     * 不按 userId 过滤，因为重启时没人登录。
     */
    suspend fun listAllFuture(now: Long): List<Todo> = withContext(Dispatchers.IO) {
        helper.readableDatabase.query(
            DbHelper.TABLE_TODOS,
            null,
            "isDone = 0 AND deadline > ?",
            arrayOf(now.toString()),
            null,
            null,
            "deadline ASC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.toTodo())
            }
        }
    }/**从 todos 表里找出所有「没完成 + 还没到期」的待办，按截止时间从早到晚排好序*/
//给“重建提醒”生成一份正确的待办清单
    private fun Todo.toValues(): ContentValues = ContentValues().apply {
        put("userId", userId)
        put("title", title)
        put("description", description)
        put("category", category)
        put("deadline", deadline)
        put("remindBeforeMinutes", remindBeforeMinutes)
        put("isDone", if (isDone) 1 else 0)
    }
//把 Kotlin 对象变成数据库能接受的数据格式。
    private fun Cursor.toTodo(): Todo = Todo(
        id = getLong(getColumnIndexOrThrow("id")),
        userId = getLong(getColumnIndexOrThrow("userId")),
        title = getString(getColumnIndexOrThrow("title")),
        description = getString(getColumnIndexOrThrow("description")),
        category = getString(getColumnIndexOrThrow("category")),
        deadline = getLong(getColumnIndexOrThrow("deadline")),
        remindBeforeMinutes = getInt(getColumnIndexOrThrow("remindBeforeMinutes")),
        isDone = getInt(getColumnIndexOrThrow("isDone")) == 1
    )//把数据库查询结果中的一行数据（Cursor），把 Kotlin 对象变成数据库能接受的数据格式。
}
