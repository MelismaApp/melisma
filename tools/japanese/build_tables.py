#!/usr/bin/env python3
"""
Builds the Japanese tables in app/src/main/resources/japanese/: what Kuromoji's dictionary (IPADIC)
does not know, or reads as something no dictionary has.

    python3 tools/japanese/build_tables.py forms --jmdict JMdict_e.gz --kanjidic kanjidic2.xml.gz --work DIR
    # then have the app's own analyser read DIR/forms.txt: see Gaps.kt.txt, beside this script
    python3 tools/japanese/build_tables.py tables --jmdict JMdict_e.gz --kanjidic kanjidic2.xml.gz \
        --opencc JPVariants.txt --work DIR --out app/src/main/resources/japanese

JMdict and KANJIDIC2 are the Electronic Dictionary Research and Development Group's, CC BY-SA 4.0:
http://ftp.edrdg.org/pub/Nihongo/JMdict_e.gz, http://www.edrdg.org/kanjidic/kanjidic2.xml.gz

Outputs:
- missing.txt   — word, tab, reading in hiragana: words with a kanji the analyser leaves as it is.
- corrected.txt — the same, for common words it reads, but as nothing JMdict lists for them.
- compounds.txt — words the analyser takes for two, in order: verbs (降り止む) and nouns with a part of one
                  character (花明かり), which are written as one in romaji.
- kanji.txt     — kanji, tab, its on readings, tab, its kun readings with a dot where the okurigana
                  begin; only those the analyser has no entry for by themselves.
- chinese.txt   — characters in everyday use in Chinese, Traditional or Simplified, that are in no
                  JMdict word and no Japanese character set, and are not an older form of one that is:
                  one of them says a line is not Japanese. OpenCC's JPVariants.txt (Apache-2.0),
                  https://github.com/BYVoid/OpenCC, lists the older forms.
"""
import argparse
import gzip
import os
import re
from collections import OrderedDict

KANJI = re.compile("[㐀-䶿一-鿿々]")
COMMON = {"news1", "ichi1", "spec1", "spec2", "gai1"}
LONGEST = 10

# In a song these are more often something else than the word JMdict means: 今日は is "today", 倒さない
# begins with 倒さ, 一度に ends with 度に, 十分 is ten minutes as often as enough, and the rest are first of all surnames and places.
NOT_CORRECTED = set("""今日は 今晩は この外 その外 入り込み 一期 十分 十二分 倒さ 入り 度に 沿い 越し 一分 一手 小人 酒店 中中 上田 新田 本山 本木 桑田 牧野 米倉 高山 高峰
中原 難波 沼沢 清澄 青梅 中越 対中 金石 内海 日本紙 三省""".split())

# Words with more than one reading in JMdict, where the analyser has one that songs do not use, or not first.
SUNG = {
    "日本": "にほん", "日本人": "にほんじん", "貴女": "あなた", "歪む": "ゆがむ", "好き好き": "すきすき", "一人": "ひとり", "二人": "ふたり",
    "大勢": "おおぜい", "火傷": "やけど", "宝物": "たからもの", "白鳥": "はくちょう", "一昨年": "おととし", "何にも": "なんにも",
    "戯れる": "たわむれる", "剥がす": "はがす", "被る": "かぶる", "格好いい": "かっこいい", "帰す": "かえす",
    # These by comparing with the romaji of 108 songs.
    "煽る": "あおる", "弾け飛ぶ": "はじけとぶ", "身体": "からだ", "一丁前": "いっちょうまえ", "僕等": "ぼくら", "俺等": "おれら", "君等": "きみら",
    "夜風": "よかぜ", "愛おしい": "いとおしい", "気怠い": "けだるい", "染まる": "そまる", "振り解く": "ふりほどく", "見惚れる": "みとれる",
    "数多": "あまた", "叩く": "たたく", "一手": "いって", "端ない": "はしたない", "失くす": "なくす", "超える": "こえる", "参る": "まいる",
    "一目惚れ": "ひとめぼれ", "許す": "ゆるす", "目醒める": "めざめる", "過ぎる": "すぎる", "鱈腹": "たらふく", "万歳": "ばんざい",
    "雨模様": "あまもよう", "弾き語り": "ひきがたり", "慈悲深い": "じひぶかい", "抱き寄せる": "だきよせる", "四の五の": "しのごの",
    "何時も": "いつも", "何時か": "いつか", "何時までも": "いつまでも", "何時だって": "いつだって",
}

# Words JMdict does not have as they are written here, and words the analyser reads only by themselves, not in a line.
ADDED = {
    "1人": "ひとり", "2人": "ふたり", "１人": "ひとり", "２人": "ふたり", "銀花": "ぎんか", "流るる": "ながるる", "たばしる": "たばしる",
    "たまに": "たまに", "いつだって": "いつだって", "まくらぎ": "まくらぎ", "くわばら": "くわばら",
    "出逢う": "であう", "置いてけぼり": "おいてけぼり", "気付ける": "きづける", "茜空": "あかねぞら", "弾き語る": "ひきがたる", "目と目": "めとめ", "抱かれ": "だかれ",
    "弾けて": "はじけて", "夜が明け": "よがあけ", "楽して": "らくして", "冴ゆる": "さゆる",
}


def hiragana(text):
    return "".join(chr(ord(c) - 0x60) if "ァ" <= c <= "ヶ" else c for c in text)


def jmdict(path):
    """Each written form: its readings in order, and how usual it is (0 common, 1 listed, 2 rare)."""
    forms = OrderedDict()
    data = gzip.open(path, "rt", encoding="utf-8").read()
    for entry in re.findall(r"<entry>.*?</entry>", data, re.S):
        readings = []
        for block in re.findall(r"<r_ele>.*?</r_ele>", entry, re.S):
            if "<re_nokanji/>" in block or re.search(r"&(ok|ik|sk|rk);", block):
                continue
            readings.append((re.search(r"<reb>(.*?)</reb>", block).group(1), set(re.findall(r"<re_restr>(.*?)</re_restr>", block))))
        for block in re.findall(r"<k_ele>.*?</k_ele>", entry, re.S):
            word = re.search(r"<keb>(.*?)</keb>", block).group(1)
            if len(word) > LONGEST or not KANJI.search(word):
                continue
            mine = [hiragana(r) for r, only in readings if not only or word in only]
            mine = [r for r in mine if re.fullmatch("[ぁ-ゖー]+", r)]
            if not mine:
                continue
            rank = 2 if re.search(r"&(oK|rK|sK|iK|io);", block) else 0 if COMMON & set(re.findall(r"<ke_pri>(.*?)</ke_pri>", block)) else 1
            forms.setdefault(word, []).append((rank, mine))
    return {w: (min(r for r, _ in all_), [x for _, m in sorted(all_, key=lambda a: a[0]) for x in m]) for w, all_ in forms.items()}


def kanjidic(path):
    out = OrderedDict()
    data = gzip.open(path, "rt", encoding="utf-8").read()
    for block in re.findall(r"<character>.*?</character>", data, re.S):
        char = re.search(r"<literal>(.*?)</literal>", block).group(1)
        on = [hiragana(r) for r in re.findall(r'r_type="ja_on">(.*?)</reading>', block)]
        kun = re.findall(r'r_type="ja_kun">(.*?)</reading>', block)
        # Forms used only as a prefix or a suffix carry a hyphen.
        kun = [k for k in kun if "-" not in k] or [k.strip("-") for k in kun]
        if len(char) == 1 and (on or kun):
            out[char] = (list(OrderedDict.fromkeys(on)), list(OrderedDict.fromkeys(kun)))
    return out


def everyday(encoding, rows, cells):
    out = set()
    for row in rows:
        for cell in cells:
            try:
                char = bytes([row, cell]).decode(encoding)
            except UnicodeDecodeError:
                continue
            if len(char) == 1 and "一" <= char <= "鿿":
                out.add(char)
    return out


def japanese_variants(kanjidic_path, opencc):
    """Other forms of characters Japanese writes, which it writes too: 黑 for 黒, 說 for 説."""
    out = set()
    data = gzip.open(kanjidic_path, "rt", encoding="utf-8").read()
    for block in re.findall(r"<character>.*?</character>", data, re.S):
        if re.search(r'var_type="jis2(08|12|13)"', block):
            out.add(re.search(r"<literal>(.*?)</literal>", block).group(1))
    with open(opencc, encoding="utf-8") as f:
        for line in f:
            if "\t" in line and not line.startswith("#"):
                out.update(c for part in line.split() for c in part)
    return out


def chinese_only(words, variants):
    chinese = everyday("big5", range(0xA4, 0xC7), [*range(0x40, 0x7F), *range(0xA1, 0xFF)])
    chinese |= everyday("gb2312", range(0xB0, 0xD8), range(0xA1, 0xFF))
    chinese -= everyday("shift_jis", [*range(0x88, 0xA0), *range(0xE0, 0xEB)], range(0x40, 0xFD))
    return sorted(chinese - {c for w in words for c in w} - variants)


def sounds(reading):
    """Long vowels, however they are written, and the particles' spellings, made one."""
    row = {}
    for vowel, kana in {"あ": "あかさたなはまやらわがざだばぱゃぁ", "い": "いきしちにひみりぎじぢびぴぃ", "う": "うくすつぬふむゆるぐずづぶぷゅぅ",
                        "え": "えけせてねへめれげぜでべぺぇ", "お": "おこそとのほもよろをごぞどぼぽょぉ"}.items():
        row.update((k, vowel) for k in kana)
    out = []
    # は may be the particle, said わ.
    for c in hiragana(reading).replace("づ", "ず").replace("ぢ", "じ").replace("は", "わ"):
        if c == "ー" and out:
            c = row.get(out[-1], c)
        elif out and c == "う" and row.get(out[-1]) == "お":
            c = "お"
        elif out and c == "い" and row.get(out[-1]) == "え":
            c = "え"
        out.append(c)
    return "".join(out)


def compounds(path, words):
    """From split.txt: a form, then each of the two words the analyser has for it with what it says they are."""
    out, misread = [], []
    for line in open(path, encoding="utf-8"):
        word, first, second = line.rstrip("\n").split("\t")
        (a, part, _, form, said), (b, part2, kind, _, said2) = (x.rsplit(",", 4) for x in (first, second))
        rank, readings = words.get(word, (9, []))
        if not readings or "*" in (said, said2):
            continue
        # 響き渡る: a stem is a noun as well.
        stem = part == "動詞" and form == "連用形" or part == "名詞" and len(a) > 1 and "ぁ" <= a[-1] <= "ゖ"
        verbs = stem and part2 == "動詞" and kind == "自立"
        nouns = part == part2 == "名詞" and kind not in ("接尾", "非自立", "数") and a != "何" and 1 in (len(a), len(b))
        right = sounds(said + said2) in {sounds(r) for r in readings}
        if right and (verbs or nouns):
            out.append(word)
        elif verbs and rank < 2:
            misread.append((word, readings[0]))
    return sorted(out, key=lambda word: word.encode("utf-16-be")), misread


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("step", choices=["forms", "tables"])
    parser.add_argument("--jmdict", required=True)
    parser.add_argument("--kanjidic", required=True)
    parser.add_argument("--work", required=True)
    parser.add_argument("--opencc", help="OpenCC's JPVariants.txt, for tables")
    parser.add_argument("--out")
    args = parser.parse_args()

    words, kanji = jmdict(args.jmdict), kanjidic(args.kanjidic)
    if args.step == "forms":
        with open(os.path.join(args.work, "forms.txt"), "w", encoding="utf-8") as f:
            f.write("\n".join(list(words) + list(kanji)) + "\n")
        print(len(words), "words,", len(kanji), "kanji")
        return

    # Each form, tab, what the analyser reads it as in kana, a "?" where it left a kanji alone.
    read = dict(line.rstrip("\n").split("\t") for line in open(os.path.join(args.work, "read.txt"), encoding="utf-8"))
    missing, corrected = [], [f"{word}\t{reading}" for word, reading in ADDED.items()]
    for word, (rank, readings) in sorted(words.items()):
        got = read.get(word) if word not in ADDED else None
        if got is None:
            continue
        if "?" in got:
            missing.append(f"{word}\t{readings[0]}")
        elif word in SUNG:
            corrected.append(f"{word}\t{SUNG[word]}")
        elif word in NOT_CORRECTED or re.match("[０-９]", word):
            continue
        elif "は" in word:
            continue  # its は is the particle, which a reading in kana does not say
        elif rank == 0 and len(word) > 1 and sounds(got) not in {sounds(r) for r in readings}:
            corrected.append(f"{word}\t{readings[0]}")
    together, misread = compounds(os.path.join(args.work, "split.txt"), words)
    known = {row.split("\t")[0] for row in corrected}
    corrected += [f"{word}\t{reading}" for word, reading in misread if word not in known]
    alone = [f"{c}\t{' '.join(on)}\t{' '.join(kun)}" for c, (on, kun) in sorted(kanji.items()) if "?" in read.get(c, "")]

    os.makedirs(args.out, exist_ok=True)
    with open(os.path.join(args.out, "chinese.txt"), "w", encoding="utf-8") as f:
        f.write("".join(chinese_only(words, japanese_variants(args.kanjidic, args.opencc))) + "\n")
    for name, lines in (("missing.txt", missing), ("corrected.txt", sorted(corrected)), ("kanji.txt", alone), ("compounds.txt", together)):
        with open(os.path.join(args.out, name), "w", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")
        print(name, len(lines))


if __name__ == "__main__":
    main()
