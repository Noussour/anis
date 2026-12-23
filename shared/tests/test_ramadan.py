import datetime
import json
import random
import sys
import unittest
from pathlib import Path

SHARED = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SHARED / "reference"))
from planner import Mushaf  # noqa: E402
from ramadan import LAST, Month, stories  # noqa: E402
from schedule import LAST_NIGHT, log_night, night_number  # noqa: E402

INDEX = json.loads((SHARED / "spec" / "warsh-index.json").read_text())
WARSH = Mushaf(INDEX["lettersUntil"], INDEX["surahEnds"], INDEX["divisionEnds"])


class CheckedMonth(Month):
    """Checks after every step what docs/planner.md promises for every khatma."""

    def look(self, *arguments, **options):
        state = super().look(*arguments, **options)
        step = self.steps[-1]
        tonight = night_number(self.first, datetime.datetime.fromisoformat(step["now"]))
        self.check(state, self.logs[step["person"]], tonight)
        return state

    def check(self, state, logs, tonight):
        test, khatma = self.test, self.khatma
        position = khatma["start"]
        for _, start, end in logs:
            test.assertEqual(start, position, "a recited night starts where the one before it stopped")
            test.assertLessEqual(start, end)
            position = end
        test.assertEqual(state["position"], position)
        test.assertLessEqual(position, khatma["target"])
        recited = [night for night, _, _ in logs]
        test.assertEqual([night["night"] for night in state["nights"]], list(range(1, len(state["nights"]) + 1)))
        test.assertEqual([n["night"] for n in state["nights"] if n["state"] == "RECITED"], recited)
        planned = [night for night in state["nights"] if night["state"] in ("NEXT", "LATER")]
        if position == khatma["target"]:
            test.assertIsNone(state["next"])
            test.assertEqual(planned, [])
            return
        following = max([tonight, 1] + [night + 1 for night in recited])
        if following > LAST_NIGHT:
            test.assertIsNone(state["next"])
            test.assertEqual(planned, [])
            return
        test.assertEqual(state["next"], following, "tonight, or the night after the last one recited")
        test.assertEqual([night["night"] for night in planned],
                         list(range(following, max(khatma["nights"], following) + 1)))
        for night in planned:
            test.assertEqual(night["start"], position, "planned nights touch each other")
            test.assertEqual(len(night["rakaat"]), khatma["rakaat"])
            for end in night["rakaat"]:
                test.assertGreaterEqual(end, position)
                position = end
            test.assertEqual(night["end"], position)
        test.assertEqual(position, khatma["target"], "the plan ends at the target")


class RamadanTest(unittest.TestCase):
    def setUp(self):
        CheckedMonth.test = self

    def test_the_stories_keep_the_rules(self):
        # CheckedMonth compares after every step. One story ends before the last verse.
        ends = [story["steps"][-1]["then"]["status"] for story in stories(WARSH, CheckedMonth)]
        self.assertEqual(ends.count("FINISHED"), len(ends) - 1)

    def test_only_the_corrected_night_and_the_start_of_the_next_one_change(self):
        logs = [(1, 0, 100), (2, 100, 200), (4, 200, 300)]
        self.assertEqual(log_night(0, LAST, logs, 1, 150), [(1, 0, 150), (2, 150, 200), (4, 200, 300)])
        self.assertEqual(log_night(0, LAST, logs, 3, 250), [(1, 0, 100), (2, 100, 200), (3, 200, 250), (4, 250, 300)])
        for night, end in ((1, 201), (2, 99), (4, LAST + 1)):
            with self.assertRaises(ValueError):
                log_night(0, LAST, logs, night, end)

    def test_random_months_keep_the_rules(self):
        self.random_months(range(40))

    def random_months(self, seeds):
        for seed in seeds:
            with self.subTest(seed=seed):
                self.random_month(random.Random(seed))

    def random_month(self, chance):
        start = chance.choice((0, 0, chance.randrange(LAST)))
        month = CheckedMonth(WARSH, "random", nights=chance.choice((29, 30, chance.randint(1, 30))),
                             rakaat=2 * chance.randint(1, 20), start=start,
                             target=chance.choice((LAST, chance.randint(start + 1, LAST))),
                             first=datetime.date(2027, 1, 1) + datetime.timedelta(days=chance.randrange(800)))
        logs = month.logs["Sara"]
        for _ in range(31):
            state = month.look(at=chance.choice(("21:30", "00:10", "11:59", "12:00")))
            event = chance.random()
            if state["next"] and event < 0.7:
                tonight = state["nights"][state["next"] - 1]
                end = chance.choice((tonight["end"], tonight["end"], chance.choice(tonight["rakaat"]),
                                     min(tonight["end"] + chance.randint(1, 300), month.khatma["target"])))
                month.log(tonight["night"], end)
            elif logs and event < 0.8:
                index = chance.randrange(len(logs))
                night, begin, _ = logs[index]
                limit = logs[index + 1][2] if index + 1 < len(logs) else month.khatma["target"]
                month.log(night, chance.randint(begin, limit))
            elif event < 0.9:
                last = max([night for night, _, _ in logs], default=1)
                month.edit(nights=chance.randint(last, 30), rakaat=2 * chance.randint(1, 20))
            logs = month.logs["Sara"]
            month.sleep()


if __name__ == "__main__":
    unittest.main()
