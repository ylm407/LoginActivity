package com.example.loginactivity.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.loginactivity.R

/**
 * 闹钟到点后系统调这里，只负责把通知弹出来。
 */
class ReminderReceiver : BroadcastReceiver() {//// ①继承广播接收器基类

    override fun onReceive(context: Context, intent: Intent) {//父类 BroadcastReceiver 中的 onReceive 方法
        val todoId = intent.getLongExtra(EXTRA_TODO_ID, -1L)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: context.getString(R.string.app_name)
        val content = intent.getStringExtra(EXTRA_CONTENT)
            ?: context.getString(R.string.notify_todo_default_content)
// //接受AlarmScheduler传过来的用户填写的信息，赋值后传给showTodoReminder函数
        NotificationHelper.showTodoReminder(context, todoId, title, content)
        Log.d("ReminderReceiver", "收到提醒广播 待办[$todoId] 标题=$title 内容=$content")
    }

    companion object {
        const val EXTRA_TODO_ID = "extra_todo_id"//intent内部是一张key-value表，这里定义的相当于key
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CONTENT = "extra_content"
    }//定义一个纯文本为intent提供索引
}
