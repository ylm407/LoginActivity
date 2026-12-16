package com.example.loginactivity.ui.todo  // 声明包名，与目录结构一致

import android.app.DatePickerDialog  // Android SDK：日期选择对话框
import android.app.TimePickerDialog  // Android SDK：时间选择对话框
import android.os.Bundle  // Android SDK：Activity 的状态容器
import android.view.MotionEvent  // Android SDK：触摸事件
import android.view.View  // Android SDK：控件基类，这里用来给 findViewById 指定泛型
import android.widget.ArrayAdapter  // Android SDK：给 Spinner 用的简易适配器
import android.widget.Spinner  // Android SDK：下拉选择框
import android.widget.TextView  // Android SDK：文本控件
import android.widget.Toast  // Android SDK：底部一闪而过的提示
import androidx.appcompat.app.AppCompatActivity  // AndroidX：带标题栏支持的 Activity 基类
import androidx.core.view.ViewCompat  // AndroidX：兼容层，抹平各系统版本的 insets 差异
import androidx.core.view.WindowInsetsCompat  // AndroidX：系统占用区域（状态栏 / 导航栏 / 键盘）的类型定义
import androidx.core.view.updatePadding  // AndroidX 扩展函数：只改指定边的内边距，其他边保持原值
import androidx.core.widget.doAfterTextChanged  // AndroidX 扩展：文本变化回调
import androidx.lifecycle.lifecycleScope  // AndroidX：绑定生命周期的协程作用域
import com.example.loginactivity.R  // 项目资源索引
import com.example.loginactivity.SessionManager  // 项目自定义：登录会话
import com.example.loginactivity.TimeUtils  // 项目自定义：时间格式化
import com.example.loginactivity.data.Todo  // 项目数据类：一条待办
import com.example.loginactivity.data.TodoRepository  // 项目数据访问层
import com.example.loginactivity.notify.AlarmScheduler  // 项目闹钟调度器
import com.google.android.material.appbar.MaterialToolbar  // Material 库：顶部标题栏
import com.google.android.material.button.MaterialButton  // Material 库：按钮
import com.google.android.material.textfield.TextInputEditText  // Material 库：输入框本体
import com.google.android.material.textfield.TextInputLayout  // Material 库：输入框外壳，负责 hint 和红字报错
import kotlinx.coroutines.launch  // Kotlin 协程库：启动协程
import java.util.Calendar  // Java 标准库：日历，用来做年月日时分的拼装
class AddEditTodoActivity : AppCompatActivity() {
    private lateinit var tilTitle: TextInputLayout  // 标题输入框的外壳
    private lateinit var etTitle: TextInputEditText  // 标题输入框本体
    private lateinit var etDesc: TextInputEditText  // 描述输入框本体
    private lateinit var spinnerCategory: Spinner
    private lateinit var spinnerRemind: Spinner
    private lateinit var btnPickDeadline: MaterialButton  // "选择截止时间"按钮
    private lateinit var tvDeadline: TextView  // 按钮下方那行已选时间
    private lateinit var btnSave: MaterialButton

    private lateinit var categories: Array<String>
    /**使用延迟，防判空（未初始化状态）*/
    private val repository by lazy { TodoRepository(this) }  //
    private val session by lazy { SessionManager(this) }  //
    //数据库和会话状态开销较大，这里使用lazy函数在第一次调用时才执行
    private val remindValues = intArrayOf(0, 5, 15, 30, 60)

    private var todoId: Long = -1L
    private var deadlineMillis: Long = System.currentTimeMillis() + 60 * 60 * 1000
    //这条待办“几点到点”的默认值即当前时间加1个小时
    private var existing: Todo? = null//暂存从数据库把原记录查回来的那条待办；只有编辑模式会用它

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)//重写父类，保存和恢复页面状态
        setContentView(R.layout.activity_add_edit_todo)//加载布局到屏幕上
        applyImeInsets()  // 让底部保存按钮不被键盘盖住
     /**页面出生与界面加载*/
        todoId = intent.getLongExtra(EXTRA_TODO_ID, -1L)  // 编辑页id获取，取不到就用 -1（当作新增）
        if (session.currentUserId() == -1L) {
            Toast.makeText(this, R.string.error_session_expired, Toast.LENGTH_SHORT).show()
            finish()
            return
        }/**核心数据获取与权限拦截，如果没有登录的话就会返回*/

        bindViews()
        clearErrorsOnEdit()
        setupToolbar()
        setupSpinners()
        updateDeadlineText()
        /**界面组件的初始化与配置*/
        btnPickDeadline.setOnClickListener { pickDeadline() }
        btnSave.setOnClickListener { save() }  // 第二行：当用户点击“保存”按钮时，触发 save() 方法，执行数据校验、存入本地数据库（SQLite）以及设置闹钟提醒的逻辑
        if (todoId != -1L) {
            loadExistingTodo()  // 查库回填之前的数据供用户修改
        }
        /**把两个按钮接到各自的函数上，然后判断当前是新增还是编辑*/
    }

    private fun bindViews() {
        tilTitle = findViewById(R.id.tilTitle)
        etTitle = findViewById(R.id.etTitle)
        etDesc = findViewById(R.id.etDesc)
        spinnerCategory = findViewById(R.id.spinnerCategory)
        spinnerRemind = findViewById(R.id.spinnerRemind)
        btnPickDeadline = findViewById(R.id.btnPickDeadline)
        tvDeadline = findViewById(R.id.tvDeadline)
        btnSave = findViewById(R.id.btnSave)
    }

    private fun clearErrorsOnEdit() {
        etTitle.doAfterTextChanged { tilTitle.error = null }
    }
    /** 用户一改标题，就把上一次的红字清掉 */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) tilTitle.error = null
        return super.dispatchTouchEvent(ev)
    }
    /** 手指按到屏幕任何地方就先清红字，只有点「保存」且校验不过时才重新出现 */
    private fun applyImeInsets() {
        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root)
        { view, insets ->  // view 就是 root，insets 是各类系统占用区域的报告
            view.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom)  // 键盘多高，底部内边距就留多高
            insets  // 原样返回
        }
    }/**
     * 全屏边到边后 windowSoftInputMode=adjustResize 不再生效，
     * 需要自己把根布局的底部抬起一个键盘高度，否则保存按钮会被键盘盖住。
     */
    private fun setupToolbar() {
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }  // 左上角返回箭头：点一下关页面，改动直接丢弃
        toolbar.setTitle(if (todoId == -1L) R.string.action_new_todo else R.string.action_edit_todo)
    }
    /**配置好顶部标题栏——让左上角箭头能关闭页面，让标题文字根据“新建/编辑”自动变化*/
    private fun setupSpinners() {
        categories = resources.getStringArray(R.array.categories)
        spinnerCategory.adapter = ArrayAdapter(  // 给分类下拉装适配器
            this,
            android.R.layout.simple_spinner_item,  // 收起时那一行怎么显示
            categories
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)  // 展开后每一行怎么显示
        }
        /***配置分类的下拉框*/
        val remindOptions = resources.getStringArray(R.array.remind_options)
        spinnerRemind.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,  // 收起时默认显示“学习”
            remindOptions
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }/**配置提醒时间的下拉框*/

    private fun loadExistingTodo() {
        lifecycleScope.launch {
            val todo = repository.getById(todoId) ?: return@launch  //-1L
            existing = todo  // 记下原始记录，保存时用它保住 isDone
            etTitle.setText(todo.title)
            etDesc.setText(todo.description)
            deadlineMillis = todo.deadline
            updateDeadlineText()  //调用下面的函数，显示文字

            val categoryIndex = categories.indexOf(todo.category)  // 控件方法，反查下标
            if (categoryIndex >= 0) spinnerCategory.setSelection(categoryIndex)  // 控件方法，安全选中

            val remindIndex = remindValues.indexOf(todo.remindBeforeMinutes)
            if (remindIndex >= 0) spinnerRemind.setSelection(remindIndex)
        }
        /**在“编辑任务”页面加载时，根据任务的值，自动把界面上的下拉框（Spinner）选中到对应的选项上*/
    }
/**这条待办以前存过什么，就把它一条条抄回界面上，打开就看到原来的内容，可以直接在上面改。*/
    private fun updateDeadlineText() {
        tvDeadline.text = TimeUtils.formatDateTime(deadlineMillis)
    }
/**截止时间格式化成 yyyy-MM-dd HH:mm*/
    private fun pickDeadline() {
        val calendar = Calendar.getInstance()//向系统申请一个新的日历对象
        calendar.timeInMillis = deadlineMillis//调到默认值
        val dialog = DatePickerDialog(  //开始构造一个日期选择对话框
            this,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    this,
                    { _, hourOfDay, minute ->
                        calendar.set(year, month, dayOfMonth, hourOfDay, minute, 0)//拼成一个时间
                        calendar.set(Calendar.MILLISECOND, 0)  // 毫秒清零
                        if (calendar.timeInMillis < System.currentTimeMillis()) {
                            Toast.makeText(this@AddEditTodoActivity, R.string.error_deadline_past, Toast.LENGTH_SHORT).show()
                            return@TimePickerDialog
                        }
                        deadlineMillis = calendar.timeInMillis
                        updateDeadlineText()  //刷新屏幕上那行时间
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    true
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
            /**时间框显示截止日期 */
        )
        dialog.datePicker.minDate = System.currentTimeMillis()  // 今天之前的日期不可选
        dialog.show()  // 设置完最小日期后再显示
    }
/**页面依次弹出日期选择框和时间选择框；两次都选完后，把结果拼成一个毫秒时间戳，保存到 deadlineMillis，并刷新按钮上的文字。*/
private fun save() {
        val title = etTitle.text?.toString()?.trim().orEmpty()
        tilTitle.error = null
        if (title.isEmpty()) {
            tilTitle.error = getString(R.string.error_title_empty)
            return
        }
        if (deadlineMillis < System.currentTimeMillis()) {
            Toast.makeText(this, R.string.error_deadline_past, Toast.LENGTH_SHORT).show()
            return
        }
        /**校验*/
        val todo = Todo(
            id = todoId,
            userId = session.currentUserId(),
            title = title,
            description = etDesc.text?.toString()?.trim().orEmpty(),
            category = spinnerCategory.selectedItem?.toString().orEmpty(),
            deadline = deadlineMillis,
            remindBeforeMinutes = remindValues[spinnerRemind.selectedItemPosition],  // 用下标换成分钟数
            isDone = existing?.isDone ?: false,  // 有就取用，没有默认无
            isPinned = existing?.isPinned ?: false
        )
      /**把界面上分散在各个控件里的值，收集成一个 Todo 对象*/
        btnSave.isEnabled = false  //数据库异步，防止协程没跑完多次点击
        lifecycleScope.launch {//启动协程
            if (todoId == -1L) {
                val newId = repository.insert(todo)  // 插入数据库返回自增的 id
                if (newId > 0) {
                    AlarmScheduler.schedule(this@AddEditTodoActivity, todo.copy(id = newId))  // 用真 id 造副本，否则闹钟的 requestCode 会是 -1；AlarmScheduler 在 notify/AlarmScheduler.kt，copy() 由 data/Todo.kt 的 data class 提供
                // 插入成功才排闹钟
                } else {
                    android.util.Log.e("AddEditTodo", "insert 返回 $newId，保存失败")
                    Toast.makeText(this@AddEditTodoActivity, "保存失败，请重试", Toast.LENGTH_SHORT).show()
                    btnSave.isEnabled = true//保存”按钮重新启用，让用户可以点击重试。
                    return@launch
                }
            } else {
                repository.update(todo)
                AlarmScheduler.cancel(this@AddEditTodoActivity, todo.id)  // 先退掉旧闹钟（时间被改到过去时 schedule 会直接跳过）；cancel() 在 notify/AlarmScheduler.kt
                AlarmScheduler.schedule(this@AddEditTodoActivity, todo)  // 再按新时间排一个；schedule() 在 notify/AlarmScheduler.kt
            }
            Toast.makeText(this@AddEditTodoActivity, R.string.toast_saved, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        const val EXTRA_TODO_ID = "extra_todo_id"
    }/**在类中声明一个共享的“键名字符串”，供 Intent 存取数据时使用*/
}
