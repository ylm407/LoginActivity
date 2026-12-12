package com.example.loginactivity.ui.todo  // 声明包名：本文件属于 ui/todo 这个包

import android.content.Intent  // Android SDK：Intent，页面跳转与传参用的"信封"
import android.os.Bundle  // Android SDK：Bundle，页面状态容器（这里只作为回调参数出现）
import android.view.View  // Android SDK：所有控件的基类，findViewById 返回的就是它
import android.widget.TextView  // Android SDK：文本控件，这里用来显示"暂无待办"
import androidx.appcompat.app.AlertDialog  // AndroidX：对话框，删除前弹确认框
import androidx.fragment.app.Fragment  // AndroidX：Fragment 基类，本类要继承它
import androidx.lifecycle.lifecycleScope  // AndroidX：把协程绑定到生命周期，页面销毁时自动取消
import androidx.recyclerview.widget.LinearLayoutManager  // AndroidX：线性布局管理器，决定列表竖着排
import androidx.recyclerview.widget.RecyclerView  // AndroidX：列表控件本身
import com.example.loginactivity.R  // 项目自定义：资源索引类，R.id / R.string 都从这里来
import com.example.loginactivity.SessionManager  // 项目自定义：会话管理，用来取当前登录用户 id
import com.example.loginactivity.data.Todo  // 项目自定义：待办数据类
import com.example.loginactivity.data.TodoRepository  // 项目自定义：待办的数据访问层
import com.example.loginactivity.notify.AlarmScheduler  // 项目自定义：闹钟调度器
import com.google.android.material.floatingactionbutton.FloatingActionButton  // Material 库：右下角圆形按钮
import kotlinx.coroutines.launch  // Kotlin 协程库：启动一个协程

class TodoFragment : Fragment(R.layout.fragment_todo) //定义了一个名为 TodoFragment 的类，它继承自 Fragment，并且绑定了名为 fragment_todo 的布局
{

    private lateinit var adapter: TodoAdapter  // 列表适配器，负责把 Todo 渲染成卡片
    private lateinit var repository: TodoRepository  // 数据访问对象，负责查库、改库
    private lateinit var emptyView: TextView  // "暂无待办"那行文字，列表为空时显示
    /**延迟初始化，避免了后续的判空操作。
      */
    private var userId: Long = -1L//声明一个用于记录“当前用户身份”的变量，并给它设置了一个代表“未登录”或“无效”的初始状态。
    private var sortDesc = false//排序方向：false = 截止日期 早→晚，true = 晚→早

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {  // Fragment 的视图已创建回调，这时才能 findViewById
        super.onViewCreated(view, savedInstanceState)  // 先让父类完成它自己的初始化

        repository = TodoRepository(requireContext())//调用构造函数创建对象，然后赋值给 repository 这个属性
        userId = SessionManager(requireContext()).currentUserId()//获取当前登录用户的 ID，并赋值给之前声明 userId 变量。
        emptyView = view.findViewById(R.id.tvEmpty)  // 在 Fragment 的布局里按 id 找到"暂无待办"文字

        adapter = TodoAdapter(  // 创建适配器，并把三个回调传进去
            onClick = { todo -> openEditor(todo.id) },  // 点卡片：带着 id 跳到编辑页
            onLongClick = { todo -> confirmDelete(todo) },  // 长按卡片：弹删除确认框
            onDoneChanged = { todo, done -> updateDone(todo, done) }  // 勾选复选框：改完成状态
        )
/**把执行逻辑传给刚才画好的卡片，在点击卡片时能执行fragment的逻辑代码*/
        val recycler = view.findViewById<RecyclerView>(R.id.recyclerTodo)  // 找到列表控件
        recycler.layoutManager = LinearLayoutManager(requireContext())  //线性排列
        recycler.adapter = adapter  //给列表设置适配器

        view.findViewById<FloatingActionButton>(R.id.fabAdd).setOnClickListener {  // 右下角"＋"按钮的点击事件
            openEditor(-1L)  // 传 -1 表示新增（编辑页靠这个值区分模式）
        }

        // ===== 排序入口：点副标题在“早→晚 / 晚→早”之间切换 =====
        sortDesc = savedInstanceState?.getBoolean(KEY_SORT_DESC) ?: false  // 旋转屏幕后把上次的排序方向捡回来
        val tvSort = view.findViewById<TextView>(R.id.tvSubtitle)  // 借副标题那一行当排序开关
        tvSort.text = getString(if (sortDesc) R.string.todo_sort_desc else R.string.todo_sort_asc)  // 先把当前排序方式写在上面
        tvSort.setOnClickListener {  // 点一下换方向
            sortDesc = !sortDesc  // 取反
            tvSort.text = getString(if (sortDesc) R.string.todo_sort_desc else R.string.todo_sort_asc)  // 文字跟着换
            loadTodos()  // 立刻重查，列表顺序马上变
        }
    }
/**把列表控件配置好用来展示数据，再给悬浮按钮装上“点击新增”的功能*/
    override fun onResume() {
        super.onResume()//调用父类 Fragment 中原本的 onResume() 方法
        if (::adapter.isInitialized) loadTodos()//检查这个 lateinit 的变量到底有没有被赋过值
        /** 从新增/编辑页回来时会走到这里，重新查一遍数据库*/
    }
/**在页面每次重新回到前台（比如从“新增/编辑”页面返回时），自动重新查询一遍数据库，刷新列表，确保用户看到的是最新的数据*/
    private fun loadTodos() {
        val order = if (sortDesc) TodoRepository.ORDER_BY_DEADLINE_DESC  // 晚→早
                    else TodoRepository.ORDER_BY_DEADLINE_ASC            // 早→晚（默认）
        viewLifecycleOwner.lifecycleScope.launch {//协程启动
            val todos = repository.listByUser(userId, order)  // 获取这个用户的所有待办，按当前排序方向
            adapter.submitList(todos)  // 把整批数据交给适配器，API，自动刷新
            emptyView.visibility = if (todos.isEmpty()) View.VISIBLE else View.GONE  // 一条都没有就显示"暂无待办"，否则隐藏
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
    private fun confirmDelete(todo: Todo) {
        AlertDialog.Builder(requireContext())  // 用建造者模式一步步拼一个对话框
            .setTitle(R.string.confirm_delete_title)  // 标题
            .setMessage(getString(R.string.confirm_delete_message, todo.title))  // 正文，把待办标题填进占位符
            .setPositiveButton(R.string.action_delete) { _, _ ->  // 确定按钮，两个下划线表示这两个参数都用不上
                viewLifecycleOwner.lifecycleScope.launch {
                    repository.delete(todo.id)  // 从数据库删掉这一行
                    AlarmScheduler.cancel(requireContext(), todo.id)  // 顺手取消闹钟，否则到点还会响
                    loadTodos()  // 重查刷新列表
                }
            }
            .setNegativeButton(R.string.action_cancel, null)  // 取消按钮，传 null 表示什么都不做
            .show()  // 到这里才真正弹出来（前面都只是配置）
    }
/**在执行“删除待办事项”这一破坏性操作前，先弹出一个确认对话框，防止用户误触*/
    /**屏幕旋转 / 进程被回收前，把排序方向存起来，重建后再从 savedInstanceState 取回来*/
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SORT_DESC, sortDesc)
    }

    companion object {
        private const val KEY_SORT_DESC = "sort_desc"  // 排序方向在 Bundle 里的键名
    }
}
