"""Build the English completion table. Use Python 3.11 with symspellpy 6.9.0."""
from collections import defaultdict
from pathlib import Path
from importlib.util import find_spec
from math import log
from struct import pack
import re

here = Path(__file__).resolve().parent
assets = here.parent / "app/src/main/assets"
source = Path(find_spec("symspellpy").origin).with_name("frequency_dictionary_en_82_765.txt")
words = {}
for line in source.read_text(encoding="utf8").splitlines():
    word, count = line.split()
    word = word.lower()
    if re.fullmatch(r"[a-z]+(?:'[a-z]+)?",word) and 2 <= len(word) <= 32:
        words[word] = max(words.get(word, 0), int(count))

# Keep the previous mobile vocabulary. Lift chat and software terms relative to
# search-engine text, without observing user input or collecting usage data.
mobile = set((here / "mobile_en.txt").read_text(encoding="utf8").split())
social = set("""hello thanks thank world welcome morning tomorrow tonight weekend wonderful
congratulations sorry okay please friend friends love goodbye happy birthday great really
android keyboard privacy english chinese pinyin mobile software computer internet
message weather awesome beautiful amazing probably definitely appreciate
meeting schedule appointment available information technology important necessary
email online offline noshare bluetooth wifi smartphone application password notification
coffee lunch dinner breakfast shopping restaurant airport university excellent""".split())
extra = set("""autocorrect emoji emojis screenshot screenshots upload download downloads
smartphones smartwatch touchpad touchscreen whatsapp telegram wechat discord tiktok
youtube github kotlin python javascript typescript chatbot chatbots coding developer developers
calculator headphones offline webpage laptop wireless earbuds streaming livestream
podcast podcasts microphone multiplayer gaming touchscreen selfie selfies playlist
unmute mute inbox emojis wallpaper browser bluetooth password passwords touchscreen
sync cloud login logout signup paypal ecommerce delivery courier takeaway contactless
you're i'm i've i'll i'd don't didn't couldn't won't haven't can't doesn't wouldn't
let's it's that's we're they're isn't shouldn't you've we'll you'll aren't wasn't""".split())
for word in mobile | social | extra:
    words.setdefault(word, 500000)
def score(w):
    return (log(1+words[w]) - 0.08*len(w) + (0.65 if w in mobile else 0)
            + (3.45 if w in social else 0) + (1.2 if w in extra else 0))
ranked = sorted(words, key=lambda w: (-score(w),w))
offsets = {}
pool = bytearray()
for w in ranked:
    offsets[w] = len(pool)
    pool.extend(w.encode('ascii') + b'\0')

# Sorted offsets double as ranks. Use precomputed best offsets for the ranges
# with >32 completions so a single keystroke has a bounded amount of work.
ordered = sorted(words)
intervals = defaultdict(list)
for i,w in enumerate(ordered):
    for k in range(1,len(w)):
        if w[k-1] == "'": break
        intervals[w[:k]].append(i)
heads = {}
for ids in intervals.values():
    if len(ids) <= 32:continue
    key = (ids[0], ids[-1]+1)
    assert len(ids)==key[1]-key[0]
    heads[key] = sorted(offsets[ordered[i]] for i in ids)[:12]
with (assets / 'english.bin').open('wb') as out:
    out.write(pack('>4sII',b'ENG1',len(ordered),len(heads)))
    for w in ordered:out.write(pack('>I', offsets[w]))
    for (start,end), values in sorted(heads.items()):
        out.write(pack('>14I',start,end,*values))
    out.write(pool)
print('Words:',len(ordered),'frequent prefix ranges:',len(heads),'bytes:',(assets/'english.bin').stat().st_size)
for prefix in ['h','he','hel','wor','key','good','tha','andr','comp','priv','eng','tom','tech','prog','algor','blu','nosh','inter','don','we','th']:
    print(prefix, [w for w in ranked if w.startswith(prefix) and w != prefix][:6])
