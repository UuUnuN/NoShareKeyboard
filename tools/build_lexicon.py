"""Build the APK asset on a development machine. No network or Android code involved."""
from collections import Counter, defaultdict
from pathlib import Path
from importlib.util import find_spec
from hashlib import sha256
from math import log
from struct import pack
import re
from pypinyin import lazy_pinyin, pinyin, Style

home = Path(__file__).resolve().parent
assets = home.parent / 'app/src/main/assets'
source = Path(find_spec('jieba').origin).with_name('dict.txt')
counts = {}
tags = {}
for line in source.read_text(encoding='utf8').splitlines():
    w, f, t = line.split()
    if re.fullmatch('[一-鿿]{1,10}', w):
        counts[w] = int(f)
        tags[w] = t

# Scale natural log frequencies to fixed point. Human preference floors correct
# formal written-corpus bias in a phone keyboard, without collecting typing.
words = {}
syllable_map = {}
fix = dict(还行='hai xing',还想='hai xiang',还得='hai dei',还在='hai zai',还需要='hai xu yao',
           还好吧='hai hao ba',长得='zhang de',长时间='chang shi jian',重新='chong xin',重复='chong fu',
           重庆='chong qing',重庆市='chong qing shi',银行='yin hang',
           还好='hai hao',还要='hai yao',还有='hai you',还是='hai shi',
           还没='hai mei',还可以='hai ke yi',还不错='hai bu cuo',
           行吗='xing ma',单田芳='shan tian fang',曾国藩='zeng guo fan',
           长安='chang an',长大='zhang da',音乐='yin yue',长乐='chang le',
           禁享='jin xiang',禁享输入法='jin xiang shu ru fa',嗯嗯='en en',
           露营='lu ying',着急='zhao ji',晚安='wan an',干嘛='gan ma',
           哪儿='na er',一会儿='yi hui er',有空='you kong',得了='de le',
           什么='shen me',觉得='jue de',知道了='zhi dao le',为了='wei le')
def put(w, score, group, py=None):
    if not py:
        py = fix[w].split() if w in fix else lazy_pinyin(w,style=Style.NORMAL)
    if len(py)!=len(w) or not all(re.fullmatch('[a-z]+',s) for s in py):return
    full = ''.join(py)
    short = ''.join(x[0] for x in py) if len(py)>1 else ''
    if (w,full) not in words or score>words[w,full][0]:
        words[w,full]=(round(score),short,group)
        syllable_map[w,full]=py
for w, f in counts.items():
    if len(w)<2 or f<16:continue
    group={'nr':'name','ns':'place','nrfg':'name','nrt':'name'}.get(tags[w],'common')
    put(w, min(1390, round(log(f+1)*100)+205), group)

for line in (home/'seed.txt').read_text(encoding='utf8').splitlines():
    code,*items=line.split()
    for i,w in enumerate(items):
        if len(w)==1:
            # Keep alternative readings available, below principal readings.
            primary = lazy_pinyin(w)[0] == code
            freq = round(log(counts.get(w,0)+1)*93)+120 if primary else 315
            floor = 1370 - i*91 if i<8 else 200
            put(w,max(freq,floor),'character',[code])
        else:
            put(w,1440-i*25,'daily')

groups = {
    'network': """微信 朋友圈 小程序 公众号 视频号 微信支付 扫码 二维码 群聊 表情包 头像 链接 点赞 收藏 关注 转发 直播 主播 粉丝 评论 评论区 弹幕 置顶 热搜 热门 搜索 下载 登录 注册 账号 网友 互联网 网络 网速 网红 网站 浏览器 服务器 数据库 开源 编程 程序员 算法 人工智能 大模型 生成式 免费 软件 更新 系统 安卓 手机 平板 电脑 应用 安装包 密码 隐私 词库 自定义词库 输入法 拼音 全拼 简拼 搜狗 百度 淘宝 天猫 美团 京东 抖音 快手 微博 小红书 哔哩哔哩 知乎 支付宝 拼多多 闲鱼 网上购物 网购 外卖 快递 订单 下单 付款 红包 转账 收款 回复 已读 消息 撤回 截图 分享 朋友圈 打卡 上线 下线 在线 离线 破防 内卷 躺平 种草 拔草 摸鱼 加班 打工人 社恐 整活 绝绝子 真香 颜值 给力 无语 靠谱 牛逼 厉害 哈哈哈哈 笑死 笑死我了 太棒了 真的假的 好家伙 收到了 好嘞 好滴 赞同 没毛病 直播间 录屏 博主 冲浪 游戏 王者荣耀 和平精英 短视频 朋友圈 网盘 无线网络 蓝牙""",
    'name': """张三 李四 王五 赵六 小明 小红 小李 老王 张伟 王伟 李伟 李明 张明 王明 张华 李华 王芳 王强 王刚 王磊 李娜 李强 李雷 韩梅梅 李小明 王小明 张小明 王小红 张敏 张强 张磊 陈晨 陈伟 刘洋 刘伟 杨洋 赵敏 李白 杜甫 苏轼 王维 白居易 鲁迅 李清照 孔子 孟子 曹操 刘备 孙权 诸葛亮 司马迁 孙悟空 曹雪芹 朱自清 曾国藩 袁隆平 钟南山 周杰伦 刘德华 陈奕迅 张学友 李小龙 成龙 王一博 肖战 姚明 马云 雷军 马化腾 爱因斯坦 牛顿""",
    'place': """北京 上海 广州 深圳 香港 澳门 台北 北京市 上海市 广州市 深圳市 香港特别行政区 澳门特别行政区 杭州 厦门 三亚 成都 武汉 重庆 重庆市 南京 苏州 福州 西安 西安市 西宁 哈尔滨 大连 沈阳 长春 济南 青岛 郑州 合肥 兰州 石家庄 桂林 南宁 贵阳 乌鲁木齐 宁波 温州 佛山 珠海 惠州 东莞 无锡 拉萨 昆明 长沙 南昌 天津 太原 海口 北京大学 清华大学 复旦大学 浙江大学 北京站 天安门 故宫 长城 西湖 黄山 香港岛 九龙 新界 旺角 铜锣湾 尖沙咀 湾区 大湾区 广东省 浙江省 江苏省 四川省 山东省 河北省 河南省 台湾省 中国大陆 中华人民共和国 中国香港 中国台湾 亚洲 欧洲 澳大利亚 新加坡 马来西亚 日本 韩国 纽约 伦敦 东京 巴黎""",
    'daily': """已经 应该 其实 现在 才能 不要 回家 上班 下班 抽空 忙吗 在吗 吗 了 呢 谢谢 非常感谢 不用了 不要紧 可以的 好的 好吧 好呀 好滴 好啦 好哒 方便吗 有空 没有空 你呢 我也是 是不是 行不行 能不能 可不可以 要不要 等一下 等我一下 等一会 等会儿 一会儿 明天见 明天晚上 今天下午 今天上午 明天上午 明天下午 今天晚上 下个星期 周末愉快 早上好 中午好 晚上好 辛苦了 知道了 回头见 没关系 没问题 谢谢你 我爱你 我想你 我知道 我想 我们 你们 他们 今天 明天 昨天 天气 天气预报 很好 不错 真好 太好了 一起 一会 吃饭 吃饭了吗 吃饭了 吃什么 吃早餐 吃午饭 吃晚饭 晚饭 午饭 早饭 喝水 喝茶 咖啡 奶茶 一杯 一点 一下 有点 找你 看看 联系一下 马上到 路上 过来 楼下 楼上 开会 工作 学习 中文 汉语 汉字 老师 学生 同学 朋友 中国人 是的 真的 刚刚 知道 喜欢 希望 需要 准备 记得 记住 想要 想去 回去 休息 睡觉 运动 打电话 打游戏 看电影 看电视 去哪里 在哪里 什么 时候 什么时候 怎么办 怎么样 为什么 多少钱 怎么了 没事 没有关系 好久不见 生日快乐 新年快乐 恭喜发财 生日 健康 身体健康 万事如意 一路平安 中秋节 春节 国庆节 元旦 今天的 明天的 我的 你的 他的 我是 这是 这个 那个 这里 那里 家里 学校 公司 去公司 去学校 去上班 去吃饭 上课 下课 买东西 多少钱 电影 火锅 苹果 香蕉 水果 面包 音乐 快乐 高兴 认识 很高兴 认识你 见到你 祝你 你好吗 你叫什么名字""",
}
for group, text in groups.items():
    for w in text.split():
        if len(w)>1: put(w,1460 if group!='name' else 1410,group)
# Resolve high-collision spelling and initials with curated head terms.
for score, line in [
    (1480,'工作 电脑 拼音 朋友 上海 天气 大家好 我爱你 中国人 手机 今天天气 禁享输入法 微信 北京 早上好 谢谢 你们 搜索 输入法 早安 感谢 加油 开心 可以 明天 现在 世界 再见 晚安 语言 什么'),
    (1500,'中国 你好 我们 今天 中文 谢谢你 谢谢 早上好 我爱你 微信 输入法 北京 上海 朋友 世界 再见 你好世界'),
    (1520,'你好 中国 我爱你 中国人 北京 微信 早上好 中文 输入法'),
]:
    for w in line.split(): put(w,score,{'北京':'place','上海':'place','微信':'network'}.get(w,'daily'))
for code,chars in (x.split(':') for x in """wo:我 ni:你 pin:拼品频聘贫 ci:词次此辞 ku:库苦哭酷 fa:发法罚 zhi:只知之直至指值制志支纸致质职治止置智 zuo:做作坐左昨座 du:读度都独毒堵 ta:他她它 hao:好号 ma:吗妈马 de:的得地 le:了乐 hen:很 shuo:说 zai:在再 qi:起期七气 yao:要药 tian:天 qu:去取 xiang:想向像相 chi:吃 he:和喝何 xian:先现线县 an:安按 wan:晚玩万完 dian:点电店 jian:见间件 zhong:中种重 guo:国过果 hui:会回 yu:与于语雨鱼 ai:爱哎 gan:干感敢 en:嗯恩 a:啊阿 xie:写谢些 xue:学雪 zhe:这着者 you:有又友由右游油 dou:都豆斗 na:那哪拿 mei:没美每 bei:被北备杯 ben:本笨 shang:上商 xi:西系洗喜 bu:不部步补 ba:吧把八爸 jia:家加价假 ji:几机及记级计 ren:人认任忍 wen:问文闻温 yi:一以已意亿 xin:新心信 shui:水谁睡 shi:是时事十使市式试 xiao:小笑消校效 nv:女 lv:绿旅律率吕 yue:月越约乐阅 shen:什身深神 ke:可课科客克 neng:能 lai:来 ge:个哥歌各 ming:明名命 jin:今进近金尽紧 qing:请情清轻青庆晴 ye:也夜业页""".split()):
    for i,c in enumerate(chars):
        if (c,code) in words: words[c,code]=(1490-85*i,'','character')

# Conversation weights supplement the news-heavy unigram corpus. Keep readings
# for both senses of polyphonic words rather than replacing alternate entries.
for w in """我的 你的 他的 她的 这个 那个 我们 你们 他们 大家 各位 现在 正在 今天 昨天 明天 好的 谢谢
不客气 不好意思 辛苦啦 没事 可以的 不用 好吧 好呀 还行 还好 不错 行啊 行吧 可以 没问题 收到 明白
知道了 再见 晚安 早安 早上好 下午好 晚上好 明天见 新年快乐 生日快乐 在吗 朋友 家人 家里 怎么 什么
为什么 什么时候 哪里 多少 怎么样 怎么办 真的 是的 不是 一起 一下 一会儿 下次 最近 注意 照顾 安全""".split():
    put(w,1495,'daily')
for w in """还没 还在 还可以 还想 还得 还需要 还好吧 好像 你说 他说 她说 我觉得 我想要 我知道了
你在哪 你在哪里 干嘛 干什么 等会儿 等一等 等我一下 收到了 明白了 知道啦 回头聊 好久不见 能不能 见面
没有问题 谢谢大家 喜欢你 工作中 忙什么 方便吗 不方便 一路顺风 慢慢来 有时间 到家告诉我 重新 重复 长得
长时间 了解一下 对不对 好了吗 早点睡 你好呀 你好啊 你好吗 我的朋友 我们一起 我们的 你们的 他们的""".split():
    put(w,1450,'daily')
for word, alternatives in {'长大':['zhang da','chang da'], '音乐':['yin yue'], '便宜':['pian yi','bian yi'],
                           '银行':['yin hang'], '行长':['hang zhang'], '重新':['chong xin'],
                           '还钱':['huan qian'], '重要':['zhong yao'], '重庆':['chong qing']}.items():
    for reading in alternatives:
        put(word,1440,'common',reading.split())

if __name__ == '__main__' and '--modes' in __import__('sys').argv:
    from modes import build
    build(home, assets, words, syllable_map, counts)
    raise SystemExit

# Flat breadth-first trie. Children of a node are contiguous; a sentinel
# supplies exclusive end offsets. IDs are stable across dictionary rebuilds.
nodes=[{}]
buckets=defaultdict(list)
completions=defaultdict(list)
entries=bytearray()
offsets=[]
ids=set()
for (w,full),(score,short,group) in sorted(words.items()):
    ident=int.from_bytes(sha256((full+':'+w).encode()).digest()[:8],'big')>>1
    assert ident and ident not in ids
    ids.add(ident)
    idx=len(offsets)+1
    offsets.append(len(entries))
    data=w.encode()
    # Upper bits indicate semantic classes used to resolve homophones at a boundary.
    flags = 0
    if (group == 'place' or tags.get(w)=='ns') and len(w)>1: flags |= 0x4000
    if w in ('喝','想喝','要喝','喜欢喝'): flags |= 0x2000
    if w in ('买','卖','看','读','想买','想看'): flags |= 0x1000
    entries.extend(pack('>QHB',ident,score|flags,len(data))+data)
    for key,post in [(full,idx),(short,-idx)]:
        if not key or (key==full and post<0): continue
        node=0
        for depth,ch in enumerate(key,1):
            if ch not in nodes[node]:
                nodes[node][ch]=len(nodes)
                nodes.append({})
            node=nodes[node][ch]
            if post>0 and depth<len(full):
                # Only proper prefixes of FULL spellings enter this posting list.
                # Do not let a very long phrase crowd out the next likely word.
                rank=score+round(9*log(1+counts.get(w,0)))-17*(len(full)-depth)-65*max(0,len(w)-2)
                completions[node].append((max(1,rank),idx))
        buckets[node].append(post)
queue=[(0,0)]
tree=bytearray()
posts=bytearray()
for symbol,node in queue:
    tree.extend(pack('>II',len(queue)<<8|symbol,len(posts)//4))
    queue.extend((ord(ch),child) for ch,child in sorted(nodes[node].items()))
    for post in buckets.get(node,[]):posts.extend(pack('>i',post))
    # bit 30 marks prefix rows, 12 bits carry rank, 18 bits carry word number.
    for rank,idx in sorted(completions.get(node,()),reverse=True)[:48]:
        assert idx < (1<<18) and rank<4096
        posts.extend(pack('>I',(1<<30)|(rank<<18)|idx))
tree.extend(pack('>II',len(queue)<<8,len(posts)//4))
with (assets/'lexicon.bin').open('wb') as f:
    f.write(pack('>4sIII',b'NSK3',len(nodes),len(posts)//4,len(offsets)))
    f.write(tree)
    f.write(posts)
    for v in offsets:f.write(pack('>I',v))
    f.write(entries)
with (assets/'readings.txt').open('w',encoding='utf8',newline='\n') as f:
    for cp in range(0x4e00,0xa000):
        c=chr(cp)
        rs=[s for s in pinyin(c,style=Style.NORMAL,heteronym=True)[0] if re.fullmatch('[a-z]+',s)]
        if rs:f.write(c+' '+' '.join(rs)+'\n')
print('prefix nodes',len(completions),'prefix hits',sum(min(48,len(v)) for v in completions.values()))
print('entries',len(words),'unique',len({w for w,py in words}),'nodes',len(nodes),'postings',len(posts)//4)
print(Counter(v[2] for v in words.values()))
print('single',len({w for w,py in words if len(w)==1}))
