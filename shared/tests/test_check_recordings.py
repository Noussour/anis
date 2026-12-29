import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[2] / "scripts" / "check_recordings.py"


class CheckRecordingsTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        self.git("init", "--quiet")

    def git(self, *arguments):
        subprocess.run(["git", *arguments], cwd=self.folder, check=True, capture_output=True)

    def check(self, name, content):
        (self.folder / name).write_bytes(content)
        self.git("add", "--force", name)
        done = subprocess.run([sys.executable, str(SCRIPT)], cwd=self.folder, capture_output=True, text=True)
        self.git("rm", "--quiet", "--cached", name)
        self.assertEqual(name in done.stderr, done.returncode == 1)
        return done.returncode

    def test_a_recording_is_refused(self):
        for name in ("a.wav", "B.M4A", "voix d'été.mp3", "memo.qta"):
            self.assertEqual(self.check(name, b""), 1, name)

    def test_a_renamed_recording_is_refused(self):
        for head in (b"RIFF\0\0\0\0WAVEfmt ", b"\0\0\0\x1cftypM4A ", b"ID3\x04", b"fLaC\0", b"OggS\0", b"caff\0\x01"):
            self.assertEqual(self.check("notes.txt", head + b"\0" * 40), 1, head)

    def test_other_files_are_accepted(self):
        for name, content in (("a.txt", b"text\n"), ("empty", b""), ("a.png", b"\x89PNG\r\n\x1a\n"),
                              ("a.webp", b"RIFF\0\0\0\0WEBPVP8 "), ("P01.labels.txt", b"1.0\t1.0\tstop\n")):
            self.assertEqual(self.check(name, content), 0, name)


if __name__ == "__main__":
    unittest.main()
