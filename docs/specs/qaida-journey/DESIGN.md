# Qaida journey

Approved direction (owner, batch 6 of PR #672, `Nimaz-qaida-rebuild.png`): the Qaida is rebuilt
around the data so a child can understand and use it. The content has 17 lessons, each made of
lines of cells, plus the 29 letters; the screens follow that shape. Big Arabic, big buttons,
colours that each mean one thing, and almost no English to read. Everything works without audio,
since no recordings exist yet; when they arrive, the same screens play them.

[All screens and states in light and dark](PREVIEWS.md) · [Letter articulation](ARTICULATION.md)
· architecture: [`ARCHITECTURE.md` §8.4](../../ARCHITECTURE.md#84-the-qaida-childrens-reader)

Every Qaida destination uses `NimazBackTopAppBar` over the transparent `NimazScreenScaffold`.
All colours come from the theme or `NimazColors`/`NimazPalette` tokens; there is no raster art,
no emoji, and every icon is a Material icon.

## Screens

| Screen | What it does |
| --- | --- |
| Journey (`QaidaHomeScreen`) | A **Keep going** card — the lesson, how many of its sounds are read, a progress bar — and a big button under it that opens the lesson where the child left off. Below it the **course map** (`QaidaCoursePath`): every lesson a 72dp medallion with its title and its stars (all three shown, earned ones filled). The current lesson says *You are here*; a locked one says *Finish lesson N*; a finished lesson whose third star can be earned today says *Read it again for a star*. Top bar: the letter explorer and settings. |
| Lesson (`QaidaReaderScreen`) | The lesson's number and title, how many of its sounds are read, and its **colour key** (one chip per mark the lesson teaches: the mark in its colour and the sound it makes). Then the lines, as on a printed qaida page: heading lines as headings, every other line a card of big cells right to left, transliteration underneath (can be turned off). Opens scrolled to the line of the last sound read. A locked lesson says what opens it instead. |
| A cell (`QaidaCellSheet`) | The sound huge, only its taught mark coloured; what it says; **Letter: …** (opens that letter's card) and where it is said (*Made with the tongue*); previous and next; the big speaker **only when the lesson's recordings exist**; and **I read it**, which counts the cell and moves on to the next one. |
| Lesson complete (`QaidaCelebrationOverlay`) | The stars, ما شاء الله, how many sounds were read and "Come back tomorrow … for your third star", the lesson that just opened, **Next lesson** and **Back to your journey**. The third star (a review on a later day) celebrates the same way, without a next lesson. Shown once, by the read that earned the star. |
| Settings (`QaidaSettingsSheet`) | A real sheet over the screen that opened it: transliteration, slower audio, saved audio (with its size, removal confirmed) and starting the journey over (confirmed; a lesson open behind it closes). Preferences stay on this device and survive a reset. |
| Letter explorer (`QaidaLettersScreen`) | The 29-letter board and each letter's card: its shapes and where it is made. |
| Tablet (840dp and up) | List-detail: the journey on the left, the open lesson on the right, opening on the lesson to keep going with. |

## Colour: one colour, one meaning

Only the mark the lesson teaches is coloured (`QaidaMarks` in the domain finds it, from each
cell's `highlight_group`). Red is "a" (fatha, fathatayn, standing fatha), blue is "i", green is
"u", orange is madd and leen, purple is sukoon, amber is shadda (`QaidaMarkColors`). Lessons 1, 2,
6, 9 and 17 teach no single mark in the data, so they show no colour and no key.

## Stars

One star for reading half a lesson, two for reading all of it (which opens the next lesson), and
three for coming back **on a later day** and reading at least half of it again. A cell counts when
the child taps **I read it**, or when its recording plays to the end. The day a lesson was finished
is kept in its existing progress row, so nothing about saved progress, sync, routes or preference
keys changes (`SUBSYSTEMS.md` §5).

## Words

Lesson titles and line instructions exist only in English in the content, so the app carries them
in `qaida_journey.xml` and its five translations (de, fr, id, ms, tr), keyed by the content's
stable lesson and line ids. A lesson or line this build does not know shows the data's English.

## Audio is optional

No Qaida recordings exist. The download path (`QaidaLessonAudioStore`) asks for a lesson's
manifest only when a lesson opens, verifies every clip, and reports `ready` only for a complete,
verified pack. Until then the lesson shows nothing about audio, no speaker and no "play line";
reading, "I read it", stars and unlocking all work. A download in progress or a failed one shows
an inline status with a retry. When a pack is published it plugs straight in: the speaker plays
the cell, "play line" plays the line, and only a clip heard to its end counts.

Recordings must match the content version pinned in `data.lock.json`; the data repository owns the
Worker and upload procedure (`audio-worker/AGENT_UPLOAD.md`, `scripts/qaida_audio_pack.py`).
Configure `-PqaidaAudioBaseUrl=https://…` when building. Fingerprint v1 is SHA-256 of the UTF-8
concatenation, sorted by numeric cell id, of `cellId + "\n" + audioKey + "\n" + textArabic + "\n"`
for every cell. Disk limits are 512 KiB per manifest, 2 MiB per clip and 16 MiB per lesson.

## Verification

Screen tests (`QaidaHomeScreenTest`, `QaidaReaderScreenTest`, `QaidaTabletTest`,
`QaidaSettingsSheetTest`), component tests (`QaidaCellSheetTest`, `QaidaLessonLinesTest`,
`QaidaColourKeyTest`, `QaidaCoursePathTest`, `HarakatColouringTest`), the star rules walked over
days (`QaidaStarsTest`, `QaidaCelebrationTest`), the colour mapping over all 525 shipped cells
(`QaidaMarksTest`) and the translations (`QaidaCopyTest`). `QaidaVisualCheckTest` captures every
state in six languages and both themes, plus a 360dp phone at 130% text and a 1280dp tablet, into
[PREVIEWS.md](PREVIEWS.md). Device checks with TalkBack and large text remain a release gate.
