"""Find where a person is in a known passage, from the letters a speech model hears.

The model gives the letters of the last seconds of sound. They are compared with the passage near the last known
place first, because many verses look like each other. Only when they are not there, and only if the follower may search,
they are compared with the whole passage, which can be the whole Quran. The numbers were chosen on real recordings: see
docs/voice-following.md. No text is ever corrected or judged here.
"""

FOLD = str.maketrans({"أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ٲ": "ا", "ٳ": "ا", "ى": "ي", "ئ": "ي", "ے": "ي",
                      "ی": "ي", "ؤ": "و", "ة": "ه", "ک": "ك"})
LETTERS = set("ءابتثجحخدذرزسشصضطظعغفقكلمنهوي")

BACK, AHEAD = 120, 250  # letters compared around the last place
SHORTEST = 10  # fewer letters than this say nothing
LONGEST = 64  # the last ones are enough, and each of them fits in one bit of a number
MOST_ERRORS = 0.3  # part of the letters that may differ
DISTANCE_COST = 0.001  # for each letter between the last place and the new one, so that the nearest verse wins
FAR, BEHIND = 25, 20  # a move longer than this must be confirmed longer
FAR_LETTERS = 24
CONFIRM, CONFIRM_FAR = 2, 4  # answers in a row that must agree
AGREE_BACK, AGREE_AHEAD = 6, 30
JOINED = 10  # letters that may be missing between the last place and what was heard, when a person simply goes on
SKIPPED = 4  # letters without which the band still goes on: with more, it starts at the words that were heard
SURE_ERRORS, SURE_CLEAR = 0.25, 0.1  # to believe a long move that goes on from the last place as fast as a short one
NEARLY = 2  # the last letters of a verse are often not heard
WAIT = 3.5  # seconds at the end of a verse without a pause and without the next verse
SEARCH_LETTERS, CONFIRM_SEARCH = 16, 3  # to find a person anywhere
CLEAR = 0.15  # part of the letters by which every other place must be worse
ELSEWHERE = 0.15  # added to the places away from the page or from the last place, so that the nearest verse wins
AROUND = 1500  # letters around the last place that are not elsewhere
OPENING_ERRORS, CONFIRM_OPENING = 0.25, 4  # to be sure that Al-Fatiha is heard
OPENING_GAP = 20  # seconds without Al-Fatiha before it can be the one of another rak'a

PIECES, RECENT, SOFTER = 70, 3, 12  # of 0.1 second, and decibels
ROOM, SPOKEN, LOUDER = 300, 15, 6  # the same: to know the noise of the room, and a voice in it


def letters(text):
    """The letters as the model writes them, without marks, spaces and numbers."""
    return "".join(c for c in text.translate(FOLD) if c in LETTERS)


def lit(text, start, band):
    """The characters of `text` to put the band behind: whole words, from the first to the last one with a letter of
    `band`. `start` is the number of letters before `text`. None when there is no such word.

    The number of a verse goes with the word before it, and any other sign with the word after it.
    """
    found, place = None, 0
    for word in text.split(" "):
        count = len(letters(word))
        first, last = start, start + count
        if not count:
            first, last = (start - 1, start) if "٠" <= word[:1] <= "٩" else (start, start + 1)
        if word and first < band[1] and last > band[0]:
            found = found[0] if found else place, place + len(word)
        start, place = start + count, place + len(word) + 1
    return found


def costs(heard, text):
    """Fewest changes between `heard` and any part of `text` that ends at each letter, from before the first one.

    Each column of the usual table is kept in the bits of two numbers (Myers, 1999, doi.org/10.1145/316542.316550),
    so that the whole Quran takes a few milliseconds on a phone.
    """
    full, high = (1 << len(heard)) - 1, 1 << (len(heard) - 1)
    places = {}
    for i, letter in enumerate(heard):
        places[letter] = places.get(letter, 0) | 1 << i
    more, less, cost = full, 0, len(heard)
    result = [cost]
    for letter in text:
        same = places.get(letter, 0)
        down = same | less
        across = (((same & more) + more) ^ more) | same
        up, lower = less | ~(across | more), more & across
        cost += 1 if up & high else -1 if lower & high else 0
        result.append(cost)
        up, lower = up << 1, lower << 1
        more, less = (lower | ~(down | up)) & full, up & down & full
    return result


class Pause:
    """Says whether the voice pauses: the last 0.3 seconds are much softer than the loud parts of the last 7."""

    def __init__(self):
        self.levels = []

    def add(self, decibels):
        self.levels = [*self.levels[1 - ROOM:], decibels]

    @property
    def is_pause(self):
        ordered = sorted(self.levels[-PIECES:])
        return not ordered or max(self.levels[-RECENT:]) < ordered[(len(ordered) - 1) * 4 // 5] - SOFTER

    @property
    def is_voice(self):
        """Something in the last 1.5 seconds was louder than the room, which is the softest tenth of the last 30 seconds.
        Without it, what the model writes was said by nobody: in silence it can invent whole sentences."""
        ordered = sorted(self.levels)
        return bool(ordered) and max(self.levels[-SPOKEN:]) >= ordered[(len(ordered) - 1) // 10] + LOUDER


class Follower:
    """`position` counts the letters recited since the start of the passage. `verse` is the verse being recited, and
    the number of verses once everything is finished.

    `common` are verses whose words a person also says outside them, like the words before a recitation. Hearing them
    does not say where the person is.

    `opening` holds the letters of Al-Fatiha when it is said before each part but is not in the passage, and `parts` the
    first verse of each part. It never moves the text to itself. Heard once more, it says that the next part begins, even
    when the end of the last one was not heard.
    """

    def __init__(self, verses, common=(), searches=False, opening="", parts=(0,)):
        self.passage = "".join(verses)
        self.ends = []
        for verse in verses:
            self.ends.append((self.ends[-1] if self.ends else 0) + len(verse))
        self.common, self.searches = [(self.start(v), self.ends[v]) for v in common], searches
        self.opening, self.parts = opening, parts
        self.opened, self.heard_opening, self.agreed_opening = None, None, 0
        self.move(0)

    def start(self, verse):
        return self.ends[verse - 1] if verse else 0

    def move(self, position):
        """The person moved the text by hand."""
        self.position = position
        self.first = None  # The first letter that was heard without a gap until `position`
        self.verse = self._finished(position)
        self.last, self.agreed, self.since = position, 0, None
        self.last_far, self.agreed_far = position, 0
        self.span = None

    def look(self, first, last):
        """The person starts anywhere, probably between these letters. Nothing is known until the place is found."""
        self.move(first)
        self.span = first, last + AHEAD

    @property
    def is_looking(self):
        return self.span is not None

    @property
    def place(self):
        """The letter to show: never in the next verse before the current one is surely finished."""
        if self.verse == len(self.ends):
            return self.ends[-1]
        return min(max(self.position, self.start(self.verse)), self.ends[self.verse] - 1)

    @property
    def band(self):
        """The letters to show as recited: from the first one heard in the verse to the last one, and at least one.
        A word that was not heard yet is outside, and nothing says that it is missing."""
        verse = min(self.verse, len(self.ends) - 1)
        if verse and self.first is not None and self.position <= self.start(verse) + NEARLY:
            verse -= 1  # It is finished, and nothing of the next one was heard: the band waits there.
        start, end = self.start(verse), self.ends[verse]
        place = min(max(self.position, start), end - 1)
        first = min(max(place if self.first is None else self.first, start), place)
        return first, end if place == end - 1 else max(place, first + 1)

    def arrive(self, position, count):
        """The last `count` letters before this place were heard."""
        first = max(0, position - count)
        self.first = first if self.first is None or first > self.position + SKIPPED else min(self.first, first)
        self.position = position

    def hear(self, heard, is_pause, now):
        """`heard` is what the model wrote for the last 7 seconds. `now` is in seconds. Returns whether it was found."""
        found = self._locate(heard)
        self._listen_for_opening(heard, found, now)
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

    def _listen_for_opening(self, heard, found, now):
        heard = heard[-LONGEST:]
        if found or not self.opening or len(heard) < FAR_LETTERS or (
                min(costs(heard, self.opening)) / len(heard) > OPENING_ERRORS):
            self.agreed_opening = 0
            return
        self.agreed_opening += 1
        if self.agreed_opening < CONFIRM_OPENING:
            return
        is_new = self.heard_opening is None or now - self.heard_opening >= OPENING_GAP
        self.heard_opening = now
        if not is_new:
            return
        part = max(sum(self.start(first) <= self.position for first in self.parts) - 1, 0)
        first = self.start(self.parts[part])
        is_last = part + 1 == len(self.parts)
        end = self.ends[-1] if is_last else self.start(self.parts[part + 1])
        # Without an earlier opening, half of the part says that it was recited.
        if not is_last and (self.opened == part or self.opened is None and 2 * (self.position - first) >= end - first):
            part += 1
            self.move(end)
        self.opened = part

    def _finished(self, position):
        return sum(end <= position for end in self.ends)

    def _locate(self, heard):
        if len(heard) > SHORTEST + 1:
            heard = heard[1:]  # The window cuts the first letter.
        heard = heard[-LONGEST:]
        if len(heard) < SHORTEST:
            self.agreed = self.agreed_far = 0
            return False
        if not self.span and self._is_near(heard):
            self.agreed_far = 0
            return True
        self.agreed = 0
        return self.searches and self._search(heard)

    def _is_near(self, heard):
        first = max(0, self.position - BACK)
        near = costs(heard, self.passage[first:self.position + AHEAD])
        best = min(range(len(near)), key=lambda j: (
            near[j] / len(heard) + DISTANCE_COST * abs(first + j - self.position), j))
        end = first + best
        is_far = end > self.position + FAR or end < self.position - BEHIND
        if near[best] / len(heard) > MOST_ERRORS or (is_far and self._is_common(end, len(heard))):
            return False
        self.agreed, self.last = self.agreed + 1 if self.agreed and self._agrees(end, self.last) else 1, end
        # After words that were not understood, a person who simply went on is far too.
        goes_on = self.position < end <= self.position + len(heard) + JOINED
        other = min(near[:max(0, best - AGREE_AHEAD)] + near[best + AGREE_AHEAD + 1:], default=len(heard))
        is_sure = goes_on and near[best] / len(heard) <= SURE_ERRORS and (
            (other - near[best]) / len(heard) >= SURE_CLEAR)
        if self.agreed >= (CONFIRM_FAR if is_far and not is_sure else CONFIRM) and (
                not is_far or len(heard) >= FAR_LETTERS):
            self.arrive(end, len(heard))
        return True

    def _search(self, heard):
        """Looks in the whole passage. A place must be much better than every other one, and more so when it is far."""
        first, last = self.span or (self.position - AROUND, self.position + AROUND)
        everywhere = costs(heard, self.passage)
        scores = [cost / len(heard) + (0 if first <= j <= last else ELSEWHERE) for j, cost in enumerate(everywhere)]
        end = min(range(len(scores)), key=lambda j: (scores[j], j))
        other = min(scores[:max(0, end - AGREE_AHEAD)] + scores[end + AGREE_AHEAD + 1:], default=1)
        if everywhere[end] / len(heard) > MOST_ERRORS or other - scores[end] < CLEAR or self._is_common(end, len(heard)):
            self.agreed_far = 0
            return False
        self.agreed_far = self.agreed_far + 1 if self.agreed_far and self._agrees(end, self.last_far) else 1
        self.last_far = end
        if self.agreed_far < CONFIRM_SEARCH or len(heard) < SEARCH_LETTERS:
            return False
        self.move(end)
        self.arrive(end, len(heard))
        return True

    def _is_common(self, end, count):
        """The end of what was heard, or the middle, because the end can be a few letters too far."""
        return any(first < place <= last for first, last in self.common for place in (end, end - count // 2))

    @staticmethod
    def _agrees(end, last):
        return -AGREE_BACK <= end - last <= AGREE_AHEAD


class PrayerFollower:
    """Follows an everyday prayer. The person is expected in the verses proposed for it, and may recite others.

    `chosen` follows the proposed verses. While it does not find the person, `whole` looks for them in the whole Quran,
    with its own rules: a place must be clearly better than every other one, and Al-Fatiha never counts. `starts` says
    where each part of the proposed verses begins in the whole Quran, in letters.

    A place inside the proposed verses moves the text there. Any other one leaves them, for the rest of the prayer: from
    then on `whole` follows alone, and finds the proposed verses too if the person comes back to them.
    """

    def __init__(self, chosen, whole, starts):
        self.chosen, self.whole, self.starts, self.has_left = chosen, whole, starts, False
        self._expect()

    @property
    def current(self):
        return self.whole if self.has_left else self.chosen

    def move(self, position):
        self.current.move(position)
        self._expect()

    def hear(self, heard, is_pause, now):
        if self.has_left:
            return self.whole.hear(heard, is_pause, now)
        if self.chosen.hear(heard, is_pause, now):
            self._expect()
            return True
        if not self.whole.hear(heard, is_pause, now):
            return False
        here = self._in_chosen(self.whole.position)
        if here is None:
            self.has_left = True
        else:
            self.chosen.move(here)
            self.chosen.arrive(here, self.whole.position - self.whole.first)
            self._expect()
        return True

    def _parts(self):
        """Where each part starts in the proposed verses and in the whole Quran, and its number of letters."""
        firsts = [self.chosen.start(verse) for verse in self.chosen.parts]
        for first, end, start in zip(firsts, [*firsts[1:], self.chosen.ends[-1]], self.starts):
            yield first, start, end - first

    def _expect(self):
        """The verses of the current part are a little more probable than the others."""
        if not self.has_left:
            first, start, count = [part for part in self._parts() if part[0] <= self.chosen.position][-1]
            self.whole.look(start, start + count)

    def _in_chosen(self, place):
        return next((first + place - start for first, start, count in self._parts() if 0 < place - start <= count), None)
