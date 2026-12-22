#!/usr/bin/env python3
"""Write a release's notes: release-notes.md for GitHub, whatsnew/whatsnew-en-US for Play.

    .github/release_notes.py 2.18.0

Uses docs/releases/v<version>.md and v<version>.play.txt where they exist. Without one, lists the
subjects of the commits since the last tag that changed the app itself, so a release nobody wrote
notes for still says something true, and nothing about workflows or documents.
"""
import pathlib
import subprocess
import sys

PLAY_LIMIT = 500
FOOTER = """
---

Download the APK below, or [install from Play](https://github.com/MelismaApp/melisma/blob/main/docs/INSTALL.md). \
Grant notification access when the app asks — that is how it sees what is playing.

Signed with the project release key; `arm64-v8a` and `armeabi-v7a`, minSdk 29.
"""


def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True, check=True).stdout.strip()


def subjects():
    # From the parent, so that the tag being released is not found as its own predecessor. Not from a
    # pre-release: most people never saw one, so what it brought is still new to them.
    previous = git("describe", "--tags", "--abbrev=0", "--match", "v*", "--exclude", "*-*", "HEAD^")
    log = git("log", "--no-merges", "--format=%s", f"{previous}..HEAD", "--", "app/src/main")
    return log.splitlines() or ["Small fixes and maintenance"]


def fit(lines):
    """As many whole lines as Play has room for."""
    kept = []
    for line in lines:
        if len("\n".join([*kept, line])) > PLAY_LIMIT:
            break
        kept.append(line)
    return "\n".join(kept)


def main(version):
    written = pathlib.Path("docs/releases")
    github, play = written / f"v{version}.md", written / f"v{version}.play.txt"

    body = github.read_text("utf-8").strip() if github.exists() else "\n".join(f"- {s}" for s in subjects())
    short = play.read_text("utf-8").strip() if play.exists() else fit([f"• {s}" for s in subjects()])
    if len(short) > PLAY_LIMIT:
        sys.exit(f"::error::{play} is {len(short)} characters; Play takes {PLAY_LIMIT}.")

    pathlib.Path("release-notes.md").write_text(body + "\n" + FOOTER, "utf-8")
    pathlib.Path("whatsnew").mkdir(exist_ok=True)
    pathlib.Path("whatsnew/whatsnew-en-US").write_text(short + "\n", "utf-8")


if __name__ == "__main__":
    main(sys.argv[1])
