package com.example.loginactivity.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.PendingIntent.FLAG_UPDATE_CURRENT
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.loginactivity.MainActivity
import com.example.loginactivity.R
import com.example.loginactivity.ui.todo.AddEditTodoActivity

object NotificationHelper {//创建一个单例

    private const val TAG = "NotificationHelper"

    const val CHANNEL_REMINDER = "reminder"//渠道的ID
    const val CHANNEL_FOCUS = "focus"//

    private const val FOCUS_NOTIFICATION_ID = 10086//专注完成”通知的唯一身份标识

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return//做一个版本判断
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        //从系统中获取通知管理器服务，防止空指针异常
        manager.createNotificationChannel(//把分类注册到系统里
            NotificationChannel(//新建一个通知分类的实体
                CHANNEL_REMINDER,
                context.getString(R.string.channel_reminder),
                NotificationManager.IMPORTANCE_HIGH
            )
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_FOCUS,
                context.getString(R.string.channel_focus),
                NotificationManager.IMPORTANCE_HIGH
            )
        )
    }


    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        //判断是否是Android13以上的版本
        val granted = ContextCompat.checkSelfPermission(//Android 官方提供的一个“查权限”的方法
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED//官方常量官方定义的一个常量，代表“已授权 / 允许
        //检查结果是否已经授权
        if (!granted) Log.w(TAG, "没有 POST_NOTIFICATIONS 权限，通知直接丢弃")
        return granted
    }
    /**检查通知权限*/
  /** 显示代办提醒通知*/

   @SuppressLint("MissingPermission")//权限已在 canNotify() 里检查过，lint 无法跨函数识别
   fun showTodoReminder(context: Context, todoId: Long, title: String, content: String) {
        if (!canNotify(context)) return
        createChannels(context)//调用前面创建的渠道

        val contentIntent = PendingIntent.getActivity(//创建一个启动activity的延迟执行意图，专门用于在未来启动一个 Activity
            context,
            todoId.toInt(),
            Intent(context, AddEditTodoActivity::class.java)
                .putExtra(AddEditTodoActivity.EXTRA_TODO_ID, todoId),
            FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
             //标志位，告诉系统组合控制组件的运行模式或安全策略，这里是更新和不可修改
        )
     /**构建点击后的跳转逻辑*/
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_todo)
            .setContentTitle(context.getString(R.string.notify_todo_title, title))
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))//：允许用户用手指把通知往下拉，展开看完整的长文本
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)//点完自动消失
            .setContentIntent(contentIntent)
            .build()
      /** 配置通知的各项属性*/
      NotificationManagerCompat.from(context).notify(todoId.toInt(), notification)
      Log.d(TAG, "已发出待办通知 id=${todoId.toInt()} 标题=$title")
    }
/**显示待办完成通知*/
/**专注，同上*/
    @SuppressLint("MissingPermission")//同上，权限已在 canNotify() 里检查过
    fun showFocusDone(context: Context, target: String) {
        if (!canNotify(context)) return
        createChannels(context)

        val contentIntent = PendingIntent.getActivity(
            context,
            FOCUS_NOTIFICATION_ID,
            Intent(context, MainActivity::class.java),
            FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_focus)
            .setContentTitle(context.getString(R.string.notify_focus_title))
            .setContentText(context.getString(R.string.notify_focus_text, target))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(FOCUS_NOTIFICATION_ID, notification)
    }
}
