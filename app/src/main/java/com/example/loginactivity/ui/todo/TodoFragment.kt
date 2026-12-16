package com.example.loginactivity.ui.todo

import android.content.Intent  // Android SDK：Intent，页面跳转与传参用的"信封"
import android.os.Bundle  // Android SDK：Bundle，页面状态容器（这里只作为回调参数出现）
import android.view.View  // Android SDK：所有控件的基类，findViewById 返回的就是它
import android.widget.EditText  // Android SDK：文本输入控件，这里用于搜索框
import android.widget.TextView  // Android SDK：文本控件，这里用来显示"暂无待办"
import androidx.appcompat.app.AlertDialog  // AndroidX：对话框，删除前弹确认框
import androidx.core.widget.doAfterTextChanged  // AndroidX 扩展：文本变化回调
import androidx.fragment.app.Fragment  // AndroidX：Fragment 基类，本类要继承它
import androidx.lifecycle.lifecycleScope  // AndroidX：把协程绑定到生命周期，页面销毁时自动取消
import androidx.recyclerview.widget.LinearLayoutManager  // AndroidX：线性布局管理器，决定列表竖着排
import androidx.recyclerview.widget.RecyclerView  // AndroidX：列表控件本身
import com.example.loginactivity.R  // 项目自定义：资源索引类，R.id / R.string 都从这里来
import com.example.loginactivity.SessionManager  // 项目自定义：会话管理，用来取当前登录用户 id
import com.example.loginactivity.data.Todo  // 项目自定义：待办数据类
import com.example.loginactivity.data.TodoRepository  // 项目自定义：待办的数据访问层
import com.example.loginactivity.notify.AlarmScheduler  // 项目自定义：闹钟调度器
import com.google.android.material.chip.Chip  // Material 库：分类筛选小标签
import com.google.android.material.chip.ChipGroup  // Material 库：装一组 Chip
import com.google.android.material.floatingactionbutton.FloatingActionButton  // Material 库：右下角圆形按钮
import kotlinx.coroutines.Job  // Kotlin 协程库：保存查询任务，输入新字时取消上一次查询
import kotlinx.coroutines.launch  // Kotlin 协程库：启动一个协程

class TodoFragment : Fragment(R.layout.fragment_todo) //定义了一个名为 TodoFragment 的类，它继承自 Fragment，并且绑定了名为 fragment_todo 的布局
{

    private lateinit var adapter: TodoAdapter
    private lateinit var repository: TodoRepository
    private lateinit var emptyView: TextView  // "暂无待办"那行文字，列表为空时显示
    /**延迟初始化，避免了后续的判空操作。
      */
    private var userId: Long = -1L//声明一个用于记录“当前用户身份”的变量，并给它设置了一个代表“未登录”或“无效”的初始状态。
    private var sortDesc = false
    private var selectedCategory = ""  // 当前分类筛选，空串表示全部
    private lateinit var searchEdit: EditText
    private var loadJob: Job? = null  // 当前正在跑的查询，输入太快时取消上一次，避免旧结果覆盖新结果

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {  // Fragment 的视图已创建回调，这时才能 findViewById
        super.onViewCreated(view, savedInstanceState)  // 先让父类完成它自己的初始化

        repository = TodoRepository(requireContext())
        userId = SessionManager(requireContext()).currentUserId()//获取当前登录用户的 ID，并赋值给之前声明 userId 变量。
        emptyView = view.findViewById(R.id.tvEmpty)  // 在 Fragment 的布局里按 id 找到"暂无待办"文字
        searchEdit = view.findViewById(R.id.etSearch)
        searchEdit.doAfterTextChanged { loadTodos() }  // 每改一个字就按关键词重查

        adapter = TodoAdapter(
            onClick = { todo -> openEditor(todo.id) },
            onLongClick = { todo -> confirmDelete(todo) },
            onDoneChanged = { todo, done -> updateDone(todo, done) },
            onPinClick = { todo -> togglePinned(todo) }
        )
        /**把执行逻辑传给刚才画好的卡片，在点击卡片时能执行fragment的逻辑代码*/
        selectedCategory = savedInstanceState?.getString(KEY_CATEGORY) ?: ""  // 旋转屏幕后把上次选的分类捡回来
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroupCategory)
        val labels = listOf(getString(R.string.todo_filter_all)) + resources.getStringArray(R.array.categories)
        labels.forEachIndexed { index, label ->
            val chip = Chip(requireContext()).apply {
                text = label
                isCheckable = true
                isChecked = if (index == 0) selectedCategory.isEmpty() else label == selectedCategory
            }
            chipGroup.addView(chip)
        }
        /**可点击标签，可自动恢复状态*/
        chipGroup.setOnCheckedStateChangeListener { group, checkedIds ->
            val checked = checkedIds.firstOrNull()?.let { group.findViewById<Chip>(it) }
            selectedCategory = if (checked == null || checked.text == getString(R.string.todo_filter_all)) ""
                               else checked.text.toString()
            loadTodos()  // 换分类立刻重查
        }
        val recycler = view.findViewById<RecyclerView>(R.id.recyclerTodo)  // 找到列表控件
        recycler.layoutManager = LinearLayoutManager(requireContext())  //线性排列
        recycler.adapter = adapter  //给列表设置适配器

        view.findViewById<FloatingActionButton>(R.id.fabAdd).setOnClickListener {  // 右下角"＋"按钮的点击事件
            openEditor(-1L)  // 传 -1 表示新增（编辑页靠这个值区分模式）
        }
       /**给分类标签加上“点击筛选”功能，把待办列表显示出来，并让右下角的“＋”按钮能打开新增页面。*/

        sortDesc = savedInstanceState?.getBoolean(KEY_SORT_DESC) ?: false  // 旋转屏幕后把上次的排序方向捡回来
        val tvSort = view.findViewById<TextView>(R.id.tvSubtitle)
        tvSort.text = getString(if (sortDesc) R.string.todo_sort_desc else R.string.todo_sort_asc)  // 先把当前排序方式写在上面
        tvSort.setOnClickListener {  // 点一下换方向，一开始是早到晚
            sortDesc = !sortDesc
            tvSort.text = getString(if (sortDesc) R.string.todo_sort_desc else R.string.todo_sort_asc)
            loadTodos()  // 更新数据
        }
    }
    override fun onResume() {
        super.onResume()
        if (::adapter.isInitialized) loadTodos()
        /** 从新增/编辑页回到前台，重新查一遍数据库*/
    }

    private fun loadTodos() {
        val order = if (sortDesc) TodoRepository.ORDER_BY_DEADLINE_DESC
                    else TodoRepository.ORDER_BY_DEADLINE_ASC
        val keyword = searchEdit.text?.toString()?.trim().orEmpty()
        loadJob?.cancel()  // 上一次查询还没回来就取消，防止输入快时旧结果把新结果盖掉
        loadJob = viewLifecycleOwner.lifecycleScope.launch {//协程启动
            val todos = repository.listByUser(userId, order, keyword, selectedCategory)  // 获取这个用户的待办，可叠加关键词和分类筛选
            adapter.submitList(todos)  // 把整批数据交给适配器，API，自动刷新
            emptyView.text = getString(  // 列表为空时按原因给不同提示
                when {
                    keyword.isNotEmpty() -> R.string.todo_search_empty
                    selectedCategory.isNotEmpty() -> R.string.todo_category_empty
                    else -> R.string.todo_empty
                }
            )
            emptyView.visibility = if (todos.isEmpty()) View.VISIBLE else View.GONE  // 一条都没有就显示提示，否则隐藏
        }
    }
/**把当前用户的全部待办从数据库重新读出来，显示到列表上*/
    private fun openEditor(todoId: Long) {
        val intent = Intent(requireContext(), AddEditTodoActivity::class.java)  // 造一个指向编辑页的 Intent
        intent.putExtra(AddEditTodoActivity.EXTRA_TODO_ID, todoId)  // 把待办 id 塞进 Intent，-1 表示新增
        startActivity(intent)  // 启动页面（不等回话，回来后靠 onResume 重查）
    }
    /**打开编辑页*/
    private fun updateDone(todo: Todo, done: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            val updated = todo.copy(isDone = done)  // 用 copy 造一个只有 isDone 变了的副本（data class 的用法）
            repository.update(updated)  // 把新状态写回数据库
            if (done) {
                AlarmScheduler.cancel(requireContext(), updated.id)  // 已完成：把闹钟退掉，别再提醒
            } else {
                AlarmScheduler.schedule(requireContext(), updated)  // 取消完成：重新排上闹钟
            }
            loadTodos()  // 改完重查一次，让列表顺序和样式跟着变
        }
    }
/**处理用户点击“完成/取消完成”待办事项时（数据处理更新储存，处理闹钟，刷新界面）*/
    private fun togglePinned(todo: Todo) {
        viewLifecycleOwner.lifecycleScope.launch {
            repository.setPinned(todo.id, !todo.isPinned)  // 置顶↔取消
            loadTodos()  // 重查后置顶的排到最上面
        }
    }

    private fun confirmDelete(todo: Todo) {
        AlertDialog.Builder(requireContext())  // 用建造者模式一步步拼一个对话框
            .setTitle(R.string.confirm_delete_title)
            .setMessage(getString(R.string.confirm_delete_message, todo.title))
            .setPositiveButton(R.string.action_delete) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    repository.delete(todo.id)
                    AlarmScheduler.cancel(requireContext(), todo.id)
                    loadTodos()  // 重查刷新列表
                }
            }
            .setNegativeButton(R.string.action_cancel, null)  // 取消按钮，传 null 表示什么都不做
            .show()
    }
   /**在执行“删除待办事项”这一破坏性操作前，先弹出一个确认对话框，防止用户误触*/
    /**屏幕旋转 / 进程被回收前，把排序方向存起来，重建后再从 savedInstanceState 取回来*/
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SORT_DESC, sortDesc)
        outState.putString(KEY_CATEGORY, selectedCategory)
    }

    companion object {
        private const val KEY_SORT_DESC = "sort_desc"  // 排序方向在 Bundle 里的键名
        private const val KEY_CATEGORY = "selected_category"  // 分类筛选在 Bundle 里的键名
    }
}
