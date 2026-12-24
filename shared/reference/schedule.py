"""Reference schedule: which night is recited, missed, next or later. docs/planner.md explains the rules.

A khatma is of one kind. TARAWIH is recited in prayer, night after night, for a month at most. DAILY is read on ordinary
days, for as long as the person wants. In the names of the code a "night" is one part of the plan, also for a day.

`logs` holds what one person really recited: (night, start, end), positions as in planner.py.
`today` is the number of today, counted from the first night. It may be below 1 or above the last one.
"""
from datetime import timedelta

from planner import load_change_percent, plan

# The longest plan a person may choose.
MOST_NIGHTS = {"TARAWIH": 30, "DAILY": 366}
# The last night that can be recited. The ones after the plan are a reserve.
LAST_NIGHT = {"TARAWIH": 30, "DAILY": 999}
# A night of tarawih belongs to its evening until noon the next day, because people pray after midnight. A day of reading
# is a day of the calendar.
STARTS_AT = {"TARAWIH": 12, "DAILY": 0}


def night_number(first, now, kind):
    return ((now - timedelta(hours=STARTS_AT[kind])).date() - first).days + 1


def night_limits(start, target, logs, night):
    """Where a night starts, and how far it may go.

    It starts where the night before it stopped, and may reach the end of the next recited night, else the target.
    """
    before = [last for number, _, last in logs if number < night]
    after = [(number, last) for number, _, last in logs if number > night]
    return max([start] + before), min(after)[1] if after else target


def log_night(start, target, logs, night, end):
    """The nights recited after this one is saved or corrected. The next recited night then starts at its end."""
    first, limit = night_limits(start, target, logs, night)
    if not first <= end <= limit:
        raise ValueError("outside the night")
    result = {number: (number, begin, last) for number, begin, last in logs}
    result[night] = (night, first, end)
    following = min((number for number in result if number > night), default=None)
    if following is not None:
        result[following] = (following, end, result[following][2])
    return [result[number] for number in sorted(result)]


def schedule(mushaf, kind, start, target, nights, rakaat, logs, today):
    logged = {night: (first, last) for night, first, last in logs}
    position = max([start] + [last for _, last in logged.values()])
    result = {"position": position, "next": None, "nightsLeft": 0, "loadChange": 0, "nights": []}
    finished = position >= target
    # Going ahead of the calendar is allowed, going back to a missed night is not planned.
    first_open = max(max(logged, default=0) + 1, min(today, LAST_NIGHT[kind] + 1))

    planned = {}
    if not finished and first_open <= LAST_NIGHT[kind]:
        # After the planned nights, the next one takes everything left.
        left = nights - first_open + 1 if first_open <= nights else 1
        for offset, night in enumerate(plan(mushaf, position, target, left, rakaat)):
            planned[first_open + offset] = night
        result["next"], result["nightsLeft"] = first_open, left
        if first_open > 1:
            result["loadChange"] = load_change_percent(mushaf, start, target, nights, position, left)

    for night in range(1, max([nights] + list(planned) + list(logged)) + 1):
        if night in logged:
            first, last = logged[night]
            result["nights"].append({"night": night, "state": "RECITED", "start": first, "end": last, "rakaat": []})
        elif night in planned:
            result["nights"].append({"night": night, "state": "NEXT" if night == first_open else "LATER", **planned[night]})
        else:
            # Nothing to show. After the end of the khatma it is a free night, before it a missed one.
            state = "FREE" if finished and night > max(logged, default=0) else "MISSED"
            result["nights"].append({"night": night, "state": state, "start": None, "end": None, "rakaat": []})
    return result
