import json
import sys
import unittest
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SHARED / "reference"))
from planner import DIVISION, SURAH, Mushaf, load_change_percent, plan, split  # noqa: E402

INDEX = json.loads((SHARED / "spec" / "warsh-index.json").read_text())
WARSH = Mushaf(INDEX["lettersUntil"], INDEX["surahEnds"], INDEX["divisionEnds"])
LAST = 6214


class PlannerTest(unittest.TestCase):
    def test_index_shape(self):
        self.assertEqual(len(INDEX["lettersUntil"]), LAST + 1)
        self.assertEqual(len(INDEX["surahEnds"]), 114)
        self.assertEqual(INDEX["surahEnds"][-1], LAST)

    def test_every_verse_is_planned_exactly_once(self):
        for nights in range(1, 31):
            for rakaat in (2, 8, 20):
                result = plan(WARSH, 0, LAST, nights, rakaat)
                position = 0
                for night in result:
                    self.assertEqual(night["start"], position)
                    self.assertEqual(len(night["rakaat"]), rakaat)
                    self.assertEqual(night["rakaat"], sorted(night["rakaat"]))
                    self.assertEqual(night["rakaat"][-1], night["end"])
                    position = night["end"]
                self.assertEqual(position, LAST)

    def test_nights_stay_close_to_the_average(self):
        until = WARSH.letters_until
        for nights in (10, 20, 27, 29, 30):
            average = until[LAST] / nights
            for night in plan(WARSH, 0, LAST, nights, 8):
                # Each end may move by 15 percent, so a night can differ by 30 percent at most.
                self.assertLessEqual(abs(until[night["end"]] - until[night["start"]] - average), average * 0.30)

    def test_nights_end_on_a_natural_stop(self):
        for night in plan(WARSH, 0, LAST, 29, 8):
            self.assertIn(WARSH.rank[night["end"]], (DIVISION, SURAH))

    def test_replanning_starts_from_the_real_position(self):
        result = plan(WARSH, 1400, LAST, 18, 8)
        self.assertEqual((result[0]["start"], result[-1]["end"]), (1400, LAST))

    def test_missing_a_night_makes_the_rest_heavier(self):
        tenth = plan(WARSH, 0, LAST, 29, 8)[9]["end"]
        percents = [load_change_percent(WARSH, 0, LAST, 29, tenth, left) for left in (19, 18, 16)]
        self.assertEqual(percents, sorted(percents))
        self.assertGreater(percents[1], 0)

    def test_small_ranges_and_bad_input(self):
        self.assertEqual(split(WARSH, LAST, LAST, 3), [LAST] * 3)
        for start, end, parts in ((5, 4, 1), (-1, 4, 1), (0, LAST + 1, 1), (0, 4, 0)):
            with self.assertRaises(ValueError):
                split(WARSH, start, end, parts)


if __name__ == "__main__":
    unittest.main()
