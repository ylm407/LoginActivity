package com.example.loginactivity.ui.todo

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView  // AndroidX：列表控件及 Adapter / ViewHolder 基类
import com.example.loginactivity.R
import com.example.loginactivity.TimeUtils
import com.example.loginactivity.data.Todo
import com.google.android.material.card.MaterialCardView  // Material 库：圆角卡片
import com.google.android.material.checkbox.MaterialCheckBox  // Material 库：复选框

class TodoAdapter(  // 适配器：把一堆 Todo 变成一屏可滚动的卡片
    private val onClick: (Todo) -> Unit,
    private val onLongClick: (Todo) -> Unit,
    private val onDoneChanged: (Todo, Boolean) -> Unit,
    private val onPinClick: (Todo) -> Unit
) : RecyclerView.Adapter<TodoAdapter.TodoViewHolder>() {//继承并指定当前适配器使用哪种类型的 ViewHolder

    private val items = mutableListOf<Todo>()
    fun submitList(list: List<Todo>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()//根据数据刷新页面
    }
    /**数据更新，把新的数据装入可变列表*/
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TodoViewHolder {
        val view = LayoutInflater.from(parent.context)  // 拿到布局加载器（用列表所在的上下文）
            .inflate(R.layout.item_todo, parent, false)  // 把 item_todo.xml 解析成 View；false 表示先别挂到 parent 上
        return TodoViewHolder(view)
    }
/**获取布局加载器，并把 XML 布局文件转换成真正的 View 对象
 */
    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: TodoViewHolder, position: Int) {//把数据填进界面并显示
        holder.bind(items[position])
    }

    inner class TodoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val card: MaterialCardView = itemView.findViewById(R.id.cardTodo)  // 整张卡片，用来挂点击和长按
        private val cbDone: MaterialCheckBox = itemView.findViewById(R.id.cbDone)  // 左侧复选框
        private val tvTitle: TextView = itemView.findViewById(R.id.tvTitle)  // 标题
        private val tvDesc: TextView = itemView.findViewById(R.id.tvDesc)  // 描述
        private val tvCategory: TextView = itemView.findViewById(R.id.tvCategory)  // 分类标签
        private val tvDeadline: TextView = itemView.findViewById(R.id.tvDeadline)  // 截止时间
        private val ivPin: ImageView = itemView.findViewById(R.id.ivPin)  // 置顶图钉

        fun bind(todo: Todo) {
            val context = itemView.context//获取当前视图所在的上下文

            tvTitle.text = todo.title
            tvDesc.text = todo.description.ifBlank { context.getString(R.string.todo_no_desc) }
            tvCategory.text = todo.category
           /**把数据源里的标题文字，赋值给界面上的 TextView，让它显示出来,存储和显示*/
            val overdue = !todo.isDone && todo.deadline < System.currentTimeMillis()  // 返回一个布尔值
            val timeText = TimeUtils.formatShort(todo.deadline)
            tvDeadline.text = if (overdue) {
                context.getString(R.string.todo_overdue, timeText)
            } else {
                context.getString(R.string.todo_deadline, timeText)
            }
            tvDeadline.setTextColor(
                ContextCompat.getColor(context, if (overdue) R.color.danger else R.color.text_secondary)
            )
            /**卡片上的任务完成的文字和颜色*/
            tvTitle.paintFlags = if (todo.isDone) {
                tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            /**获取todo表里面的isdone属性，动态设置文本删除线（根据任务是否完成）*/

            cbDone.setOnCheckedChangeListener(null)
            cbDone.isChecked = todo.isDone
            cbDone.setOnCheckedChangeListener { _, checked -> onDoneChanged(todo, checked) }
            /** 复用时先摘掉监听再改状态，避免触发上一次的 onDoneChanged*/
            card.setOnClickListener { onClick(todo) }  // 点卡片：把这条待办抛给 Fragment
            ivPin.alpha = if (todo.isPinned) 1f else 0.35f  // 已置顶实心高亮，未置顶半透明
            ivPin.setOnClickListener { onPinClick(todo) }
            card.setOnLongClickListener {
                onLongClick(todo)
                true
                /**设置点击事件*/
            }
        }
    }
}
