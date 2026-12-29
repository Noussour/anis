"""Made-up times and positions only: no sound, no Quran text."""
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[2] / "scripts" / "measure_voice.py"
sys.path.insert(0, str(SCRIPT.parent))
from measure_voice import BadFile, measure, position, read_labels, read_output  # noqa: E402
from replay_recordings import parts  # noqa: E402

# Four verses of ten seconds, a stop of twenty seconds, then two more verses.
PRAYER = [(10, "start 36:0"), (20, "36:1"), (30, "36:2"), (40, "36:3"), (50, "36:4"), (50, "stop"),
          (70, "start 36:4"), (80, "36:5"), (90, "36:6"), (90, "stop")]
FOLLOWED = [(12, "36:1:1"), (21, "36:1"), (31, "36:2"), (41, "36:3"), (51, "36:4"), (52, None),
            (74, "36:5:2"), (81, "36:5"), (89.8, "36:6")]


class MeasureVoiceTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)

    def write(self, labels, output, name="P01"):
        text = "".join(f"{time:.6f}\t{time:.6f}\t{label}\n" for time, label in labels)
        (self.folder / f"{name}.labels.txt").write_text(text)
        rows = "".join(f"{time},{place or ''},{'yes' if place else 'no'}\n" for time, place in output)
        (self.folder / f"{name}.output.csv").write_text("time,position,sure\n" + rows)

    def result(self, labels, output):
        self.write(labels, output)
        return measure(read_labels(self.folder / "P01.labels.txt"), read_output(self.folder / "P01.output.csv"))

    def test_positions_are_warsh_boundaries(self):
        self.assertEqual(position("1:0"), (0, 0))
        self.assertEqual(position("2:0"), position("1:7"))
        self.assertEqual(position("114:6"), (6214, 0))
        self.assertLess(position("2:5:3"), position("2:5"))
        self.assertLess(position("2:4"), position("2:5:1"))
        for wrong in ("2:286", "115:1", "0:1", "2", "2:0:1", "2:5:0", "2:5:x", ""):
            with self.assertRaises(ValueError):
                position(wrong)

    def test_good_following(self):
        result = self.result(PRAYER, FOLLOWED)
        self.assertEqual((result.blocks, result.wrong_moves, result.backward), (6, [], 0))
        # The last answer comes 0.2 s before the hand mark. This is the precision of the hand, not a mistake.
        self.assertEqual([round(delay, 1) for delay in result.delays], [1, 1, 1, 1, 1, 0])
        self.assertEqual(result.found_again, [2, 4])
        # Not sure from 10 to 12 and from 70 to 74, out of 60 seconds of recitation. Silence does not count.
        self.assertEqual((result.recited, result.right, result.wrong), (60, 54, 0))

    def test_a_wrong_jump_is_counted_once_and_its_blocks_are_not_on_time(self):
        # SC-006
        result = self.result(PRAYER, [(12, "36:1:1"), (21, "36:4:2"), (31, "36:4:2"), (41, "36:4:2"), (51, "36:4")])
        self.assertEqual(result.wrong_moves, [21])
        self.assertEqual(result.delays, [1, None, None, 1, None, None])
        self.assertGreater(result.wrong, 0)
        self.assertEqual(result.checks()[0][1], False)

    def test_moving_during_the_silence_is_wrong(self):
        result = self.result(PRAYER, FOLLOWED[:5] + [(60, "36:5")])
        self.assertEqual(result.wrong_moves, [60])

    def test_going_beyond_the_passage_is_wrong(self):
        self.assertEqual(self.result(PRAYER, FOLLOWED + [(92, "41:3")]).wrong_moves, [92])

    def test_landing_between_two_passages_is_wrong(self):
        labels = [(0, "start 55:76"), (10, "55:77"), (10, "stop"), (30, "start 77:0"), (40, "77:1"), (40, "stop")]
        self.assertEqual(self.result(labels, [(11, "55:77"), (35, "77:1:1"), (41, "77:1")]).wrong_moves, [])
        result = self.result(labels, [(11, "55:77"), (31, "60:3"), (41, "77:1")])
        self.assertEqual((result.wrong_moves, result.wrong), ([31], 9))

    def test_not_sure_never_moves_the_text(self):
        result = self.result(PRAYER, [(time, None) for time, _ in FOLLOWED])
        self.assertEqual((result.wrong_moves, result.delays, result.found_again), ([], [None] * 6, [None, None]))
        self.assertEqual((result.right, result.wrong), (0, 0))

    def test_late_is_right_for_three_seconds(self):
        result = self.result([(0, "start 36:0"), (10, "36:1"), (20, "36:2"), (20, "stop")],
                             [(0, "36:0"), (15, "36:1"), (24, "36:2")])
        self.assertEqual((result.delays, result.on_time), ([5, 4], 0))
        # Still right until 13, then wrong until the answer of 15.
        self.assertEqual((result.right, result.wrong), (18, 2))

    def test_a_repeated_verse(self):
        labels = [(0, "start 36:0"), (10, "36:1"), (20, "36:2"), (21, "start 36:1"), (30, "36:2"), (40, "36:3"),
                  (40, "stop")]
        kept = self.result(labels, [(1, "36:0"), (10, "36:1"), (20, "36:2"), (40, "36:3")])
        self.assertEqual((kept.blocks, kept.wrong_moves, kept.backward, kept.wrong), (3, [], 0, 0))
        self.assertEqual(len(kept.found_again), 1)
        followed = self.result(labels, [(1, "36:0"), (10, "36:1"), (20, "36:2"), (25, "36:2:2"), (30, "36:2"),
                                        (40, "36:3")])
        self.assertEqual((followed.backward, followed.backward_with_person, followed.wrong_moves), (1, 1, []))
        lost = self.result(PRAYER, FOLLOWED[:4] + [(45, "36:1"), (51, "36:4")])
        self.assertEqual((lost.backward, lost.backward_with_person), (1, 0))

    def test_an_answer_kept_from_before_the_stop_is_not_found_again(self):
        result = self.result(PRAYER, FOLLOWED[:5] + [(72, "36:4"), (82, "36:5")])
        self.assertEqual(result.found_again[1], 12)
        self.assertEqual(result.checks()[2][1], False)

    def test_one_hundred_blocks_are_needed(self):
        # SC-006
        labels = [(0, "start 55:0")] + [(10 * n, f"55:{n}") for n in range(1, 78)] + [(770, "stop")]
        output = [(10 * n - 9, f"55:{n}:1") for n in range(1, 78)]
        output = sorted(output + [(10 * n, f"55:{n}") for n in range(1, 78)])
        one = self.result(labels, output)
        self.assertEqual([passed for _, passed in one.checks()], [None, True, True])
        self.assertEqual([passed for _, passed in (one + one).checks()], [True, True, True])

    def test_mistakes_in_the_files_are_named(self):
        for labels in ([(1, "36:1")], [(1, "start 36:0"), (2, "36:1")], [(1, "start 36:3"), (2, "36:2"), (3, "stop")],
                       [(5, "start 36:0"), (2, "36:1"), (6, "stop")], [(1, "start 36:0"), (2, "36:83"), (3, "stop")],
                       [(1, "stop")], []):
            self.write(labels, [])
            with self.assertRaises(BadFile):
                read_labels(self.folder / "P01.labels.txt")
        for text in ("", "time,position\n", "time,position,sure\n1,36:1,maybe\n", "time,position,sure\n2,,no\n1,,no\n",
                     "time,position,sure\nnan,,no\n", "time,position,sure\n1,,yes\n"):
            path = self.folder / "P01.output.csv"
            path.write_text(text)
            with self.assertRaises(BadFile):
                read_output(path)

    def test_the_command(self):
        self.write(PRAYER, FOLLOWED)
        self.write(PRAYER, FOLLOWED, "P02")
        run = [sys.executable, str(SCRIPT), str(self.folder)]
        done = subprocess.run(run, capture_output=True, text=True, check=True)
        self.assertIn("All 2 recordings", done.stdout)
        self.assertIn("not enough data  no wrong forward move", done.stdout)
        (self.folder / "P02.output.csv").unlink()
        failed = subprocess.run(run, capture_output=True, text=True)
        self.assertEqual(failed.returncode, 1)
        self.assertIn("P02", failed.stderr)

    def test_the_passage_is_what_was_marked(self):
        labels = [(1, "start 55:0"), (9, "55:77"), (9, "stop"), (20, "start 77:0"), (30, "77:2"), (31, "start 77:1"),
                  (40, "77:3:4"), (40, "stop"), (50, "start 77:3"), (60, "77:5"), (60, "stop")]
        self.write(labels, [])
        first, second = position("55:0")[0], position("77:0")[0]
        found = parts(read_labels(self.folder / "P01.labels.txt"))
        self.assertEqual(found, [(first + 1, first + 77), (second + 1, second + 5)])


if __name__ == "__main__":
    unittest.main()
