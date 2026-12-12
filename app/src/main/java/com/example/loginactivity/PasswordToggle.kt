package com.example.loginactivity

import android.text.method.PasswordTransformationMethod
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * 密码框右侧的眼睛图标：隐藏时显示「闭眼带斜杠」，点开显示明文时换成「睁眼」。
 * Material 自带的 password_toggle 正好是反过来的（隐藏时是睁眼），所以这里自己接管。
 */
fun TextInputLayout.setupPasswordToggle(edit: TextInputEditText) {
    var visible = false

    // endIconMode 在布局里已改成 custom，这里先摆好「隐藏」该有的图标
    setEndIconDrawable(R.drawable.ic_eye_off)
    setEndIconOnClickListener {
        visible = !visible
        edit.transformationMethod =
            if (visible) null else PasswordTransformationMethod.getInstance()
        // 切换后把光标放回末尾，否则会跳到最前面
        edit.setSelection(edit.text?.length ?: 0)
        setEndIconDrawable(if (visible) R.drawable.ic_eye_open else R.drawable.ic_eye_off)
    }
}
