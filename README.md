# LoginActivity —— Android 待办 / 专注 / 账号练习项目

一个基于 **Kotlin + XML 布局** 的 Android 入门项目，从"登录注册"起步，逐步扩展成
**账号体系 + 待办清单 + 专注计时 + 个人资料** 四块完整功能。

数据落地用 SQLite（账号、待办）和 SharedPreferences（登录态、主题、计时状态），
提醒走 `AlarmManager` + 通知渠道，手机重启后能自动恢复。

---

## 一、项目简介

| 项 | 内容 |
|---|---|
| 应用名称 | LoginActivity |
| 包名 | `com.example.loginactivity` |
| 语言 | Kotlin |
| 界面方案 | XML 布局 + `findViewById`（未使用 Compose / ViewBinding） |
| 数据存储 | SharedPreferences（登录态、主题、计时状态）+ SQLite（`users` / `todos`） |
| 最低支持 | Android 7.0（API 24） |
| 目标版本 | API 37 |

---

## 二、功能清单

### 账号

- [x] 登录页表单校验（账号、密码非空）
- [x] 登录走数据库校验：`UserRepository.login()` 查 `users` 表比对账号密码
- [x] 注册页校验：账号 ≥ 3 位、密码不超过 6 位且必须同时含字母和数字、两次输入一致
- [x] 注册写入 `users` 表，用户名唯一，重复注册给红字提示
- [x] 注册成功返回登录页，由用户自己输入（不再自动回填密码）
- [x] "记住密码"：勾选后下次进入自动回填，取消勾选会清除已存数据
- [x] 登录态保持：已登录再次启动直接进主页
- [x] 密码可见性切换（眼睛图标），明文 / 密文图标语义正确
- [x] 输入即清红字：一改输入框或按下屏幕，上一次的红色报错立即消失

### 主页（四个页签）

- [x] 底部导航四项：首页 / 待办 / 专注 / 我的，`hide` / `show` 切换，不重建 Fragment
- [x] 首页：按时段变化的问候语、今天日期、未完成待办数、四宫格快捷入口
- [x] 四宫格（待办清单 / 专注计时 / 我的资料 / 深色模式）点击跳转对应页签或切换主题
- [x] 切页签与界面重建后仍停在原页签（`onSaveInstanceState` 存 `selectedItemId`）
- [x] 深色 / 浅色模式双向切换，所有页面跟随，两套配色分别在 `values` 与 `values-night`

### 待办

- [x] 列表展示：标题、描述、分类、截止时间、完成状态，逾期标红
- [x] 新增 / 编辑待办（`AddEditTodoActivity`，新增与编辑复用同一页面）
- [x] 日期 + 时间选择器选截止时间，Spinner 选分类和提前提醒量
- [x] 勾选完成 / 取消完成，实时写库并同步闹钟
- [x] 删除待办（确认框，删除同时撤销闹钟）
- [x] 按截止时间排序切换（早→晚 / 晚→早），排序方向随界面重建保留
- [x] 空列表提示

### 待办提醒

- [x] `AlarmManager` 定点闹钟，触发时刻 = 截止时间 − 提前分钟数
- [x] Android 12+ 无精确闹钟权限时自动降级为非精确 `set()`
- [x] 到点弹通知（独立通知渠道，点击跳主页）
- [x] 开机后自动重排所有未完成待办的闹钟（`BootReceiver`）
- [x] Android 13+ 运行时申请通知权限，被拒绝时提示

### 专注计时

- [x] 输入专注目标 + 时长（1–180 分钟），未开始时大字实时预览总时长
- [x] 开始 / 暂停 / 继续 / 提前结束 / 本次作废
- [x] 大字倒计时 + 横向进度条同步收缩
- [x] 计时期间屏幕常亮，暂停或结束立即恢复自动息屏
- [x] 计时状态存 SharedPreferences，切页签、退后台、界面重建都不丢
- [x] 时间到自动完成并发通知；提前结束按完成处理，作废不留通知

### 我的

- [x] 显示当前账号、昵称、邮箱，可修改昵称与邮箱并保存
- [x] 深色模式开关
- [x] 退出登录（确认框，只清登录态，保留记住的账号密码）

---

## 三、技术栈

| 分类 | 使用内容 |
|---|---|
| 语言 | Kotlin（`data class`、`enum class`、`lateinit`、`by lazy`、扩展函数、自定义属性访问器、协程 `suspend` / `Dispatchers.IO` / `lifecycleScope`） |
| 界面 | ConstraintLayout、RecyclerView + ListAdapter、Material Components（`TextInputLayout`、`MaterialButton`、`MaterialSwitch`、`BottomNavigationView`） |
| 导航 | 以 `MainActivity` 承载 4 个 Fragment，`hide` / `show` 切换不重建；共 4 个 Activity：`LoginActivity`、`RegisterActivity`、`MainActivity`、`AddEditTodoActivity` |
| 存储 | `SharedPreferences`、`SQLiteOpenHelper`、Repository 数据访问层 |
| 系统能力 | `AlarmManager` 精确闹钟、`NotificationCompat` 通知渠道、`BroadcastReceiver` 开机广播 |
| 构建 | Gradle 9 + Kotlin DSL（`build.gradle.kts`）、Version Catalog（`libs.versions.toml`） |

主要依赖：

```kotlin
implementation(libs.androidx.core.ktx)
implementation(libs.androidx.appcompat)
implementation(libs.androidx.activity.ktx)
implementation(libs.androidx.constraintlayout)
implementation(libs.androidx.recyclerview)
implementation(libs.androidx.lifecycle.runtime.ktx)
implementation(libs.material)
```

---

## 四、页面流程

```
桌面图标
   │
   ▼
LoginActivity ──── 已登录 ─────────────────────────┐
   │                                              │
   │ 账号密码 / 点“立即注册”                        │
   ▼                                              ▼
RegisterActivity（校验 → 写库 → 回登录页）      MainActivity
                                                  │
                    ┌─────────────┬───────────────┼───────────────┐
                    ▼             ▼               ▼               ▼
                  首页          待办            专注            我的
              HomeFragment  TodoFragment  FocusFragment  ProfileFragment
                                  │
                                  └─> AddEditTodoActivity（新增 / 编辑）
```

- `LoginActivity` 为启动页（`MAIN` / `LAUNCHER`）
- 其余 Activity 均 `exported="false"`，只能由应用内部跳转
- 四个 Fragment 在 `MainActivity` 一次性 `add` 完，之后只做 `hide` / `show`，控件状态与滚动位置不丢

---

## 五、项目结构

```
LoginActivity/
├── app/src/main/
│   ├── java/com/example/loginactivity/
│   │   ├── App.kt                    Application：启动时应用主题、建通知渠道、清旧明文密码
│   │   ├── LoginActivity.kt          登录页：校验、查库、写登录态、跳主页
│   │   ├── RegisterActivity.kt       注册页：校验、写库、拦截重复用户名
│   │   ├── MainActivity.kt           主页容器：四个 Fragment 的 hide/show 与页签恢复
│   │   ├── SessionManager.kt         登录态 / 记住密码（session.xml）
│   │   ├── ThemeManager.kt           深浅色模式存取与切换（theme.xml）
│   │   ├── PasswordToggle.kt         密码框眼睛图标的扩展函数
│   │   ├── TimeUtil.kt               时间格式化（长日期 / 短日期 / mm:ss）
│   │   ├── data/
│   │   │   ├── DbHelper.kt           SQLite 建表、版本管理、单例连接
│   │   │   ├── User.kt               账号实体
│   │   │   ├── UserRepository.kt     账号数据访问：注册 / 登录 / 查询 / 改资料
│   │   │   ├── Todo.kt               待办实体
│   │   │   └── TodoRepository.kt     待办数据访问：增删改查 / 切完成 / 查未来待办
│   │   ├── notify/
│   │   │   ├── AlarmScheduler.kt     算触发时刻交给系统 AlarmManager，可撤销
│   │   │   ├── ReminderReceiver.kt   闹钟到点接收广播，转交通知模块
│   │   │   ├── NotificationHelper.kt 建渠道、查权限、组装并发出通知
│   │   │   └── BootReceiver.kt       开机后按数据库重排所有未来闹钟
│   │   └── ui/
│   │       ├── home/HomeFragment.kt          首页：问候语、汇总数字、四宫格入口
│   │       ├── todo/TodoFragment.kt          待办列表：加载、排序、完成、删除
│   │       ├── todo/TodoAdapter.kt           列表适配器（ListAdapter + DiffUtil）
│   │       ├── todo/AddEditTodoActivity.kt   新增 / 编辑待办，保存后同步闹钟
│   │       ├── focus/FocusFragment.kt        专注计时界面与交互
│   │       ├── focus/FocusTimerStore.kt      计时状态仓库（时间戳 + 累计时长）
│   │       └── profile/ProfileFragment.kt    资料修改、主题开关、退出登录
│   ├── res/
│   │   ├── layout/                   activity_* / fragment_* / item_todo
│   │   ├── menu/bottom_nav_menu.xml  底部四个页签
│   │   ├── values/                   strings / colors / themes / arrays
│   │   └── values-night/             深色模式下的 colors
│   └── AndroidManifest.xml
├── gradle/libs.versions.toml         依赖版本集中管理
└── README.md
```

---

## 六、数据库设计

数据库文件：`/data/data/com.example.loginactivity/databases/login_app.db`

### users（账号表）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | INTEGER | PRIMARY KEY AUTOINCREMENT | 用户唯一编号 |
| username | TEXT | NOT NULL UNIQUE | 账号，唯一约束用于拦截重复注册 |
| password | TEXT | NOT NULL | 密码（当前明文，见"已知限制"） |
| nickname | TEXT | NOT NULL DEFAULT '' | 昵称 |
| email | TEXT | NOT NULL DEFAULT '' | 邮箱 |

### todos（待办表）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | INTEGER | PRIMARY KEY AUTOINCREMENT | 待办编号 |
| userId | INTEGER | NOT NULL | 归属用户（逻辑外键） |
| title | TEXT | NOT NULL | 标题 |
| description | TEXT | NOT NULL DEFAULT '' | 描述 |
| category | TEXT | NOT NULL DEFAULT '' | 分类 |
| deadline | INTEGER | NOT NULL | 截止时间（毫秒时间戳） |
| remindBeforeMinutes | INTEGER | NOT NULL DEFAULT 0 | 提前多少分钟提醒 |
| isDone | INTEGER | NOT NULL DEFAULT 0 | 是否完成（0 / 1） |

> 当前数据库版本 `DB_VERSION = 2`（新增 `todos` 表时由 1 升级而来）。
> `onUpgrade` 采用**删表重建**，升版本会清空本地数据；改表结构前先定好迁移策略。

---

## 七、存储分工

| 数据 | 存储位置 | 原因 |
|---|---|---|
| 当前登录用户 id | SharedPreferences `session.xml` | 只有一个值，启动就要读 |
| 记住的账号密码 | SharedPreferences `session.xml` | 少量键值对 |
| 深浅色模式 | SharedPreferences `theme.xml` | 必须在任何 Activity 创建前读到 |
| 专注计时状态 | SharedPreferences `focus_timer.xml` | 只存时间戳，读写频繁、无需查询 |
| 账号、待办 | SQLite | 多行多列，需要查询、排序、统计 |

原则：**只有单个当前值且不需要查询 → SharedPreferences；会有很多条且需要查询 → SQLite。**

---

## 八、核心类说明

| 类 | 职责 | 关键方法 |
|---|---|---|
| `App` | 全局初始化，早于任何 Activity | `onCreate()` |
| `LoginActivity` | 登录校验与跳转 | `login()`、`fillRememberedAccount()`、`openMain()` |
| `RegisterActivity` | 注册校验与落库 | `register()`、`isValidPassword()` |
| `MainActivity` | 四页签容器 | `showFragment()`、`onSaveInstanceState()` |
| `SessionManager` | 登录态与记住密码 | `saveLogin()`、`logout()`、`isLoggedIn()`、`currentUserId()` |
| `ThemeManager` | 深浅色模式 | `isDark()`、`setDark()`、`applySaved()` |
| `HomeFragment` | 首页汇总与入口跳转 | `loadSummary()`、`openTab()` |
| `TodoFragment` | 待办列表交互 | `loadTodos()`、`updateDone()`、`confirmDelete()` |
| `TodoAdapter` | 列表渲染 | `onBindViewHolder()`、`DiffUtil` |
| `AddEditTodoActivity` | 新增 / 编辑并同步闹钟 | `save()`、`pickDeadline()` |
| `FocusFragment` | 专注计时界面 | `startFocus()`、`pauseFocus()`、`resumeFocus()`、`complete()`、`discard()` |
| `FocusTimerStore` | 计时状态与计算 | `start()`、`pause()`、`resume()`、`remainingMs()`、`clear()` |
| `ProfileFragment` | 资料、主题、退出 | `loadUser()`、`saveProfile()`、`confirmLogout()` |
| `DbHelper` | 数据库入口 | `onCreate()`、`onUpgrade()`、`get(context)` |
| `UserRepository` | `users` 表唯一读写入口 | `register()`、`login()`、`findById()`、`updateProfile()` |
| `TodoRepository` | `todos` 表唯一读写入口 | `listByUser()`、`insert()`、`update()`、`delete()`、`setDone()`、`listAllFuture()` |
| `AlarmScheduler` | 闹钟注册与撤销 | `schedule()`、`cancel()` |
| `ReminderReceiver` | 到点收广播 | `onReceive()` |
| `NotificationHelper` | 通知创建与发送 | `createChannels()`、`canNotify()`、`showTodoReminder()`、`showFocusDone()` |
| `BootReceiver` | 开机重排闹钟 | `onReceive()` |

分层方向单向：`ui` → `notify` / `data` → `DbHelper`，界面层不直接写 SQL。

---

## 九、关键实现说明

### 1. 登录态判断放在 `setContentView` 之前

已登录直接跳转，避免登录页闪一下。`SessionManager` 只依赖 `Context`，`onCreate` 早期即可用；
控件依赖 View 树，必须等 `setContentView` 之后才能访问。

### 2. 页签切换为什么不重建 Fragment

```kotlin
supportFragmentManager.beginTransaction()
    .hide(current)
    .show(target)
    .commit()
```

`hide` / `show` 只切可见性，不走 `onResume`，所以页面需要同时补 `onHiddenChanged` 才能刷新数据。

### 3. 深浅色切换为什么必须两处调用

```kotlin
prefs.edit().putInt(KEY_MODE, mode).apply()   // 记住，下次启动用
AppCompatDelegate.setDefaultNightMode(mode)   // 立刻生效，会重建所有 Activity
```

`App.onCreate()` 里先 `applySaved()` 把上次的选择设为默认值，早于第一个 Activity，所以启动不白闪。
开关控件加了 `android:saveEnabled="false"`，防止重建时把旧状态写回去导致主题弹回。

### 4. 提醒链路

```
保存待办 ──> AlarmScheduler.schedule() ──> 系统 AlarmManager
                                              │ 到点
                                              ▼
                                       ReminderReceiver
                                              │
                                              ▼
                                  NotificationHelper.showTodoReminder()
                                              │
                                              ▼
                                           通知栏

开机 ──> BootReceiver ──> listAllFuture() ──> 逐条重新 schedule()
```

`triggerAt = deadline − remindBeforeMinutes × 60_000`，已过去的时刻直接跳过，否则会立刻响一次。
`PendingIntent` 的 requestCode 用 `todo.id`，同一待办重复排会覆盖而不是叠加。

### 5. 专注计时只存时间戳

```kotlin
elapsed = accumulatedMs + (now - startAt)   // 计时中
elapsed = accumulatedMs                     // 暂停中
remain  = totalMs - elapsed                 // 剩余每次现算
```

不存"还剩多少秒"。暂停时把 `now - startAt` 结算进 `accumulatedMs`，继续时重写 `startAt`。
这样切页、退后台、界面重建都不丢；进程被杀后重开也能算出正确的剩余时间。

### 6. 输入框红字随输入清除

`TextInputLayout` 加了 `app:errorEnabled="true"` 固定错误行高，避免红字出现/消失时布局跳动。
输入用 `doAfterTextChanged` 清错；Fragment 没有 `dispatchTouchEvent`，只有两个 Activity
重写了该方法做"按下即清"。

---

## 十、已知限制

1. **密码明文存储**：SharedPreferences 与数据库中的密码都是明文，仅适合学习演示。
2. **`onUpgrade` 删表重建**：升数据库版本会清空全部本地数据。
3. **专注记录未落库**：计时状态只存当前值，没有历史表。"提前结束"和"作废"除了提示文案
   与是否发通知之外后台不留数据，也做不了"本周专注时长"这类统计。
4. **专注不在后台响铃**：计时靠应用内循环刷新，进程被系统杀掉后不会到点提醒；重新打开会按
   时间戳补算，已超时则立即结算并补发通知。要后台响铃需要前台服务。
5. **改系统时间会影响专注计时**：用的是 `System.currentTimeMillis()`，手动往前调时间会让
   剩余时间瞬间归零。
6. **开机重建只处理 `BOOT_COMPLETED`**：应用覆盖升级（`MY_PACKAGE_REPLACED`）后系统同样会
   清掉闹钟，当前没有补排。
7. **遗留布局**：`activity_session_manager.xml` 是早期残留，未被任何代码引用。

---

## 十一、如何运行

1. 使用 Android Studio 打开项目根目录（`File → Open`）
2. 等待 Gradle Sync 完成
3. 选择模拟器或真机，点击 Run

### 环境要求

| 项 | 要求 |
|---|---|
| JDK | **JDK 25**（`gradle/gradle-daemon-jvm.properties` 中 `toolchainVersion=25`）；也可直接用 Android Studio 自带 JBR |
| Gradle | 9.6.0（由 `gradle-wrapper.properties` 固定，首次构建自动下载） |
| Android SDK | Platform 37 + 对应 Build Tools |

> 若本机 JDK 版本不符，Gradle 会尝试自动下载 JDK 25；国内网络下可能超时。
> 此时把 `JAVA_HOME` 指向 Android Studio 自带的 JBR 目录再构建。

命令行构建（Windows）：

```bash
gradlew.bat assembleDebug
```

产物路径：`app/build/outputs/apk/debug/app-debug.apk`

> 改了布局控件 id 后需要一次 `Sync Project with Gradle Files`，让 `R` 类重新生成。

---

## 十二、版本记录

| 版本 | 日期 | 说明 |
|---|---|---|
| 1.0 | 2026-11 | 登录、注册页面与本地会话管理；搭建 SQLite 基础设施 |
| 1.1 | 2026-11 | 数据层完成：`User` / `UserRepository` / `Todo` / `TodoRepository`；`todos` 建表，版本升至 2 |
| 1.2 | 2026-12 | 登录注册接入数据库校验；待办列表、新增/编辑、排序、删除；闹钟提醒与开机重排；底部四页签与首页；深浅色模式 |
| 1.3 | 2026-12 | 专注计时支持暂停 / 继续 / 提前结束 / 作废并持久化状态；输入框红字随输入清除；密码眼睛图标语义修正 |

---

## 十三、许可

个人学习项目，可自由参考。
