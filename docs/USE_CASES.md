# Use-case specification

Zidong Yuan leads four supporting use cases in PR #17. The guided-study guide
specifies [UC-11 and UC-12](GUIDED_STUDY.md). This document specifies
[UC-13 offline pronunciation](#uc-13-offline-pronunciation) and
[UC-14 backup and restore](#uc-14-back-up-and-restore-learning). The team MVP
and its three individual leads are documented below.

These specifications describe user-observable behavior. Implementation classes
belong in `ARCHITECTURE.md`. UC-01 through UC-08 are the AI-assisted application
led by Zidong Yuan; his complete UC-08 flow was merged into delivery through
[PR #3](https://github.com/fanfan170721/team-project/pull/3). Fuxuan Xu's UC-09 core
and eight tests were merged through [PR #4](https://github.com/fanfan170721/team-project/pull/4).
Fuxuan's CSV adapter and 11 tests are now merged through
[PR #8](https://github.com/fanfan170721/team-project/pull/8). Its controller,
presenter, Swing screen and application wiring are in
[PR #9](https://github.com/fanfan170721/team-project/pull/9), reviewed and merged
as `f968b44`. Xinyu Huang's UC-10 core and 13 tests are merged through
[PR #7](https://github.com/fanfan170721/team-project/pull/7); the complete
review-plan flow is in [PR #11](https://github.com/fanfan170721/team-project/pull/11),
reviewed and merged as `3f4b4f3` after the combined integration passed 147 tests
and eight online checks. Both complete flows are included in integrated delivery.
Each member's own TA demonstration and
explanation remain unverified.
The following UC-09/10 scenarios specify the intended complete MVP behavior.

## UC-01: Sign in to my learning account

- **Primary actor:** Registered learner or administrator.
- **Preconditions:** The application is open and the actor has an account.
- **Trigger:** The actor requests access using a username and password.
- **Success outcome:** The actor accesses their own saved vocabulary and history.
- **Main success scenario:**
  1. The actor supplies account credentials.
  2. The system checks them against the stored account.
  3. The system begins a session and displays that account's learning area.
- **Extensions:** 2a. Invalid credentials: explain the failure and remain signed
  out. 2b. Account data cannot be read: explain the problem and preserve it.
  3a. A previous user was active: discard that user's unfinished session before
  showing the new account.

First-run administrator setup, ordinary learner registration and sign-out are
implemented supporting account operations. Sign-in itself does not create an account.

## UC-02: Find a word and inspect its meaning

- **Primary actor:** Signed-in learner.
- **Preconditions:** Vocabulary is available to the account.
- **Trigger:** The learner requests vocabulary matching a topic or search text.
- **Success outcome:** The learner sees matching words, a chosen meaning and its source.
- **Main success scenario:**
  1. The learner specifies a topic and/or search text.
  2. The system lists matching words visible to that account.
  3. The learner selects a word.
  4. The system shows the saved definition, example and source.
- **Extensions:** 2a. No matches: show an empty result. 4a. The learner requests an
  online definition: show the external provider's result and attribution separately
  from the saved meaning. 4a1. Both providers fail: explain the failure and leave
  local vocabulary unchanged and usable.

## UC-03: Complete a flashcard review

- **Primary actor:** Signed-in learner.
- **Preconditions:** At least one word is available in the selected study set.
- **Trigger:** The learner begins reviewing a selected topic or saved-word set.
- **Success outcome:** A deliberately completed review is recorded for the account.
- **Main success scenario:**
  1. The learner selects a study set.
  2. The system presents a word with its meaning hidden.
  3. The learner recalls the meaning, then requests its reveal.
  4. The system shows the meaning and example.
  5. The learner marks this review complete.
  6. The system saves the review and offers another card.
- **Extensions:** 1a. Empty set: explain and do not change progress. 5a. Meaning
  has not been revealed: require that step first. 5b. Same visit already counted:
  prevent a duplicate. 6a. Saving fails: report it and allow a safe retry. A new
  visit to the word can count another review; daily distinct-word totals stay deduplicated.

## UC-04: Complete a vocabulary quiz

- **Primary actor:** Signed-in learner.
- **Preconditions:** The chosen topic has eligible questions.
- **Trigger:** The learner requests a quiz of 1–100 questions.
- **Success outcome:** The learner receives feedback and one saved final result.
- **Main success scenario:**
  1. The learner chooses a topic and requested question count.
  2. The system presents a randomized question with four distinct choices.
  3. The learner selects and submits an answer.
  4. The system explains whether it is correct.
  5. The learner continues; steps 2–4 repeat for remaining questions.
  6. The system saves the final result and displays the score.
- **Extensions:** 1a. Invalid count or no eligible questions: explain without
  starting. 2a. Fewer questions exist: use the available number. 3a. No choice or
  a repeated submission: reject without advancing. 5a. Abandonment: do not save a
  completed result. 6a. Save fails: allow retry without recording twice.

## UC-05: Maintain a private review list

- **Primary actor:** Signed-in learner.
- **Preconditions:** The chosen word is visible to the account.
- **Trigger:** The learner asks to save a difficult word for later review.
- **Success outcome:** The word appears once in the account's persistent review list.
- **Main success scenario:**
  1. The learner identifies a word and requests to save it.
  2. The system records its membership in that account's review list.
  3. The system displays the updated list, available for later flashcard study.
- **Extensions:** 1a. The learner requests removal: remove the membership.
  2a. Already saved: preserve a single entry. 2b. Save fails: report failure and
  keep the previous list. Other accounts cannot inspect this private list.

## UC-06: Inspect learning progress

- **Primary actor:** Signed-in learner.
- **Preconditions:** The account exists; an empty history is valid.
- **Trigger:** The learner asks to see learning progress.
- **Success outcome:** The learner sees an accurate summary of their own history.
- **Main success scenario:**
  1. The learner requests the progress view.
  2. The system summarizes distinct studied words, total reviews, saved words,
     recent daily study, streak and completed quiz results.
  3. The learner inspects the summary and newest-first quiz history.
- **Extensions:** 2a. No study or quiz history: show zeros and an explicit empty
  state. 2b. Different quiz lengths: calculate overall accuracy using all answered
  questions, not an unweighted average of quiz percentages. 2c. Reading history
  fails: explain the problem rather than displaying invented progress.

## UC-07: Add learning content

- **Primary actor:** Administrator.
- **Preconditions:** The actor is signed in with the administrator role.
- **Trigger:** The administrator requests a new shared vocabulary entry.
- **Success outcome:** Valid new content is available to learners after restart.
- **Main success scenario:**
  1. The administrator supplies a term, topic and definition, with optional example/source.
  2. The system validates and stores the word.
  3. The administrator optionally supplies a linked question and four distinct choices.
  4. The system stores valid question content and makes it available for quizzes.
- **Extensions:** 1a. Online lookup supplies a suggestion: the administrator can
  edit it before saving. 2a. Missing, oversized or duplicate input: explain and
  save nothing. 3a. No question requested: finish with the saved word. 4a. Invalid
  choices or answer index: reject the question. Any unauthorized attempt is rejected.

## UC-08: Maintain my personal vocabulary (MVP; Zidong Yuan)

- **Primary actor:** Signed-in learner.
- **Preconditions:** The account exists. Editing requires a word visible to that account.
- **Trigger:** The learner asks to add a personal word or revise a personal definition.
- **Success outcome:** The account's vocabulary reflects the change and survives restart,
  without changing another learner's vocabulary.
- **Main success scenario:**
  1. The learner supplies a word, topic and meaning, with optional example/source.
  2. The system validates the entry and saves it to the learner's personal vocabulary.
  3. The system confirms the save, selects the saved entry in browsing, and makes
     it available for learning.
- **Extensions:** 1a. The learner edits a visible word's meaning: save a private
  definition override. 1b. The learner cancels: change nothing. 2a. Empty, duplicate
  or unauthorized data: explain and preserve existing vocabulary. 2b. Save fails:
  report failure without publishing a partial change and keep the entered text
  available for correction or retry. 3a. A quiz was already in
  progress: keep that quiz's original question snapshot; new quizzes use the new meaning.

## UC-09: Export my quiz results (MVP; Fuxuan Xu; complete flow merged)

- **Primary actor:** Signed-in learner.
- **Preconditions:** The account is active; a history with no completed quizzes is valid.
- **Trigger:** The learner requests a portable copy of completed quiz results.
- **Success outcome:** A UTF-8 CSV contains only that account's completed results.
- **Main success scenario:**
  1. The learner selects a destination and confirms the export.
  2. The system obtains the learner's completed results in chronological order.
  3. The system writes completion time, topic, correct answers and total questions.
  4. The system reports where the file was saved and how many results it contains.
- **Extensions:** 1a. Cancel: write nothing. 1b. Existing file: obtain overwrite
  confirmation before replacing it. 2a. Empty history: export a header and report
  zero results. 3a. Commas, quotes or line breaks in a topic: preserve them with
  valid CSV quoting. 3b. Writing fails: show failure, never success; preserve existing
  files when the write cannot complete. Another account's results are never exported.

Acceptance includes empty history, account isolation, chronological sorting, CSV
escaping, cancellation, overwrite refusal and write failure. The merged core
handles authentication, destination validation, account-specific chronological
rows, empty history, unchanged progress and success/failure output through ports
(eight interactor tests with an exporter double). The merged CSV exporter writes
UTF-8 with RFC 4180 quoting through a temporary file and an atomic replace, so a
failed write leaves any existing file unchanged. Its 11 tests cover UTF-8 output,
escaping, empty history, atomic replacement and ordinary failure protection/cleanup.
Fuxuan implemented the CSV adapter; no handoff to Allen is needed.

**Using it:** sign in, open **All tools → Export results** and choose **Export results (CSV)...**. The save
dialog adds `.csv` when the name has none; if that final file already exists, the
learner must confirm replacing it. Cancelling either dialog writes nothing and shows
"Export cancelled". The screen then shows the saved path and the number of results
(0 for an empty history, whose file has only the header), or the error on failure.
Columns are `completed_at_utc,topic,correct,total`, oldest first.

PR #9 is reviewed and merged. Its automated acceptance tests cover each
scenario above through the real application,
the real Swing button with scripted dialog answers, and the real CSV files. On
November 20, 2026 the author also manually operated the native dialogs with a
separate demo data directory: export, declining a replacement (file unchanged),
confirming a replacement, and switching accounts (only that account's results).
This records the author's manual verification, not a verified TA demonstration.

## UC-10: Generate today's review plan (MVP; Xinyu Huang; complete flow merged)

- **Primary actor:** Signed-in learner.
- **Preconditions:** The account is active; its visible vocabulary and review history can be read.
- **Trigger:** The learner requests a review plan for a topic and a limit of 1–20 words.
- **Success outcome:** The learner sees due words and why they are due; generating
  the plan does not mark any word as studied.
- **Main success scenario:**
  1. The learner specifies the topic and desired maximum number of words.
  2. The system evaluates visible words using the current local date and review history.
  3. The system selects never-reviewed words first, then the earliest due words,
     with alphabetical tie-breaking, up to the limit.
  4. The system shows the words, personal meanings, due dates and selection reasons.
- **Extensions:** 1a. Invalid limit: explain and generate no plan. 2a. A word was
  never reviewed: it is eligible today. 2b. A word was reviewed once/twice/at least
  three times: it becomes due 1/3/7 local calendar days after its last review.
  3a. No words are due: show an explicit empty result. 4a. A personal meaning exists:
  use it; another account's private words are excluded.

Acceptance includes fixed-date due/not-due boundaries, topic and limit behavior,
private-word isolation, personal meanings and unchanged study counters. This is
a simple disclosed scheduling policy, not a claim of a mature adaptive algorithm.
The interactor, input/output boundaries, entry/response DTOs and 13 fixed-clock
tests are merged through PR #7. The dedicated controller, presenter, **Review plan**
tab, application wiring and complete application-flow acceptance tests are in
PR #11, reviewed and merged as `3f4b4f3`; it is included in integrated delivery.

**Using it:** sign in and choose **Review plan** on the home screen or under **All tools**. Choose a topic and a word limit
from 1 to 20, then select **Generate plan**. The table shows due words, effective
personal definitions, due dates and scheduling reasons; select a row to read its
full definition and reason. Changing a filter or re-entering the tab clears the
old plan. The unfiltered choice is distinct from a real topic named **All topics**.

Adapter, panel and real Swing workflow tests cover filtering, due boundaries,
private definitions, account isolation, empty/failure states and identical saved
progress after repeated plan generation. Automated tests run headlessly; they
are not evidence of a completed personal desktop or TA demonstration.

## UC-13 Offline pronunciation

**Primary actor.** A learner who wants to hear a selected or typed English word.

1. Choose a word in Vocabulary, Review later, Flashcards, Quiz, guided study or the word bank. A new spelling can also be entered in the word bank.
2. Choose an accent and click **Listen**. The Windows build synthesizes the spelling locally using the selected US or UK voice. The standalone Java voice produces US English.
3. The app plays the result, reports the actual voice and preserves the learner's place. **Stop**, selecting a different word or leaving the screen cancels playback. A sound-device error can be retried after checking the output device.

## UC-14 Back up and restore learning

**Primary actor.** A signed-in learner moving a checkpoint between computers or
recovering an earlier one.
**Preconditions.** Export needs a new file in a writable location. Restore needs
a compatible archive and a signed-in destination account, which can have a
different name from the archive owner.
**Trigger.** The learner asks to export or restore a checkpoint in **Backup & restore**.
**Success outcome.** The exported archive holds one learner's records. A confirmed restore
creates a recovery archive of the destination learner's previous records, replaces
those records and signs the learner out. Other learners keep their data.

1. Click **Export learning backup** and choose a new JSON filename. Take the file
   to the destination computer if needed.
2. Sign in to the intended destination account. Click **Choose and validate backup**
   and select the file. Read the displayed filename, archive owner and target account.
3. Tick **Replace my learning records with this validated backup**, then click
   **Restore and sign out**. WordTrail checks the file again and creates a recovery
   copy before writing the replacement.
4. Read the recovery location, sign in with the same credentials, and resume the
   restored learning records, including any unfinished guided round.

**Alternatives and failures.**

- **1a.** Cancelling the chooser writes nothing. An existing export filename
  requires a different name.
- **2a.** Selecting or cancelling another file clears prior confirmation. An invalid
  or oversized archive cannot be confirmed.
- **3a.** If the validated file changes, validate it again. A preview made for a
  different signed-in account cannot authorize a restore.
- **3b.** If the recovery copy or replacement cannot be written, the learner stays
  signed in with their previous records. Fix the storage problem and validate again.
- **4a.** To undo a completed restore, validate the saved recovery archive and confirm
  it through the same workflow. Credentials, permissions and other accounts are preserved.

## UC-15 Choose a starting level and goal

**Actor and trigger.** After a learner registers, the application opens the first placement question.

1. Start at Level 8. Each correct answer raises the next question's level by one and a wrong or unknown answer lowers it by one. Choose **Skip test and choose my level** at any point to choose a reading band using example words and texts.
2. After a completed placement, review the recommended level and change it if desired.
3. Select a level from 1 to 15 and a positive new-word target, then finish setup. Home displays the saved level and goal.

**Alternatives.** Signing out mid-test preserves the exact next question. Existing accounts can change these preferences from Home. A level change that replaces an unfinished round requires confirmation. Completed progress is retained.

## UC-16 Track guided practice achievements

**Actor and trigger.** A signed-in learner starts or finishes a new 20-word round, then opens **Achievements** from Home.

1. Starting the first guided round unlocks the first-use badge.
2. Finishing new rounds adds 20 practice words per round. The six practice milestones are 100, 200, 500, 1,000, 2,000 and 3,000 words.
3. The achievements screen displays earned and locked badges, progress and available dates.

**Alternatives.** Placement, unfinished rounds and replaying history add no completed practice words. Earlier profiles can display an earned first-use badge without an exact first-open date.

## UC-17 Review an English essay

**Actor and trigger.** A signed-in learner opens **Write an essay**. Topic generation and drafting are available offline. Online review is available to invited course participants aged 18 or older in Canada through the privately configured course build.

1. Topic practice opens with a question and a supporting task. **New topic** selects a different question. **Free writing** hides the prompt. The draft stays in place, and switching back restores the current topic.
2. The learner reads the free-tier data-use notice and selects **Review with Gemini**. The service sends the draft, the learner's current WordTrail level and any assigned question to Google. The account name stays on the device. The shared service holds the API key.
3. The result begins with the submitted text. Spelling and grammar errors have red wavy underlines. Local revision suggestions use yellow for high priority, green for medium and blue for low. Notes explain each correction or suggestion. Whole-essay advice appears below the text.
4. Scores and suggestions reflect the learner's level. Levels 1–5 emphasize understandable ideas and basic sentences, levels 6–10 emphasize connections and support, and levels 11–15 expect precision and cohesion. A polished draft can have no suggested changes. Topic practice scores spelling, grammar, clarity, organization and topic relevance out of 20 each and explains the relevance score. Free writing scores the first four dimensions out of 25 each.
5. The learner edits the copy of the submitted draft beneath the feedback and submits a revision. The service sends the revised text with the immediately preceding reviewed draft and up to 6,000 characters of its feedback. Gemini identifies specific improvements and remaining issues, then scores and annotates the revised text. Topic practice reassesses relevance against the original question and explains any drift. Free writing keeps its four scoring dimensions.
6. After each successful review the new draft becomes the starting point for the next revision. A failed review leaves the learner’s edits and previous result available for retry.

**Alternatives.** Empty or oversized drafts stay local. An unavailable course service, an exhausted quota, incomplete feedback or ungrounded corrections leave the draft and topic available for revision. A clean draft can receive feedback with no corrections. Signing out clears the draft, topic and results.
