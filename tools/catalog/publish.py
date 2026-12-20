#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
"""
Publishes catalog v2 alongside the frozen v1 feed.json.

Writes:
  feed.json               (v1, unchanged, for apps <= 0.6.x)
  manifest.json           (tiny: version, generated, files with sha256 + size)
  catalog-v2.json.gz      (higher caps, future films, people ids)
  people-v1.json.gz       (people index)

Usage (from film-feed.yml or manually):
  python3 -I tools/catalog/publish.py --feed dist/feed.json --out dist/
"""
import argparse
import datetime
import gzip
import hashlib
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import people as people_mod

def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()

def write_gz(path, data):
    with gzip.open(path, "wt", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--feed", required=True, help="Path to the v1 feed.json")
    parser.add_argument("--out", required=True, help="Output directory")
    args = parser.parse_args()

    os.makedirs(args.out, exist_ok=True)
    with open(args.feed, encoding="utf-8") as f:
        feed = json.load(f)

    films = feed.get("films") or []
    # Skeleton catalog-v2: same films for now, higher conceptual caps
    catalog_v2 = {
        "version": 2,
        "generated": datetime.datetime.utcnow().isoformat() + "Z",
        "films": films,
        "rows": feed.get("rows") or [],
        "notes": "v2 skeleton — people ids and higher caps come in the next step",
    }
    people_data = people_mod.build_people(films)

    catalog_path = os.path.join(args.out, "catalog-v2.json.gz")
    people_path = os.path.join(args.out, "people-v1.json.gz")
    write_gz(catalog_path, catalog_v2)
    write_gz(people_path, people_data)

    manifest = {
        "version": 2,
        "generated": catalog_v2["generated"],
        "files": [
            {
                "name": "catalog-v2.json.gz",
                "sha256": sha256_file(catalog_path),
                "size": os.path.getsize(catalog_path),
            },
            {
                "name": "people-v1.json.gz",
                "sha256": sha256_file(people_path),
                "size": os.path.getsize(people_path),
            },
        ],
        "counts": {
            "films": len(films),
            "people": len(people_data),
        },
    }
    manifest_path = os.path.join(args.out, "manifest.json")
    with open(manifest_path, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)

    print(f"Wrote manifest + catalog-v2 + people-v1 to {args.out}", file=sys.stderr)
    print(json.dumps(manifest["counts"], indent=2))

if __name__ == "__main__":
    main()
