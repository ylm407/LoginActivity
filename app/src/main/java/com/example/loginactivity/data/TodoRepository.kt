package com.example.loginactivity.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


class TodoRepository(context: Context) {
    private val helper = DbHelper.get(context.applicationContext)
    suspend fun listByUser(
        userId: Long,
        orderBy: String = ORDER_BY_DEADLINE_ASC,  // 排序规则由调用方决定，默认“置顶/未完成在前、到期早的在前”
        keyword: String = "",
        category: String = ""  // 分类筛选，空串表示全部
    ): List<Todo> = withContext(Dispatchers.IO) {
        val query = keyword.trim()
        val conditions = mutableListOf("userId = ?")
        val args = mutableListOf(userId.toString())
        if (query.isNotEmpty()) { conditions += "title LIKE ?"; args += "%$query%" }
        if (category.isNotEmpty()) { conditions += "category = ?"; args += category }
        val selection = conditions.joinToString(" AND ")
        helper.readableDatabase.query(//拿着只读权限，按照指定条件去数据库里“搜数据”，最后拿到一个“结果集指针”（Cursor）
            DbHelper.TABLE_TODOS,
            null,
            selection,
            args.toTypedArray(),
            null,
            null,
            orderBy                     // 排序 → 直接拼进 SQL 的 ORDER BY（只允许传本类常量，绝不能用用户输入）
        ).use { cursor ->
            buildList {//创建一个可变动态列表作为接收者
                while (cursor.moveToNext()) add(cursor.toTodo())//游标遍历，将每行数据添加到列表中
            }
        }
    }
    /**负责根据当前的筛选条件，从数据库里把该显示的待办事项捞出来，返回成一份清单交给界面去显示*/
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
            put("isDone", if (done) 1 else 0)
        }
        helper.writableDatabase.update(
            DbHelper.TABLE_TODOS,
            values,
            "id = ?",
            arrayOf(id.toString())
        )
    }

    suspend fun setPinned(id: Long, pinned: Boolean): Int = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("isPinned", if (pinned) 1 else 0)
        }
        helper.writableDatabase.update(
            DbHelper.TABLE_TODOS,
            values,
            "id = ?",
            arrayOf(id.toString())
        )
    }
    /**把某一条待办事项标记为"置顶"或"取消置顶"，更新数据*/
    suspend fun listAllFuture(now: Long): List<Todo> = withContext(Dispatchers.IO) {
        helper.readableDatabase.query(
            DbHelper.TABLE_TODOS,
            null,
            "isDone = 0 AND deadline > ?",//SQL 筛选条件，找到截止时间晚于某一时间点的行
            arrayOf(now.toString()),
            null,
            null,
            "deadline ASC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.toTodo())
            }
        }
    }/**从 todos 表里找出所有「没完成 + 还没到期」的待办，按截止时间从早到晚排好序，在BootReceiver.kt被调用*/
//给“重建提醒”生成一份正确的待办清单
    private fun Todo.toValues(): ContentValues = ContentValues().apply {
        put("userId", userId)
        put("title", title)
        put("description", description)
        put("category", category)
        put("deadline", deadline)
        put("remindBeforeMinutes", remindBeforeMinutes)
        put("isDone", if (isDone) 1 else 0)
        put("isPinned", if (isPinned) 1 else 0)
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
        isDone = getInt(getColumnIndexOrThrow("isDone")) == 1,
        isPinned = getInt(getColumnIndexOrThrow("isPinned")) == 1
    )//把数据库查询结果中的一行数据（Cursor），把 Kotlin 对象变成数据库能接受的数据格式。

    companion object {
        /** 置顶优先，未完成在前，再按截止时间升序（早到期的在前）—— 默认排序 */
        const val ORDER_BY_DEADLINE_ASC = "isPinned DESC, isDone ASC, deadline ASC"
        /** 置顶优先，未完成在前，再按截止时间降序（晚到期的在前） */
        const val ORDER_BY_DEADLINE_DESC = "isPinned DESC, isDone ASC, deadline DESC"
    }
}
