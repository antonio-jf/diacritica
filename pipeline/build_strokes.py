#!/usr/bin/env python3
"""Stroke order data for the app (Dictionary › Characters › Stroke order).

Source: Make Me a Hanzi, graphics.txt (https://github.com/skishore/makemeahanzi), derived from Arphic PL
KaitiM GB and Arphic PL UKai, under the Arphic Public License. About 9,500 characters, simplified and
traditional.

Output: app/src/main/assets/strokes/NN.jsonl.gz, 64 shards by code point (cp % 64), so the app reads only the
small shard of the character it shows. One line per character: {"c": "永", "s": [svg paths], "m": [medians]}.
Coordinates are Make Me a Hanzi's: a 1024 box with y pointing up (baseline at y = 900 after flipping).

    python3 pipeline/build_strokes.py [graphics.txt]   # downloads it when no file is given
"""
import gzip, json, os, sys, urllib.request

URL = "https://raw.githubusercontent.com/skishore/makemeahanzi/master/graphics.txt"
SHARDS = 64
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "strokes")


def main():
    if len(sys.argv) > 1:
        lines = open(sys.argv[1], encoding="utf-8").read().splitlines()
    else:
        lines = urllib.request.urlopen(URL).read().decode("utf-8").splitlines()
    shards = [[] for _ in range(SHARDS)]
    for line in lines:
        if not line.strip():
            continue
        g = json.loads(line)
        ch = g["character"]
        if len(ch) != 1:
            continue
        shards[ord(ch) % SHARDS].append(json.dumps({"c": ch, "s": g["strokes"], "m": g["medians"]}, ensure_ascii=False, separators=(",", ":")))
    os.makedirs(OUT, exist_ok=True)
    total = 0
    for i, rows in enumerate(shards):
        path = os.path.join(OUT, "%02d.jsonl.gz" % i)
        with gzip.GzipFile(path, "wb", compresslevel=9, mtime=0) as f:
            f.write(("\n".join(rows) + "\n").encode("utf-8"))
        total += os.path.getsize(path)
    with open(os.path.join(OUT, "NOTICE.txt"), "w", encoding="utf-8") as f:
        f.write("Stroke data: Make Me a Hanzi (https://github.com/skishore/makemeahanzi), graphics.txt,\n"
                "derived from Arphic PL KaitiM GB and Arphic PL UKai, under the Arphic Public License\n"
                "(http://ftp.gnu.org/non-gnu/chinese-fonts-truetype/LICENSE).\n")
    print(f"{sum(len(s) for s in shards)} characters, {SHARDS} shards, {total / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
