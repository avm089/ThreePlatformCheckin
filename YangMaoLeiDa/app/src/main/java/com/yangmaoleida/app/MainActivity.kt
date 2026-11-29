package com.yangmaoleida.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val bg = Color.rgb(15,18,28)
    private val panel = Color.rgb(29,35,50)
    private val gold = Color.rgb(255,193,75)
    private val prefs by lazy { getSharedPreferences("yangmao", MODE_PRIVATE) }
    private var category = "今日精选"
    private var tab = "首页"
    private var query = ""
    private data class Deal(val id:String,val title:String,val detail:String,val type:String)
    private val deals = listOf(
        Deal("new","新人专享活动","平台公开新人优惠，资格以官方页面为准","新人福利"),
        Deal("shop","购物平台优惠","查找店铺券、平台券及满减活动","购物优惠"),
        Deal("food","外卖红包与满减","查看官方红包、配送优惠和满减规则","本地生活"),
        Deal("phone","话费充值优惠","比较正规渠道的充值活动和适用条件","生活缴费"),
        Deal("video","视频会员优惠","查看官方会员折扣和限时活动","会员福利"),
        Deal("free","免费试用与签到","关注官方试用、签到积分及任务活动","免费福利"),
        Deal("price","商品价格观察","购买前核对规格、运费和优惠门槛","价格观察")
    )
    private val categories = listOf("今日精选","淘宝优惠","京东优惠","拼多多","美团外卖","抖音优惠","话费充值","视频会员","免费福利")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        render()
    }

    private fun label(s:String, size:Float, color:Int, bold:Boolean=false) =
        TextView(this).apply { text=s; textSize=size; setTextColor(color); if(bold) typeface=Typeface.DEFAULT_BOLD }

    private fun render() {
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,18,18,10); setBackgroundColor(bg) }
        root.addView(label("羊毛雷达",28f,Color.WHITE,true))
        root.addView(label("把公开优惠装进口袋 · 下单前核对活动规则",12f,Color.LTGRAY).apply { setPadding(0,4,0,14) })
        val input=EditText(this).apply {
            hint="搜索优惠、平台或关键词"; setSingleLine(true); setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY); textSize=14f; setPadding(14,6,14,6); setBackgroundColor(panel); setText(query)
        }
        root.addView(input,LinearLayout.LayoutParams(-1,48))
        input.setOnEditorActionListener { v,_,_ -> query=v.text.toString(); render(); true }

        val horizontal=HorizontalScrollView(this)
        val chips=LinearLayout(this)
        categories.forEach { c ->
            chips.addView(Button(this).apply {
                text=c; textSize=11f; isAllCaps=false; setTextColor(if(category==c) gold else Color.WHITE)
                setOnClickListener { category=c; tab="首页"; render() }
            })
        }
        horizontal.addView(chips); root.addView(horizontal)
        root.addView(label(if(tab=="收藏") "我的收藏" else if(tab=="我的") "使用说明" else category,19f,Color.WHITE,true).apply { setPadding(0,14,0,10) })

        val scroll=ScrollView(this)
        val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        if(tab=="我的") {
            list.addView(info("关于羊毛雷达","当前为本地 UI 原型。卡片内容是演示数据，不代表实时优惠或保证返利。"))
            list.addView(info("安全提醒","仅通过平台官方 App 或官方网站领取。不要向陌生人提供验证码、密码或付款码。"))
            list.addView(info("数据说明","收藏保存在本机。真实优惠需要平台授权 API，不会伪造订单或绕过风控。"))
        } else {
            val saved=prefs.getStringSet("favorites", emptySet()) ?: emptySet()
            val visible=deals.filter { d ->
                val categoryOk = if(tab=="收藏") saved.contains(d.id) else category=="今日精选" || matches(category,d.type)
                categoryOk && (query.isBlank() || (d.title+d.detail+d.type).contains(query,true))
            }
            if(visible.isEmpty()) list.addView(info("暂时没有内容","换一个关键词，或先在优惠卡片上点击收藏。"))
            visible.forEach { d ->
                val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(15,14,15,12); setBackgroundColor(panel) }
                card.addView(label(d.title,17f,Color.WHITE,true))
                card.addView(label(d.detail,13f,Color.LTGRAY).apply { setPadding(0,7,0,9) })
                card.addView(label(d.type+" · 演示内容",11f,gold))
                card.addView(Button(this).apply {
                    text=if(saved.contains(d.id)) "取消收藏" else "收藏"; isAllCaps=false
                    setOnClickListener {
                        val updated=(prefs.getStringSet("favorites",emptySet()) ?: emptySet()).toMutableSet()
                        if(!updated.add(d.id)) updated.remove(d.id)
                        prefs.edit().putStringSet("favorites",updated).apply()
                        render()
                    }
                })
                list.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=10 })
            }
            if(tab!="收藏") list.addView(label("提示：当前为演示内容，尚未连接实时优惠接口。",11f,Color.LTGRAY))
        }
        scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val nav=LinearLayout(this).apply { gravity=Gravity.CENTER }
        listOf("首页","收藏","我的").forEach { t ->
            nav.addView(Button(this).apply {
                text=t; isAllCaps=false; setTextColor(if(tab==t) gold else Color.WHITE)
                setOnClickListener { tab=t; if(t=="首页") category="今日精选"; render() }
            },LinearLayout.LayoutParams(0,-2,1f))
        }
        root.addView(nav); setContentView(root)
    }

    private fun matches(c:String,t:String)=when(c) {
        "淘宝优惠","京东优惠","拼多多","抖音优惠" -> t=="购物优惠" || t=="新人福利"
        "美团外卖" -> t=="本地生活"
        "话费充值" -> t=="生活缴费"
        "视频会员" -> t=="会员福利"
        "免费福利" -> t=="免费福利" || t=="新人福利"
        else -> true
    }

    private fun info(title:String,detail:String)=LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL; setPadding(15,14,15,14); setBackgroundColor(panel)
        addView(label(title,16f,Color.WHITE,true))
        addView(label(detail,13f,Color.LTGRAY).apply { setPadding(0,6,0,0) })
        layoutParams=LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=10 }
    }
}
