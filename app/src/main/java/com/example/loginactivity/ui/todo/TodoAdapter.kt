package com.example.loginactivity.ui.todo

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.loginactivity.R
import com.example.loginactivity.TimeUtils
import com.example.loginactivity.data.Todo
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox

class TodoAdapter(
    private val onClick: (Todo) -> Unit,
    private val onLongClick: (Todo) -> Unit,
    private val onDoneChanged: (Todo, Boolean) -> Unit
) : RecyclerView.Adapter<TodoAdapter.TodoViewHolder>() {//继承并指定当前适配器使用哪种类型的 ViewHolder

    private val items = mutableListOf<Todo>()//创建一个可变的（Mutable）列表

    fun submitList(list: List<Todo>) {//接收一个只读的 Todo 列表
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()//RecyclerView.Adapter 提供的方法，刷新界面
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TodoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_todo, parent, false)
        return TodoViewHolder(view)//把创建好的 View 传给 ViewHolder 的构造函数，并返回
    }
/**获取布局加载器，并把 XML 布局文件转换成真正的 View 对象
 */
    override fun getItemCount(): Int = items.size//告诉 RecyclerView 总共有多少个列表项需要展示

    override fun onBindViewHolder(holder: TodoViewHolder, position: Int) {
        holder.bind(items[position])//让 holder 执行 bind 操作，并把列表中当前位置的数据传给它，让它把这条数据展示在对应的 UI 控件上
    }

    inner class TodoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val card: MaterialCardView = itemView.findViewById(R.id.cardTodo)
        private val cbDone: MaterialCheckBox = itemView.findViewById(R.id.cbDone)
        private val tvTitle: TextView = itemView.findViewById(R.id.tvTitle)
        private val tvDesc: TextView = itemView.findViewById(R.id.tvDesc)
        private val tvCategory: TextView = itemView.findViewById(R.id.tvCategory)
        private val tvDeadline: TextView = itemView.findViewById(R.id.tvDeadline)

        fun bind(todo: Todo) {
            val context = itemView.context//获取当前视图所在的上下文

            tvTitle.text = todo.title//把数据源里的标题文字，赋值给界面上的 TextView，让它显示出来（.text 是一个语法糖代表的是 TextView 内部用来存储和显示文本内容的属性。）
            tvDesc.text = todo.description.ifBlank { context.getString(R.string.todo_no_desc) }
            tvCategory.text = todo.category

            val overdue = !todo.isDone && todo.deadline < System.currentTimeMillis()
            val timeText = TimeUtils.formatShort(todo.deadline)
            tvDeadline.text = if (overdue) {
                context.getString(R.string.todo_overdue, timeText)
            } else {
                context.getString(R.string.todo_deadline, timeText)
            }
            tvDeadline.setTextColor(
                ContextCompat.getColor(context, if (overdue) R.color.danger else R.color.text_secondary)
            )//根据是否逾期，设置不同的文字颜色。逾期显示红色（R.color.danger），正常显示灰色（R.color.text_secondary

            tvTitle.paintFlags = if (todo.isDone) {
                tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }

            // 复用时先摘掉监听再改状态，避免触发上一次的 onDoneChanged
            cbDone.setOnCheckedChangeListener(null)
            cbDone.isChecked = todo.isDone
            cbDone.setOnCheckedChangeListener { _, checked -> onDoneChanged(todo, checked) }

            card.setOnClickListener { onClick(todo) }
            card.setOnLongClickListener {
                onLongClick(todo)
                true
                /**将具体的数据（Todo 对象）渲染到界面上，并处理各种状态（如逾期、已完成、点击事件等）。*/
            }
        }
    }
}
