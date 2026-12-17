package com.example.loginactivity

import android.text.method.PasswordTransformationMethod
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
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
