package com.example.loginactivity.ui.home

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.loginactivity.R
import com.example.loginactivity.SessionManager
import com.example.loginactivity.ThemeManager
import com.example.loginactivity.data.TodoRepository
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 首页：问候语 + 一条主卡片 + 四个宫格入口。
 * 入口本身不做事，只是把底部导航切到对应的页签，真正的功能仍在原来的三个 Fragment 里。
 */
class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var repository: TodoRepository
    private lateinit var session: SessionManager
    private lateinit var themeManager: ThemeManager
    private lateinit var tvHeroSub: TextView
    private lateinit var tvThemeSub: TextView
    private var userId: Long = -1L
    private var ready = false   // 视图建好之前，onHiddenChanged 可能先来，用这个挡住

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        repository = TodoRepository(requireContext())
        session = SessionManager(requireContext())
        themeManager = ThemeManager(requireContext())
        userId = session.currentUserId()

        // 问候语按时段换，日期按系统时间格式化
        view.findViewById<TextView>(R.id.tvGreeting).text = getString(greetingRes())
        view.findViewById<TextView>(R.id.tvDate).text =
            SimpleDateFormat(getString(R.string.home_date_format), Locale.CHINA).format(Date())

        tvHeroSub = view.findViewById(R.id.tvHeroSub)
        tvThemeSub = view.findViewById(R.id.tvThemeSub)

        // 四个入口 + 主卡片：都是切底部导航，切页由 MainActivity 统一处理
        view.findViewById<View>(R.id.cardHero).setOnClickListener { openTab(R.id.nav_todo) }
        view.findViewById<MaterialCardView>(R.id.cardTodo).setOnClickListener { openTab(R.id.nav_todo) }
        view.findViewById<MaterialCardView>(R.id.cardFocus).setOnClickListener { openTab(R.id.nav_focus) }
        view.findViewById<MaterialCardView>(R.id.cardProfile).setOnClickListener { openTab(R.id.nav_profile) }
        view.findViewById<MaterialCardView>(R.id.cardTheme).setOnClickListener {
            themeManager.setDark(!themeManager.isDark())   // 存 + 应用，界面会被系统重建
        }

        ready = true
        loadSummary()
    }

    override fun onResume() {
        super.onResume()
        if (ready) loadSummary()
    }

    /** 用 show/hide 切页时不会走 onResume，靠这个回调在重新露出来时刷新数字 */
    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && ready) loadSummary()
    }

    private fun greetingRes(): Int {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 11 -> R.string.home_greeting_morning
            hour < 13 -> R.string.home_greeting_noon
            hour < 18 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        }
    }

    /** 主卡片副标题显示未完成条数，深色模式入口显示当前是深还是浅 */
    private fun loadSummary() {
        tvThemeSub.text = getString(
            if (themeManager.isDark()) R.string.tile_theme_sub_dark
            else R.string.tile_theme_sub_light
        )
        viewLifecycleOwner.lifecycleScope.launch {
            val todos = repository.listByUser(userId)
            val pending = todos.count { !it.isDone }
            tvHeroSub.text = when {
                todos.isEmpty() -> getString(R.string.home_hero_sub_empty)
                pending == 0 -> getString(R.string.home_hero_sub_all_done)
                else -> getString(R.string.home_hero_sub_pending, pending)
            }
        }
    }

    /** 选中底部导航的某一项，会触发 MainActivity 里的监听去 show/hide */
    private fun openTab(itemId: Int) {
        requireActivity().findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = itemId
    }
}
