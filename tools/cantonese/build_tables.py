#!/usr/bin/env python3
"""
Builds the Cantonese tables in app/src/main/resources/cantonese/.

    python3 tools/cantonese/build_tables.py \
        --rime path/to/rime-cantonese \
        --unihan path/to/Unihan_Readings.txt \
        --fold app/src/main/resources/hokkien/fold.txt \
        --out app/src/main/resources/cantonese

Sources (docs/ROMANIZATION.md has the reasoning):

- rime-cantonese 2023.06.15, by the Cantonese Computational Linguistics Infrastructure Development Workgroup
  (CanCLID), https://github.com/rime/rime-cantonese, CC BY 4.0: `jyut6ping3.chars.dict.yaml` and
  `jyut6ping3.words.dict.yaml`. Not `jyut6ping3.maps.dict.yaml`, which is ODbL, and not the phrase
  list, which carries no readings.
- Unicode's Unihan database, `kCantonese`, Unicode License v3: the most customary reading of a
  character, to choose between readings rime weighs equally and for characters rime lacks.

- fold.txt, the Traditional-to-Simplified table the Hokkien script builds from OpenCC. rime writes
  爲, 裏 and 羣 where a lyric may write 為, 裡 and 群, or 为, 里 and 群; folded, they are one word.

Outputs, both Jyutping:
- chars.txt — character, tab, its default syllable.
- words.txt — word folded to Simplified, then a tab and its reading where that differs from the
  characters' defaults; one syllable per character, always. A word the defaults already read
  correctly is listed bare: it is still needed to say where a word ends, so a neighbour cannot take
  one of its characters. Bare only when every way of writing the word reads the same by default.
"""
import argparse
import os
import re
from collections import Counter, defaultdict

SYLLABLE = re.compile(r"^[a-z]+[1-6]$")

# Characters a lyric nearly always means one way, where the dictionaries weigh the readings equally
# or lead with another: 著 the particle rather than 著名, 會 "will" rather than a meeting, 為 "for"
# rather than "to be", 嗎 the question rather than 嗎啡. And three that Simplified text merges: 里 is
# nearly always 裡, 几 is 幾 and 舍 is 捨. Applied to every way of writing the character. A listed
# word keeps its own reading, since it then differs from the default and is written out: 機會 stays
# gei1 wui6, 公里 gung1 lei5.
LYRIC_READINGS = {
    "著": "zoek6", "會": "wui5", "為": "wai6", "嗎": "maa3",
    "里": "leoi5", "几": "gei2", "舍": "se2",
    # As 86 songs on Apple Music are read: the written 聽 rather than the spoken teng1, and the 彷 of 彷彿.
    "聽": "ting1", "彷": "fong2",
}

# The 里 that is a distance or a neighbourhood, which rime does not list and the default above would
# now read as 裡.
EXTRA_WORDS = {
    "千里": "cin1 lei5", "萬里": "maan6 lei5", "百里": "baak3 lei5", "十里": "sap6 lei5",
    "故里": "gu3 lei5", "鄰里": "leon4 lei5", "鄉里": "hoeng1 lei5", "里程": "lei5 cing4",
    # Sung more often than they are written, and not in rime, which leaves 重 heavy rather than again.
    "重遇": "cung4 jyu6", "重燃": "cung4 jin4", "重遊": "cung4 jau4", "雋永": "syun5 wing5", "偕老": "gaai1 lou5",
    "變淡": "bin3 taam5", "心淡": "sam1 taam5", "彷似": "fong2 ci5",
}

# Words rime gives another way, or several: 輕輕 as it is written, and 好聽 as it is spoken, unlike 聽 alone.
SUNG = {
    "輕輕": "hing1 hing1", "轻轻": "hing1 hing1",
    "好聽": "hou2 teng1", "難聽": "naan4 teng1", "聽歌": "teng1 go1",
}


def is_han(char):
    code = ord(char)
    return (
        0x4E00 <= code <= 0x9FFF
        or 0x3400 <= code <= 0x4DBF
        or 0xF900 <= code <= 0xFAFF
        or 0x20000 <= code <= 0x323AF
    )


def entries(path):
    """Rows of a rime dictionary, after the YAML header."""
    started = False
    with open(path, encoding="utf-8") as handle:
        for raw in handle:
            line = raw.rstrip("\n")
            if not started:
                started = line == "..."
                continue
            if not line or line.startswith("#"):
                continue
            yield line.split("\t")


def load_chars(path):
    """character -> {reading: weight}; a row with no weight is the reading in ordinary use."""
    out = defaultdict(dict)
    for row in entries(path):
        if len(row) < 2 or len(row[0]) != 1 or not SYLLABLE.match(row[1]):
            continue
        weight = 100.0
        if len(row) > 2 and row[2].endswith("%"):
            weight = float(row[2][:-1])
        out[row[0]][row[1]] = max(weight, out[row[0]].get(row[1], 0.0))
    return out


def load_words(path):
    """word -> its readings, each a list with one syllable per character."""
    out = defaultdict(list)
    for row in entries(path):
        if len(row) < 2:
            continue
        word, syllables = row[0], row[1].split(" ")
        # Longer than this is a proverb or a line of verse, and reads the same word by word.
        if not 2 <= len(word) <= 8 or not all(is_han(c) for c in word):
            continue
        if len(syllables) != len(word) or not all(SYLLABLE.match(s) for s in syllables):
            continue
        if syllables not in out[word]:
            out[word].append(syllables)
    return out


def load_unihan(path):
    """character -> the first kCantonese reading, which Unihan gives as the customary one."""
    out = {}
    with open(path, encoding="utf-8") as handle:
        for line in handle:
            if "\tkCantonese\t" not in line:
                continue
            code, _, value = line.rstrip("\n").split("\t")
            reading = value.split(" ")[0]
            if SYLLABLE.match(reading):
                out[chr(int(code[2:], 16))] = reading
    return out


def load_fold(path):
    out = {}
    with open(path, encoding="utf-8") as handle:
        for line in handle:
            line = line.rstrip("\n")
            if len(line) == 3 and line[1] == "\t":
                out[line[0]] = line[2]
    return out


def defaults(chars, words, unihan, fold):
    usage = defaultdict(Counter)
    for word, readings in words.items():
        for syllables in readings:
            for char, syllable in zip(word, syllables):
                usage[char][syllable] += 1

    out = {}
    for char, readings in chars.items():
        best = max(readings.values())
        top = [reading for reading, weight in readings.items() if weight == best]
        if len(top) == 1:
            out[char] = top[0]
        elif unihan.get(char) in top:
            out[char] = unihan[char]
        else:
            out[char] = max(top, key=lambda reading: (usage[char][reading], -top.index(reading)))
    for char, reading in unihan.items():
        out.setdefault(char, reading)
    for char, reading in LYRIC_READINGS.items():
        target = fold.get(char, char)
        for other in out:
            if other == target or fold.get(other) == target:
                out[other] = reading
    return out


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--rime", required=True)
    parser.add_argument("--unihan", required=True)
    parser.add_argument("--fold", required=True)
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    chars = load_chars(os.path.join(args.rime, "jyut6ping3.chars.dict.yaml"))
    words = load_words(os.path.join(args.rime, "jyut6ping3.words.dict.yaml"))
    for word, reading in EXTRA_WORDS.items():
        words.setdefault(word, [reading.split(" ")])
    for word, reading in SUNG.items():
        words[word] = [reading.split(" ")]
    unihan = load_unihan(args.unihan)
    fold = load_fold(args.fold)
    default = defaults(chars, words, unihan, fold)

    # Every reading the characters written like this one have by default, the character included.
    spellings = defaultdict(set)
    for char, reading in default.items():
        spellings[fold.get(char, char)].add(reading)

    os.makedirs(args.out, exist_ok=True)
    with open(os.path.join(args.out, "chars.txt"), "w", encoding="utf-8") as handle:
        # By UTF-16 unit, which is how the app looks a character up in the file.
        for char in sorted(default, key=lambda c: c.encode("utf-16-be")):
            handle.write(f"{char}\t{default[char]}\n")

    table = {}
    for word in sorted(words):
        if not all(c in default for c in word):
            continue
        plain = [default[c] for c in word]
        readings = words[word]
        # Several readings: the plain one if it is among them, else the nearest to it, which keeps
        # a colloquial tone change from winning over the reading a lyric is more often sung with.
        chosen = plain if plain in readings else min(
            readings, key=lambda r: sum(a != b for a, b in zip(r, plain))
        )
        key = "".join(fold.get(c, c) for c in word)
        bare = all(spellings[k] == {syllable} for k, syllable in zip(key, chosen))
        # Two words that fold together: the first keeps the slot, a written-out reading over a bare one.
        if key not in table or (table[key] is None and not bare):
            table[key] = None if bare else chosen

    with open(os.path.join(args.out, "words.txt"), "w", encoding="utf-8") as handle:
        for key in sorted(table):
            handle.write(key if table[key] is None else f"{key}\t{' '.join(table[key])}")
            handle.write("\n")

    written = sum(1 for reading in table.values() if reading is not None)
    print(f"{len(default)} characters, {len(table)} words, {written} with their reading written out")


if __name__ == "__main__":
    main()
