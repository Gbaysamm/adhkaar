"""Tests for the selection rules in build.py. Offline: they use made-up verses, not the sources."""
import unittest

import json

from build import (
    Collection, Verse, books_from_takhrij, drop_repeated_verses, fill_sourced, hadith_sharing_numbers,
    numbers_from_reference, rotation, select_verses, self_contained, sourced_hadith, sourced_verse, special_ayahs,
    special_json, starts_a_sentence, sunan_reference, usable_text, verse_reminder,
)


def verses(*english: str, surah: int = 2) -> list[Verse]:
    return [Verse(surah, i + 1, f"آية {i + 1}", e) for i, e in enumerate(english)]


class VerseRules(unittest.TestCase):
    def test_continuations_do_not_open_a_reminder(self):
        for text in ["And establish prayer.", "Those who believe will be rewarded.", "they will be questioned.",
                     "Lord of the heavens and earth.", "[Remember] when your Lord said...", "On that Day they will know."]:
            self.assertFalse(starts_a_sentence(text), text)
        for text in ["Indeed, Allah is with the patient.", "O you who believe, seek help in patience.",
                     "[O Prophet], say: He is Allah.", "Say, “He is Allah, the One.”"]:
            self.assertTrue(starts_a_sentence(text), text)

    def test_speech_inside_a_story_is_not_self_contained(self):
        self.assertFalse(self_contained("What is wrong with you that you do not speak?”"))
        self.assertFalse(self_contained("O my people, worship Allah."))
        self.assertTrue(self_contained("Say, “My Lord knows best, and He is with me.”"))

    def test_pronouns_need_something_to_refer_to(self):
        self.assertFalse(self_contained("The decree will befall them because of their wrongdoing."))
        self.assertTrue(self_contained("Those who believe, their reward is with their Lord."))
        # A capital He, Him, His is Allah in this translation.
        self.assertTrue(self_contained("He knows what is in the hearts."))

    def test_footnotes_stories_and_rulings_are_left_out(self):
        self.assertFalse(usable_text("Therefore remember Me; I will remember you[66]."))
        self.assertFalse(usable_text("Moses said to his people, “Seek help from Allah.”"))
        self.assertFalse(usable_text("Divorced women shall wait for three periods."))
        self.assertTrue(usable_text("Allah does not burden any soul beyond what it can bear."))


class Selection(unittest.TestCase):
    def test_a_standalone_verse_is_taken_alone(self):
        chosen = select_verses(verses("Indeed, Allah is with those who are patient and do good.", "Allah is Most Merciful to all the believers."), set())
        self.assertEqual([[1], [2]], [[v.ayah for v in g] for g in chosen])

    def test_a_sentence_over_two_verses_becomes_a_passage(self):
        chosen = select_verses(verses("Indeed, with hardship comes ease for the believer,", "indeed, with hardship comes ease."), set())
        self.assertEqual([[1, 2]], [[v.ayah for v in g] for g in chosen])
        item = verse_reminder(chosen[0])
        self.assertEqual("q2_1_2", item["id"])
        self.assertEqual("Surah al-Baqarah 2:1–2 · QuranEnc.com", item["reference"])
        self.assertEqual("آية 1 ﴿١﴾ آية 2", item["arabic"])

    def test_a_sentence_that_never_ends_is_dropped(self):
        long = ["Indeed, the believers are those who remember Allah often,"] + ["and who pray at night,"] * 4
        self.assertEqual([], select_verses(verses(*long), set()))

    def test_excluded_ids_are_left_out(self):
        self.assertEqual([], select_verses(verses("Indeed, Allah is with those who are patient and do good."), {"q2_1"}))


class HadithNumbers(unittest.TestCase):
    def test_reading_hadeethenc_references(self):
        reference = "صحيح البخاري (9/ 2) (6864).\nصحيح مسلم (3/ 1304) (1678)."
        self.assertEqual(6864, numbers_from_reference(reference, "bukhari"))
        self.assertEqual(1678, numbers_from_reference(reference, "muslim"))
        one_line = "صحيح البخاري (1/ 11) (8)، صحيح مسلم (1/ 45) (16)، و(1/ 88) (82)"
        self.assertEqual(8, numbers_from_reference(one_line, "bukhari"))
        self.assertEqual(16, numbers_from_reference(one_line, "muslim"))
        # A commentary's volume and page is not a hadith number.
        self.assertIsNone(numbers_from_reference("شرح صحيح مسلم (140/7).", "muslim"))

    def test_matching_ignores_vowels_and_the_chain(self):
        book = Collection([
            (1, "حَدَّثَنَا فُلَانٌ قَالَ ‏\"‏ إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى ‏\"‏"),
            (2, "حَدَّثَنَا فُلَانٌ قَالَ الدِّينُ النَّصِيحَةُ لِلَّهِ وَلِكِتَابِهِ"),
        ])
        number, share = book.find("عن عمر قال: «إنما الأعمال بالنيات، وإنما لكل امرئ ما نوى»")
        self.assertEqual((1, 1.0), (number, share))
        self.assertFalse(book.contradicts("«إنما الأعمال بالنيات وإنما لكل امرئ ما نوى»", 1, 1))


class Repeats(unittest.TestCase):
    def test_a_refrain_is_shown_once(self):
        refrain = "وَإِنَّ رَبَّكَ لَهُوَ ٱلْعَزِيزُ ٱلرَّحِيمُ"
        items = [
            {"id": "q26_9", "kind": "verse", "arabic": refrain, "meaning": "Indeed, your Lord is the All-Mighty, the Most Merciful."},
            {"id": "q26_68", "kind": "verse", "arabic": refrain, "meaning": "Your Lord is surely the All-Mighty, the Most Merciful."},
            {"id": "q45_2", "kind": "verse", "arabic": "تَنزِيلُ", "meaning": "The revelation of this Book is from Allah."},
            {"id": "q46_2", "kind": "verse", "arabic": "تَنْزِيلُ ٱلْكِتَابِ", "meaning": "The revelation of this Book is from Allah."},
            {"id": "q97_3", "kind": "verse", "arabic": "لَيْلَةُ ٱلْقَدْرِ", "meaning": "The Night of Decree is better than a thousand months."},
        ]
        special = [{"id": "qadr", "kind": "verse", "arabic": "لَيْلَةُ ٱلْقَدْرِ", "meaning": "Another wording."}]
        kept, dropped = drop_repeated_verses(items, special)
        self.assertEqual(["q26_9", "q45_2"], [r["id"] for r in kept])
        self.assertEqual(["q26_68", "q46_2", "q97_3"], dropped)

    def test_hadith_citing_one_number_are_listed_until_reviewed(self):
        everyday = [
            {"id": "h1", "kind": "hadith", "reference": "Sahih al-Bukhari 8; Sahih Muslim 16 · HadeethEnc.com"},
            {"id": "h2", "kind": "hadith", "reference": "Sahih Muslim 16 · HadeethEnc.com"},
            {"id": "h3", "kind": "hadith", "reference": "Sahih Muslim 854 · HadeethEnc.com"},
        ]
        special = [
            {"id": "friday", "kind": "hadith", "reference": "Sahih Muslim 854"},
            {"id": "a", "kind": "fact", "reference": "Sahih Muslim 1162"},
            {"id": "b", "kind": "hadith", "reference": "Sahih Muslim 1162"},
        ]
        self.assertEqual(
            ["friday and h3 (Sahih Muslim 854)", "h1 and h2 (Sahih Muslim 16)"],
            hadith_sharing_numbers(everyday, special, []),
        )
        self.assertEqual(["friday and h3 (Sahih Muslim 854)"], hadith_sharing_numbers(everyday, special, [["h2", "h1"]]))


class SourcedSpecialDays(unittest.TestCase):
    def test_sunan_attribution_is_read_or_refused(self):
        self.assertEqual(["Sunan Abi Dawud", "Jami' at-Tirmidhi", "Musnad Ahmad"], books_from_takhrij("رواه أبو داود والترمذي وأحمد"))
        self.assertEqual(["Jami' at-Tirmidhi", "an-Nasa'i's as-Sunan al-Kubra"], books_from_takhrij("رواه الترمذي والنسائي في الكبرى"))
        self.assertIsNone(books_from_takhrij("رواه ابن خزيمة"))
        self.assertIsNone(books_from_takhrij("حديث أبي ذر رواه الترمذي"))
        self.assertEqual("Sunan Abi Dawud and Musnad Ahmad (hasan) · HadeethEnc.com",
                         sunan_reference(["Sunan Abi Dawud", "Musnad Ahmad"], "hasan"))

    def row(self, **fields):
        return {"id": "7", "title": "", "hadith_text": "He said: fast.", "hadith_text_ar": "«صوموا»",
                "grade_ar": "صحيح", "takhrij_ar": "رواه أبو داود", **fields}

    def test_hadith_must_be_graded_sahih_or_hasan_and_short(self):
        def make(**fields):
            return sourced_hadith({"id": "h7"}, {"7": self.row(**fields)}, lambda r: {"muslim": 1})
        item, problem = make()
        self.assertIsNone(problem)
        self.assertEqual("Sunan Abi Dawud (sahih) · HadeethEnc.com", item["reference"])
        self.assertEqual("«صوموا»", item["arabic"])
        self.assertEqual("Sahih Muslim 1 · HadeethEnc.com", make(takhrij_ar="رواه مسلم")[0]["reference"])
        self.assertIsNone(make(grade_ar="حسن")[1])
        self.assertIsNotNone(make(grade_ar="ضعيف")[1])
        self.assertIsNotNone(make(grade_ar="إسناده صحيح")[1])
        self.assertIsNotNone(make(hadith_text="x" * 401)[1])
        self.assertIsNotNone(sourced_hadith({"id": "h7"}, {"7": self.row(takhrij_ar="رواه مسلم")}, lambda r: {"muslim": None})[1])

    def test_verse_must_have_no_footnote(self):
        by_ayah = {(62, 10): Verse(62, 10, "فَإِذَا", "When the prayer is over, disperse in the land."),
                   (2, 183): Verse(2, 183, "يَا", "O you who believe, fasting[80] is prescribed upon you.")}
        item, problem = sourced_verse({"id": "q62_10"}, by_ayah)
        self.assertEqual(("Surah al-Jumu'ah 62:10 · QuranEnc.com", None), (item["reference"], problem))
        self.assertIsNotNone(sourced_verse({"id": "q2_183"}, by_ayah)[1])
        self.assertIsNotNone(sourced_verse({"id": "q62_11"}, by_ayah)[1])

    def test_sourced_items_are_filled_in_and_keep_their_place(self):
        special = [
            {"id": "hand", "kind": "fact", "meaning": "Mine.", "reference": "R", "tags": ["friday"], "event": "JUMUAH"},
            {"id": "h7", "tags": ["fasting"], "event": "RAMADAN", "source": "HadeethEnc"},
            {"id": "h8", "tags": [], "event": "RAMADAN", "source": "Elsewhere"},
        ]
        filled, problems = fill_sourced(special, lambda e: ({"id": e["id"], "kind": "hadith", "meaning": "M", "reference": "X"}, None))
        self.assertEqual(["hand", "h7"], [r["id"] for r in filled])
        self.assertEqual({"id": "h7", "kind": "hadith", "meaning": "M", "reference": "X", "tags": ["fasting"],
                          "event": "RAMADAN", "source": "HadeethEnc"}, filled[1])
        self.assertEqual(1, len(problems))

    def test_special_verses_leave_the_rotation_by_ayah(self):
        special = [{"kind": "verse", "reference": "Surah al-Baqarah 2:185 (part)"},
                   {"kind": "verse", "reference": "Surah al-Jumu'ah 62:9–10 · QuranEnc.com"},
                   {"kind": "hadith", "reference": "Sahih Muslim 1:2"}]
        self.assertEqual({(2, 185), (62, 9), (62, 10)}, special_ayahs(special))

    def test_reminders_json_keeps_its_layout(self):
        document = {"version": 1, "note": "n", "schema": {"id": "x"}, "reminders": []}
        reminders = [{"id": "a", "tags": ["friday", "dua"], "event": "JUMUAH"}]
        text = special_json(document, reminders, ["notice"])
        self.assertIn('"tags": ["friday", "dua"],', text)
        self.assertEqual(["version", "note", "notice", "schema", "reminders"], list(json.loads(text)))


class Rotation(unittest.TestCase):
    def test_kinds_take_turns_and_order_is_stable(self):
        items = [{"id": f"q1_{i}", "kind": "verse"} for i in range(30)] + [{"id": f"h{i}", "kind": "hadith"} for i in range(20)]
        order = rotation(items)
        self.assertEqual(order, rotation(list(reversed(items))))
        kinds = [r["kind"] for r in order]
        self.assertFalse(any(len(set(kinds[i:i + 3])) == 1 for i in range(len(kinds) - 2)))


if __name__ == "__main__":
    unittest.main()
