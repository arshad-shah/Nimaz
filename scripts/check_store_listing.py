"""Check the Play Store listing text in fastlane/metadata against Google Play's limits.

Play counts characters in UTF-16 code units, not code points: an emoji outside the Basic
Multilingual Plane (the section icons, 🕌 📖 …) counts twice. A description that is 3,988 code
points with fourteen such emoji is 4,002 to Play, and the whole listing upload is rejected —
the release with it, because fastlane sends everything as one edit. That happened to fr-FR.

    python3 scripts/check_store_listing.py
"""
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
META = ROOT / "fastlane" / "metadata" / "android"
LIMITS = {"title.txt": 30, "short_description.txt": 80, "full_description.txt": 4000}
# "What's new" per release, per locale. default.txt is hand-written; the numbered files are generated
# per upload by fastlane/release_notes.rb (which fits its own text) and gitignored, but a local
# dry run can leave one behind, so check whatever is there.
CHANGELOG_LIMIT = 500
# Words Play's metadata policy treats as price or promotion in the title and short description.
PROMO = ("free", "ad-free", "best", "#1", "download now", "install now", "top ")


def play_length(text: str) -> int:
    return len(text.encode("utf-16-le")) // 2


def problems() -> list[str]:
    out = []
    for locale in sorted(p for p in META.iterdir() if p.is_dir()):
        for name, limit in LIMITS.items():
            f = locale / name
            if not f.exists():
                continue
            text = f.read_text(encoding="utf-8").strip()
            n = play_length(text)
            if n > limit:
                out.append(f"{locale.name}/{name}: {n} > {limit} (UTF-16 units, as Play counts)")
            if name != "full_description.txt":
                low = text.lower()
                out += [f"{locale.name}/{name}: promotional term {w!r}" for w in PROMO if w in low]
        for f in sorted((locale / "changelogs").glob("*.txt")):
            n = play_length(f.read_text(encoding="utf-8").strip())
            if n > CHANGELOG_LIMIT:
                out.append(f"{locale.name}/changelogs/{f.name}: {n} > {CHANGELOG_LIMIT} (UTF-16 units, as Play counts)")
    return out


if __name__ == "__main__":
    found = problems()
    for p in found:
        print(p)
    print(f"Store listing: {len(found)} problem(s)." if found else "Store listing text is within Play's limits.")
    sys.exit(1 if found else 0)
