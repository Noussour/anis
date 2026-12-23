"""Reference khatma planner. docs/planner.md explains the rules; Java and Swift must match it.

Positions are verse boundaries: 0 is before the first verse, N is after the last one.
Only integers are used, so every language gives the same answer.
"""

SURAH, DIVISION, VERSE = 2, 1, 0


class Mushaf:
    def __init__(self, letters_until, surah_ends, division_ends):
        self.letters_until = letters_until
        self.rank = [VERSE] * len(letters_until)
        for position in division_ends:
            self.rank[position] = DIVISION
        for position in surah_ends:
            self.rank[position] = SURAH


def split(mushaf, start, end, parts):
    """Cut the verses between two boundaries into `parts` near-equal pieces. Returns the piece ends."""
    if parts < 1 or not 0 <= start <= end < len(mushaf.letters_until):
        raise ValueError("invalid range")
    until = mushaf.letters_until
    base, total = until[start], until[end] - until[start]
    stops, previous = [], start
    for part in range(1, parts):
        # Everything is multiplied by `parts` to stay in integers.
        ideal = total * part
        best, best_key = previous, None
        for position in range(previous, end + 1):
            distance = abs((until[position] - base) * parts - ideal)
            near = distance * 100 <= total * 15
            key = (-(mushaf.rank[position] if near else VERSE), distance, position)
            if best_key is None or key < best_key:
                best, best_key = position, key
            if (until[position] - base) * parts > ideal and not near:
                break
        stops.append(best)
        previous = best
    return stops + [end]


def plan(mushaf, start, target, nights, rakaat):
    """Nights, each with its rak'a ends. Replanning is the same call from the real position."""
    result = []
    for end in split(mushaf, start, target, nights):
        result.append({"start": start, "end": end, "rakaat": split(mushaf, start, end, rakaat)})
        start = end
    return result


def load_change_percent(mushaf, start, target, nights, position, nights_left):
    """How much heavier (or lighter) each remaining night is, rounded half up."""
    until = mushaf.letters_until
    planned = (until[target] - until[start]) * nights_left
    actual = (until[target] - until[position]) * nights
    return ((actual - planned) * 200 + planned) // (2 * planned)
