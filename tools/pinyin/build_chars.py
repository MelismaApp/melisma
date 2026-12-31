#!/usr/bin/env python3
"""
Builds app/src/main/resources/pinyin/chars.txt: every Han character's reading by itself, as ICU's
Han-Latin has it, so that a television need not spend seconds loading ICU's rules for it.

    python3 tools/pinyin/build_chars.py DUMP app/src/main/resources/pinyin/chars.txt

DUMP is a line for each character ICU changes, the character, a tab and its reading: what
android.icu.text.Transliterator.getInstance("Han-Latin") says of each of U+2E80 to U+2FDF, U+3400 to U+9FFF and U+F900
to U+FAFF, one at a time. The one here is Android 14's. ICU's data is Unicode's, under the Unicode
License v3; see NOTICE.md.

The output has a row for each reading, a tab, and the characters read so.
"""
import sys
from collections import defaultdict

rows = defaultdict(list)
with open(sys.argv[1], encoding="utf-8") as f:
    for line in f:
        char, reading = line.rstrip("\n").split("\t")
        rows[reading].append(char)
with open(sys.argv[2], "w", encoding="utf-8") as f:
    for reading in sorted(rows):
        f.write(f"{reading}\t{''.join(rows[reading])}\n")
