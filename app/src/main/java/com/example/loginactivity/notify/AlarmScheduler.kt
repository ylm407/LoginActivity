package com.example.loginactivity.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.loginactivity.R
import com.example.loginactivity.data.Todo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
object AlarmScheduler {
/**闹钟定时提醒调度器。它的核心作用是：计算出一个未来的时间点，
 * 让系统在app关闭时也能发送通知
 * */
    private const val TAG = "AlarmScheduler"

    /** 时间戳 → 日志里好读的文字，方便和手机当前时间对照 */
    private fun fmt(millis: Long): String =
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(millis))

    fun schedule(context: Context, todo: Todo) {
        val triggerAt = todo.deadline - todo.remindBeforeMinutes * 60_000L
        val now = System.currentTimeMillis()
        if (triggerAt <= now) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        //向 Android 系统申请一个AlarmManager，如果不是返回一个null防止崩溃
        val pendingIntent = buildPendingIntent(context, todo, PendingIntent.FLAG_UPDATE_CURRENT)//调用下面函数，定时启动ReminderReceiver

        // Android 12(S) 起精确闹钟要单独授权；没授权就退化成非精确的 set()，至少还能响
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.set(
                //向 Android 系统注册一个“一次性”的定时任务
                AlarmManager.RTC_WAKEUP,//闹钟类型
                triggerAt,
                pendingIntent
            )
        } else {
            //向 Android 系统注册一个“一次性”的定时任务
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,//闹钟类型
                triggerAt,
                pendingIntent
            )
            Log.d(TAG, "已排精确闹钟，待办[${todo.id}] 触发于 ${fmt(triggerAt)}")
        }
    }

    fun cancel(context: Context, todoId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            todoId.toInt(),
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: run {
            Log.d(TAG, "取消闹钟 待办[$todoId]：系统里没有这单委托，直接返回")
            return
        }//如果返回null就return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d(TAG, "已取消闹钟 待办[$todoId]")
    }
/**按 todoId 找到当初排的那个闹钟，把它撤掉，让这条待办不再提醒。*/
    private fun buildPendingIntent(context: Context, todo: Todo, flags: Int): PendingIntent
    {
        val intent = Intent(context, ReminderReceiver::class.java).apply{
            //创建一个intent对象，定时任务出发时启动ReminderReceiverputExtra(ReminderReceiver.EXTRA_TODO_ID, todo.id)

            putExtra(ReminderReceiver.EXTRA_TITLE, todo.title)
            putExtra(
                ReminderReceiver.EXTRA_CONTENT,
                todo.description.ifBlank { context.getString(R.string.notify_todo_default_content) }
            )//利用PutExtra打包数据并绑定ReminderReceive的标签和用户待办的id title description
        }
        return PendingIntent.getBroadcast(
            context,//用谁的身份发
            todo.id.toInt(),//委托编号，同id会覆盖旧的
            intent,//内容
            flags or PendingIntent.FLAG_IMMUTABLE//开关：更新旧值 + 内容不可被改
        )
    }/**打包一个“待处理的广播”，用来在未来某个时刻（比如闹钟响了）自动通知系统去执行“弹出提醒”的操作*/
}
