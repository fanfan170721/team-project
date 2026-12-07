# Guided study: restore the complete learning loop

Click **Start studying** or **Continue studying** on the home screen to open a round of 20 words.
The home dashboard links directly to each available tool and scrolls on shorter screens.
This supporting extension is led by Zidong Yuan; it does not replace the existing
UC-09/UC-10 ownership or claim another member's review.

## User story

As a learner, I want to work through a manageable round, revisit words I miss,
and resume where I stopped so that completion reflects learning rather than
merely answering some questions.

## UC-11: Complete a guided vocabulary round

- **Primary actor:** Signed-in learner.
- **Preconditions:** A valid local account and the bundled sample curriculum.
- **Trigger:** The learner starts or resumes guided study.
- **Success outcome:** All 20 words are mastered; only newly learned words advance
  the goal, and completion/history are recorded exactly once.
- **Main success scenario:**
  1. The system restores unfinished work or selects 20 distinct words, preferring
     unmastered vocabulary near the learner's target level.
  2. The learner reviews the overview and marks words they already know.
  3. The learner studies the remaining meanings, then answers four-choice questions
     with a single click or the keys **1–4**. Choose **I don't know** or press **0** to record an unknown word.
  4. Each new question draws three different wrong definitions from the complete curriculum. It prefers options unused earlier in the round and shuffles the four choices. The system saves the question and its option order as soon as it is posed.
  5. The learner relearns and retests only incorrect/unknown words, using the
     original options, until every remaining word is answered correctly.
  6. The system records mastery, net-new progress, practice totals and history
     together. Learned content joins private vocabulary, review dates and quiz
     history; words ever missed also join Review later. CSV export includes the
     completed first-pass score, including words declared already known.
- **Extensions:**
  - At 2, declaring all words already known completes the round with zero net-new
    words. If 5 were known and 15 were newly learned, mastery increases by 20 and
    net-new learning by 15.
  - At 3–5, closing/reopening or logging out preserves the current step. A stale
    question token cannot submit an answer to a newer round or another account.
  - At 4–6, a failed write leaves the previous state intact and allows retry. No
    success is presented and no partial completion is counted.
  - After completion, replaying history uses the saved original questions and
    creates a separate history entry without increasing mastery, goals, practice
    totals or exported quiz-completion counts.
  - Invalid goals, answer selections and out-of-date screens report a useful error.

## UC-12: Reassess and immediately start at the recommended level

- **Primary actor:** Signed-in learner.
- **Preconditions:** The sample curriculum is available; an existing study round
  may be unfinished.
- **Trigger:** The learner chooses **Check my level** on the home screen.
- **Success outcome:** Explicitly adopting a completed result opens a fresh
  20-word round immediately while preserving completed learning and the goal.
- **Main success scenario:**
  1. The first question is at L8. A correct answer raises the target for the next question by one. A wrong or unknown answer lowers it by one. Levels stay between 1 and 15.
  2. Each response and the next distinct headword are saved together. On reopening, the learner sees the same question and choices. An unfinished placement from an older release preserves the question on screen and adapts after the next answer.
  3. After 20 answers, WordTrail averages the last five post-answer level estimates and rounds to the nearest level. The result shows the recommended level and the raw score.
  4. The learner selects **Apply level and start fresh 20 words**, after seeing
     that unfinished work will be replaced without completion credit.
  5. The system archives unfinished work as replaced, applies the level and creates
     the new round in one durable update.
- **Extensions:** Incomplete results cannot be adopted. Reapplying the same result
  does not create another round. A failed save preserves the original round.

The bank contains **7,500 English words across 15 learning levels**. Levels 1–12 each contain 400 words, and Levels 13–15 each contain 900. The previous 6,000 entries retain their identifiers, levels and meanings.
The manual level guide groups practice by reading context. Levels 1–3 cover everyday routines, 4–7 everyday articles and school texts, 8–10 examples from English-language middle-school science and social studies, 11–13 high-school subject reading, and 14–15 academic or specialist writing. The reading contexts illustrate the bands. The project has no calibrated school-grade or CEFR equivalences.
![Adaptive placement at Level 8](images/adaptive-placement.png)

![Manual level guide and examples](images/level-guide.png)

A replacement round can include previously seen words.
[Dictionary sources and level selection](CONTENT_CREDITS.md#english-curriculum)

Normal new rounds prefer unseen words even when this requires a nearby level. The separate topic Quiz also draws its built-in and personal definition questions from the large bank. Administrator-authored questions keep the four answers their author chose.

## Persistence and architecture

`StudyController` calls a dedicated input boundary. `StudyInteractor` owns the
learning rules and presents through `StudyOutputBoundary` / `StudyPresenter`.
The Swing view receives display models only. `StudyRepository` is implemented by
the existing atomic JSON store, so guided state and shared completion records
commit together under its existing process lock.

Old profiles load without being rewritten merely to open them. The optional,
versioned guided-study section is validated, and corrupt original files are
preserved. Private definition edits affect newly created questions; active rounds
and replays retain their original snapshots. No native playback is triggered.

## Guided-study snapshot — November 28, 2026

These counts cover the guided-study increment. Find the complete PR's measurements
under [Validation in the README](../README.md#validation).

- Maven `verify`: **167 tests**, no failures, errors or skips.
- Entity and Use Case line coverage: **882/882 (100%)**, with the existing gate retained.
- Real JSON tests cover restart, account isolation, failed-save retry, exact
  snapshot recovery, persistent mistakes, known/new accounting, replay, private
  edits, immediate reassessment replacement and preserved corrupt files.
- Real Swing workflows complete learning, unknown-word retry, reopen, CSV export
  and placement adoption at 934×660 and 1080×780. Text viewport sizes and visible
  controls are checked. The current screenshots below use ordinary curriculum words.
- Native desktop acceptance remains a peer-review step. Remaining product gaps
  are tracked in [the reference audit](REFERENCE_PARITY_AUDIT.md).

![Guided round overview](images/guided-overview.png)

![Guided question in a compact window](images/guided-question-compact.png)

## Try the preview

For an isolated practice profile, run from a source checkout:

```text
mvn verify
java -jar target/wordtrail.jar --data-dir .wordtrail/guided-preview
```

Create a test account and select **Start studying** on the home screen. PR #17 merged the original guided-study implementation. The home screen uses the same learning records and use cases.
