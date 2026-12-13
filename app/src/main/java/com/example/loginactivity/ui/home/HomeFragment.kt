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
    private var ready = false   //防止界面尚未建好时就去刷新数据、导致崩溃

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
        //获取当前系统时间，并按照 strings.xml 中定义的格式，将其转换为中文格式的日期字符串。
        tvHeroSub = view.findViewById(R.id.tvHeroSub)
        tvThemeSub = view.findViewById(R.id.tvThemeSub)

        view.findViewById<View>(R.id.cardHero).setOnClickListener { openTab(R.id.nav_todo) }
        view.findViewById<MaterialCardView>(R.id.cardTodo)
            .setOnClickListener { openTab(R.id.nav_todo) }
        view.findViewById<MaterialCardView>(R.id.cardFocus)
            .setOnClickListener { openTab(R.id.nav_focus) }
        view.findViewById<MaterialCardView>(R.id.cardProfile)
            .setOnClickListener { openTab(R.id.nav_profile) }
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
/**，这里的ready变量，防止在 Fragment 的界面（View）还没完全准备好时，就提前去执行数据加载（loadSummary()），从而导致程序崩溃（空指针异常）*/

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && ready) loadSummary()
    }
/**首页从别的页签切回来时，刷新一遍汇总数字。(参数是系统自动调的)*/
    private fun greetingRes(): Int {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 11 -> R.string.home_greeting_morning
            hour < 13 -> R.string.home_greeting_noon
            hour < 18 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        }
    }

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
    /**在不阻塞主线程（UI 线程）的前提下，从数据库获取待办事项列表，统计未完成的任务数量，并根据统计结果动态更新界面上的副标题文本*/
    /** 选中底部导航的某一项，会触发 MainActivity 里的监听去 show/hide */
    private fun openTab(itemId: Int) {
        requireActivity().findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = itemId
    }
}
