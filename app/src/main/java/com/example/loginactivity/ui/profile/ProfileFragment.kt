package com.example.loginactivity.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.loginactivity.LoginActivity
import com.example.loginactivity.R
import com.example.loginactivity.SessionManager
import com.example.loginactivity.ThemeManager
import com.example.loginactivity.data.UserRepository
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private lateinit var tvUsername: TextView
    private lateinit var etNickname: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var switchDark: MaterialSwitch
    private lateinit var repository: UserRepository
    private lateinit var session: SessionManager
    private lateinit var themeManager: ThemeManager
    private var userId: Long = -1L

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        repository = UserRepository(requireContext())
        session = SessionManager(requireContext())
        themeManager = ThemeManager(requireContext())
        userId = session.currentUserId()

        tvUsername = view.findViewById(R.id.tvUsername)
        etNickname = view.findViewById(R.id.etNickname)
        etEmail = view.findViewById(R.id.etEmail)
        switchDark = view.findViewById(R.id.switchDark)

        view.findViewById<MaterialButton>(R.id.btnSaveProfile).setOnClickListener { saveProfile() }
        view.findViewById<MaterialButton>(R.id.btnLogout).setOnClickListener { confirmLogout() }
        setupThemeSwitch()
    }/**点击按钮实现对应功能*/

    /** 深色模式开关：先把状态显示成当前实际的深浅色，用户拨动后再保存并重建界面 */
    private fun setupThemeSwitch() {
        switchDark.isChecked = themeManager.isDark()   // 先设状态，再挂监听，否则会误触发一次
        switchDark.setOnCheckedChangeListener { _, checked ->
            if (checked != themeManager.isDark()) {
                themeManager.setDark(checked)   // 存 + 应用；界面会被系统重建，回来时 isChecked 重新读
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::repository.isInitialized) loadUser()
    }
/**每次用户回到这个页面时，都能自动刷新并显示最新的用户信息*/
    private fun loadUser() {
        viewLifecycleOwner.lifecycleScope.launch {
            val user = repository.findById(userId) ?: return@launch//获取数据并“防空处理
            tvUsername.text = getString(R.string.profile_account, user.username)
            etNickname.setText(user.nickname)
            etEmail.setText(user.email)
        }
    }/**异步获取当前用户的详细信息，并将其自动填充到“个人资料”页面的各个输入框和文本视图中。*/

    private fun saveProfile() {
        val nickname = etNickname.text?.toString()?.trim().orEmpty()
        val email = etEmail.text?.toString()?.trim().orEmpty()
        viewLifecycleOwner.lifecycleScope.launch {
            repository.updateProfile(userId, nickname, email)
            Toast.makeText(requireContext(), R.string.toast_profile_saved, Toast.LENGTH_SHORT).show()
        }
    }
/**保存昵称和邮箱*/
    private fun confirmLogout() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.confirm_logout_title)
            .setMessage(R.string.confirm_logout_message)
            .setPositiveButton(R.string.action_logout) { _, _ -> logout() }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }
/**点击退出按钮时的对话框，防止误触*/
    private fun logout() {
        session.logout()//调用了Session里面的方法，只清登录状态，记住的账号密码保留，方便下次登录
        val intent = Intent(requireContext(), LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    //标志位，在启动目标 Activity之前，先强行把当前应用所有的页面历史记录（任务栈）全部清空，然后在一个全新的任务栈中启动这个目标页面。
        startActivity(intent)//启动activity界面
    }
}
/**“彻底退出登录”*/