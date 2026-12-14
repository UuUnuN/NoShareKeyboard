"""Build local suggestions for the last explicitly selected word only."""
from pathlib import Path
from collections import defaultdict
from importlib.util import find_spec
from modes import write
import re
rows=defaultdict(list)
for line in Path(find_spec('jieba').origin).with_name('dict.txt').read_text(encoding='utf8').splitlines():
    text,freq,_=line.split()
    if not re.fullmatch('[一-鿿]{2,7}',text) or int(freq)<20:continue
    for i in range(1,min(4,len(text))):
        rows[text[:i]].append((int(freq),text[i:]))
for row in """今天 晚上 下午 早上 天气
明天 见 早上 晚上 一起
我 想 是 觉得 知道 也是 在
你 好 呢 在吗 觉得 知道
你好 呀 啊 吗 朋友
谢谢 你 大家 啦 ！ 您
好的 谢谢 没问题 知道了
好 的 吧 了 啊 呀
现在 在 可以 还有 几点
我们 一起 去 可以 在 先
晚上 好 见 吃什么
生日 快乐
新年 快乐
北京 市 大学 时间 天安门
中国 人 银行 移动 人民
没有 问题 关系 了
怎么 了 办 样
麻烦 你 了 一下
知道 了 啦 吗
已经 到了 收到 完成
马上 到 回来 出发
收到 了 谢谢
辛苦 了 啦""".splitlines():
    k,*values=row.split()
    rows[k].extend((10000000-i,w) for i,w in enumerate(values))
write(Path(__file__).resolve().parents[1]/'app/src/main/assets/next.idx',rows)
