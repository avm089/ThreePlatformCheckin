package com.yangmaoleida.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.content.Intent
import android.net.Uri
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
    private data class ApiPlatform(val name:String,val group:String,val purpose:String,val docs:String,val portal:String)
    private val deals = listOf(
        Deal("new","新人专享活动","平台公开新人优惠，资格以官方页面为准","新人福利"),
        Deal("shop","购物平台优惠","查找店铺券、平台券及满减活动","购物优惠"),
        Deal("food","外卖红包与满减","查看官方红包、配送优惠和满减规则","本地生活"),
        Deal("phone","话费充值优惠","比较正规渠道的充值活动和适用条件","生活缴费"),
        Deal("video","视频会员优惠","查看官方会员折扣和限时活动","会员福利"),
        Deal("free","免费试用与签到","关注官方试用、签到积分及任务活动","免费福利"),
        Deal("price","商品价格观察","购买前核对规格、运费和优惠门槛","价格观察")
    )
    private val apis = listOf(
        ApiPlatform("淘宝 / 天猫联盟","电商购物","商品搜索、优惠券、推广链接、效果数据","https://developer.alibaba.com/","https://pub.alimama.com/"),
        ApiPlatform("京东联盟","电商购物","联盟商品、优惠券、推广链接、订单效果","https://union.jd.com/openplatform","https://union.jd.com/"),
        ApiPlatform("拼多多 / 多多进宝","电商购物","商品查询、优惠券、推广转链、佣金数据","https://open.pinduoduo.com/","https://jinbao.pinduoduo.com/"),
        ApiPlatform("唯品会联盟","电商购物","品牌特卖、商品推广、推广效果","https://union.vip.com/","https://union.vip.com/"),
        ApiPlatform("苏宁易购开放平台","电商购物","开放平台商品及合作业务能力","https://open.suning.com/","https://open.suning.com/"),
        ApiPlatform("美团联盟 / 开放平台","外卖与本地生活","外卖、到店优惠及推广链接（按获批权限）","https://openapi.meituan.com/","https://union.meituan.com/"),
        ApiPlatform("抖音开放平台 / 电商","内容与本地生活","授权登录、内容及获批电商/生活服务能力","https://open.douyin.com/","https://op.jinritemai.com/"),
        ApiPlatform("快手开放平台","内容与电商","账号授权、内容及获批商业能力","https://open.kuaishou.com/","https://open.kuaishou.com/"),
        ApiPlatform("小红书开放平台","内容与电商","商家及内容生态开放能力（需申请权限）","https://open.xiaohongshu.com/","https://open.xiaohongshu.com/"),
        ApiPlatform("福禄开放平台","话费与虚拟商品","话费、视频会员、游戏点卡及生活卡券","https://open.fulu.com/catalog.html","https://open.fulu.com/")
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

    private fun openUrl(url:String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this,"无法打开链接，请检查浏览器",Toast.LENGTH_SHORT).show() }
    }

    private fun render() {
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,18,18,10); setBackgroundColor(bg) }
        root.addView(label("羊毛雷达",28f,Color.WHITE,true))
        root.addView(label("把公开优惠装进口袋 · 下单前核对活动规则",12f,Color.LTGRAY).apply { setPadding(0,4,0,14) })
        val input=EditText(this).apply {
            hint=if(tab=="接口") "搜索平台或接口用途" else "搜索优惠、平台或关键词"
            setSingleLine(true); setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY); textSize=14f; setPadding(14,6,14,6); setBackgroundColor(panel); setText(query)
        }
        root.addView(input,LinearLayout.LayoutParams(-1,48))
        input.setOnEditorActionListener { v,_,_ -> query=v.text.toString(); render(); true }

        if(tab=="首页") {
            val horizontal=HorizontalScrollView(this)
            val chips=LinearLayout(this)
            categories.forEach { c ->
                chips.addView(Button(this).apply {
                    text=c; textSize=11f; isAllCaps=false; setTextColor(if(category==c) gold else Color.WHITE)
                    setOnClickListener { category=c; tab="首页"; render() }
                })
            }
            horizontal.addView(chips); root.addView(horizontal)
        }
        val heading=when(tab) { "收藏"->"我的收藏"; "我的"->"使用说明"; "接口"->"API 接口中心"; else->category }
        root.addView(label(heading,19f,Color.WHITE,true).apply { setPadding(0,14,0,10) })

        val scroll=ScrollView(this)
        val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        when(tab) {
            "我的" -> {
                list.addView(info("关于羊毛雷达","当前为本地 UI 原型。卡片内容是演示数据，不代表实时优惠或保证返利。"))
                list.addView(info("安全提醒","仅通过平台官方 App 或官方网站领取。不要向陌生人提供验证码、密码或付款码。"))
                list.addView(info("数据说明","收藏保存在本机。真实优惠需要平台授权 API，不会伪造订单或绕过风控。"))
            }
            "接口" -> {
                list.addView(info("接入状态说明","已加入官方平台入口与接口目录；当前均为“待授权 / 待配置”，尚未连接真实账号或拉取实时数据。"))
                val filtered=apis.filter { query.isBlank() || (it.name+it.group+it.purpose).contains(query,true) }
                filtered.forEach { api ->
                    val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(15,14,15,12); setBackgroundColor(panel) }
                    card.addView(label(api.name,16f,Color.WHITE,true))
                    card.addView(label(api.group+" · 待授权",11f,gold).apply { setPadding(0,5,0,5) })
                    card.addView(label(api.purpose,13f,Color.LTGRAY))
                    card.addView(label("官方文档："+api.docs,10f,Color.rgb(150,190,255)).apply { setPadding(0,7,0,2) })
                    val actions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
                    actions.addView(Button(this@MainActivity).apply {
                        text="打开官方文档"; textSize=11f; isAllCaps=false
                        setOnClickListener { openUrl(api.docs) }
                    },LinearLayout.LayoutParams(0,-2,1f))
                    actions.addView(Button(this@MainActivity).apply {
                        text="开放平台 / 注册"; textSize=11f; isAllCaps=false
                        setOnClickListener { openUrl(api.portal) }
                    },LinearLayout.LayoutParams(0,-2,1f))
                    card.addView(actions)
                    list.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=10 })
                }
                list.addView(info("密钥安全","AppKey、AppSecret、授权令牌必须保存在自建服务端的环境变量或密钥管理服务中。不要写进 APK、Git 仓库或客户端配置。"))
                list.addView(info("上线前必须完成","逐个平台申请开发者账号与对应联盟权限；服务端实现签名、令牌刷新、限流、错误处理和数据缓存；通过审核后再显示“已连接”。"))
            }
            else -> {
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
        }
        scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val nav=LinearLayout(this).apply { gravity=Gravity.CENTER }
        listOf("首页","收藏","接口","我的").forEach { t ->
            nav.addView(Button(this).apply {
                text=t; textSize=12f; isAllCaps=false; setTextColor(if(tab==t) gold else Color.WHITE)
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
