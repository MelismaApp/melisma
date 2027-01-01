#!/usr/bin/env python3
"""Builds app/src/main/resources/pinyin/words.txt from words.txt beside this file.

The app looks words up where they lie in the file, so everything that would otherwise be done to the
table as it is read is done here: it leaves out the words that would steal a particle, adds the ones
that protect the rest, keys all of them folded to Simplified as lines are looked up, and sorts them by
UTF-16 unit, which SortedRows needs.

    python3 tools/pinyin/build_words.py

With --check it writes nothing, and fails when the file is not what it would write.
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RESOURCES = ROOT / "app/src/main/resources"

# The particle reading of each character a lyric almost always means as one.
PARTICLES = {"的": "de", "了": "le", "着": "zhe"}

# Two-character words that read one of PARTICLES otherwise at an edge, and are common enough to be
# meant when they appear. The rest are dropped: longest match takes the first word it finds, so 的真
# dí zhēn, "genuine", read 愛你的真心 as dí zhēn xīn, 着手 made 牽著手 zhuó shǒu, and 明了 made 說明了
# míng liǎo.
KEPT = set(
    "的确 的士 的哥 目的 了解 了断 不了 未了 执着 着急 着迷 着凉 着火 着魔 着慌 睡着 不着".split()
)

# Words ICU already reads right, listed so the ones kept above cannot take a character from them:
# 为了解决 is not wèi liǎo jiě, and 盲目的爱 is not máng mù dì.
ADDED = {
    "为了": "wèi le", "除了": "chú le",
    "盲目": "máng mù", "醒目": "xǐng mù", "注目": "zhù mù", "夺目": "duó mù",
    "瞩目": "zhǔ mù", "耀目": "yào mù", "炫目": "xuàn mù", "悦目": "yuè mù",
    "节目": "jié mù", "项目": "xiàng mù", "题目": "tí mù", "面目": "miàn mù",
    "乾坤": "qián kūn", "乾隆": "qián lóng", "瞭望": "liào wàng",
}

# Rare words that take their characters from common ones, which is worse than not having them: 为什 from
# 为什么, 都会 (a metropolis) from 我都会, 乐地 from 快乐地. Found by comparing with the pinyin of 201 songs.
DROPPED = set(
    "为什 没什 说什 做什 可什 生什 说什么 做什么 可什么 不差什么 都会 天都 下都 大都 两都 有似 "
    "也曾 何曾 几曾 可曾 多曾 惯曾 无曾 曾伤 曾加 曾思 曾折 曾挠 曾逝 曾累 曾空 "
    "悄地 易地 完地 身地 乐地 冷地 热地 远地 意地 散地 紧地 厚地 动地 显地 性地 情地 心地 光地 密地 美地".split()
)

# Words the dictionary reads another way than they are sung, or that need to be whole.
CORRECTED = {
    "落下": "luò xià", "不落": "bú luò", "落了": "luò le", "出落": "chū luò", "猛地落下": "měng de luò xià",
    "砰地落下": "pēng de luò xià", "重重地落下": "zhòng zhòng de luò xià", "这些": "zhè xiē", "这些个": "zhè xiē gè",
    "彷佛": "fǎng fú", "犹疑": "yóu yí", "人行道": "rén xíng dào", "之地": "zhī dì", "匮乏": "kuì fá", "厘清": "lí qīng",
    "好长": "hǎo cháng", "很长": "hěn cháng", "越长越大": "yuè zhǎng yuè dà", "心地善良": "xīn dì shàn liáng",
    "惊天动地": "jīng tiān dòng dì",
}


def rows(path):
    return [line.split("\t") for line in path.read_text(encoding="utf-8").splitlines() if "\t" in line]


def steals_particle(word, reading):
    syllables = reading.split(" ")
    if len(word) != 2 or word in KEPT or len(syllables) != 2:
        return False
    return any(PARTICLES.get(word[i], syllables[i]) != syllables[i] for i in (0, 1))


def main():
    simplified = dict(rows(RESOURCES / "hokkien/fold.txt"))

    def fold(word):
        return "".join(simplified.get(char, char) for char in word)

    words = {word: reading for word, reading in rows(Path(__file__).with_name("words.txt")) if not steals_particle(word, reading)}
    # 纔 is 才 once folded, and read shān in old words: 纔可 had 我才可以 as shān.
    words = {word: reading for word, reading in words.items() if "纔" not in word and fold(word) not in DROPPED}
    # 么 is me in all of them but 幺么, whatever the dictionary has.
    words = {word: reading if "幺" in word else " ".join("me" if s == "mǒ" else s for s in reading.split(" ")) for word, reading in words.items()}
    words.update(ADDED)
    words.update(CORRECTED)
    # A line is folded before it is looked up: 名著 is 名着 by then. The word already in Simplified keeps its place.
    table = {word: reading for word, reading in words.items() if fold(word) == word}
    for word, reading in words.items():
        table.setdefault(fold(word), reading)
    out = sorted(table.items(), key=lambda row: row[0].encode("utf-16-be"))
    text = "".join(f"{word}\t{reading}\n" for word, reading in out)
    target = RESOURCES / "pinyin/words.txt"
    if "--check" in sys.argv:
        sys.exit(0 if target.read_bytes() == text.encode("utf-8") else "run tools/pinyin/build_words.py")
    target.write_bytes(text.encode("utf-8"))
    print(f"{len(out)} words, the longest {max(len(word) for word in table)}")


if __name__ == "__main__":
    main()
