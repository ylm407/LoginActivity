package com.example.loginactivity.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.loginactivity.R
import com.example.loginactivity.SessionManager
import com.example.loginactivity.ThemeManager
import com.example.loginactivity.data.Todo
import com.example.loginactivity.data.TodoRepository
import com.example.loginactivity.notify.AlarmScheduler
import com.example.loginactivity.ui.todo.AddEditTodoActivity
import com.example.loginactivity.ui.todo.TodoAdapter
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var repository: TodoRepository
    private lateinit var session: SessionManager
    private lateinit var themeManager: ThemeManager
    private lateinit var tvHeroSub: TextView
    private lateinit var tvThemeSub: TextView
    private var userId: Long = -1L
    private var ready = false   //防止界面尚未建好时就去刷新数据、导致崩溃
    private lateinit var rvHomeTodos: RecyclerView
    private lateinit var tvHomeTodosEmpty: TextView

    private val homeTodoAdapter = TodoAdapter(
        onClick = { todo ->  // 点卡片：直接进这条待办的编辑页
            startActivity(
                Intent(requireContext(), AddEditTodoActivity::class.java)
                    .putExtra(AddEditTodoActivity.EXTRA_TODO_ID, todo.id)
            )
        },
        onLongClick = { openTab(R.id.nav_todo) },
        onDoneChanged = { todo, done -> updateDone(todo, done) },
        onPinClick = { todo -> togglePinned(todo) }
    )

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
        rvHomeTodos = view.findViewById(R.id.rvHomeTodos)
        tvHomeTodosEmpty = view.findViewById(R.id.tvHomeTodosEmpty)
        rvHomeTodos.layoutManager = LinearLayoutManager(requireContext())
        rvHomeTodos.adapter = homeTodoAdapter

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
/**防止在 Fragment 的界面（View）还没完全准备好时，就提前去执行数据加载（loadSummary()），从而导致程序崩溃（空指针异常）*/

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)//获取当前手机系统时间的小时数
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

            // 主页只放未完成的前 5 条；排序沿用查询的“置顶 → 截止时间早的在前”
            val preview = todos.filter { !it.isDone }.take(5)
            homeTodoAdapter.submitList(preview)
            tvHomeTodosEmpty.visibility = if (preview.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    /** 主页勾选完成：写库、撤/排闹钟，然后重新加载预览 */
    private fun updateDone(todo: Todo, done: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            val updated = todo.copy(isDone = done)
            repository.update(updated)
            if (done) {
                AlarmScheduler.cancel(requireContext(), updated.id)
            } else {
                AlarmScheduler.schedule(requireContext(), updated)
            }
            loadSummary()
        }
    }

    /** 主页点图钉：切换置顶状态后刷新 */
    private fun togglePinned(todo: Todo) {
        viewLifecycleOwner.lifecycleScope.launch {
            repository.setPinned(todo.id, !todo.isPinned)
            loadSummary()
        }
    }
    /**在不阻塞主线程（UI 线程）的前提下，从数据库获取待办事项列表，统计未完成的任务数量，并根据统计结果动态更新界面上的副标题文本*/
    /** 选中底部导航的某一项，会触发 MainActivity 里的监听去 show/hide */
    private fun openTab(itemId: Int) {
        requireActivity().findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = itemId
    }
}
