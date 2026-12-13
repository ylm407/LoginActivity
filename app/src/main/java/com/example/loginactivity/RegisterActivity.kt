package com.example.loginactivity

import android.os.Bundle
import android.view.MotionEvent
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.loginactivity.data.UserRepository
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var tilUsername: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var tilConfirm: TextInputLayout
    private lateinit var etUsername: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var etConfirm: TextInputEditText
    private lateinit var btnRegister: MaterialButton
    private lateinit var tvGoLogin: TextView

    private val repo by lazy { UserRepository(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        bindViews()

        clearErrorsOnEdit()  // 用户一改输入框就清掉上次的红字

        btnRegister.setOnClickListener { register() }
        tvGoLogin.setOnClickListener { finish() }
    }

    private fun bindViews() {
        tilUsername = findViewById(R.id.tilRegUsername)
        tilPassword = findViewById(R.id.tilRegPassword)
        tilConfirm = findViewById(R.id.tilRegConfirm)
        etUsername = findViewById(R.id.etRegUsername)
        etPassword = findViewById(R.id.etRegPassword)
        etConfirm = findViewById(R.id.etRegConfirm)
        btnRegister = findViewById(R.id.btnRegister)
        tvGoLogin = findViewById(R.id.tvGoLogin)
        // 两个密码框的眼睛图标：隐藏时闭眼、明文时睁眼
        tilPassword.setupPasswordToggle(etPassword)
        tilConfirm.setupPasswordToggle(etConfirm)
    }

    /** 用户一改输入框，就把上一次的红字清掉 */
    private fun clearErrorsOnEdit() {
        etUsername.doAfterTextChanged { tilUsername.error = null }
        etPassword.doAfterTextChanged { tilPassword.error = null }
        etConfirm.doAfterTextChanged { tilConfirm.error = null }
    }

    /** 手指按到屏幕任何地方就先清红字，只有点「注册」且校验不过时才重新出现 */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            tilUsername.error = null
            tilPassword.error = null
            tilConfirm.error = null
        }
        return super.dispatchTouchEvent(ev)
    }

    /**
     * 密码规则：必须同时包含字母和数字，且长度不超过 6 位。
     * 任何一条不满足就返回 false。
     */
    private fun isValidPassword(p: String): Boolean =
        p.length <= 6 &&             // 不超过 6 位
            p.any { it.isLetter() } &&   // 至少一个字母
            p.any { it.isDigit() }       // 至少一个数字

    private fun register() {
        val username = etUsername.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString().orEmpty()
        val confirm = etConfirm.text?.toString().orEmpty()
        /**把控件上的信息赋值给变量*/
        tilUsername.error = null
        tilPassword.error = null
        tilConfirm.error = null
        /**清除界面上的错误提示信息*/

        if (username.isEmpty()) {
            tilUsername.error = getString(R.string.error_username_empty)
            return
        }
        if (username.length < 3) {
            tilUsername.error = getString(R.string.error_username_short)
            return
        }//
        if (password.isEmpty()) {
            tilPassword.error = getString(R.string.error_password_empty)
            return
        }
        if (!isValidPassword(password)) {
            tilPassword.error = getString(R.string.error_password_rule)
            return
        }
        if (confirm.isEmpty()) {
            tilConfirm.error = getString(R.string.error_confirm_empty)
            return
        }
        if (password != confirm) {
            tilConfirm.error = getString(R.string.error_password_mismatch)
            return
        }
        /**注册账号时的结构要求，均不能为空，用户名不小于3，密码不少于6且有字有数字，两次输入密码必须一致*/
        btnRegister.isEnabled = false
        lifecycleScope.launch {
            val ok = repo.register(username, password)
            btnRegister.isEnabled = true

            if (!ok) {
                tilUsername.error = getString(R.string.error_username_exists)
                return@launch
            }
/***/
            // 注册成功后不再保存账号密码，回到登录页由用户自己输入
            Toast.makeText(this@RegisterActivity, getString(R.string.toast_register_success), Toast.LENGTH_SHORT).show()
            setResult(RESULT_OK)
            finish()
        }
    }
}
