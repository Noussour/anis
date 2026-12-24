"""Khatmas followed evening by evening, with the mistakes of a real month. Java and Swift replay every step.

A step is what one person did at one moment: they saved a night, changed the khatma, or only opened the app. `then` is
what the app must know right after it. docs/planner.md explains the rules.
"""
import datetime
from itertools import groupby

from schedule import log_night, night_number, schedule

EVENING = "21:30"
FIRST_EVENING = datetime.date(2027, 2, 7)
LAST = 6214


class Month:
    def __init__(self, mushaf, name, nights=29, rakaat=8, start=0, target=LAST, first=FIRST_EVENING, people=("Sara",)):
        self.mushaf, self.name, self.first, self.people = mushaf, name, first, people
        self.khatma = {"start": start, "target": target, "nights": nights, "rakaat": rakaat}
        self.logs = {person: [] for person in people}
        self.paused = False
        self.opened = {"name": name, "firstEvening": first.isoformat(), **self.khatma, "people": list(people)}
        self.steps = []
        # The date of this evening. It only moves when the story says so.
        self.today = first

    # What the app knows

    def state(self, person, now):
        return schedule(self.mushaf, **self.khatma, logs=self.logs[person], today=night_number(self.first, now))

    def status(self):
        done = all(any(end >= self.khatma["target"] for _, _, end in logs) for logs in self.logs.values())
        return "FINISHED" if done else "PAUSED" if self.paused else "ACTIVE"

    # What a person does

    def look(self, at=EVENING, person=None, **action):
        """Opens the app. A time before noon is on the date after this evening."""
        time = datetime.time.fromisoformat(at)
        day = self.today + datetime.timedelta(days=time.hour < 12)
        now = datetime.datetime.combine(day, time)
        person = person or self.people[0]
        state = self.state(person, now)
        tonight = next((night for night in state["nights"] if night["state"] == "NEXT"), None)
        self.steps.append({"now": now.isoformat(timespec="minutes"), "person": person, **action, "then": {
            "status": self.status(), "position": state["position"], "next": state["next"],
            "nightsLeft": state["nightsLeft"], "loadChange": state["loadChange"],
            "tonight": [tonight["start"], *tonight["rakaat"]] if tonight else [],
            "nights": " ".join(f"{len(list(same))}{letter}"
                               for letter, same in groupby(night["state"][0] for night in state["nights"]))}})
        return state

    def log(self, night, end, at=EVENING, person=None):
        """Saves a night, or corrects one."""
        person = person or self.people[0]
        self.logs[person] = log_night(self.khatma["start"], self.khatma["target"], self.logs[person], night, end)
        return self.look(at, person, log=[night, end])

    def pray(self, at=EVENING, person=None, rakaat=None, ahead=0):
        """Recites the night the app proposes, or stops after some rak'at of it, or goes on by some verses."""
        now = datetime.datetime.combine(self.today, datetime.time.fromisoformat(EVENING))
        state = self.state(person or self.people[0], now)
        night = state["nights"][state["next"] - 1]
        end = night["rakaat"][rakaat - 1] if rakaat else min(night["end"] + ahead, self.khatma["target"])
        return self.log(night["night"], end, at, person)

    def sleep(self, evenings=1):
        self.today += datetime.timedelta(days=evenings)

    def keep(self, evenings):
        for _ in range(evenings):
            self.pray()
            self.sleep()

    def miss(self, evenings=1):
        """Nothing is recited. The app is opened again on the evening after."""
        self.sleep(evenings)
        self.look()

    def pause(self, paused=True):
        self.paused = paused
        self.look(pause=paused)

    def edit(self, **changes):
        if "firstEvening" in changes:
            self.first = changes["firstEvening"]
        self.khatma.update({name: value for name, value in changes.items() if name != "firstEvening"})
        self.look(edit={name: value if isinstance(value, int) else value.isoformat() for name, value in changes.items()})

    def written(self):
        return {**self.opened, "steps": self.steps,
                "logs": {person: [list(log) for log in logs] for person, logs in self.logs.items()}}


def stories(mushaf, kind=Month):
    """`kind` lets a test check more after every step."""
    months = []

    def month(name, **khatma):
        months.append(kind(mushaf, name, **khatma))
        return months[-1]

    kept = month("every night as planned")
    kept.keep(29)
    kept.look()

    hard = month("thirty nights with every kind of mistake", nights=30)
    hard.keep(3)
    hard.miss()
    hard.pray(at="01:15")  # After midnight: still the fifth night.
    hard.sleep()
    hard.keep(1)
    hard.pray(rakaat=3)
    hard.sleep()
    hard.pray(ahead=60)
    hard.sleep()
    hard.keep(2)
    hard.miss(3)
    hard.pray()
    recited = {night: (start, end) for night, start, end in hard.logs["Sara"]}
    hard.log(4, sum(recited[5]) // 2)  # The missed night gets a part of the night after it.
    hard.log(7, sum(recited[8]) // 2)  # The person had recited more than they said.
    hard.sleep()
    hard.pause()
    hard.sleep(2)
    hard.pause(False)
    hard.keep(3)
    hard.edit(nights=28, rakaat=20)
    hard.keep(2)
    hard.edit(nights=30, rakaat=8)
    hard.keep(9)

    half = month("half of the Quran, without the first and the last night", nights=10, start=3153)
    half.miss()
    half.keep(8)
    half.miss()
    half.pray()  # The reserve night takes everything left.

    early = month("finished early, then corrected", nights=10, start=3153)
    early.keep(1)
    for _ in range(3):
        early.pray(ahead=600)
        early.sleep()
    early.pray(ahead=LAST)
    early.sleep()
    early.look()
    early.log(5, LAST - 40)
    early.keep(1)

    group = month("two people, each at their own pace", nights=4, target=292, people=("Sara", "Omar"))
    group.pray()
    group.pray(person="Omar", rakaat=4)
    group.sleep()
    group.pray(ahead=292)
    group.sleep()
    group.look(person="Omar")
    group.pray(person="Omar")
    group.sleep()
    group.look()
    group.pray(person="Omar")

    clock = month("over the new year, with a clock that is wrong for a while", nights=5, target=789,
                  first=datetime.date(2027, 12, 30))
    clock.keep(1)
    clock.pray(at="00:40")  # The clock already says 2028.
    clock.sleep()
    clock.look(at="11:59")  # The third night lasts until noon, then it is missed.
    clock.sleep()
    clock.look(at="12:00")
    right = clock.today
    clock.today = datetime.date(2027, 12, 1)
    clock.look()
    clock.today = datetime.date(2028, 3, 1)
    clock.look()
    clock.today = right
    clock.look()
    clock.keep(2)

    late = month("the thirty nights are over, then the dates change", nights=3, target=292)
    late.keep(1)
    late.miss(29)
    late.edit(firstEvening=late.today - datetime.timedelta(days=1))
    late.keep(2)
    return [story.written() for story in months]
