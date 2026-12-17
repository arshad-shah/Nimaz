"""Audit the pinned reader asset before mapping engine positions to rendered words."""
import hashlib
import json
import sqlite3
from pathlib import Path

root = Path(__file__).resolve().parents[1]
lock = json.loads((root / "data.lock.json").read_text())
asset = lock["artifact"]
path = root / "app/build/generated/nimazData/assets" / asset["assetPath"]
with path.open("rb") as stream:
    if hashlib.file_digest(stream, "sha256").hexdigest() != asset["sha256"]:
        raise ValueError("Run fetchNimazData to obtain the pinned database")
db = sqlite3.connect(path.as_uri() + "?mode=ro", uri=True)


def texts(source):
    return dict(db.execute(
        "SELECT ayah_id, text FROM mushaf_ayah_texts WHERE text_source=?", (source,)
    ))


canonical = texts("UTHMANI")
if len(canonical) != 6236:
    raise ValueError("Incomplete Uthmani text")
print(lock["tag"], len(canonical), "ayahs")
for source in ("SIMPLE", "INDOPAK", "INDOPAK_13"):
    rows = texts(source)
    if rows.keys() != canonical.keys():
        raise ValueError(f"Incomplete {source} text")
    print(source, sum(rows[k].count(" ") != v.count(" ") for k, v in canonical.items()),
          "ayahs with different space-delimited token counts")
    for lines in {"INDOPAK": (15, 16), "INDOPAK_13": (13,)}.get(source, ()):
        script = f"INDOPAK_{lines}"
        last = {}
        for key, start, end in db.execute("""
            SELECT ayah_id, first_word_position, last_word_position
            FROM mushaf_layout_lines WHERE script=? AND line_type='ayah'
            ORDER BY page, line, id
        """, (script,)):
            if start != last.get(key, 0) + 1 or end < start:
                raise ValueError(f"{script} discontinuity at {key}, token {start}")
            last[key] = end
        if last != {k: len(v.split(" ")) for k, v in rows.items()}:
            raise ValueError(f"{script} layout coverage mismatch")
        print(script, "complete layout coverage")
parsed = {k: "".join(seg["t"] for seg in json.loads(v)) for k, v in
          db.execute("SELECT id, text_tajweed FROM ayahs WHERE text_tajweed IS NOT NULL")}
print(len(parsed), "tajweed rows,", sum(v != canonical[k] for k, v in parsed.items()),
      "differ from Uthmani text")
print(sum(v.count(" ") != canonical[k].count(" ") for k, v in parsed.items()),
      "tajweed rows with different token counts")
row = db.execute(
    "SELECT text_tajweed FROM ayahs WHERE surah_id=106 AND number_in_surah=4"
).fetchone()
print("106:4 final ruled segment:", next(seg for seg in reversed(json.loads(row[0])) if seg["r"]))
