package com.example.loginactivity

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.example.loginactivity.ui.focus.FocusFragment
import com.example.loginactivity.ui.home.HomeFragment
import com.example.loginactivity.ui.profile.ProfileFragment
import com.example.loginactivity.ui.todo.TodoFragment
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    private lateinit var todoFragment: TodoFragment
    private lateinit var focusFragment: FocusFragment
    private lateinit var profileFragment: ProfileFragment
    private lateinit var homeFragment: HomeFragment
    private var activeFragment: Fragment? = null

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(this, R.string.notify_permission_denied, Toast.LENGTH_LONG).show()
            }
        }
/**接收用户对通知权限申请的选择结果，并在用户拒绝时给出友好提示*/
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionManager(this).isLoggedIn()) {
            Toast.makeText(this, R.string.error_session_expired, Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        /** 没登录就别进来，直接打回登录页*/
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
        // 根布局避开"顶部"遮挡
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.bottomNav)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bottom = systemBars.bottom)
            insets
        }
        //底部导航避开"手势条"遮挡
        requestNotificationPermission()

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)

        if (savedInstanceState == null) {
            todoFragment = TodoFragment()
            focusFragment = FocusFragment()
            profileFragment = ProfileFragment()
            homeFragment = HomeFragment()
        /**赋值给变量，真正造出三个页面对象*/
            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, profileFragment, TAG_PROFILE).hide(profileFragment)
                .add(R.id.fragmentContainer, focusFragment, TAG_FOCUS).hide(focusFragment)
                .add(R.id.fragmentContainer, todoFragment, TAG_TODO).hide(todoFragment)
                .add(R.id.fragmentContainer, homeFragment, TAG_HOME)
                .commit()
            activeFragment = homeFragment }
        /**开一个 Fragment 事务：把三个页面都加进容器 fragmentContainer，
         * "我的"和"专注"加完立刻藏起来，只留"待办"显示，最后 commit() 提交生效。*/
        else {
            // 屏幕旋转 / 进程被回收 / 切深浅色后重建，把原来的实例找回来
            todoFragment = supportFragmentManager.findFragmentByTag(TAG_TODO) as TodoFragment
            focusFragment = supportFragmentManager.findFragmentByTag(TAG_FOCUS) as FocusFragment
            profileFragment = supportFragmentManager.findFragmentByTag(TAG_PROFILE) as ProfileFragment
            homeFragment = supportFragmentManager.findFragmentByTag(TAG_HOME) as HomeFragment
        /**在屏幕旋转后，找回系统自动恢复的那四个 Fragment 实例，防止空引用，或者不小心又新建了四个重复的 Fragment。导致数据不同步*/

            val tabId = savedInstanceState.getInt(KEY_TAB, R.id.nav_home)//从状态包里拿出一个叫 KEY_TAB 的数字，如果拿不到，就默认是首页的 ID/
            activeFragment = when (tabId) {
                R.id.nav_todo -> todoFragment
                R.id.nav_focus -> focusFragment
                R.id.nav_profile -> profileFragment
                else -> homeFragment
            }
            /**从状态包里读出之前选中的 Tab ID（系统再销毁前自动存），然后根据这个 ID，找到对应的 Fragment，让它在屏幕旋转后继续显示。”*/
            val transaction = supportFragmentManager.beginTransaction()
            for (fragment in listOf(todoFragment, focusFragment, profileFragment, homeFragment)) {
                if (fragment === activeFragment) transaction.show(fragment)
                else transaction.hide(fragment)
            }
            transaction.commit()
            bottomNav.selectedItemId = tabId//强制让底部的按钮状态，跟上面显示的内容保持一致
        }
        /** 只露出当前页签，其余保持隐藏*/
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> showFragment(homeFragment)
                R.id.nav_todo -> showFragment(todoFragment)
                R.id.nav_focus -> showFragment(focusFragment)
                R.id.nav_profile -> showFragment(profileFragment)
            }
            true
        }
    }/**监听用户的点击，并决定显示哪个页面*/

    /** 记住当前停在哪个页签，重建后（比如切深浅色）才能回到同一页 */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId)
    }
/**防止 Activity 被系统销毁重建后（比如屏幕旋转、切换深浅色模式），丢失当前选中的底部导航栏页签。*/
    private fun showFragment(target: Fragment) {
        val current = activeFragment ?: return
        if (current === target) return
        supportFragmentManager.beginTransaction()
            .hide(current)
            .show(target)
            .commit()
        activeFragment = target
    }
    /**在 Activity 中实现多个 Fragment 之间的平滑切换，同时保留它们的状态*/
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
/**在 Android 13 及以上系统中，动态检查并请求通知权限*/
    companion object {
    private const val TAG_HOME = "tag_home"
    private const val TAG_TODO = "tag_todo"
    private const val TAG_FOCUS = "tag_focus"
    private const val TAG_PROFILE = "tag_profile"
    private const val KEY_TAB = "active_tab"
}
}
