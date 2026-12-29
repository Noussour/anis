"""Find where a person is in a known passage, from the letters a speech model hears.

The model knows the Quran, and often writes the rest of a verse before it is said. So a letter counts only once its time
in the sound holds still. All the letters help to know the verse, and only the ones that count say how far the person is.
They are followed one by one near the last place. Only when they are not there, and only if the follower may search,
they are compared with the whole passage, which can be the whole Quran. The numbers were chosen on real recordings: see
docs/voice-following.md. No text is ever corrected or judged here.
"""

FOLD = str.maketrans({"أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ٲ": "ا", "ٳ": "ا", "ى": "ي", "ئ": "ي", "ے": "ي",
                      "ی": "ي", "ؤ": "و", "ة": "ه", "ک": "ك"})
LETTERS = set("ءابتثجحخدذرزسشصضطظعغفقكلمنهوي")

AHEAD = 250  # letters after the page where a person can also start
LONGEST = 64  # the last letters are enough for a search, and each of them fits in one bit of a number
MOST_ERRORS = 0.3  # part of the letters that may differ in a search
FAR_LETTERS = 24  # to hear Al-Fatiha
AGREE_BACK, AGREE_AHEAD = 6, 30

# How well a path of letters fits, in hundredths of a letter. Whole numbers are the same in every language.
FITS, OTHER, GAP, HELD = 100, 200, 150, 20  # the right letter, another one, one too many or too few, one held long
MOST = 1000  # what was said long ago does not hide what is said now
INSIDE, AWAY, NEAR = 100, 300, 400  # to start inside a word, or further than this number of letters
DISTANCE = 300  # at most, 1 for each letter from the last place: the nearest verse wins
ALIVE, KNOWN, SURE, CLEAR_PATH = 300, 400, 800, 200  # to go on, to start where the text is, to go elsewhere, and by how much
SAME_ENDS = 3  # letters between two ends of the same place
STEP_BACK, STEP_AHEAD = 2, 30  # letters: a path that goes on
FEW, TIMES = 3, 3  # letters that count, or answers that agree, before going elsewhere
MISSED, LONG = 6, 20  # after more letters than this that were not in the passage, a new place needs a longer path
QUIET = 3  # answers in a pause, after which a new start is as probable as going on
FRAME, SHIFT = 1500, 500  # letters followed on each side, and how far the place goes before they move with it
SKIPPED = 4  # letters without which the band still goes on: with more, it starts at the words that were heard
NEARLY = 2  # the last letters of a verse are often not heard
WAIT = 3.5  # seconds at the end of a verse without a pause and without the next verse
SEARCH_LETTERS, SEARCH_SECONDS = 16, 1  # to find a person anywhere
CLEAR = 0.15  # part of the letters by which every other place must be worse
ELSEWHERE = 0.15  # added to the places away from the page or from the last place, so that the nearest verse wins
AROUND = 1500  # letters around the last place that are not elsewhere
OPENING_ERRORS, OPENING_SECONDS = 0.25, 1.5  # to be sure that Al-Fatiha is heard
OPENING_GAP = 20  # seconds without Al-Fatiha before it can be the one of another rak'a

KEPT = 8  # seconds of letters for a search
# In hundredths of a second: how long a letter must hold still, how much it may move meanwhile, and how much it can move
# between two answers and be the same one
SETTLED, STILL, SAME = 40, 10, 45
CUT = 4  # the same, for the first letters of a window when all the ones that count have left it
PIECES, RECENT, SOFTER = 70, 3, 12  # of 0.1 second, and decibels
ROOM, SPOKEN, LOUDER = 300, 15, 6  # the same: to know the noise of the room, and a voice in it


def letters(text):
    """The letters as the model writes them, without marks, spaces and numbers."""
    return "".join(c for c in text.translate(FOLD) if c in LETTERS)


def words(text):
    """The letters, with one space between the words. A word without letters, like a number, does not count."""
    return " ".join(filter(None, map(letters, text.split(" "))))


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


class Transcript:
    """Follows each letter from one window of sound to the next, and says which ones were really said.

    The model writes a verse that it knows before its end is said, with the last letters pressed together at the end of
    the sound. When more is heard, those letters move. The ones that were said stay where they are. The same happens at
    the start of a window, where the sound is cut.
    """

    def __init__(self):
        self.written = []  # letter, time, where it began to hold still, since when, and whether it counts
        self.end = -CUT - 1  # the time of the last letter that counts

    def add(self, written, start, now):
        """`written` holds what the model wrote, with its time in the window. The window starts at `start`. Returns the
        letters that count from now on, and the ones after them that are only a guess."""
        now = round(100 * now)
        new = [[c, time, time, now, False]
               for text, seconds in written for time in [round(100 * start) + round(100 * seconds)] for c in letters(text)]
        last = -1
        for before, after in self._same(self.written, new):
            letter, old = new[after], self.written[before]
            if abs(letter[1] - old[2]) <= STILL:
                letter[2:4] = old[2:4]
            letter[4] = old[4]
            last = after if letter[4] else last
        if last >= 0:
            self.end = max(self.end, new[last][1])
        said, guess = "", ""
        for letter in new[last + 1:]:
            if last < 0 and letter[1] <= self.end + CUT:
                continue
            if now - letter[3] >= SETTLED:
                letter[4], self.end = True, letter[1]
                said, guess = said + guess + letter[0], ""
            else:
                guess += letter[0]
        self.written = new
        return said, guess

    @staticmethod
    def _same(old, new):
        """The pairs of letters that are the same in two windows: in the same order, and as near as possible."""
        best = [[0] * (len(new) + 1) for _ in range(len(old) + 1)]
        for i in range(len(old) - 1, -1, -1):
            for j in range(len(new) - 1, -1, -1):
                apart = abs(old[i][1] - new[j][1])
                both = best[i + 1][j + 1] + 100 - apart if old[i][0] == new[j][0] and apart <= SAME else 0
                best[i][j] = max(best[i + 1][j], best[i][j + 1], both)
        i, j, pairs = 0, 0, []
        while i < len(old) and j < len(new):
            if best[i][j] == best[i + 1][j]:
                i += 1
            elif best[i][j] == best[i][j + 1]:
                j += 1
            else:
                pairs.append((i, j))
                i, j = i + 1, j + 1
        return pairs


class Paths:
    """How well the letters fit each place around the last one, when a person can stop anywhere and go on from another
    place. A place is the number of letters before it, and `begins` says where the path to it began."""

    def __init__(self, first, last):
        self.first, self.fits, self.begins = first, [0] * (last - first + 1), list(range(first, last + 1))
        self.reached = None  # Where each path was when the guess began, or -1 when it began in the guess
        self.letter = ""

    def guess(self):
        """The same paths, to go on with letters that do not count yet."""
        copy = Paths(self.first, self.first)
        copy.fits, copy.begins, copy.letter = self.fits, self.begins, self.letter
        copy.reached = list(range(self.first, self.first + len(self.fits)))
        return copy

    def hear(self, letter, text, starts, near):
        fits, begins, reached = [0], [self.first], [-1]
        is_held, self.letter = letter == self.letter, letter
        before = self.reached or self.begins
        for i in range(len(self.fits) - 1):
            place = self.first + i
            fit, begin, at = self.fits[i], self.begins[i], before[i]
            start = (0 if place in starts else -INSIDE) - (AWAY if abs(place - near) >= NEAR else 0)
            if start > fit:
                fit, begin, at = start, place, -1
            is_right = text[place] == letter
            fit += FITS if is_right else -OTHER
            more = self.fits[i + 1] - (HELD if is_held and is_right else GAP)
            if more > fit:
                fit, begin, at = more, self.begins[i + 1], before[i + 1]
            if fits[i] - GAP > fit:
                fit, begin, at = fits[i] - GAP, begins[i], reached[i]
            if fit <= 0:
                fit, begin, at = 0, place + 1, -1
            fits.append(min(fit, MOST))
            begins.append(begin)
            reached.append(at)
        self.fits, self.begins = fits, begins
        self.reached = reached if self.reached else None

    def rest(self):
        """The voice paused."""
        self.fits = [fit // 2 for fit in self.fits]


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

    `verses` hold the letters of each verse, as `words` writes them: the spaces only say where a person may start again.

    `common` are verses whose words a person also says outside them, like the words before a recitation. Hearing them
    does not say where the person is.

    `opening` holds the letters of Al-Fatiha when it is said before each part but is not in the passage, and `parts` the
    first verse of each part. It never moves the text to itself. Heard once more, it says that the next part begins, even
    when the end of the last one was not heard.
    """

    def __init__(self, verses, common=(), searches=False, opening="", parts=(0,)):
        self.passage, self.ends, self.words = "", [], set()
        for verse in verses:
            for word in verse.split(" "):
                self.words.add(len(self.passage))
                self.passage += word
            self.ends.append(len(self.passage))
        self.common, self.searches = [(self.start(v), self.ends[v]) for v in common], searches
        self.opening, self.parts = opening, parts
        self.opened, self.heard_opening, self.opening_from = None, None, None
        self.move(0)

    def start(self, verse):
        return self.ends[verse - 1] if verse else 0

    def move(self, position):
        """The person moved the text by hand."""
        self.position = position
        self.first = None  # The first letter that was heard without a gap until `position`
        self.verse = self._finished(position)
        self.since = None
        self.last_far, self.far_from = position, None
        self.span = None
        self.recent = []  # The letters that count, with the time of the answer
        self.elsewhere, self.times, self.quiet = None, 0, 0
        self.missed = 0  # Letters since the person was last followed
        self._frame(position, position)

    def look(self, first, last):
        """The person starts anywhere, probably between these letters. Nothing is known until the place is found."""
        self.move(first)
        self.span = first, last + AHEAD
        self._frame(first, last)

    def _frame(self, first, last):
        self.middle = self.position
        self.paths = Paths(max(0, first - FRAME), min(len(self.passage), last + FRAME))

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

    def arrive(self, position, first):
        """The letters from `first` to this place were heard."""
        goes_on = self.first is not None and first <= self.position + SKIPPED and position >= self.first
        self.first, self.position = min(first, self.first) if goes_on else first, position

    def hear(self, said, guess, is_pause, now):
        """`said` are the letters that count since the last answer, and `guess` the ones after them that do not count yet.
        Both are empty in silence. `now` is in seconds. Returns whether the person was found."""
        self.recent = [(c, time) for c, time in self.recent if now - time < KEPT] + [(c, now) for c in said]
        heard = ("".join(c for c, _ in self.recent) + guess)[-LONGEST:] if said or guess else ""
        self.quiet = self.quiet + 1 if is_pause or not heard else 0
        if self.quiet == QUIET:
            self.paths.rest()
        found = self._is_near(said, guess)
        if found:
            self.far_from = None
        else:
            found = self.searches and self._search(heard, now)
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
        if found or not self.opening or len(heard) < FAR_LETTERS or (
                min(costs(heard, self.opening)) / len(heard) > OPENING_ERRORS):
            self.opening_from = None
            return
        self.opening_from = now if self.opening_from is None else self.opening_from
        if now - self.opening_from < OPENING_SECONDS:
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

    def _is_near(self, said, guess):
        if abs(self.position - self.middle) > SHIFT:
            self._move_frame()
        for letter in said:
            self.paths.hear(letter, self.passage, self.words, self.position)
        if not said and not guess:
            return False
        self.missed += len(said)
        paths = self.paths.guess()
        for letter in guess:
            paths.hear(letter, self.passage, self.words, self.position)
        places = [i for i, fit in enumerate(paths.fits) if fit >= ALIVE]
        if not places:
            self.elsewhere = None
            return False
        scores = {i: paths.fits[i] - min(DISTANCE, abs(paths.first + i - self.position)) for i in places}
        best = min(places, key=lambda i: (-scores[i], i))
        end, begin, reached = paths.first + best, paths.begins[best], paths.reached[best]
        is_known = self.first is not None
        if not self.span and self.position - STEP_BACK <= end <= self.position + STEP_AHEAD and (
                begin <= self.position + SKIPPED) and (
                is_known or begin >= self.position - STEP_BACK and paths.fits[best] >= KNOWN):
            self.elsewhere, self.missed = None, 0
            if reached > max(begin, self.position - STEP_BACK - 1):
                self.arrive(reached, begin)
            return True
        other = max((scores[i] for i in places if paths.begins[i] != begin and abs(i - best) > SAME_ENDS), default=0)
        is_lost = self.missed + len(guess) - (end - begin) > MISSED
        if paths.fits[best] < SURE or scores[best] - other < CLEAR_PATH or self._is_common(end, end - begin) or (
                is_lost and end - begin < LONG):
            self.elsewhere = None
            return False
        self.times = self.times + 1 if self.elsewhere == begin else 1
        self.elsewhere = begin
        if reached < begin + FEW and self.times < TIMES:
            return False
        self.span, self.first, self.elsewhere, self.since, self.missed = None, None, None, None, 0
        self.arrive(max(reached, begin + 1), begin)
        self.verse = self._finished(self.position - 1)
        return True

    def _move_frame(self):
        """The same paths, around the place where the person is now."""
        old = self.paths
        self._frame(self.position, self.position)
        self.paths.letter = old.letter
        for i in range(len(self.paths.fits)):
            before = self.paths.first + i - old.first
            if 0 <= before < len(old.fits):
                self.paths.fits[i], self.paths.begins[i] = old.fits[before], old.begins[before]

    def _search(self, heard, now):
        """Looks in the whole passage. A place must be much better than every other one, and more so when it is far."""
        if len(heard) < SEARCH_LETTERS:
            self.far_from = None
            return False
        first, last = self.span or (self.position - AROUND, self.position + AROUND)
        everywhere = costs(heard, self.passage)
        scores = [cost / len(heard) + (0 if first <= j <= last else ELSEWHERE) for j, cost in enumerate(everywhere)]
        end = min(range(len(scores)), key=lambda j: (scores[j], j))
        other = min(scores[:max(0, end - AGREE_AHEAD)] + scores[end + AGREE_AHEAD + 1:], default=1)
        if everywhere[end] / len(heard) > MOST_ERRORS or other - scores[end] < CLEAR or self._is_common(end, len(heard)):
            self.far_from = None
            return False
        if self.far_from is None or not self._agrees(end, self.last_far):
            self.far_from = now
        self.last_far = end
        if now - self.far_from < SEARCH_SECONDS:
            return False
        self.go(end, len(heard))
        return True

    def go(self, position, count):
        """The last `count` letters were heard before this place."""
        self.move(position)
        begin = max(0, position - count)
        self.arrive(position, begin)
        self.paths.fits[position - self.paths.first], self.paths.begins[position - self.paths.first] = SURE, begin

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

    def hear(self, said, guess, is_pause, now):
        if self.has_left:
            return self.whole.hear(said, guess, is_pause, now)
        if self.chosen.hear(said, guess, is_pause, now):
            self._expect()
            return True
        if not self.whole.hear(said, guess, is_pause, now):
            return False
        here = self._in_chosen(self.whole.position)
        if here is None:
            self.has_left = True
        else:
            self.chosen.go(here, self.whole.position - self.whole.first)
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
