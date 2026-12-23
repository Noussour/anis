import sqlite3
import unittest
from pathlib import Path

MIGRATIONS = sorted((Path(__file__).resolve().parent.parent / "db" / "user").glob("*.sql"))


def statements(path):
    """Same splitting rule as the Android and iOS runners."""
    lines = [line for line in path.read_text(encoding="utf-8").splitlines() if not line.lstrip().startswith("--")]
    current = []
    for line in lines:
        current.append(line)
        if line.rstrip().endswith(";"):
            yield "\n".join(current)
            current = []
    if "".join(current).strip():
        raise ValueError(f"{path.name}: last statement has no semicolon")


class UserSchemaTest(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.addCleanup(self.db.close)
        for path in MIGRATIONS:
            for statement in statements(path):
                self.db.execute(statement)
        self.db.execute("PRAGMA foreign_keys = ON")
        self.leader, self.member = self.user("leader@example.test"), self.user("member@example.test")

    def user(self, email):
        return self.db.execute(
            "INSERT INTO user (display_name, email, password_hash, password_salt, password_iterations) VALUES (?,?,?,?,?)",
            ("Test", email, b"h", b"s", 600000)).lastrowid

    def group(self):
        group = self.db.execute("INSERT INTO khatma_group (name, leader_id) VALUES ('Family', ?)", (self.leader,)).lastrowid
        self.db.execute("INSERT INTO membership (group_id, user_id) VALUES (?,?)", (group, self.member))
        return group

    def khatma(self, **changes):
        row = {"owner_id": self.leader, "group_id": None, "name": "Ramadan", "start_date": "2027-02-07",
               "nights": 29, "rakaat": 8, **changes}
        return self.db.execute(
            f"INSERT INTO khatma ({', '.join(row)}) VALUES ({', '.join('?' * len(row))})", tuple(row.values())).lastrowid

    def rejects(self, action, *args, **kwargs):
        with self.assertRaises(sqlite3.IntegrityError):
            action(*args, **kwargs)

    def count(self, table):
        return self.db.execute(f"SELECT count(*) FROM {table}").fetchone()[0]

    def test_email_is_unique_without_case_and_has_a_format(self):
        self.rejects(self.user, "LEADER@example.test")
        for bad in ("", "name", "a@b", "@example.test"):
            self.rejects(self.user, bad)

    def test_only_one_session(self):
        self.db.execute("INSERT INTO session (id, user_id) VALUES (1, ?)", (self.leader,))
        self.rejects(self.db.execute, "INSERT INTO session (id, user_id) VALUES (2, ?)", (self.member,))

    def test_khatma_rules(self):
        self.khatma()
        for bad in ({"nights": 0}, {"nights": 31}, {"rakaat": 7}, {"rakaat": 0}, {"name": "  "}, {"status": "LATE"},
                    {"start_date": "2027-02-30"}, {"start_date": "7/2/2027"}, {"owner_id": None},
                    {"group_id": self.group()}, {"start_verse": 6214}, {"target_verse": 6215}, {"riwaya": "hafs"}):
            with self.subTest(bad):
                self.rejects(self.khatma, **bad)

    def test_roles(self):
        group = self.group()
        roles = dict(self.db.execute("SELECT user_id, role FROM group_role WHERE group_id = ?", (group,)))
        self.assertEqual(roles, {self.leader: "LEADER", self.member: "MEMBER"})

    def test_leader_must_hand_over_before_leaving(self):
        group = self.group()
        self.rejects(self.db.execute, "DELETE FROM user WHERE id = ?", (self.leader,))
        self.db.execute("UPDATE khatma_group SET leader_id = ? WHERE id = ?", (self.member, group))
        self.db.execute("DELETE FROM user WHERE id = ?", (self.leader,))
        self.assertEqual(self.db.execute("SELECT role FROM group_role").fetchall(), [("LEADER",)])

    def test_deleting_an_account_removes_its_data(self):
        self.db.execute("INSERT INTO session (id, user_id) VALUES (1, ?)", (self.leader,))
        khatma = self.khatma()
        night = self.db.execute("INSERT INTO night_log (khatma_id, user_id, night, start_verse, end_verse) VALUES (?,?,1,0,153)",
                                (khatma, self.leader)).lastrowid
        self.db.execute("INSERT INTO rakaa_log (night_log_id, rakaa, end_verse) VALUES (?,1,31)", (night,))
        self.db.execute("DELETE FROM user WHERE id = ?", (self.leader,))
        for table in ("session", "khatma", "night_log", "rakaa_log"):
            self.assertEqual(self.count(table), 0, table)

    def test_night_log_rules(self):
        khatma = self.khatma()
        insert = "INSERT INTO night_log (khatma_id, user_id, night, start_verse, end_verse) VALUES (?,?,?,?,?)"
        self.db.execute(insert, (khatma, self.leader, 1, 0, 153))
        for bad in ((khatma, self.leader, 1, 153, 200), (khatma, self.leader, 2, 200, 153),
                    (khatma, self.leader, 31, 0, 1), (999, self.leader, 2, 0, 1)):
            with self.subTest(bad):
                self.rejects(self.db.execute, insert, bad)


if __name__ == "__main__":
    unittest.main()
