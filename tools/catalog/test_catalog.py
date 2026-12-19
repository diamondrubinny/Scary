#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
"""
Checks of the catalog tools that need no network: the people index's rules (build_people.py) and the second
generation's files (publish.py), against the feed packed with the app.

    python3 -I tools/catalog/test_catalog.py
"""
import datetime
import gzip
import hashlib
import importlib.util
import json
import os
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
FEED = os.path.join(ROOT, "app/src/main/assets/feed.json")


def load(name):
    spec = importlib.util.spec_from_file_location("scary_" + name, os.path.join(HERE, name + ".py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


PEOPLE = load("build_people")
PUBLISH = load("publish")
WD = "http://www.wikidata.org/entity/"


def row(imdb, person, role):
    return {"imdb": {"value": imdb}, "p": {"value": WD + person}, "role": {"value": role}}


def label(person, lang, name):
    return {"p": {"value": WD + person}, "label": {"xml:lang": lang, "value": name}}


class PeopleRules(unittest.TestCase):
    def test_collect_keeps_only_what_was_asked_for(self):
        films = PEOPLE.collect([
            row("tt0077651", "Q95008", "d"),
            row("tt0077651", "Q95008", "d"),          # the same row twice
            row("tt0077651", "Q106997", "a"),
            row("tt0077651", "L123", "a"),            # not a person's id
            row("nm0000118", "Q95008", "d"),          # not a film's id
            row("tt0077651", "Q5", "writer"),         # a role nobody asked for
            {"imdb": {"value": "tt0077651"}},         # a row cut short
        ])
        self.assertEqual(films, {"tt0077651": {"d": ["Q95008"], "a": ["Q106997"]}})

    def test_collect_cuts_a_runaway_cast(self):
        rows = [row("tt0077651", f"Q{n}", "a") for n in range(1, 500)]
        self.assertEqual(len(PEOPLE.collect(rows)["tt0077651"]["a"]), PEOPLE.MAX_FILM_PEOPLE)

    def test_names_are_cleaned_and_must_be_in_their_script(self):
        names = PEOPLE.collect_names([
            label("Q95008", "en", "  John   Carpenter "),
            label("Q95008", "he", "ג'ון קרפנטר"),
            label("Q95008", "ru", "John Carpenter"),      # the English name filed under Russian
            label("Q95008", "fr", "John Carpenter"),      # not one of SCARY's languages
            label("Q1", "en", "Q1"),                      # an id, not a name
            label("Q2", "en", "x" * 200),                 # too long to be a name
            label("Q3", "en", "Evil\u202eName"),          # a direction override is taken out
        ])
        self.assertEqual(names["Q95008"], {"en": "John Carpenter", "he": "ג'ון קרפנטר"})
        self.assertNotIn("Q1", names)
        self.assertNotIn("Q2", names)
        self.assertEqual(names["Q3"], {"en": "EvilName"})

    def test_select_needs_enough_films_and_follows_the_feed_order(self):
        feed_ids = [f"tt000000{n}" for n in range(1, 9)]
        credits = {
            "tt0000003": {"d": ["Q10"], "a": ["Q20", "Q30"]},
            "tt0000001": {"d": ["Q10"], "a": ["Q20"]},
            "tt0000002": {"d": ["Q10"], "a": ["Q20"]},
            "tt0000004": {"d": ["Q11"], "a": ["Q20"]},
            "tt9999999": {"d": ["Q11", "Q11"], "a": ["Q30", "Q30", "Q30"]},   # not in the feed
        }
        kept = PEOPLE.select(credits, feed_ids)
        self.assertEqual(kept["Q10"], {"d": ["tt0000001", "tt0000002", "tt0000003"], "a": []})
        self.assertEqual(kept["Q20"]["a"], ["tt0000001", "tt0000002", "tt0000003", "tt0000004"])
        self.assertNotIn("Q11", kept)   # one film in the feed
        self.assertNotIn("Q30", kept)   # one film in the feed

    def test_a_person_overrides_leave_out_is_not_listed(self):
        feed_ids = [f"tt000000{n}" for n in range(1, 5)]
        credits = {imdb: {"d": ["Q10"], "a": ["Q20"]} for imdb in feed_ids}
        self.assertEqual(set(PEOPLE.select(credits, feed_ids)), {"Q10", "Q20"})
        self.assertEqual(set(PEOPLE.select(credits, feed_ids, {"Q20"})), {"Q10"})
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "overrides.json")
            with open(path, "w", encoding="utf-8") as handle:
                json.dump({"excludePeople": ["Q20", "tt0000001", "Q0", 7, "Q20; rm"]}, handle)
            self.assertEqual(PEOPLE.left_out(path), {"Q20"})
            self.assertEqual(PEOPLE.left_out(os.path.join(folder, "none.json")), set())
        # The file in the repository is one both builders read.
        self.assertEqual(PEOPLE.left_out(), set())

    def test_a_film_is_asked_again_only_when_its_turn_comes(self):
        today = datetime.date(2026, 12, 19)
        self.assertTrue(PEOPLE.due("tt0077651", None, today))
        self.assertTrue(PEOPLE.due("tt0077651", "not a date", today))
        self.assertFalse(PEOPLE.due("tt0077651", "2026-12-18", today))
        self.assertTrue(PEOPLE.due("tt0077651", "2026-09-01", today))
        # Films fetched on one day do not all come due on one day.
        fetched = (today - datetime.timedelta(days=PEOPLE.REFRESH_DAYS)).isoformat()
        asked = sum(PEOPLE.due(f"tt{n:07d}", fetched, today) for n in range(1, 301))
        self.assertTrue(0 < asked < 300, asked)

    def test_assemble_and_check(self):
        feed_ids = [f"tt{n:07d}" for n in range(1, 2001)]
        kept, names = {}, {}
        for n in range(1, PEOPLE.MIN_PEOPLE + 6):
            person = f"Q{n}"
            kept[person] = {"d": feed_ids[n:n + 3], "a": []}
            names[person] = {"en": f"Person {n}"}
        names.pop("Q1")              # no English name: left out
        kept["Q2"]["a"] = feed_ids[100:110]
        index = PEOPLE.assemble(kept, names, datetime.date(2026, 12, 19))
        self.assertEqual(index["people"][0]["id"], "Q2")   # the most films first
        self.assertNotIn("Q1", [p["id"] for p in index["people"]])
        self.assertNotIn("a", index["people"][1])          # an empty list is not written
        PEOPLE.check(index, feed_ids)
        index["people"][3]["d"] = ["tt9999999"] * 3        # a film the feed lacks
        with self.assertRaises(AssertionError):
            PEOPLE.check(index, feed_ids)


class SecondGenerationFiles(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with open(FEED, encoding="utf-8") as handle:
            cls.text = handle.read()
        cls.feed = json.loads(cls.text)

    def people(self):
        films = [film["imdb"] for film in self.feed["films"]]
        return {"version": 1, "source": "test", "generated": self.feed["generated"],
                "people": [{"id": f"Q{n}", "n": {"en": f"Person {n}"}, "d": films[n:n + 3]} for n in range(1, 301)]}

    def test_the_packed_feed_is_still_one_every_installed_app_reads(self):
        self.assertEqual(PUBLISH.v1_problems(self.feed, len(self.text), datetime.date.today().year), [])

    def test_what_the_old_reader_refuses_is_named(self):
        grown = {**self.feed, "rows": self.feed["rows"] + [{"id": "one_more", "films": self.feed["rows"][0]["films"]}] * 5}
        late = {**self.feed, "films": self.feed["films"] + [{**self.feed["films"][0], "imdb": "tt9999999", "y": 2999}]}
        self.assertTrue(any("rows" in p for p in PUBLISH.v1_problems(grown, len(self.text), 2026)))
        self.assertTrue(any("dated after" in p for p in PUBLISH.v1_problems(late, len(self.text), 2026)))
        self.assertTrue(any("characters" in p for p in PUBLISH.v1_problems(self.feed, 3_000_001, 2026)))

    def test_files_match_their_manifest_and_are_reproducible(self):
        files = PUBLISH.build(self.feed, self.people())
        self.assertEqual(sorted(files), ["catalog-v2.json.gz", "manifest.json", "people-v1.json.gz"])
        self.assertEqual(files, PUBLISH.build(self.feed, self.people()))   # no time in the bytes
        manifest = json.loads(files["manifest.json"])
        self.assertEqual(manifest["generated"], self.feed["generated"])
        listed = manifest["files"]["catalog-v2.json.gz"]
        self.assertEqual(listed["sha256"], hashlib.sha256(files["catalog-v2.json.gz"]).hexdigest())
        catalog = json.loads(gzip.decompress(files["catalog-v2.json.gz"]))
        self.assertEqual(catalog["version"], 2)
        self.assertEqual(catalog["films"], self.feed["films"])
        self.assertEqual(catalog["rows"], self.feed["rows"])
        self.assertEqual(listed["films"], len(self.feed["films"]))
        with tempfile.TemporaryDirectory() as folder:
            for name, data in files.items():
                with open(os.path.join(folder, name), "wb") as handle:
                    handle.write(data)
            PUBLISH.check(folder)
            # One byte changed in a file: its manifest no longer vouches for it.
            path = os.path.join(folder, "people-v1.json.gz")
            with open(path, "rb") as handle:
                data = bytearray(handle.read())
            data[-1] ^= 1
            with open(path, "wb") as handle:
                handle.write(bytes(data))
            with self.assertRaises(AssertionError):
                PUBLISH.check(folder)

    def test_without_people_only_the_catalog_is_listed(self):
        files = PUBLISH.build(self.feed)
        self.assertEqual(sorted(json.loads(files["manifest.json"])["files"]), ["catalog-v2.json.gz"])

    def test_people_must_name_films_of_the_catalog(self):
        people = self.people()
        people["people"][0]["d"] = ["tt9999999"]
        with self.assertRaises(AssertionError):
            PUBLISH.build(self.feed, people)


if __name__ == "__main__":
    unittest.main()
