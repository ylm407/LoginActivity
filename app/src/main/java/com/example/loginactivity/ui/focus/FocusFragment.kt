package com.example.loginactivity.ui.focus

import android.os.Bundle  // Android SDK：保存/恢复状态用的数据容器
import android.os.Handler  // Android SDK：往主线程消息队列里丢任务
import android.os.Looper  // Android SDK：主线程的 Looper，Handler 要挂在它上面
import android.view.MotionEvent  // Android SDK：触摸事件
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
import kotlin.random.Random  // Kotlin 标准库：随机抽名言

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
    private lateinit var tvQuote: TextView  // 随机名言
    private lateinit var btnNewQuote: MaterialButton  // 换一句名言
    private var quoteIndex = -1  // 保证第一次抽签时能顺利抽到第一句话，不会被防重复逻辑给卡住

    private lateinit var store: FocusTimerStore  // 计时状态放在 SharedPreferences 里，不靠内存变量

    private val handler = Handler(Looper.getMainLooper())//找得线程自带的给消息循环的类，并把handler绑在主线程looper上

    private val ticker = object : Runnable {//构造一个匿名对象实现Runnable接口
        override fun run() {
            refresh()//把界面按 store 里的状态重新摆一遍
            if (store.phase == FocusTimerStore.Phase.RUNNING) {
                handler.postDelayed(this, 200L)//如果状态时running就再排下一次
            }
        }
    }
    /**每次执行时刷新界面，这里利用run（）让系统能够在0.2秒后自动自行代码，形成循环。*/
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
        tvQuote = view.findViewById(R.id.tvQuote)  // 随机名言
        btnNewQuote = view.findViewById(R.id.btnNewQuote)  // 换一句名言
        btnNewQuote.setOnClickListener {
            clearErrors()  // 点别处也算重新操作，先清掉上次红字
            showRandomQuote()
        }  // 点刷新图标随机换一条

        btnPrimary.setOnClickListener { onPrimaryClick() }  // 一个按钮三种身份，点了再看当前是哪种状态
        btnStop.setOnClickListener { complete(early = true) }  // 提前结束：按完成处理
        btnDiscard.setOnClickListener { confirmDiscard() }  // 作废：先弹框确认

        clearErrorsOnEdit()  // 一改输入框就清掉上次的红字
        clearErrorsOnTouch(view)  // 手指按到页面空白或输入框也清红字
        refresh()  // 可能上次没结束（切页、退后台），按存下来的状态把界面摆对
        showRandomQuote()  // 进页面先显示一条名言
    }

    private fun clearErrorsOnEdit() {
        etTarget.doAfterTextChanged {
            tilTarget.error = null
            previewWhileIdle()
        }
        etMinutes.doAfterTextChanged {
            tilMinutes.error = null
            previewWhileIdle()
        }
    }
    /**当用一概输入框就把红字删掉，并且下面的大字和输入框内的字一样*/
    private fun clearErrorsOnTouch(root: View) {
        val listener = View.OnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) clearErrors()
            false  // 返回 false，不拦截点击，输入框和按钮照常工作
        }
        root.setOnTouchListener(listener)
        etTarget.setOnTouchListener(listener)
        etMinutes.setOnTouchListener(listener)
    }
    /**手指按到页面空白或任一输入框时，把两个红字清掉；只有再次点开始且校验不过才重新出现*/

    private fun clearErrors() {
        tilTarget.error = null
        tilMinutes.error = null
    }
    /**清掉目标和时长输入框的红字报错*/

    private fun onPrimaryClick() {
        when (store.phase) {
            FocusTimerStore.Phase.IDLE -> startFocus()
            FocusTimerStore.Phase.RUNNING -> pauseFocus()
            FocusTimerStore.Phase.PAUSED -> resumeFocus()
        }
    }/** 主按钮：没开始就启动，在跑就暂停，暂停了就继续 */

    private fun startFocus() {
        val target = etTarget.text?.toString()?.trim().orEmpty()  // 取目标，null 就当成空串
        val minutes = etMinutes.text?.toString()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0  // 支持小数分钟，逗号小键盘当小数点

        tilTarget.error = null
        tilMinutes.error = null
        if (target.isEmpty()) {
            tilTarget.error = getString(R.string.error_target_empty)
            return
        }
        if (minutes !in 0.1..180.0) {
            tilMinutes.error = getString(R.string.error_minutes_invalid)
            return
        }

        val totalMs = (minutes * 60_000).toLong()  // 分钟换算成毫秒，统一用一个单位算，避免来回取整丢秒
        store.start(target, totalMs, System.currentTimeMillis())
        showRandomQuote()  // 每次开始专注换一条名言
        //调用FoucsFragment里面的start函数，把最一开始的信息存到SharedPreferences中
        Toast.makeText(requireContext(), R.string.toast_focus_started, Toast.LENGTH_SHORT).show()
        startTicking()  // 把刷新循环拉起来
        refresh()
    } /** 开始一次新的专注 ，规范目标和专注时间填写的格式，并把初始信息存到sharedpreferences中*/

    private fun pauseFocus() {
        store.pause(System.currentTimeMillis())//获取状态
        handler.removeCallbacks(ticker)
        Toast.makeText(requireContext(), R.string.toast_focus_paused, Toast.LENGTH_SHORT).show()
        refresh()
    }
    /** 暂停：把这一轮已经跑的时间结算进磁盘，然后停表 */
    private fun resumeFocus() {
        store.resume(System.currentTimeMillis())
        Toast.makeText(requireContext(), R.string.toast_focus_resumed, Toast.LENGTH_SHORT).show()
        startTicking()
        refresh()
    }
    /**“恢复专注”按钮的点击事件*/
    private fun complete(early: Boolean) {
        val phase = store.phase
        if (phase == FocusTimerStore.Phase.IDLE) return  // 本来就没在计时，什么都不做

        val target = store.target
        store.clear()  // 状态清空，下次进来就是干净的 IDLE
        stopTicking()//停止刷新循环：移除尚未执行的 ticker，循环立即中断
        applyKeepScreenOn(false)//屏幕常亮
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
    /**用户中途点结束或到点自然结束后的收尾工作*/

    private fun confirmDiscard() {
        if (store.phase == FocusTimerStore.Phase.IDLE) return
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.confirm_focus_discard_title)
            .setMessage(R.string.confirm_focus_discard_message)
            .setPositiveButton(R.string.action_discard_confirm) { _, _ -> discard() }
            .setNegativeButton(R.string.action_cancel, null)  // 取消什么都不做
            .show()
    }/** 作废前先确认，避免手滑把已经跑了半小时的记录清掉 */

    private fun discard() {
        store.clear()
        stopTicking()
        applyKeepScreenOn(false)
        refresh()
        Toast.makeText(requireContext(), R.string.toast_focus_discarded, Toast.LENGTH_SHORT).show()
    }
    /** 作废：清状态、不发通知、不留记录 */
    private fun refresh() {
        when (store.phase) {
            FocusTimerStore.Phase.IDLE -> renderIdle()
            FocusTimerStore.Phase.RUNNING, FocusTimerStore.Phase.PAUSED -> renderRunning()
        }
    }/** 把界面按 store 里的状态重新摆一遍，所有显示都由这里算出来！*/

    private fun renderIdle() {
        applyKeepScreenOn(false)  // 没计时就不该常亮
        btnPrimary.text = getString(R.string.action_start_focus)
        btnPrimary.isEnabled = true//主按钮
        btnStop.isEnabled = false//
        btnDiscard.isEnabled = false//作废按钮
        etTarget.isEnabled = true
        etMinutes.isEnabled = true
        previewWhileIdle()  // 大字显示输入框里的分钟数
    }
    /** 没在计时情况下下调用该函数，按钮回到“开始”，输入框可编辑，大字跟着输入框预览 */
    private fun renderRunning() {
        val phase = store.phase
        val remainMs = store.remainingMs(System.currentTimeMillis())
        if (phase == FocusTimerStore.Phase.RUNNING && remainMs <= 0L) {
            complete(early = false)
            return
        }
        /**Case1：正在运行中并走完了，界面显示为自动收尾*/
        applyKeepScreenOn(phase == FocusTimerStore.Phase.RUNNING)
        // 只有真在跑才常亮，暂停就让它能息屏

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
        //设置控件和显示的文本
        val totalSec = (store.totalMs / 1000).toInt().coerceAtLeast(1)
        //总毫秒数除以 1000，变成总秒数，如果最小值小于一就变成一
        val remainSec = ((remainMs + 999) / 1000).toInt()  //算剩余秒数，并向上取整，最后半秒也显示 00:01 而不是提前跳 00:00
        progressTimer.max = totalSec
        progressTimer.progress = remainSec  // 进度条从满格往下掉
        tvTimer.text = TimeUtils.formatClock(remainSec)
    }
        /** 计时中或暂停中：按钮换成暂停/继续，输入框锁住，大字显示真实剩余时间 */
    private fun previewWhileIdle() {
        if (store.phase != FocusTimerStore.Phase.IDLE) return//在空闲的时候进入预览状态
        val minutes = etMinutes.text?.toString()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        if (minutes <= 0) {
            tvTimer.text = TimeUtils.formatClock(0)
            progressTimer.max = 1
            progressTimer.progress = 0
            return
        }
        val totalSec = (minutes * 60).toInt()
        progressTimer.max = totalSec//输入总秒数
        progressTimer.progress = totalSec
        tvTimer.text = TimeUtils.formatClock(totalSec)
    }

    private fun showRandomQuote() {
        val quotes = resources.getStringArray(R.array.focus_quotes)
        if (quotes.isEmpty()) return
        var next = Random.nextInt(quotes.size)//随机抽一个数字
        if (quotes.size > 1 && next == quoteIndex) {
            next = (next + 1) % quotes.size  //如果前后一样就顺延下一张，区域能保证不会越界
        }
        quoteIndex = next
        tvQuote.text = quotes[next]
    }

    /** 还没开始时，输入分钟数时下方有预览效果*/
    private fun applyKeepScreenOn(need: Boolean) {
        val window = activity?.window ?: return//activity?.window获取当前窗口
        if (need) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
}
     /**根据调用函数传进来的参数来判断窗口是否常亮*/
    private fun startTicking() {
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }
    /**启动刷新循环：先从消息队列中移除尚未执行的 ticker，防止重复排队导致刷新频率翻倍；
     * 再立即安排一次 ticker，让界面在下一拍刷新*/
    private fun stopTicking() {
        handler.removeCallbacks(ticker)
    }

    /**停止刷新循环：移除尚未执行的 ticker，循环立即中断。*/
    override fun onResume() {
        super.onResume()//Activity进入“已恢复”状态，进入前台，并且准备好与用户进行交互时，系统就会调用这个方法
        if (!this::store.isInitialized) return  // View 还没建好时不碰
        refresh()
        if (store.phase == FocusTimerStore.Phase.RUNNING) startTicking()
    }
    /**切换页面再回到页面时更新*/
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
    /**用户切到别的页面了，停止计时，屏幕关闭；用户又切回来了，相反。*/
    override fun onDestroyView() {
        stopTicking()  // 必须撤掉，否则 Runnable 持有 View 会泄漏
        applyKeepScreenOn(false)  // 走了就别再让屏幕常亮
        super.onDestroyView()//回收控件
    }
}   /**切到别的页面，彻底销毁*/
