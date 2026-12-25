"""Which two surahs to propose for a prayer, so that they change and come back before they are forgotten.

A person says after a prayer whether a surah was recited by heart or with the text. The reasons and the sources are in
docs/everyday-prayer.md. Nothing here says what must be recited.
"""

LADDER = range(114, 77, -1)  # the short surahs, from the last one, in the order in which people often learn them
KNOWN = 3  # times by heart before a surah counts as known
GAPS = (0, 0, 0, 1, 3, 7, 21)  # days before a surah comes back, for each step
DAY = 86400


def rate(step, by_heart):
    """The step after one more recitation."""
    return min(step + 1, len(GAPS) - 1) if by_heart else max(min(step, KNOWN) - 1, 0)


def suggest(memory, now, shown=()):
    """Two surahs in the order of the mushaf. One is being learned, the other is known and waits for the longest time.

    `memory` gives a step and the second of the last recitation for each surah. `shown` were already proposed for this
    prayer, and count as just recited.
    """
    steps = {surah: step for surah, (step, _) in memory.items()}
    last = {surah: at for surah, (_, at) in memory.items()} | {surah: now + i for i, surah in enumerate(shown)}
    learning = [surah for surah in LADDER if steps.get(surah, 0) < KNOWN]
    known = sorted((s for s in steps if steps[s] >= KNOWN), key=lambda s: (last[s] + GAPS[steps[s]] * DAY, -s))
    # Two are learned at a time, or three when nothing is known, so that no surah is in every prayer.
    learning = sorted(learning[:2 if known else 3], key=lambda s: (last.get(s, 0), -s))
    return sorted((learning[:1 if known else 2] + known)[:2])
