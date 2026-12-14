package com.noshare.keyboard

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class LexiconTest {
    private val engine = Dictionary(File("src/main/assets/lexicon.bin").inputStream())
    private fun first(py: String) = engine.lookup(py).first().text

    @Test fun topChoices() {
        val samples = """
            nihao 你好
            nh 你好
            zg 中国
            zgr 中国人
            bj 北京
            wx 微信
            srf 输入法
            woaini 我爱你
            wan 晚
            zsh 早上好
            wanan 晚安
            jintian 今天
            shijie 世界
            shouji 手机
            weixin 微信
            pengyou 朋友
            zhangsan 张三
            chongqing 重庆
            yinhang 银行
            xiaohongshu 小红书
            jintiantianqihenhao 今天天气很好
            woshizhongguoren 我是中国人
            wojintianqubeijing 我今天去北京
            womenmingtianyiqichifan 我们明天一起吃饭
            woxiangqushanghai 我想去上海
            woxihuanzhongguo 我喜欢中国
            nihaoshijie 你好世界
            mingtianniyoukongma 明天你有空吗
            nijintianzenmeyang 你今天怎么样
            zhongwen 中文
            nhzg 你好中国
            jttqhh 今天天气很好
            tianqi 天气
            zaoshanghao 早上好
            zhonghuarenmingongheguo 中华人民共和国
            zhrmghg 中华人民共和国
            shengrikuaile 生日快乐
            wsm 为什么
            nizaiganma 你在干嘛
            woxiangni 我想你
            zaijian 再见
            haode 好的
            bukeqi 不客气
            zhongwenpinyin 中文拼音
            ninhao 您好
            zaima 在吗
            zaoshang 早上
            shenzhen 深圳
            shanghai 上海
            guangzhou 广州
            hangzhou 杭州
            zhoujielun 周杰伦
            zhangwei 张伟
            woxuexizhongwen 我学习中文
            woxiangheyibeikafei 我想喝一杯咖啡
            woxiangchifan 我想吃饭
            mingtiantianqizenmeyang 明天天气怎么样
            womenyiqiquchifan 我们一起去吃饭
            jintianwanshangchishenme 今天晚上吃什么
            wojintianhenkaixin 我今天很开心
            wozaibeijingshangban 我在北京上班
            zheshishenme 这是什么
            woyaoqushangban 我要去上班
            nihaowoshizhangsan 你好我是张三
            jintianxingqiji 今天星期几
            jintiantianqizhenhao 今天天气真好
            jintianxiayule 今天下雨了
            wozaijia 我在家
            woxiangmaiyigeshouji 我想买一个手机
            woxiangmaiyibenshu 我想买一本书
            woxihuanchipingguo 我喜欢吃苹果
            woxiangqubeijingwan 我想去北京玩
            womenmingtianjian 我们明天见
            nihaozaijian 你好再见
            woaizhongguo 我爱中国
            woaibeijingtiananmen 我爱北京天安门
            qingwenniyoukongma 请问你有空吗
            woxianzaiquchifan 我现在去吃饭
            xiexienidebangzhu 谢谢你的帮助
            zheshiyigeceshi 这是一个测试
            jintianwoyaoqushangban 今天我要去上班
            nihaozhongguo 你好中国
            xiexieni 谢谢你
        """.trimIndent().lines()
        val bad = samples.mapNotNull { line ->
            val (code, expected) = line.split(" ")
            val actual = engine.lookup(code).take(5).map { it.text }
            if (actual.firstOrNull() == expected) null else "$code = $actual (expected $expected)"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun customAndInitials() {
        val readings = Readings(File("src/main/assets/readings.txt").reader())
        assertEquals(listOf("chong","qing"), readings.resolve("重庆","chongqing"))
        assertEquals(listOf("lv","ye"), readings.resolve("绿叶","lü ye"))
        assertNull(readings.resolve("青云","abc"))
        assertNull(readings.resolve("一二三","yi er"))
        val item = CustomWord(-1,"青云社",readings.resolve("青云社","")!!)
        engine.personal.insert(item)
        assertEquals("青云社",first("qingyunshe"))
        assertEquals("青云社",first("qys"))
        assertEquals("我爱青云社", first("woaiqingyunshe"))
        engine.personal.remove(null)
        assertFalse(engine.lookup("qys").any { it.id == -1L })
    }

    @Test fun learningOnlyWhenEnabledAndAllowed() {
        val s = Session(engine)
        val p = engine.personal
        fun choose(text: String, code: String = "hao") {
            code.forEach { s.letter(it.toString()) }
            val item = s.choices.first { it.text == text }
            s.select(item)
            s.learn(item)
        }
        choose("号")
        assertTrue(p.counts.isEmpty())
        p.enabled = true
        choose("号")
        assertEquals("号",first("hao"))
        assertEquals("好",engine.lookup("hao",true).first().text)
        s.start(false,false,false,true)
        choose("号")
        assertEquals(1,p.counts.values.single())
        s.start(false,false,false)
        choose("我今天去北京", "wojintianqubeijing")
        assertEquals(1,p.counts.values.single())
        p.counts.clear()
        assertEquals("好",first("hao"))
        val old = engine.lookup("hao").first()
        s.start(true,false,false)
        s.learn(old)
        assertTrue(p.counts.isEmpty())
    }

    @Test fun ambiguousSpellingsAndClearing() {
        assertTrue(engine.lookup("wan").take(4).any { it.text == "我爱你" })
        assertTrue(engine.lookup("xian").take(5).any { it.text == "西安" })
        val p = engine.personal
        p.enabled = true
        val item = CustomWord(-2, "青云社", listOf("qing","yun","she"))
        p.insert(item)
        p.selected(-2)
        val builtIn = engine.lookup("hao").first().id
        p.selected(builtIn)
        p.remove(null)
        assertEquals(mapOf(builtIn to 1),p.counts)
        assertTrue(p.startingWith('q').isEmpty())
    }

    @Test fun dynamicFrequencyAndDisable() {
        val p = engine.personal
        p.enabled = true
        val id = engine.lookup("hao").first { it.text == "号" }.id
        repeat(4) { p.selected(id) }
        assertEquals(4,p.counts[id])
        assertEquals("号", first("hao"))
        p.enabled = false
        assertEquals("好", first("hao"))
        p.selected(id)
        assertEquals(4,p.counts[id])
        p.enabled = true
        assertEquals("号", first("hao"))
        p.counts.clear()
        assertEquals("好", first("hao"))
    }

    @Test fun benchmark() {
        val queries = listOf("jintiantianqihenhao","wojintianqubeijing","zhongguoren","nihao","srf","zg","shijie")
            .flatMap { q -> (1..q.length).map { q.take(it) } }
        repeat(3) { queries.forEach { engine.lookup(it) } }
        val ns = (1..15).flatMap { queries.map { q ->
            kotlin.system.measureNanoTime { engine.lookup(q) }
        } }.sorted()
        println("queries = ${ns.size} p50 = ${ns[ns.size/2]/1000} us, p95 = ${ns[ns.size*95/100]/1000} us")
    }
}
