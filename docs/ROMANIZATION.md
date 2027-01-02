# Romanization

How the app turns a script you may not read into one you do, what it gets right, and where it
cannot win. Turned on under **Settings → Language → Romanization**; on by default.

Six writing systems are handled, and they are not equally hard.

| Script | Engine | Ambiguity |
|---|---|---|
| **Japanese** | Kuromoji, a morphological analyser, with JMdict's words for what it does not know | Solved. It reads words, so 行った is *itta* and 行く is *iku*. |
| **Chinese** | ICU `Han-Latin`, plus a word table | Not solvable by character. See below. |
| **Taiwanese Hokkien** | Word and character tables of its own | Written in the same characters as Mandarin. See [below](#taiwanese-hokkien). |
| **Cantonese** | Word and character tables of its own | The same characters again, and usually the same words. See [below](#cantonese). |
| **Korean** | Jamo plus the Revised Romanization's rules | Hangul spells its own sounds, but not one syllable at a time. See [below](#korean). |
| **Cyrillic** | ICU `Cyrillic-Latin`, respelled | None, once it is spelled the way a lyric page does. |
| **Greek** | ICU `Greek-Latin` | None. |

## The Chinese problem

A Chinese character does not have a reading. It has a reading *in a word*. ICU's `Han-Latin` gives
each character one fixed reading regardless, which is wrong often enough to matter, and the words it
breaks are ordinary:

| | ICU alone | Actually said |
|---|---|---|
| 音乐 *music* | `yīn lè` | `yīn yuè` |
| 银行 *bank* | `yín xíng` | `yín háng` |
| 了解 *to understand* | `le jiě` | `liǎo jiě` |
| 地方 *place* | `de fāng` | `dì fāng` |
| 目的 *purpose* | `mù de` | `mù dì` |
| 重复 *to repeat* | `zhòng fù` | `chóng fù` |

The reported version of this was 的, 地 and 得 — all `de` to ICU, when they can be *dí*, *dì*, *dé* or
*děi*. That is the middle of the problem rather than its edge.

### What the app does about it

`PinyinWords` began as **31,710 words**: exactly those where a per-character reading disagrees with a
word-level dictionary. It was built by taking every word containing a character that has more than
one reading anywhere in the data — 264,677 of them — running each through the real `Han-Latin`, and
keeping only the disagreements. ICU was already right about 232,967 of them, and those are not
stored, which is why the table is 295 KB in the APK rather than several megabytes.

What ICU says of each character by itself is bundled as well (`pinyin/chars.txt`), because loading ICU's
own rules took a television seconds on the first Chinese song, and because Android's versions disagree
about a few: 乾 was *qián* on one phone and *gān* on another.

Reading a line consults the table first, longest match forward, and falls back to ICU's for any stretch
no word covered — so a line is a mix of the two, and "not in the table" means "ICU was already
right". The table is in Simplified characters, so Traditional lyrics are looked up folded to
Simplified (OpenCC's character table); until they were, 音樂 came out *yīn lè*.

Longest match takes the first word it finds, which a particle cannot survive: 的真, a rare word for
"genuine", read 愛你的真心 as *dí zhēn xīn*. So two-character words that read 的, 了 or 着 as anything
but *de*, *le* and *zhe* at an edge are dropped, except the common ones — 的确, 目的, 了解, 执着, 着急
and a few more — and words such as 为了 and 盲目 are listed so those cannot take a character from
them either. A 着 or 著 that no word covers is always *zhe*: newer versions of Android read 著 alone as
the *zhù* of 著名, which made 等著 *děng zhù*.

Other rare words did the same to ordinary ones: 为什 took its characters from 为什么, 都会, a metropolis, from
我都会, and 才可 was *shān kě*, which is 纔 and not 才. `tools/pinyin/build_words.py` lists what is left out and what
is read another way. They were found by comparing each line of 201 Mandarin songs with the pinyin Apple Music has for
it. The same was done with 108 Japanese songs, and 12 Cantonese and 116 Korean ones, which had little to change. What
Apple has was a place to look and not the answer: a word was changed only where it is said that way in general.

One reading comes from the timing rather than the text: 了 held out is sung *liǎo*, not the
particle's *le*, because a held note needs a vowel to hold. In word-synced lyrics a syllable ending in
了 that lasts at least twice the song's typical syllable, and 700 ms, reads *liǎo* where it would have
read *le*. Measured on eleven word-timed songs, 了 sung in passing lasts 0.2 to 1 times the typical
syllable, and one held out 2.4 to 3.7 times. Line-synced lyrics have no timing to go on and keep *le*.

Some singers sing *liǎo* throughout, held or not, and nothing in the lyrics or the timing says so.
**This song → Sing 了 as liǎo** reads every particle 了 in that song as *liǎo*; words such as 了解
keep their own reading. Shown for songs read as Mandarin that have a 了, and kept on the phone.

The same lookup picks up the tone sandhi of 一 and 不, which are rules rather than lexical exceptions
but cannot be expressed per character either: 不要 is *bú yào*, 一起 is *yì qǐ*.

### Why this needed the line and not the syllable

Word timings arrive per syllable, and a syllable is usually one character. Romanizing each on its own
— which is what the app did — means 音 and 乐 are handed over separately and neither of them is 音乐.
So a Chinese line is now reconstructed whole, read as words, and the readings handed back to the
syllables they came from. Japanese already worked this way for the same reason.

### What is still not fixed

Segmentation is longest-match, not a parser, so a phrase that can be cut two ways can be cut the
wrong one. A word absent from the dictionary falls back to per-character readings. And a reading that
depends on meaning rather than word membership — 行 in a name, say — is beyond any table.

Which is why the characters can stay on screen: **Romanization → Show original characters** shows them
small under the reading, swept in step with it, so a reading you cannot trust is one you can check.

## Characters that only look like characters

Reported as "some characters just show up as characters, no romanization" — 見, 貝 and 一 coming out raw
in 帶你飛 by 告五人, while romanizing those same characters by hand worked.

They were not those characters. Apple Music sends them from the **Kangxi Radicals** block, which exists
so dictionaries can refer to radicals, and which renders identically to the ideographs it depicts:

```
⾒ U+2F92 KANGXI RADICAL SEE     looks like 見 U+898B
⾙ U+2F99 KANGXI RADICAL SHELL   looks like 貝 U+8C9D
⼀ U+2F00 KANGXI RADICAL ONE     looks like 一 U+4E00
```

Nine of them in that one track. Nothing that reads Chinese has a reading for a radical — ICU returns it
untouched, no dictionary word contains one — so the character was shown where its reading should be.
They were not counted as Han by the script detector either, so a line made mostly of them could fail to
register as romanizable at all.

`HanCanonical` maps them back for lookups, one character in and one character out. The length has to be
preserved because a reading is handed to its syllable by index, so full NFKC is not usable here — it
turns a single ﷺ into thirty-odd letters and would put every later reading on the wrong character. Only
single-character results are accepted.

**What gets drawn is still what the provider sent.** The two forms are visually identical, so rewriting
the lyrics would be an invisible change to text the app does not own.

## Japanese

Kuromoji's dictionary, IPADIC, is a newspaper's. It has no 檸檬, no 噓 and no 嗤う, and hands back a word
it does not have as it came, kanji and all. It also reads by the smallest pieces, so 一本 was *ichi hon*
and 中々 was *naka 々*. Three tables, built by `tools/japanese/build_tables.py`, are what it gets wrong:

- `missing.txt`: the 11,820 of JMdict's 225,771 written forms with a kanji it left alone. Looked up only
  where it leaves one, longest first, and with a verb's or an adjective's ending changed: 嗤って, 頑なに.
- `corrected.txt`: common words it reads as something JMdict does not list for them at all. Used only where
  it too sees a word begin and end, and never after another numeral: 三日 is *mikka*, 十三日 is not. Words a
  song may as well mean otherwise are left out by hand: 今日は (*konnichiwa*), and 十分, which is ten minutes
  or enough.
- `compounds.txt`: words of JMdict it takes for two, for where the spaces go.
- `kanji.txt`: KANJIDIC2's readings for each kanji it has no entry for. Kun before kana or alone, on beside
  another kanji.

`corrected.txt` also has words with two readings where it takes the one songs do not use: 一人 is *hitori*, not
*ichi nin*. Two things no table can say are in `JapaneseWords`:

- **What is beside it.** 君 is *kun* only straight after a name, and otherwise *kimi*; it had been *kun* after a
  space. 側 is *soba* after a particle or by itself, and *gawa* in こちら側. 街, 手 and 家 are *machi*, *te* and *ie*
  unless they end a longer word, and 風 is *fuu* in そんな風.
- **The old spelling.** 想ひ and 笑ふ are read as 想い and 笑う, and stay on screen as they are written.

### Long vowels

As they are spelled: 今日 is *kyou*, 先生 *sensei* and 遠い *tooi*. They were as they sound, *kyoo* and *sensee*,
which nobody else writes, and which made 王 and 大 look alike. Particles are still as they sound, は as *wa*.

### Where the spaces go

The analyser takes a verb to pieces, and a space between each had 苦しくて as *kurushiku te*. Endings are written with
their word now (`WordEndings`): て, た, ない, たい and ば, but not particles or a helping verb, so 消えてしまう is *kiete
shimau*. Compound verbs and short compound nouns, 降り止む and 花明かり, are one word where JMdict has them
(`compounds.txt`). The rules were checked against Apple Music's spaces in 43 songs, which agree with ours in 95 of
100 places; in most of the rest Apple Music does not agree with itself.

### When the source has a romanization

Apple Music and lrc.red have one for most Japanese songs, timed like the words, and it is used in place of ours: it
knows that a singer sings 宇宙 as *sora*. A correction you made still stands over it. Their Mandarin has no tones and
their Korean is spelled letter by letter, so for those two ours is used. So it is for NetEase's Japanese, which
is a kana at a time.

### Is it Japanese

Kana used to settle it, any kana, for the whole song, which is the rule Spicy Lyrics has. One の for the
look of it, or a ・ between two names, then had a Chinese song read as Japanese: 我愛你 as *waga 愛 你*. Of
1,784 Chinese songs in the sample this was measured on, that was about 35.

Now a song is Chinese when more of its lines say so than say Japanese, or when lines of nothing but kanji
are more than three times those with kana. A line then goes by itself where it can: a character Japanese
has no word with (你, 说, 这, but not 說 or 黑, older forms that Japanese writes too) says Chinese, kana says Japanese, and a line that says neither is what the song
is: 存在、不安 has 在 and 不 in it and is Japanese in a Japanese song. A Chinese line there with no such
character is read as Japanese too, which is the mistake this would rather make. ・ and ー are not kana for this, because Chinese lyrics have both.

What it does not do is divide a line: Chinese and Japanese in one line are read as whichever the line is.

## Taiwanese Hokkien

A Taiwanese song is written in the same characters as a Mandarin one and sung in a different
language: 你攏無咧看 is *lí lóng bô leh khuànn*, and 原來 is *guân-lâi* where Mandarin has *yuán lái*.
Nothing in the script says which, so the app used to give every Chinese song pinyin.

Two questions, then: is this song Hokkien, and how is each word read.

### Is it Hokkien

Decided for the whole song, as Japanese is, because most single lines could be either — and only
for a song whose own script is Chinese: one with more Hangul, kana or any other non-Latin letters
than Chinese characters is never read as Hokkien. English lines do not count against it.
`HokkienDetector` weighs every character and every pair of characters by how much more often it
appears in Hokkien text than in Mandarin — trained on the Hokkien headwords of the dictionaries below
against their Mandarin glosses — and the song's average decides. Credit lines ("作词：…") are skipped;
they are in Mandarin whatever the song is. Text is folded to Simplified first, so a song sent in
either script is weighed the same.

Built to rather miss a Hokkien song than misread a Mandarin one. A score of 0 or more is Hokkien.
Between that and −0.4, two words Mandarin does not use — 毋, 袂, 知影, 阮, 甲意 … — decide it. The
words were picked from songs by Hokkien singers and checked against Mandarin ones. On singers left
out of the picking it finds 96 of 261 songs, many of which are in Mandarin, where the fourteen words
it began with found 73; of 675 by Mandarin singers it flags six, five of them by a band that sings in
a close relative of Hokkien. Cantonese has characters of its own (嘅, 唔, 咗) and is ruled out by those.

What it cannot see is a song written almost entirely in characters both languages share. For those,
and anything else it gets wrong, **This song → Read this song as** sets Auto, Mandarin, Hokkien or
Cantonese for that one track. The choice is kept on the phone, and with the cache server's admin key it is sent to
the server as well (see [CACHE-SERVER.md](CACHE-SERVER.md#language-tags)). A language the server
reports for a track is used before the detector; a choice made on the phone is used before both.
**Language → Recognise Hokkien and Cantonese** turns the detector off, leaving only tagged songs.

### A song that is part Hokkien, part Mandarin

One line says too little to tell the two apart: plainly Hokkien lines score as low as Mandarin ones.
So the song is still decided as a whole, and lines in the other language are marked by hand:
**Correct a reading** in the ⋯ menu, then **Read as** Mandarin, Hokkien or Cantonese. A mark is on the line's words rather than its
place, so a chorus marked once is marked each time it returns, and changing source keeps it. It is
stored as a digest, never as lyrics.

### Correcting a reading

No table is right about every song: singers say 了 as *liǎo*, and 著 as whichever of three they like.
**Correct a reading** in the ⋯ menu, pick a line, then **Change a word in this line**: tap a character, or two beside each other for a
word, and choose or type how it is said. Pinyin and Tâi-lô take tone numbers as well as marks.

| How far | Changes |
| --- | --- |
| Just here | that character in that line, each time the line is sung |
| This song | every such character in the song |
| Every song | every such character anywhere |

A single character for a song or for every song changes only where the app would have said it the way
it was: 了 as *liǎo* rather than *le* leaves 了解 alone. The narrowest correction wins, then the longest.
A correction is for one language, so a Mandarin one does nothing to a line read as Hokkien.

Japanese goes by the word rather than the character: 今日 is *kyō* as a whole. **Change a reading** shows
the line as the dictionary divides it, and two words side by side can be picked and said as one. Songs
often write one word and sing another — 宇宙 as *sora*, 運命 as *sadame* — which nothing on the page says,
so the common ones are offered and any other can be typed, in kana or in Roman letters. The romaji and the
furigana both follow. For a song or for every song a word changes only where the dictionary sees it as one:
私 is not the 私 of 私立. Korean is not offered, because Hangul is already written as it is said.

**Language → Export my corrections** writes every song's corrections, line marks and language to a file
for the cache server ([CACHE-SERVER.md](CACHE-SERVER.md#corrections)). They are in a settings backup too,
and restoring one adds to what is on the phone rather than replacing it.

### How it is read

In Tâi-lô, the Ministry of Education's romanization, or POJ under **Spell Hokkien in**.

`HokkienWords` reads words first, longest match forward, as `PinyinWords` does, and falls back to a
per-character default. Unlike Mandarin there is no ICU transliterator to fall back on, so the
characters have a table too: 69,120 words and 6,733 characters. Tâi-lô also puts its spaces between
words and hyphens inside them (*sim-kuann*, *tsa-bóo-gín-á*), so the word table has to hold every word,
not only the ones the character defaults get wrong. Those it gets right are listed without a reading,
to say where the word ends.

Readings are citation tones, the way dictionaries and Tâi-lô texts write them; tone sandhi is not
applied. A neutral tone is written with `--`, as in *tsia̍h-pá--buē*.

Lyrics write much of a song the Mandarin way and sing it as the Hokkien word: 會 for *ē*, 沒 for *bô*,
怎麼 for *án-tsuánn*, 回來 for *tńg-lâi*. Others borrow a character for its sound: 乎 for 予 *hōo*, 擱
for 閣 *koh*, 抹 for 袂 *bē*. The dictionaries give those characters their literary readings, which is
right inside the words they list and wrong on their own in a song. `tools/hokkien/lyric_readings.txt`
is the hand-made list of what is sung instead, about 130 characters and 260 words. Listed words keep
their own reading: 不過 is still *put-kò*, and 高尚 *ko-siōng* although 尚 alone is *siōng*, "most".

A few syllables are replaced inside listed words as well, where the dictionary's form is hardly ever
the one sung: 如 is *jû* rather than *jî*, 女 *lú*, 阮 *gún*.

The list was checked against about 270 songs somebody romanized by hand, tones ignored: 150 from
[Pe̍h-ōe-jī Koa-sû](https://koasu.poj.tw), where syllables agreeing went from 83% to 90%, and 120 from
[Taiwanese DIVO](https://taiwanesedivo.blogspot.com), from 88% to 92%. Part of the list was chosen
from those songs, so expect less of a gain on others. Some of what is left is accent, *mê* or *mî* for
暝. None of the songs' text is in the repository.

Where one reading cannot be right every time, `options.txt` lists the others, and changing a reading
offers them first: 就 *tō*, *tio̍h*, *tiō* or *tsiū*, 在 *tī*, *tsāi* or *teh*, 阮 *gún* or *guán*. They
are the readings those songs use for the character, and any the list above replaced.

Some Mandarin spellings cannot be read this way at all. 他們 is sung *in*, one syllable for two
characters, and a reading is handed to each character; those come out as the dictionary lists them,
not as they are sung.

When a song is read as Hokkien, a romanization the provider sent is replaced rather than kept. NetEase
has some for Hokkien hits, in a toneless spelling of its own, and one song spelled two ways is worse
than either.

**Drop tone marks** keeps POJ's o͘ dot: it is part of the vowel, not a tone.

### Where its data comes from

Built by `tools/hokkien/build_tables.py`:

- **台華線頂對照典** (CC BY-SA 4.0) and **iTaigi 華台對照典** (CC0), from the
  [ChhoeTaigi database](https://github.com/ChhoeTaigi/ChhoeTaigiDatabase). The edited dictionary's
  readings count four times iTaigi's, because iTaigi is crowd-sourced and disagrees with itself: it
  has 查某囡仔 as *tsa-póo gín-á* more often than as *tsa-bóo-gín-á*.
- **English Wiktionary**'s Hokkien readings, via [kaikki.org](https://kaikki.org) (CC BY-SA 4.0),
  General Taiwanese only. Its readings are votes on words and fill characters the dictionaries lack;
  they never change a character default, because Wiktionary does not mark which reading is literary.
  Its Quanzhou, Zhangzhou and Xiamen readings are left out: *huê-khìr* is how some people say 回去, not
  how Taiwanese songs sing it.
  Characters none of the three read by themselves are filled from its words and from any place's reading,
  678 of them, so that fewer are left as they are. About 250 rare ones still have no source that can be used.
- **OpenCC**'s `TSCharacters.txt` (Apache-2.0), to fold Traditional to Simplified.

The tables are an adaptation of BY-SA material and are licensed **CC BY-SA 4.0** themselves, apart
from the AGPL-3.0 code; attribution is in `app/src/main/resources/hokkien/NOTICE.txt` and
[NOTICE.md](../NOTICE.md).

Not bundled:

- **The Ministry of Education's 臺灣台語常用詞辭典**, the reference dictionary, is CC BY-ND 3.0 TW.
  No-derivatives allows only verbatim copies, and a merged table is a derivative. It is offered as a
  download instead — see below.
- **Dictionaries licensed non-commercial** (CC BY-NC-SA). NC is incompatible with the AGPL, which
  lets anyone sell the app, and measured against the sources above they made the output worse.

### The Ministry's dictionary, on request

**Language → Download the Ministry of Education's dictionary** fetches its spreadsheet, 4.5 MB,
from `sutian.moe.edu.tw` — the phone downloads it from the Ministry, so the app never distributes a
copy. `HokkienDictionary` streams the 70 MB of XML inside it, keeps each word's readings (the
entries, their 又唸作 alternatives, and the 異用字 variant spellings lyrics often use) in the app's
own storage, and deletes the download. **Remove** deletes that too.

It lists 27,819 words. Where one of its readings for a word is the one the bundled tables already
give, that one stays — it lists 大人 as both *tāi-jîn* and *tuā-lâng*, and only a disagreement is a
reason to change. Otherwise its first reading wins: 7,496 words read differently or are new, such as
聽著 *thiann--tio̍h* and 明白 *bîng-pi̍k*. Single characters keep the bundled defaults, because a
dictionary's first reading of a character is as often its literary one.

## Cantonese

Android's ICU reads Han as Mandarin and has nothing for Cantonese, so a Cantonese song used to get
pinyin too.

### Is it Cantonese

lrc.red, which needs no token, reads a Cantonese song in Jyutping and a Mandarin one in pinyin, and its page for
a song says what it is sung in, Hokkien too. Apple Music, with its tokens, says what each recording was made for. Either is believed
whoever's words are shown. A song they file as Mandarin is still looked at, since a Hokkien one sometimes is.

Where neither has the song, mostly the page cannot say. Cantonese songs are nearly all written in standard Chinese and sung in
Cantonese, so the lyric of a Cantonese ballad and of a Mandarin one are the same characters and the
same words. `CantoneseDetector` recognises only the colloquial kind: at least two different
characters that Cantonese alone writes — 嘅, 咗, 喺, 哋, 嚟, 啲, 嘢, 噉, 咁, 睇, 諗, 嗰, 㗎, 瞓, 搵 —
and enough of them for the length of the song. 唔, 佢, 冇, 乜, 咩 and 喎 count towards the total but
not on their own, because Hakka and older Hokkien lyrics write them too.

For every other Cantonese song, **This song → Read this song as → Cantonese** says so, and is kept
on the phone. With a cache server and its admin key, the choice is stored there as `yue`, so the
song is read as Cantonese from then on wherever it is played. **Language → Recognise Hokkien and
Cantonese** turns both detectors off, leaving tagged songs and what lrc.red and Apple Music say.

### How it is read

In Jyutping, *nei5 hou2*, or Yale, *néih hóu*, under **Spell Cantonese in**. Drop tone marks removes
the numbers, and Yale's marks and its *h*.

`CantoneseWords` reads words first, longest match forward, and falls back to a default per
character. The words settle a character with several readings — 音樂 is *jam1 ngok6* where 樂 alone
is *lok6*, 銀行 *ngan4 hong4* where 行 is *hang4* — and listing the ones the defaults already read
correctly says where a word ends, so a neighbour cannot take one of its characters.

Three things are adjusted for lyrics, in `tools/cantonese/build_tables.py`:

- **A lyric's usual meaning is the default.** 會 is *wui5*, "will", 為 *wai6*, "for", 著 *zoek6*, the
  particle, and 嗎 *maa3*, the question — where a dictionary weighs those equally with 會議, 成為, 著名
  and 嗎啡. The listed words keep their own readings.
- **Variant spellings are one word.** The dictionary writes 爲, 裏 and 羣; lyrics write 為, 裡 and 群,
  or 为, 里 and 群. Words are keyed folded to Simplified, so all of them match.
- **Simplified characters that merge two.** 里 is nearly always 裡 *leoi5*, 几 is 幾 *gei2* and 舍 is 捨
  *se2*; 公里, 千里 and 宿舍 are listed with their own.

A romanization the provider sent is replaced, as for Hokkien, so the song is spelled one way.

Not handled: which of a colloquial and a literary reading a singer chooses (聽 is read *ting1*, sometimes sung *teng1*),
and tone changes a dictionary does not list.

### Where its data comes from

- **[rime-cantonese](https://github.com/rime/rime-cantonese)**, by the Cantonese Computational
  Linguistics Infrastructure Development Workgroup (CC BY 4.0): its character list, with the weights
  that say which reading is the ordinary one, and its 100,000 words. Its place-name list is ODbL
  and is not used.
- **Unihan**'s `kCantonese` (Unicode License v3): the customary reading of a character, to choose
  between readings rime-cantonese weighs equally, and for characters it lacks.

## Korean

ICU has `Hangul-Latin`, and it is the wrong tool: a *transliteration*, reversible and letter for
letter, where what a reader wants is the Revised Romanization. It gave 좋아 as `joh-a` for *joa*,
같이 as `gat-i` for *gachi*, 사랑해 as `salanghae` for *saranghae* — ㄹ is `l` to it always, where the
Romanization writes `r` at the start of a syllable — and it put its syllable hyphens inside words.

What makes this more than a letter table is that a syllable's spelling depends on the next one. The
consonant closing 좋 is silent because 아 opens with a vowel; the ㅌ closing 같 is read with the ㅣ
after it. So `Hangul` decomposes each block into its three jamo, rewrites the pairs where two
syllables meet, and only then spells them — the same shape as the Chinese word tables, read by the
line and handed back per syllable so the karaoke fill still lands.

The rules it implements, all from the Romanization itself: linking a closing consonant onto a
following vowel (맑은 *malgeun*, 앉아 *anja*), ㅇ staying put (강아지 *gangaji*), ㅎ going silent
(좋아 *joa*), palatalization of ㄷ and ㅌ before ㅣ (같이 *gachi*), nasalization before ㄴ and ㅁ
(한국말 *Hangungmal*), the ㄹ and ㄴ assimilations (설날 *seollal*), and aspiration after a closing ㅎ
(좋고 *joko*).

Not implemented: tensing, which the Romanization does not write either; the noun exception that
keeps 묵호 as *Mukho*, since nothing here can tell a noun from a verb; vowel length, which nothing
writes; and which half of a two-consonant close is sounded before another consonant beyond the two
regular cases (읽고 *ilgo*, 넓다 *neolda*), which is irregular enough that a rule would be wrong
more often than the plain table. The context also stops at a line read by the Hokkien or Cantonese
path, and at one the provider already romanized in part, where Korean is read a syllable at a time.
No tables ship for this — it is rules, not data.

## Cyrillic

ICU is kept here and its answer respelled. `Cyrillic-Latin` is scientific transliteration: х is
`h`, ж `ž`, ш `š`, щ `ŝ`, so хорошо came out `horošo` where a reader wants *khorosho*. `Cyrillic`
maps those eleven letters to the practical romanization — the one on passports and song titles —
and drops the soft and hard signs, except that ь before a vowel becomes the glide a singer actually
sings (счастье *schastye*, подъезд *podyezd*), and nothing before a vowel that already brings its
own y, or семья would come out *semyya*. Read in one pass, so the `h` introduced for ш is never
mistaken for an х. Unlike Korean this has no line-level pass, so a word split across two timed
syllables loses the glide between them — rare enough in Cyrillic lyrics to leave alone.

## Where the data comes from

The pinyin word readings are the non-CC-CEDICT half of
[phrase-pinyin-data](https://github.com/mozillazg/phrase-pinyin-data) (MIT) — its `pinyin.txt`,
`overwrite.txt`, `di.txt`, and the two 汉典 files.

Its combined `large_pinyin.txt` also folds in [CC-CEDICT](https://cc-cedict.org/), which is
CC-BY-SA 4.0. An upstream project relabelling third-party data does not change that data's licence,
so those entries are left out rather than relied on. Everything shipped here traces to MIT-licensed
input.

CC-CEDICT could be used — Creative Commons designates GPLv3 a BY-SA 4.0-compatible licence, and a
derived table could equally ship as a separate CC-BY-SA file with attribution while the code stays
AGPL-3.0 — but there was no need once an MIT source covered it.

## Cost

The table is loaded from a classpath resource on the first Chinese line of a session, never on the
main thread, and never at all if no Chinese is played. A few megabytes of heap, against the tens of
megabytes Kuromoji costs to do the same job for Japanese.

The Hokkien tables are about 1.3 MB uncompressed, loaded the same way, on the first Chinese song.
The Cantonese ones are 1.7 MB, loaded on the first song read as Cantonese. Korean and Cyrillic cost
nothing to load: both are rules over the text.

## Furigana

A separate feature and a different bargain: kana over the kanji, rather than Latin instead of them.
Only shown while romanization is **off**, because the two are alternative answers to the same
question and stacking them helps nobody. Kuromoji supplies the readings, so it is as accurate as the
Japanese romanization is.
