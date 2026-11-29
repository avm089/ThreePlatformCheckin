package com.kuaishou.taskassistant

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TaskItem(val id: Long, val title: String, var done: Boolean)

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("task_data", Context.MODE_PRIVATE) }
    private lateinit var list: LinearLayout
    private lateinit var summary: TextView
    private lateinit var earnings: TextView
    private val tasks = mutableListOf<TaskItem>()
    private var cents: Long = 0

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        resetForNewDayIfNeeded()
        loadData()
        render()
        requestNotificationPermission()
    }

    private fun resetForNewDayIfNeeded() {
        if ((prefs.getString("day", "") ?: "") != today()) {
            prefs.edit().putString("day", today()).putLong("earnings", 0).remove("tasks").apply()
        }
    }

    private fun loadData() {
        cents = prefs.getLong("earnings", 0)
        val raw = prefs.getString("tasks", null)
        if (raw == null) {
            tasks.addAll(listOf(
                TaskItem(1, "查看今日任务列表", false),
                TaskItem(2, "完成平台允许的签到任务", false),
                TaskItem(3, "检查可参与的活动", false),
                TaskItem(4, "主动观看符合规则的激励广告", false),
                TaskItem(5, "核对任务奖励到账情况", false)
            ))
            saveTasks()
        } else {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    tasks.add(TaskItem(o.getLong("id"), o.getString("title"), o.getBoolean("done")))
                }
            } catch (_: Exception) { tasks.clear() }
        }
    }

    private fun saveTasks() {
        val arr = JSONArray()
        tasks.forEach { t -> arr.put(JSONObject().put("id", t.id).put("title", t.title).put("done", t.done)) }
        prefs.edit().putString("tasks", arr.toString()).putString("day", today()).apply()
    }

    private fun saveEarnings() { prefs.edit().putLong("earnings", cents).apply() }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 28, 20, 20)
            setBackgroundColor(Color.rgb(13, 19, 32))
        }
        val scroller = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(TextView(this).apply {
            text = "快手任务助手"
            textSize = 27f
            setTextColor(Color.WHITE)
        })
        content.addView(TextView(this).apply {
            text = "每日任务 · 快手快捷入口 · 进度提醒 · 奖励记录"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 6, 0, 18)
        })
        summary = TextView(this).apply { textSize = 16f; setTextColor(Color.WHITE); setPadding(0, 8, 0, 12) }
        content.addView(summary)
        earnings = TextView(this).apply { textSize = 16f; setTextColor(Color.rgb(115, 220, 170)); setPadding(0, 0, 0, 16) }
        content.addView(earnings)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(list)
        content.addView(actionButton("打开快手") { openKuaishou() })
        content.addView(actionButton("添加自定义任务") { addTask() })
        content.addView(actionButton("设置 1 小时后提醒") { scheduleReminder() })
        content.addView(actionButton("记录已核实到账奖励") { addEarnings() })
        content.addView(actionButton("清空今日任务完成状态") {
            tasks.forEach { it.done = false }; saveTasks(); updateList()
        })
        content.addView(TextView(this).apply {
            text = "\n使用方式：点击“打开快手”进入官方应用，自己完成平台允许的任务；返回本助手勾选已完成项目。每日首次打开助手时会自动重置当天清单。"
            textSize = 12f
            setTextColor(Color.rgb(155, 170, 192))
        })
        content.addView(TextView(this).apply {
            text = "\n安全说明：本应用不会读取或控制快手内部页面，不会自动点击、模拟观看、刷播放量或伪造奖励。任务和奖励以快手官方记录为准。"
            textSize = 12f
            setTextColor(Color.rgb(155, 170, 192))
        })
        scroller.addView(content)
        root.addView(scroller)
        setContentView(root)
        updateList()
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun openKuaishou() {
        val launch = packageManager.getLaunchIntentForPackage("com.smile.gifmaker")
        if (launch != null) {
            startActivity(launch)
        } else {
            Toast.makeText(this, "未检测到快手，请先从官方应用商店安装", Toast.LENGTH_LONG).show()
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=com.smile.gifmaker"))) }
            catch (_: Exception) { }
        }
    }

    private fun updateList() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        tasks.forEach { task ->
            val cb = CheckBox(this).apply {
                text = task.title
                textSize = 15f
                setTextColor(Color.WHITE)
                isChecked = task.done
                buttonTintList = android.content.res.ColorStateList.valueOf(Color.rgb(105, 190, 255))
                setOnCheckedChangeListener { _, checked ->
                    task.done = checked
                    saveTasks()
                    updateSummary()
                }
            }
            list.addView(cb)
        }
        updateSummary()
    }

    private fun updateSummary() {
        val done = tasks.count { it.done }
        summary.text = "今日进度：$done / ${tasks.size} 项"
        earnings.text = "今日已核实奖励：¥${"%.2f".format(Locale.US, cents / 100.0)}"
    }

    private fun addTask() {
        val input = EditText(this).apply { hint = "例如：检查活动页面" }
        AlertDialog.Builder(this).setTitle("添加任务").setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val title = input.text.toString().trim()
                if (title.isNotEmpty()) {
                    tasks.add(TaskItem(System.currentTimeMillis(), title, false))
                    saveTasks(); updateList()
                }
            }.show()
    }

    private fun addEarnings() {
        val input = EditText(this).apply {
            hint = "输入实际到账金额，例如 0.50"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        AlertDialog.Builder(this).setTitle("记录已核实奖励").setMessage("只记录快手账户中实际到账的金额。")
            .setView(input).setNegativeButton("取消", null)
            .setPositiveButton("记录") { _, _ ->
                val amount = input.text.toString().toDoubleOrNull()
                if (amount != null && amount > 0 && amount < 100000) {
                    cents += (amount * 100).toLong()
                    saveEarnings(); updateSummary()
                } else Toast.makeText(this, "请输入有效金额", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun scheduleReminder() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 22)
        }
        val intent = Intent(this, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(this, 77, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        val trigger = System.currentTimeMillis() + 60 * 60 * 1000L
        if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        } else {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        }
        Toast.makeText(this, "已设置约 1 小时后提醒", Toast.LENGTH_LONG).show()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 22)
        }
    }
}
