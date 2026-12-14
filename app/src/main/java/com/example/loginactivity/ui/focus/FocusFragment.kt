package com.example.loginactivity.ui.focus

import android.os.Bundle  // Android SDK：保存/恢复状态用的数据容器
import android.os.Handler  // Android SDK：往主线程消息队列里丢任务
import android.os.Looper  // Android SDK：主线程的 Looper，Handler 要挂在它上面
import android.view.View  // Android SDK：所有控件的基类
import android.view.WindowManager  // Android SDK：窗口标志位（屏幕常亮）
import android.widget.ProgressBar  // Android SDK：进度条控件
import android.widget.TextView  // Android SDK：文本控件
import android.widget.Toast  // Android SDK：短提示弹窗
import androidx.appcompat.app.AlertDialog  // AndroidX：确认对话框，作废前拦一下
import androidx.core.widget.doAfterTextChanged  // AndroidX 扩展：文本变化回调
import androidx.fragment.app.Fragment  // AndroidX：Fragment 基类
import com.example.loginactivity.R  // 项目：资源索引（R.id / R.string）
import com.example.loginactivity.TimeUtils  // 项目：秒数格式化成 mm:ss
import com.example.loginactivity.notify.NotificationHelper  // 项目：发完成通知
import com.google.android.material.button.MaterialButton  // Material 库：按钮
import com.google.android.material.textfield.TextInputEditText  // Material 库：输入框本体
import com.google.android.material.textfield.TextInputLayout  // Material 库：输入框外壳，负责 hint 和报错

class FocusFragment : Fragment(R.layout.fragment_focus) {  // 构造时直接传入布局文件

    private lateinit var tilTarget: TextInputLayout  // 目标输入框外壳，用来显示红色错误
    private lateinit var etTarget: TextInputEditText  // 目标输入框，用户打字的地方
    private lateinit var tilMinutes: TextInputLayout  // 时长输入框外壳
    private lateinit var etMinutes: TextInputEditText  // 时长输入框
    private lateinit var tvTimer: TextView  // 大字倒计时
    private lateinit var progressTimer: ProgressBar  // 横向进度条
    private lateinit var btnPrimary: MaterialButton  // 主按钮：开始 / 暂停 / 继续，按状态换文字
    private lateinit var btnStop: MaterialButton  // 提前结束：算作完成
    private lateinit var btnDiscard: MaterialButton  // 本次作废：不留记录

    private lateinit var store: FocusTimerStore  // 计时状态放在 SharedPreferences 里，不靠内存变量

    private val handler = Handler(Looper.getMainLooper())  // 所有刷新都回主线程做

    // 每 200ms 重算一次剩余时间，数字跳得准，又不用每帧都干活
    private val ticker = object : Runnable {
        override fun run() {
            refresh()  // 用时间戳重算，不依赖计时器自己数到哪了
            if (store.phase == FocusTimerStore.Phase.RUNNING) {
                handler.postDelayed(this, 200L)  // 还在跑就继续排下一次
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {  // View 创建完成后回调
        super.onViewCreated(view, savedInstanceState)  // 执行一遍父类（Fragment）里同名的方法

        store = FocusTimerStore(requireContext())  // 状态仓库，读写的是磁盘上的一个小 xml

        tilTarget = view.findViewById(R.id.tilFocusTarget)  // 绑定控件
        etTarget = view.findViewById(R.id.etFocusTarget)
        tilMinutes = view.findViewById(R.id.tilFocusMinutes)
        etMinutes = view.findViewById(R.id.etFocusMinutes)
        tvTimer = view.findViewById(R.id.tvTimer)
        progressTimer = view.findViewById(R.id.progressTimer)
        btnPrimary = view.findViewById(R.id.btnStartFocus)  // 主按钮
        btnStop = view.findViewById(R.id.btnStopFocus)  // 提前结束
        btnDiscard = view.findViewById(R.id.btnDiscardFocus)  // 本次作废

        btnPrimary.setOnClickListener { onPrimaryClick() }  // 一个按钮三种身份，点了再看当前是哪种状态
        btnStop.setOnClickListener { complete(early = true) }  // 提前结束：按完成处理
        btnDiscard.setOnClickListener { confirmDiscard() }  // 作废：先弹框确认

        clearErrorsOnEdit()  // 一改输入框就清掉上次的红字
        refresh()  // 可能上次没结束（切页、退后台），按存下来的状态把界面摆对
    }

    /** 用户一改输入框，就把上一次的红字清掉 */
    private fun clearErrorsOnEdit() {
        etTarget.doAfterTextChanged {
            tilTarget.error = null
            previewWhileIdle()  // 还没开始时，让大字跟着输入框里的分钟数走
        }
        etMinutes.doAfterTextChanged {
            tilMinutes.error = null
            previewWhileIdle()
        }
    }

    /** 主按钮：没开始就启动，在跑就暂停，暂停了就继续 */
    private fun onPrimaryClick() {
        when (store.phase) {
            FocusTimerStore.Phase.IDLE -> startFocus()
            FocusTimerStore.Phase.RUNNING -> pauseFocus()
            FocusTimerStore.Phase.PAUSED -> resumeFocus()
        }
    }

    /** 开始一次新的专注 */
    private fun startFocus() {
        val target = etTarget.text?.toString()?.trim().orEmpty()  // 取目标，null 就当成空串
        val minutes = etMinutes.text?.toString()?.toIntOrNull() ?: 0  // 转不成数字当 0

        tilTarget.error = null
        tilMinutes.error = null  // 清掉上一次的旧状态

        if (target.isEmpty()) {
            tilTarget.error = getString(R.string.error_target_empty)
            return
        }
        if (minutes !in 1..180) {
            tilMinutes.error = getString(R.string.error_minutes_invalid)
            return
        }

        val totalMs = minutes * 60_000L  // 分钟换算成毫秒，统一用一个单位算，避免来回取整丢秒
        store.start(target, totalMs, System.currentTimeMillis())  // 只写时间戳，状态落盘

        Toast.makeText(requireContext(), R.string.toast_focus_started, Toast.LENGTH_SHORT).show()
        startTicking()  // 把刷新循环拉起来
        refresh()
    }

    /** 暂停：把这一轮已经跑的时间结算进磁盘，然后停表 */
    private fun pauseFocus() {
        store.pause(System.currentTimeMillis())
        handler.removeCallbacks(ticker)  // 不跑了就不用再刷新
        Toast.makeText(requireContext(), R.string.toast_focus_paused, Toast.LENGTH_SHORT).show()
        refresh()
    }

    /** 继续：重新记一个起点，之前累计的时间不动 */
    private fun resumeFocus() {
        store.resume(System.currentTimeMillis())
        Toast.makeText(requireContext(), R.string.toast_focus_resumed, Toast.LENGTH_SHORT).show()
        startTicking()
        refresh()
    }

    /**
     * 收尾。early = true 是用户点了「提前结束」，也按完成算，发通知；
     * early = false 是时间自然走完，同样发通知。两者的差别只在提示文案。
     */
    private fun complete(early: Boolean) {
        val phase = store.phase
        if (phase == FocusTimerStore.Phase.IDLE) return  // 本来就没在计时，什么都不做

        val target = store.target
        store.clear()  // 状态清空，下次进来就是干净的 IDLE
        stopTicking()
        applyKeepScreenOn(false)
        refresh()  // 界面回到初始态

        if (!isAdded) return  // 页面已经脱离时不能取 context
        NotificationHelper.showFocusDone(requireContext(), target)  // 发系统通知
        val message = if (early) {
            getString(R.string.toast_focus_finished_early, target)  // 提前结束也算完成，文案里说清楚
        } else {
            getString(R.string.toast_focus_done)
        }
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    /** 作废前先确认，避免手滑把已经跑了半小时的记录清掉 */
    private fun confirmDiscard() {
        if (store.phase == FocusTimerStore.Phase.IDLE) return
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.confirm_focus_discard_title)
            .setMessage(R.string.confirm_focus_discard_message)
            .setPositiveButton(R.string.action_discard_confirm) { _, _ -> discard() }
            .setNegativeButton(R.string.action_cancel, null)  // 取消什么都不做
            .show()
    }

    /** 作废：清状态、不发通知、不留记录 */
    private fun discard() {
        store.clear()
        stopTicking()
        applyKeepScreenOn(false)
        refresh()
        Toast.makeText(requireContext(), R.string.toast_focus_discarded, Toast.LENGTH_SHORT).show()
    }

    /** 把界面按 store 里的状态重新摆一遍，所有显示都由这里算出来 */
    private fun refresh() {
        when (store.phase) {
            FocusTimerStore.Phase.IDLE -> renderIdle()
            FocusTimerStore.Phase.RUNNING, FocusTimerStore.Phase.PAUSED -> renderRunning()
        }
    }

    /** 没在计时：按钮回到“开始”，输入框可编辑，大字跟着输入框预览 */
    private fun renderIdle() {
        applyKeepScreenOn(false)  // 没计时就不该常亮
        btnPrimary.text = getString(R.string.action_start_focus)
        btnPrimary.isEnabled = true
        btnStop.isEnabled = false
        btnDiscard.isEnabled = false
        etTarget.isEnabled = true
        etMinutes.isEnabled = true
        previewWhileIdle()  // 大字显示输入框里的分钟数
    }

    /** 计时中或暂停中：按钮换成暂停/继续，输入框锁住，大字显示真实剩余时间 */
    private fun renderRunning() {
        val phase = store.phase
        val remainMs = store.remainingMs(System.currentTimeMillis())

        // 时间刚好走完：自动收尾。只在 RUNNING 时判，暂停时剩余时间本来就不动
        if (phase == FocusTimerStore.Phase.RUNNING && remainMs <= 0L) {
            complete(early = false)
            return
        }

        applyKeepScreenOn(phase == FocusTimerStore.Phase.RUNNING)  // 只有真在跑才常亮，暂停就让它能息屏

        btnPrimary.text = if (phase == FocusTimerStore.Phase.RUNNING) {
            getString(R.string.action_focus_pause)
        } else {
            getString(R.string.action_focus_resume)
        }
        btnPrimary.isEnabled = true
        btnStop.isEnabled = true
        btnDiscard.isEnabled = true
        etTarget.isEnabled = false  // 已经开始了就别让中途改目标和时长
        etMinutes.isEnabled = false

        val totalSec = (store.totalMs / 1000).toInt().coerceAtLeast(1)
        val remainSec = ((remainMs + 999) / 1000).toInt()  // 向上取整，最后半秒也显示 00:01 而不是提前跳 00:00
        progressTimer.max = totalSec
        progressTimer.progress = remainSec  // 进度条从满格往下掉
        tvTimer.text = TimeUtils.formatClock(remainSec)
    }

    /** 还没开始时，用输入框里的分钟数预览一下总时长，省得用户猜 */
    private fun previewWhileIdle() {
        if (store.phase != FocusTimerStore.Phase.IDLE) return
        val minutes = etMinutes.text?.toString()?.toIntOrNull() ?: 0
        if (minutes <= 0) {
            tvTimer.text = TimeUtils.formatClock(0)
            progressTimer.max = 1
            progressTimer.progress = 0
            return
        }
        val totalSec = minutes * 60
        progressTimer.max = totalSec
        progressTimer.progress = totalSec  // 预览态进度条是满的，符合“还没消耗”的直觉
        tvTimer.text = TimeUtils.formatClock(totalSec)
    }

    /** 屏幕常亮开关，状态变了就同步一次，避免来回加标志位 */
    private fun applyKeepScreenOn(need: Boolean) {
        val window = activity?.window ?: return
        if (need) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun startTicking() {
        handler.removeCallbacks(ticker)  // 先撤掉可能还在排的那一个，防止叠加出多条循环
        handler.post(ticker)
    }

    private fun stopTicking() {
        handler.removeCallbacks(ticker)
    }

    /** 切回这个页签时不会走 onResume（Fragment 只是 hide），所以两个回调都要补一遍 */
    override fun onResume() {
        super.onResume()
        if (!this::store.isInitialized) return  // View 还没建好时不碰
        refresh()
        if (store.phase == FocusTimerStore.Phase.RUNNING) startTicking()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!this::store.isInitialized) return
        if (hidden) {
            stopTicking()  // 页面藏起来了，没必要继续每秒刷 UI
            applyKeepScreenOn(false)  // 也别占着屏幕常亮
        } else {
            refresh()
            if (store.phase == FocusTimerStore.Phase.RUNNING) startTicking()
        }
    }

    override fun onDestroyView() {
        stopTicking()  // 必须撤掉，否则 Runnable 持有 View 会泄漏
        applyKeepScreenOn(false)  // 走了就别再让屏幕常亮
        super.onDestroyView()
    }
}
