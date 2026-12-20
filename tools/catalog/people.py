#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
"""
Builds the people index for SCARY catalog v2 (docs/SCARY_TV_PLAN.md section 7).

Sources: Wikidata (CC0) — directors (P57) and cast (P161) for horror films already in the feed.
Output: people-v1.json.gz (id, names in 5 languages, role, film ids).

Thresholds (to be tuned after a dry run):
- Director: at least 3 films in the catalog
- Actor: at least 4 films in the catalog

No TMDB at build time. No images in this file.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
LANGS = ["en", "he", "ru", "pt", "ar"]

def build_people(films):
    """films: list of dicts with 'imdb' and optional 'd' (director name).
    Returns a list of people dicts ready for people-v1.json.
    This is a skeleton — full Wikidata SPARQL for cast/directors comes next.
    """
    people = {}
    # Placeholder: group by director name for now (real version uses QID)
    for film in films:
        director = film.get("d")
        if not director:
            continue
        key = director.lower().strip()
        if key not in people:
            people[key] = {
                "id": f"name:{key}",
                "names": {"en": director},
                "roles": ["director"],
                "films": [],
            }
        people[key]["films"].append(film["imdb"])
    # Filter by threshold
    result = []
    for p in people.values():
        if len(p["films"]) >= 3:
            p["films"] = sorted(set(p["films"]))
            result.append(p)
    return sorted(result, key=lambda x: -len(x["films"]))

if __name__ == "__main__":
    print("people.py skeleton — run from publish.py", file=sys.stderr)
