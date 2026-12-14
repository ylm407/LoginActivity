package com.example.loginactivity.ui.focus

import android.content.Context  // Android SDK：取 SharedPreferences 要用

/**
 * 专注计时的状态仓库。
 *
 * 只存三样东西：状态、本次开始的时间戳、暂停前已经累计跑了多久。
 * 不存“还剩多少秒”——剩余时间每次都现算，这样切页、退到后台、甚至进程被杀，
 * 回来读时间戳就能立刻算出正确的剩余时间，不依赖内存里的计时器有没有活着。
 */
class FocusTimerStore(context: Context) {
    enum class Phase { IDLE, RUNNING, PAUSED }//定义一个枚举类，里面只有空闲，运行中  暂停 三种状态

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var phase: Phase//自定义属性访问器
        get() = when (prefs.getInt(KEY_PHASE, Phase.IDLE.ordinal)) {
            //.ordinal是 Kotlin 给每个枚举状态自动分配的号，这里的条件就是取出系统自动编号
            Phase.RUNNING.ordinal -> Phase.RUNNING
            Phase.PAUSED.ordinal -> Phase.PAUSED
            else -> Phase.IDLE
        }
        private set(value) = prefs.edit().putInt(KEY_PHASE, value.ordinal).apply()
    /**最后这个状态返回给调用它的代码，变量在被调用时相当于也调用了这两个方法，实时在临时会话中进行更新和读取
     * 这样可以保存状态*/
    var target: String
        get() = prefs.getString(KEY_TARGET, "").orEmpty()
        private set(value) = prefs.edit().putString(KEY_TARGET, value).apply()

    /** 本次专注目标，结束后发通知用 */
    var totalMs: Long
        get() = prefs.getLong(KEY_TOTAL, 0L)
        private set(value) = prefs.edit().putLong(KEY_TOTAL, value).apply()
    /** 本次设定的总时长（毫秒） */
    private var startAt: Long
        get() = prefs.getLong(KEY_START_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_START_AT, value).apply()

    /** 本轮计时开始的时刻。暂停时会清掉，继续时重新写 */
    private var accumulatedMs: Long
        get() = prefs.getLong(KEY_ACCUMULATED, 0L)
        set(value) = prefs.edit().putLong(KEY_ACCUMULATED, value).apply()
    /** 之前几轮跑过的总时长，每次暂停时结算进来 */

    fun elapsedMs(now: Long): Long {
        val raw = when (phase) {
            Phase.RUNNING -> accumulatedMs + (now - startAt).coerceAtLeast(0L)
            Phase.PAUSED -> accumulatedMs
            Phase.IDLE -> 0L
        }
        return raw.coerceIn(0L, totalMs)//coerceIn用来把数字强行拉回到（0L, totalMs）
    }/** 到 now 这一刻为止，这次专注一共过去了多少毫秒 */


    fun remainingMs(now: Long): Long = (totalMs - elapsedMs(now)).coerceAtLeast(0L)
    /** 还剩多少毫秒，最小是 0 */

    fun start(target: String, totalMs: Long, now: Long) {
        prefs.edit()
            .putString(KEY_TARGET, target)
            .putLong(KEY_TOTAL, totalMs)
            .putLong(KEY_START_AT, now)
            .putLong(KEY_ACCUMULATED, 0L)
            .putInt(KEY_PHASE, Phase.RUNNING.ordinal)
            .apply()
    }
    /** 开始一次新的专注：先清掉上一次的残留，再写新的起点 用在最开始的时候*/
    fun pause(now: Long) {
        if (phase != Phase.RUNNING) return
        accumulatedMs = accumulatedMs + (now - startAt).coerceAtLeast(0L)
        phase = Phase.PAUSED
    }
    /** 暂停：把这一轮已经跑的时间结算进 accumulatedMs，然后停表 */
    fun resume(now: Long) {
        if (phase != Phase.PAUSED) return
        startAt = now
        phase = Phase.RUNNING
    }
    /** 继续：重新记一个起点，累计时间不动 */

    fun clear() {
        prefs.edit().clear().apply()
    }
    /**  收尾：不管结束还是作废，状态都归零 */
    private companion object {
        const val PREFS_NAME = "focus_timer"
        const val KEY_PHASE = "phase"
        const val KEY_TARGET = "target"
        const val KEY_TOTAL = "total_ms"
        const val KEY_START_AT = "start_at"
        const val KEY_ACCUMULATED = "accumulated_ms"
    }
}
