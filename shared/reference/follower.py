"""Find where a person is in a known passage, from the letters a speech model hears.

The model gives the letters of the last seconds of sound. They are compared with the passage near the last known
place only, never with the whole Quran, because many verses look like each other. The numbers were chosen on real
recordings: see docs/voice-following.md. No text is ever corrected or judged here.
"""

FOLD = str.maketrans({"أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ٲ": "ا", "ٳ": "ا", "ى": "ي", "ئ": "ي", "ے": "ي",
                      "ی": "ي", "ؤ": "و", "ة": "ه", "ک": "ك"})
LETTERS = set("ءابتثجحخدذرزسشصضطظعغفقكلمنهوي")

BACK, AHEAD = 120, 250  # letters compared around the last place
SHORTEST = 10  # fewer letters than this say nothing
MOST_ERRORS = 0.3  # part of the letters that may differ
DISTANCE_COST = 0.001  # for each letter between the last place and the new one, so that the nearest verse wins
FAR, BEHIND = 25, 20  # a move longer than this must be confirmed longer
FAR_LETTERS = 24
CONFIRM, CONFIRM_FAR = 2, 4  # answers in a row that must agree
AGREE_BACK, AGREE_AHEAD = 6, 30
NEARLY = 2  # the last letters of a verse are often not heard
WAIT = 3.5  # seconds at the end of a verse without a pause and without the next verse
LOOK_LETTERS, CONFIRM_LOOK = 16, 3  # to find where a person starts on a page
CLEAR = 0.1  # part of the letters by which every other place on the page must be worse

PIECES, RECENT, SOFTER = 70, 3, 12  # of 0.1 second, and decibels


def letters(text):
    """The letters as the model writes them, without marks, spaces and numbers."""
    return "".join(c for c in text.translate(FOLD) if c in LETTERS)


class Pause:
    """Says whether the voice pauses: the last 0.3 seconds are much softer than the loud parts of the last 7."""

    def __init__(self):
        self.levels = []

    def add(self, decibels):
        self.levels = [*self.levels[1 - PIECES:], decibels]

    @property
    def is_pause(self):
        ordered = sorted(self.levels)
        return not ordered or max(self.levels[-RECENT:]) < ordered[(len(ordered) - 1) * 4 // 5] - SOFTER


class Follower:
    """`position` counts the letters recited since the start of the passage. `verse` is the verse being recited, and
    the number of verses once everything is finished."""

    def __init__(self, verses):
        self.passage = "".join(verses)
        self.ends = []
        for verse in verses:
            self.ends.append((self.ends[-1] if self.ends else 0) + len(verse))
        self.move(0)

    def start(self, verse):
        return self.ends[verse - 1] if verse else 0

    def move(self, position):
        """The person moved the text by hand."""
        self.position = position
        self.verse = self._finished(position)
        self.last, self.agreed, self.since = position, 0, None
        self.span = None

    def look(self, first, last):
        """The person starts anywhere between these letters. Nothing is known until the place is found."""
        self.move(first)
        self.span = first, min(last + AHEAD, len(self.passage))

    @property
    def is_looking(self):
        return self.span is not None

    @property
    def place(self):
        """The letter to show: never in the next verse before the current one is surely finished."""
        if self.verse == len(self.ends):
            return self.ends[-1]
        return min(max(self.position, self.start(self.verse)), self.ends[self.verse] - 1)

    def hear(self, heard, is_pause, now):
        """`heard` is what the model wrote for the last 7 seconds. `now` is in seconds. Returns whether it was found."""
        found = self._locate(heard)
        reached = self._finished(self.position + NEARLY)
        sure = self._finished(self.position - NEARLY - 1)
        if reached > max(sure, self.verse):
            self.since = now if self.since is None else self.since
            if is_pause or now - self.since >= WAIT:
                sure, self.since = reached, None
        else:
            self.since = None
        if sure > self.verse or self.position < self.start(self.verse) - NEARLY - 2:
            self.verse = sure
        return found

    def _finished(self, position):
        return sum(end <= position for end in self.ends)

    def _locate(self, heard):
        if len(heard) > SHORTEST + 1:
            heard = heard[1:]  # The window cuts the first letter.
        if len(heard) < SHORTEST:
            self.agreed = 0
            return False
        first, last = self.span or (max(0, self.position - BACK), self.position + AHEAD)
        near = self.passage[first:last]
        # Fewest changes between what was heard and any part of the passage that ends at each letter.
        costs = [0] * (len(near) + 1)
        for i, letter in enumerate(heard, start=1):
            previous, costs = costs, [i]
            for j, expected in enumerate(near):
                costs.append(min(previous[j] + (letter != expected), previous[j + 1] + 1, costs[j] + 1))
        if self.span:
            return self._look(first, costs, len(heard))
        best = min(range(len(costs)), key=lambda j: (
            costs[j] / len(heard) + DISTANCE_COST * abs(first + j - self.position), j))
        if costs[best] / len(heard) > MOST_ERRORS:
            self.agreed = 0
            return False
        end = first + best
        self._agree(end)
        is_far = end > self.position + FAR or end < self.position - BEHIND
        if self.agreed >= (CONFIRM_FAR if is_far else CONFIRM) and (not is_far or len(heard) >= FAR_LETTERS):
            self.position = end
        return True

    def _look(self, first, costs, count):
        best = min(range(len(costs)), key=lambda j: (costs[j], j))
        others = [cost for j, cost in enumerate(costs) if abs(j - best) > AGREE_AHEAD]
        # A verse that is twice on the page says nothing alone.
        if costs[best] / count > MOST_ERRORS or (min(others, default=count) - costs[best]) / count < CLEAR:
            self.agreed = 0
            return False
        self._agree(first + best)
        if self.agreed < CONFIRM_LOOK or count < LOOK_LETTERS:
            return False
        self.position, self.span = self.last, None
        return True

    def _agree(self, end):
        agrees = self.agreed and -AGREE_BACK <= end - self.last <= AGREE_AHEAD
        self.agreed, self.last = self.agreed + 1 if agrees else 1, end
