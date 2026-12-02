package com.example.loginactivity.ui.focus

import android.os.Bundle  // Android SDK：保存/恢复状态用的数据容器
import android.os.CountDownTimer  // Android SDK：倒计时器，到点回调
import android.view.View  // Android SDK：所有控件的基类
import android.view.WindowManager  // Android SDK：窗口标志位（屏幕常亮）
import android.widget.ProgressBar  // Android SDK：进度条控件
import android.widget.TextView  // Android SDK：文本控件
import android.widget.Toast  // Android SDK：短提示弹窗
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
    private lateinit var btnStart: MaterialButton  // 开始按钮
    private lateinit var btnStop: MaterialButton  // 结束按钮

    private var countDownTimer: CountDownTimer? = null  // 计时器；null 表示当前没在计时
    private var targetText: String = ""  // 记住目标文案，结束时通知里要用

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {  // View 创建完成后回调
        super.onViewCreated(view, savedInstanceState)  // 先让父类做默认处理

        tilTarget = view.findViewById(R.id.tilFocusTarget)  // 绑定 8 个控件
        etTarget = view.findViewById(R.id.etFocusTarget)
        tilMinutes = view.findViewById(R.id.tilFocusMinutes)
        etMinutes = view.findViewById(R.id.etFocusMinutes)
        tvTimer = view.findViewById(R.id.tvTimer)
        progressTimer = view.findViewById(R.id.progressTimer)
        btnStart = view.findViewById(R.id.btnStartFocus)
        btnStop = view.findViewById(R.id.btnStopFocus)

        btnStart.setOnClickListener { startFocus() }  // 点「开始专注」
        btnStop.setOnClickListener { stopFocus(showToast = true) }  // 点「结束本次」
    }

    private fun startFocus() {  // 开始一次专注
        if (countDownTimer != null) return  // 已在计时就不重复启动

        val target = etTarget.text?.toString()?.trim().orEmpty()  // 取目标文字、去空格，null 兜成空串
        val minutes = etMinutes.text?.toString()?.toIntOrNull() ?: 0  // 取分钟数，转不成数字就当 0

        tilTarget.error = null  // 先清掉上一次的红色错误
        tilMinutes.error = null

        if (target.isEmpty()) {  // 目标必填
            tilTarget.error = getString(R.string.error_target_empty)  // 框下报红提示
            return
        }
        if (minutes !in 1..180) {  // 时长限制 1-180 分钟
            tilMinutes.error = getString(R.string.error_minutes_invalid)  // 框下报红提示
            return
        }

        targetText = target  // 存起来给结束通知用
        val totalSeconds = minutes * 60  // 分钟换算成秒

        progressTimer.max = totalSeconds  // 进度条满格 = 总秒数
        progressTimer.progress = totalSeconds  // 一开始满格，之后随剩余时间收缩
        tvTimer.text = TimeUtils.formatClock(totalSeconds)  // 显示成 mm:ss
        btnStart.isEnabled = false  // 计时中不能再点开始
        btnStop.isEnabled = true  // 这时才允许结束

        // 计时期间别让屏幕熄灭
        requireActivity().window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)  // 给窗口加常亮标志
        Toast.makeText(requireContext(), R.string.toast_focus_started, Toast.LENGTH_SHORT).show()  // 提示已开始

        countDownTimer = object : CountDownTimer(totalSeconds * 1000L, 1000L) {  // 总时长(毫秒)，每 1000ms 回调一次
            override fun onTick(millisUntilFinished: Long) {  // 每秒调用一次，参数是剩余毫秒
                val remainSeconds = (millisUntilFinished / 1000).toInt()  // 毫秒转整秒
                tvTimer.text = TimeUtils.formatClock(remainSeconds)  // 刷新大字时间
                progressTimer.progress = remainSeconds  // 进度条同步收缩
            }

            override fun onFinish() {  // 倒计时归零
                countDownTimer = null  // 状态复位，否则下次开始会被拦住
                resetUi()  // 界面复位
                if (!isAdded) return  // 页面已脱离时不能取 context，直接返回
                NotificationHelper.showFocusDone(requireContext(), targetText)  // 发系统通知
                Toast.makeText(requireContext(), R.string.toast_focus_done, Toast.LENGTH_LONG).show()  // 屏幕内再提示一次
            }
        }.start()  // start() 真正启动计时
    }

    private fun stopFocus(showToast: Boolean) {  // 主动结束（不算完成，不发通知）
        val wasRunning = countDownTimer != null  // 记住之前是否真在跑
        countDownTimer?.cancel()  // 取消计时，不再回调
        countDownTimer = null
        resetUi()
        if (showToast && wasRunning) {  // 只有确实在跑才提示，避免无脑弹 Toast
            Toast.makeText(requireContext(), R.string.toast_focus_stopped, Toast.LENGTH_SHORT).show()
        }
    }

    private fun resetUi() {  // 把界面恢复成未开始的样子
        activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)  // 清常亮，恢复自动熄屏
        btnStart.isEnabled = true  // 开始按钮可用
        btnStop.isEnabled = false  // 结束按钮变灰
        tvTimer.text = TimeUtils.formatClock(0)  // 时间归零
        progressTimer.progress = 0  // 进度条清空
    }

    override fun onDestroyView() {  // 页面销毁时收尾
        countDownTimer?.cancel()  // 必须取消，否则匿名内部类持有 View 会泄漏
        countDownTimer = null
        activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)  // 走了就别再让屏幕常亮
        super.onDestroyView()
    }
}
