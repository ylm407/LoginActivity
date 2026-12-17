package com.example.loginactivity.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.loginactivity.data.TodoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 手机重启后，系统里排队的所有闹钟都会被清空，这里重新排一遍。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return//判断广播传递给intent的方法是不是和系统预定义的“开机完成”常量一致


        val pendingResult = goAsync()//它返回一个 PendingResult 对象，相当于申请一个异步通行证
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = TodoRepository(context)
                repository.listAllFuture(System.currentTimeMillis()).forEach { todo ->
                    AlarmScheduler.schedule(context, todo)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
