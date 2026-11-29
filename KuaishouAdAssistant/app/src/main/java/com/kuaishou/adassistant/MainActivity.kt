package com.kuaishou.adassistant

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 18, 32)
        window.navigationBarColor = Color.rgb(12, 18, 32)
        window.decorView.setBackgroundColor(Color.rgb(12, 18, 32))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 44, 24, 24)
            gravity = Gravity.TOP
        }
        root.addView(TextView(this).apply {
            text = "快手广告助手"
            textSize = 28f
            setTextColor(Color.WHITE)
        })
        root.addView(TextView(this).apply {
            text = "官方激励广告接入版"
            textSize = 14f
            setTextColor(Color.rgb(145, 165, 195))
            setPadding(0, 8, 0, 28)
        })
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 18)
            setBackgroundColor(Color.rgb(25, 35, 55))
        }
        panel.addView(TextView(this).apply {
            text = "观看激励广告"
            textSize = 20f
            setTextColor(Color.WHITE)
        })
        panel.addView(TextView(this).apply {
            text = "点击后由快手官方 SDK 加载广告。只有平台回调确认有效观看后，才能记录奖励。"
            textSize = 14f
            setTextColor(Color.rgb(190, 202, 220))
            setPadding(0, 12, 0, 18)
        })
        status = TextView(this).apply {
            text = "当前状态：等待官方 AppId、广告位 ID 和 SDK 文件"
            textSize = 14f
            setTextColor(Color.rgb(255, 205, 120))
            setPadding(0, 0, 0, 16)
        }
        panel.addView(status)
        panel.addView(Button(this).apply {
            text = "检查广告接入配置"
            setOnClickListener {
                status.text = "尚未配置：请先在快手广告平台申请 AppId、激励视频广告位 ID，并取得官方 SDK AAR。"
                Toast.makeText(this@MainActivity, "当前为可运行界面骨架，尚未连接真实广告", Toast.LENGTH_LONG).show()
            }
        })
        root.addView(panel, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(TextView(this).apply {
            text = "\n安全说明\n• 不会后台自动播放或循环刷广告\n• 不会模拟点击、伪造观看时长或虚构奖励\n• 真实奖励必须以快手 SDK/服务端验证结果为准\n• 广告 SDK 初始化前应先展示隐私政策并取得必要同意"
            textSize = 14f
            setTextColor(Color.rgb(160, 176, 198))
        })
        setContentView(root)
    }
}
