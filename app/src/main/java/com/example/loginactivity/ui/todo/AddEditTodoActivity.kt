package com.example.loginactivity.ui.todo  // 声明包名，与目录结构一致

import android.app.DatePickerDialog  // Android SDK：日期选择对话框
import android.app.TimePickerDialog  // Android SDK：时间选择对话框
import android.os.Bundle  // Android SDK：Activity 的状态容器
import android.view.View  // Android SDK：控件基类，这里用来给 findViewById 指定泛型
import android.widget.ArrayAdapter  // Android SDK：给 Spinner 用的简易适配器
import android.widget.Spinner  // Android SDK：下拉选择框
import android.widget.TextView  // Android SDK：文本控件
import android.widget.Toast  // Android SDK：底部一闪而过的提示
import androidx.appcompat.app.AppCompatActivity  // AndroidX：带标题栏支持的 Activity 基类
import androidx.core.view.ViewCompat  // AndroidX：兼容层，抹平各系统版本的 insets 差异
import androidx.core.view.WindowInsetsCompat  // AndroidX：系统占用区域（状态栏 / 导航栏 / 键盘）的类型定义
import androidx.core.view.updatePadding  // AndroidX 扩展函数：只改指定边的内边距，其他边保持原值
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

/**
 * 新增和编辑共用这一个页面：
 * todoId == -1 表示新增，否则是编辑。
 */
class AddEditTodoActivity : AppCompatActivity() {
    private lateinit var tilTitle: TextInputLayout  // 标题输入框的外壳
    private lateinit var etTitle: TextInputEditText  // 标题输入框本体
    private lateinit var etDesc: TextInputEditText  // 描述输入框本体
    private lateinit var spinnerCategory: Spinner  // 分类下拉框
    private lateinit var spinnerRemind: Spinner  // 提醒提前量下拉框
    private lateinit var btnPickDeadline: MaterialButton  // "选择截止时间"按钮
    private lateinit var tvDeadline: TextView  // 按钮下方那行已选时间
    private lateinit var btnSave: MaterialButton  // 底部保存按钮

    private lateinit var categories: Array<String>  // 分类选项数组，编辑模式要用它反查下标

    private val repository by lazy { TodoRepository(this) }  // 委托属性：第一次用到才创建，之后复用同一个
    private val session by lazy { SessionManager(this) }  // 同上，用来取当前登录用户

    // 与 R.array.remind_options 一一对应
    private val remindValues = intArrayOf(0, 5, 15, 30, 60)  // 每个下拉位置对应的"提前分钟数"

    private var todoId: Long = -1L  // -1 表示新增，否则是要编辑的那条的 id
    private var deadlineMillis: Long = System.currentTimeMillis() + 60 * 60 * 1000  // 默认截止时间 = 现在 + 1 小时
    private var existing: Todo? = null  // 编辑模式下的原始记录，保存时用来保住 isDone

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)//保存和恢复 Activity（或 Fragment）在销毁前的状态数据
        setContentView(R.layout.activity_add_edit_todo)
        applyImeInsets()  // 让底部保存按钮不被键盘盖住

        todoId = intent.getLongExtra(EXTRA_TODO_ID, -1L)  // 从 Intent 取 id，取不到就用 -1（当作新增）
        if (session.currentUserId() == -1L) {  // 会话失效，说明没登录
            Toast.makeText(this, R.string.error_session_expired, Toast.LENGTH_SHORT).show()  // 先提示一句
            finish()  // 立刻关掉页面
            return  // 后面的初始化都别做了
        }

        bindViews()  // 找齐 8 个控件
        setupToolbar()  // 配置标题栏
        setupSpinners()  // 给两个下拉框装适配器
        updateDeadlineText()  // 先把默认时间显示出来

        btnPickDeadline.setOnClickListener { pickDeadline() }  // 点按钮 → 选日期 + 选时间
        btnSave.setOnClickListener { save() }  // 点保存 → 校验 + 落库 + 排闹钟

        if (todoId != -1L) {  // 是编辑模式
            loadExistingTodo()  // 查库回填表单
        }
    }

    private fun bindViews() {  // 把 XML 里的控件接到 Kotlin 变量上
        tilTitle = findViewById(R.id.tilTitle)  // 标题外壳
        etTitle = findViewById(R.id.etTitle)  // 标题输入框
        etDesc = findViewById(R.id.etDesc)  // 描述输入框
        spinnerCategory = findViewById(R.id.spinnerCategory)  // 分类下拉
        spinnerRemind = findViewById(R.id.spinnerRemind)  // 提醒下拉
        btnPickDeadline = findViewById(R.id.btnPickDeadline)  // 选时间按钮
        tvDeadline = findViewById(R.id.tvDeadline)  // 时间文字
        btnSave = findViewById(R.id.btnSave)//把 XML 里画的控件，接入 Kotlin 代码里的变量
    }

    private fun applyImeInsets() {
        val root = findViewById<View>(R.id.root)  // 根布局；左边没写类型，所以必须显式给泛型 <View>
        ViewCompat.setOnApplyWindowInsetsListener(root)//设置一个系统的状态栏、导航栏或软键盘的大小发生变化的监听器
        { view, insets ->  // lambda 的两个参数：view 就是 root，insets 是各类系统占用区域的报告
            view.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom)  // 键盘多高，底部内边距就留多高
            insets  // 原样返回 = 我不消费这个事件，继续往下分发
        }
    }/**
     * 全屏边到边后 windowSoftInputMode=adjustResize 不再生效，
     * 需要自己把根布局的底部抬起一个键盘高度，否则保存按钮会被键盘盖住。
     */
    private fun setupToolbar() {  // 配置顶部标题栏
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)  // 按 id 拿到标题栏
        toolbar.setNavigationOnClickListener { finish() }  // 左上角返回箭头：点一下关页面，改动直接丢弃
        toolbar.setTitle(if (todoId == -1L) R.string.action_new_todo else R.string.action_edit_todo)
        // if 当表达式用：-1 显示"新建"，否则"编辑"
    }

    private fun setupSpinners() {  // 给两个下拉框准备数据和样式
        categories = resources.getStringArray(R.array.categories)  // 从 arrays.xml 读分类，存成字段供回填时反查
        spinnerCategory.adapter = ArrayAdapter(  // 给分类下拉装适配器
            this,  // 上下文
            android.R.layout.simple_spinner_item,  // 收起时那一行怎么显示（android. 前缀 = 系统内置布局）
            categories  // 数据源
        ).apply {  // apply 执行完会把适配器本身返回，可以接着配置
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)  // 展开后每一行怎么显示
        }

        val remindOptions = resources.getStringArray(R.array.remind_options)  // 提醒的 5 个文案选项
        spinnerRemind.adapter = ArrayAdapter(  // 给提醒下拉装适配器
            this,  // 上下文
            android.R.layout.simple_spinner_item,  // 收起时那一行
            remindOptions  // 数据源
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)  // 展开时每一行
        }
    }

    private fun loadExistingTodo() {  // 编辑模式专用：查库并把数据填回表单
        lifecycleScope.launch {  // 起协程，页面销毁时自动取消
            val todo = repository.getById(todoId) ?: return@launch  // 查不到就直接从协程返回（?: 是 Elvis 操作符）
            existing = todo  // 记下原始记录，保存时用它保住 isDone

            etTitle.setText(todo.title)  // 回填标题
            etDesc.setText(todo.description)  // 回填描述
            deadlineMillis = todo.deadline  // 回填截止时间戳
            updateDeadlineText()  // 让下面那行文字跟着更新

            val categoryIndex = categories.indexOf(todo.category)  // Spinner 只能按位置选，所以要先反查下标
            if (categoryIndex >= 0) spinnerCategory.setSelection(categoryIndex)  // 找到了才选，找不到保持第一项

            val remindIndex = remindValues.indexOf(todo.remindBeforeMinutes)  // 同理：30 分钟反查出下标 3
            if (remindIndex >= 0) spinnerRemind.setSelection(remindIndex)  // 选到对应那一项
        }
    }

    private fun updateDeadlineText() {  // 把时间戳变成人看得懂的文字
        tvDeadline.text = TimeUtils.formatDateTime(deadlineMillis)  // 格式化成 yyyy-MM-dd HH:mm
    }

    private fun pickDeadline() {  // 先选日期，选完再选时间
        val calendar = Calendar.getInstance().apply { timeInMillis = deadlineMillis }  // 用当前已选值初始化日历

        DatePickerDialog(  // 第一步：弹日期选择框
            this,  // 上下文
            { _, year, month, dayOfMonth ->  // 日期选完的回调（第一个参数是对话框本身，用不上）
                TimePickerDialog(  // 第二步：紧接着弹时间选择框
                    this,  // 上下文
                    { _, hourOfDay, minute ->  // 时间选完的回调
                        calendar.set(year, month, dayOfMonth, hourOfDay, minute, 0)  // 年月日时分一次性设进去
                        calendar.set(Calendar.MILLISECOND, 0)  // 毫秒清零，避免出现 20:30:00.437 这种值
                        deadlineMillis = calendar.timeInMillis  // 更新页面字段
                        updateDeadlineText()  // 刷新界面上的文字
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),  // 时间框默认停在当前小时
                    calendar.get(Calendar.MINUTE),  // 默认停在当前分钟
                    true  // true = 24 小时制
                ).show()
            },
            calendar.get(Calendar.YEAR),  // 日期框默认显示当前年
            calendar.get(Calendar.MONTH),  // 月（Calendar 里 0 代表 1 月）
            calendar.get(Calendar.DAY_OF_MONTH)  // 日
        ).show()
    }

    private fun save() {  // 校验 + 落库 + 排闹钟，三步走
        val title = etTitle.text?.toString()?.trim().orEmpty()  // 取文字：可空链 + 去首尾空格 + null 兜成空串
        tilTitle.error = null  // 先清掉上一次的错误提示
        if (title.isEmpty()) {  // 标题必填
            tilTitle.error = getString(R.string.error_title_empty)  // 在输入框下方显示红字，并给边框描红
            return  // 不往下走了
        }

        val todo = Todo(  // 用当前表单的值造一条待办
            id = todoId,  // 新增时是 -1，编辑时是真实 id
            userId = session.currentUserId(),  // 用户 id 从会话取，不信任外部传进来的值
            title = title,  // 标题
            description = etDesc.text?.toString()?.trim().orEmpty(),  // 描述，允许为空
            category = spinnerCategory.selectedItem?.toString().orEmpty(),  // 分类取选中项的文字
            deadline = deadlineMillis,  // 截止时间戳
            remindBeforeMinutes = remindValues[spinnerRemind.selectedItemPosition],  // 用下标换成分钟数
            isDone = existing?.isDone ?: false  // 编辑时保住原来的完成状态，新增时默认未完成
        )

        btnSave.isEnabled = false  // 防连点：协程没跑完就再点会插两条重复数据
        lifecycleScope.launch {
            if (todoId == -1L) {  // 新增分支
                val newId = repository.insert(todo)  // 插入数据库，返回自增的 id
                if (newId > 0) {  // 插入成功才排闹钟
                    AlarmScheduler.schedule(this@AddEditTodoActivity, todo.copy(id = newId))  // 用真 id 造副本，否则闹钟的 requestCode 会是 -1
                }
            } else {  // 编辑分支
                repository.update(todo)  // 更新这一行
                AlarmScheduler.cancel(this@AddEditTodoActivity, todo.id)  // 先退掉旧闹钟（时间被改到过去时 schedule 会直接跳过）
                AlarmScheduler.schedule(this@AddEditTodoActivity, todo)  // 再按新时间排一个
            }
            Toast.makeText(this@AddEditTodoActivity, R.string.toast_saved, Toast.LENGTH_SHORT).show()  // 提示"已保存"
            finish()  // 关页面回列表，列表会在 onResume 里重查
        }
    }

    companion object {  // 伴生对象，作用约等于 Java 的 static 区
        const val EXTRA_TODO_ID = "extra_todo_id"  // Intent 传 id 用的 key，调用方和本类引用同一个常量，不会拼错
    }
}
