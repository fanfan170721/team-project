# WordTrail — Vocabulary Learning

WordTrail is a Java 11 Swing desktop application for learning English vocabulary.
A learner can save personal meanings, study flashcards, complete quizzes, export
results and plan the next review. Administrators can add shared words and questions.

Vocabulary, Flashcards and Quiz share **7,504 distinct English headwords across 69 topics** on a fresh account. Every topic has at least 25 words. Choose one in the alphabetical menu or type the start of its name while the menu has focus. Each quiz draws up to **100 different headwords**. Guided study and placement use the 7,500 levelled words. Four additional starter words remain available in the topic tools. The technology deck uses the computing sense of ambiguous words such as *mouse* and *chip*. From **Home → Word bank**, choose a row to see its source or type a new spelling to hear it. Saved rounds resume at the same question. Adopting a new placement replaces the unfinished round.
[Dictionary sources](docs/CONTENT_CREDITS.md#english-curriculum) ·
[Guided-study walkthrough](docs/GUIDED_STUDY.md) ·
[Offline pronunciation and portable backups](docs/LEARNING_RESOURCES.md)

**Domain:** Education / language learning. **Team:** Zidong Yuan
([fanfan170721](https://github.com/fanfan170721)), Fuxuan Xu
([Xfx689781](https://github.com/Xfx689781)) and Xinyu Huang
([XinyuuHuang](https://github.com/XinyuuHuang)).

[Running and modifying WordTrail](docs/QUICKSTART.md)

**Switching computers:** [Current progress and continuation instructions](docs/HANDOFF.md).

**Teammates continuing now:** [Completed feature work and remaining review/demo steps](docs/START_HERE.zh-CN.md).

This repository integrates the application with the
signed [team contract](TeamContract.md), merged through
[PR #1](https://github.com/fanfan170721/team-project/pull/1).
The implementation history is preserved. Code review and each member's own
use-case contribution must be assessed separately from the contract signatures.

The three MVP flows have been merged into `main`. Their implementation leads
and PRs are listed under [Minimum viable product](#minimum-viable-product).
Earlier build measurements are dated in the [verification record](docs/VERIFICATION.md).
For the demonstration, see the [demo guide](docs/DEMO_PREPARATION.md) and
[presentation outline](docs/PRESENTATION_OUTLINE.md).

## Contents

- [Run](#run)
- [Features and stories](#features-and-stories)
- [Use cases](#use-cases)
- [Minimum viable product](#minimum-viable-product)
- [API and persistence](#api-and-persistence)
- [Design](#design)
- [Validation](#validation)
- [Screenshots](#screenshots)
- [Project documents](#project-documents)

## Run

**Windows desktop.** Download the Windows ZIP from the [public Gemini demo release](https://github.com/fanfan170721/team-project/releases/tag/v1.0.0-public-demo), extract it and double-click **WordTrail.exe**. The ZIP includes Java. The release also provides a standalone JAR for computers with Java 11 or later.

After signing in, click the large **Start studying** card. **Continue studying** reopens your saved round. Choose a definition or press **1–4** to answer, or **0** for **I don't know**. **Home** returns to your study home. The home dashboard links directly to vocabulary, flashcards, quizzes, review, progress, CSV export and writing. On a small screen, scroll the dashboard to reach every tool.

**Build from source.** Install a JDK 11 or later and Maven 3.9 or later, then run from the project root:

```sh
mvn verify
java -jar target/wordtrail.jar
```

When working from a source checkout on Windows, double-click `run.cmd`, or run `.\run.ps1`. The launcher uses the
project directory for saved data and rebuilds when source files have changed.
Use `.\run.ps1 -Build` to force a complete build, or `.\run.ps1 -Check` to check
the packaged entry point without opening a window or accessing the internet.

`mvn verify` produces `target/wordtrail.jar`, including the runtime dependencies and
sample content. Generated builds and local account data are ignored by Git.

In IntelliJ IDEA, open `pom.xml` as a Maven project, select JDK 11+, and run
`com.wordtrail.app.Main`. Keep the working directory set to the project root.

New accounts start with a 20-question adaptive placement at Level 8. A correct answer raises the next level by one. A wrong answer or **I don't know** lowers it by one, within Levels 1–15. Choose **Skip test and choose my level** to use the reading guide and set a goal yourself. After question 20, the app recommends a starting level using the last five estimates. You can adjust that level before practice. The home screen lists seven achievements, from starting your first round through 3,000 practice words. History replays do not add practice credit.

The first launch asks you to create an administrator. Choose your own username
and password; no default credentials are shipped. Log out and select **Register
a learner account** to create ordinary learner accounts. Usernames are case
insensitive. All registered learners can use all learning features.

```sh
java -jar target/wordtrail.jar --data-dir path/to/my-data
java -jar target/wordtrail.jar --check-api hello
```

The second command performs a live dictionary diagnostic without opening the GUI
or modifying saved data. The packaged JAR includes its JSON and audio libraries and offline
learning content, so Maven is not required on the machine running the JAR.

## Writing practice

From Home, choose **Write an essay**. **Topic practice** opens with a question and a writing task. Choose **New topic** for a different question or **Free writing** to write about anything. Opening the page and changing topics work offline. The draft stays in the editor when you change topics or modes. Switching back to topic practice restores the assigned prompt.

In the public demo download, open **Write an essay**, confirm the eligibility checkbox and choose **Review with Gemini**. WordTrail uses its shared free allowance. You do not need an invitation, a Google sign-in or an API key. Your submitted draft appears at the top of the results. Red wavy underlines mark spelling and grammar errors. Yellow, green and blue highlights identify high-, medium- and low-priority revisions. Advice about the whole essay appears below. Edit the copy beneath the feedback and submit it for another review. Gemini identifies what improved since the last draft and what still needs work. Topic practice also checks the new draft against the original question. You can repeat this process.

The score and feedback reflect your current WordTrail level. Beginners get broad feedback on meaning and sentence basics. Advanced writers receive closer attention to precision, development and cohesion. A strong draft may need no suggested revisions. Topic practice scores spelling, grammar, clarity, organization and topic relevance out of 20 each. Free writing scores the first four dimensions out of 25 each.

The public demo is for adults aged 18 or older evaluating WordTrail in a Gemini-supported free-service region (outside the EEA, UK and Switzerland). The public and course demos share up to four submissions per minute and 30 per UTC day. Reviews pause when the allowance runs out. Your draft stays in the editor so you can retry. Submitting for review sends your draft, current level and any assigned question to Google. Submitting a revision also sends the immediately preceding reviewed draft and its feedback, up to 6,000 characters of feedback. Your WordTrail account name stays on your device. On the free tier, Google uses submissions and responses to improve its products, and human reviewers may read them. Use a practice draft free of sensitive, personal or confidential details. Drafting works offline. Reviewing requires an internet connection. [Supported regions](https://ai.google.dev/gemini-api/docs/available-regions). [Course deployment guide](docs/QUICKSTART.md#configure-the-private-course-review-service) · [Gemini API terms](https://ai.google.dev/gemini-api/terms#unpaid-services)

## Features and stories

| Story | Behavior | Initial implementation lead |
| --- | --- | --- |
| US-01 | First-run admin setup, learner registration, login and logout | Zidong Yuan |
| US-02 | Topic vocabulary, case-insensitive search, live dictionary lookup | Zidong Yuan |
| US-03 | Reveal flashcards, complete reviews, study the review list | Zidong Yuan |
| US-04 | Randomized four-choice quizzes, feedback and saved results | Zidong Yuan |
| US-05 | Add/remove words from a private review list | Zidong Yuan |
| US-06 | Distinct words studied, daily chart, streak and quiz history | Zidong Yuan |
| US-07 | Admin forms for new words, topics and quiz questions | Zidong Yuan |
| US-08 | Personal words, personal definitions, completed-review counts and sorting | Zidong Yuan |
| US-09 | Account-specific completed-quiz CSV export with a dedicated screen | Fuxuan Xu |
| US-10 | Topic-filtered daily review plans with due dates and reasons | Xinyu Huang |
| US-11 | Resume a 20-word guided round, retest missed words and track mastery | Zidong Yuan |
| US-12 | Apply a placement result and immediately replace the active round | Zidong Yuan |
| US-13 | Hear a selected or typed word with offline English speech | Zidong Yuan |
| US-14 | Export, validate and restore a learner's records with a recovery copy | Zidong Yuan |
| US-15 | Choose a starting level and learning goal through placement or manual setup | Zidong Yuan |
| US-16 | Track first-use and completed-practice achievements | Zidong Yuan |
| US-17 | Write to a generated topic or freely and use Gemini feedback to revise | Zidong Yuan |

The first eight stories came from Zidong's baseline. Fuxuan's export flow and
Xinyu's review-plan flow have individual implementation and review histories.
US-11 through US-14 were added in PR #17.
[Acceptance criteria](docs/USER_STORIES.md) · [Course delivery checklist](docs/DELIVERY_CHECKLIST.md)

The personal-vocabulary extension adds **Add my word** and **Edit my definition**
to Vocabulary. Additions and edits belong only to the logged-in account. Flashcards,
search and new quizzes use that account's definitions. Uncovered words get generated
four-choice questions when at least four different definitions are available.
Complete a flashcard review once per visit; revisiting it can increase the count
again on the same day. Vocabulary and Review later offer word order, least/most
reviewed and most-recently-reviewed order. Daily study bars still count distinct words.

## Use cases

The [formal specifications for UC-01 through UC-10](docs/USE_CASES.md) cover
account access, word lookup, flashcards, quizzes, the review list, progress,
shared content and the three team MVP flows. Each specifies the actor,
preconditions, trigger, success outcome, numbered steps and alternate paths.

| Additional use case | Trigger and success outcome | Alternative to check |
| --- | --- | --- |
| [UC-11 Guided round](docs/GUIDED_STUDY.md#uc-11-complete-a-guided-vocabulary-round) | A learner starts or resumes 20 words. Completing the round records mastery and history. | An incorrect answer returns in a wrong-only retest. Reopening restores the checkpoint. |
| [UC-12 Reassessment](docs/GUIDED_STUDY.md#uc-12-reassess-and-immediately-start-at-the-recommended-level) | The learner completes placement and adopts the recommendation. The next 20-word round adopts that level immediately. | Leaving without adopting keeps the current round. |
| [UC-13 Offline pronunciation](docs/USE_CASES.md#uc-13-offline-pronunciation) | The learner selects a word and clicks **Listen**. Playback identifies the actual recording, source and license. | **Stop** or switching words cancels the request. An unavailable recording leaves study usable. |
| [UC-14 Backup and restore](docs/USE_CASES.md#uc-14-back-up-and-restore-learning) | A signed-in learner exports a checkpoint, validates it for a destination account and confirms restore. A recovery copy is saved before replacement and sign-out. | Cancelling, changing the file or a failed recovery write leaves the destination's records intact. |
| [UC-15 Initial learning setup](docs/USE_CASES.md#uc-15-choose-a-starting-level-and-goal) | New learners take placement or set a level and goal manually. | Resume unfinished placement after signing in. |
| [UC-16 Achievements](docs/USE_CASES.md#uc-16-track-guided-practice-achievements) | View round and practice milestones. | Replaying a round adds no badge credit. |
| [UC-17 Essay feedback](docs/USE_CASES.md#uc-17-review-an-english-essay) | Review a draft against its assigned topic or the free-writing rubric for a score out of 100. | Switching modes and service errors preserve the draft. |

## Minimum viable product

The team delivery plan combines the existing learning loop with a personal review
plan and a portable record of quiz results. A learner can maintain vocabulary,
decide what to study today, complete a quiz and retain a copy of the results.

| MVP use case | Designated lead | Current evidence |
| --- | --- | --- |
| UC-08: Maintain personal vocabulary and definitions | Zidong Yuan | Complete flow, dedicated edit output boundary, presenter and tested UI; PR #3 merged into delivery |
| UC-09: Export my completed quiz results | Fuxuan Xu | Core (PR #4), atomic CSV adapter (PR #8), dedicated controller/presenter, **Export results** tab, application wiring and acceptance tests (PR #9) reviewed and merged |
| UC-10: Generate today's due-review plan | Xinyu Huang | Core and 13 tests (PR #7), dedicated controller/presenter, **Review plan** tab, wiring and acceptance tests (PR #11) reviewed and merged |

A learner can add a personal word, choose today's due words, complete a quiz and
export the completed results. Export uses only the signed-in learner's history
and asks before replacing a CSV. Generating a review plan leaves study counts
unchanged. The [MVP use cases](docs/USE_CASES.md) include the actors, prerequisites,
steps and failure scenarios for these flows.

Accounts, the catalog, flashcards, quizzes, progress and JSON persistence support
the MVP. Guided study, placement, recorded speech and portable backups extend this
release. Future work includes calibrated placement and additional goal types.
[Reference comparison](docs/REFERENCE_PARITY_AUDIT.md) · [Demo steps](docs/DEMO.md)

## Domain entities

| Entity | Instance state | Relevant operations |
| --- | --- | --- |
| `User` | username, passwordHash, role | Read canonical username and role; expose the encoded hash to authentication only |
| `VocabularyWord` | id, term, topic, definition, example, source | Retrieve word content and attribution; immutable snapshot |
| `QuizQuestion` | id, wordId, prompt, four options, correctIndex | Validate distinct options and correct index; retrieve question data |
| `QuizAttempt` | completedAt, topic, correct, total | Validate score bounds; retrieve the completed result |
| `LearningProgress` | reviewWordIds, studyDays, attempts, personalWords, definitions, reviewCounts, lastReviewed | `withReviewWord`, `withCompletedReview`, `withAttempt`, `withPersonalWord`, `withDefinition`; retrieve account-specific history |
| `StudyState` | level, goalTarget, goalBaseline, mastered, mistakes, history, round, assessment | Copy a detached checkpoint with its mid-round answers and pending items |
| `PronunciationClip` | audio, accent, source, license | `audio()` returns a copy of the audio bytes. `accent()`, `source()` and `license()` identify the recording. |

The [architecture document](docs/ARCHITECTURE.md) explains invariants and storage;
the [use-case specification](docs/USE_CASES.md) describes observable behavior.

## API and persistence

- **External API:** [Free Dictionary API](https://dictionaryapi.dev/),
  `GET https://api.dictionaryapi.dev/api/v2/entries/en/{word}`. No API key required.
  Use **Look up selected word online** in Vocabulary or **Fill from online
  dictionary** in Admin. Lookup returns the first usable definition and optional
  example, with the request URL retained as attribution.
- **Fallback dictionary.** [Datamuse API](https://www.datamuse.com/api/),
  `GET https://api.datamuse.com/words?sp={word}&md=d&max=1`. When primary lookup
  fails, the app accepts only an exact word match and displays the actual provider.
  On November 29, 2026 the packaged primary lookup returned a definition of
  `hello`. A separate request to the fallback endpoint returned the exact word
  with two definitions.
- **Offline speech.** The Windows download includes Piper neural English voices for the United States and Great Britain. The standalone Java JAR includes a portable US English FreeTTS voice. The app synthesizes the spelling when you press **Listen**, including newly added words. [Voice sources and controls](docs/LEARNING_RESOURCES.md#offline-pronunciation)
- **Persistence and older profiles.** `.wordtrail/wordtrail.json` stores accounts,
  password hashes, shared content and private learning records. Version-1 profiles
  still load. Missing review-count fields default to zero. Without a guided-study
  section, a learner starts with fresh guided progress. Saved rounds keep their
  original questions and all 60 legacy curriculum IDs and meanings still resolve.
- **Offline content.** The shared catalogue combines 7,500 curriculum words with the original 16 sample words and questions. Twelve starter headwords overlap. Existing starter IDs, examples, authored questions and private edits stay usable. The 1,500 new curriculum entries have traceable WordNet senses and extend Levels 13–15. [Dictionary and category sources](docs/CONTENT_CREDITS.md#english-curriculum)
- **File safety and portability.** A process lock protects the profile directory.
  Profile updates use a temporary snapshot and atomic replacement where supported.
  **Backup & restore** exports one learner's records to a new file. Restore checks
  the previewed bytes, saves a recovery archive and then replaces that learner's
  records. The [backup guide](docs/LEARNING_RESOURCES.md#backup-and-restore)
  explains the file format and recovery steps.

- The supplied `DBUserDataAccessObject.java` informed the repository/adapter design.
  This project uses a public dictionary API plus local storage instead of the
  example's shared HTTP user server. These provide the API and persistence
  mechanisms requested by the project overview.

Local storage is intended for a classroom desktop demo. Anyone with write access
to the data folder can edit its contents. Cross-device sync, remote account
security and password recovery are future extensions.

## Design

```text
Swing view → controller → input boundary / interactor → entity
                           ↓ repository / gateway ports
                     JSON, PBKDF2, HTTP adapters
Interactor results → presenter → plain view models → Swing view
```

`entity` and `usecase` contain no Swing, HTTP or JSON dependencies. `Application`
wires implementations through interfaces. Focused use-case interfaces give each
story a focused boundary. Background `SwingWorker` tasks keep I/O off the EDT.
Repository, Adapter, Strategy and dependency injection patterns support the design.

Personal vocabulary edits pass immutable input DTOs to the interactor, which
reports persisted success or expected failure through `PersonalVocabularyOutputBoundary`.
The dedicated presenter creates the save result. The UI keeps entered text after
failure and selects the saved word after a successful refresh. Pronunciation and backup
each have their own input and output boundaries, interactor, controller and presenter.
The backup screen passes the validated preview back for confirmation. See the
[UC-08 walkthrough](docs/ARCHITECTURE.md#uc-08-personal-vocabulary-edit-flow) for the
request, output and thread boundaries.

## Validation

The shared-topic build exercises Vocabulary, Flashcards and Quiz for all **69 topics** and passed **213 JUnit tests** with all **1,174/1,174 Entity and Use Case lines** covered. On Windows, both neural voices generated non-silent PCM for every one of the 7,504 shared headwords and seven additional spellings. These checks did not open a speaker. The portable Java voice was also checked with words outside the catalogue.

The adaptive placement and pronunciation build passed **218 JUnit tests** with **1,154/1,154 Entity and Use Case lines** covered. Tests exercise both paths through new-account setup, changes in question difficulty, restored placements, varied quiz choices, and small-screen navigation. The packaged Windows build decoded the human recording for *escalate* and opened an audio output line with digital silence.

The expanded word bank passed **211 JUnit tests** with **1,088/1,088 Entity and Use Case lines** covered. The curriculum tests compare all 1,128 original entries, verify 400 words per level, and exercise source lookup in the desktop UI.

The December 1 topic-writing build passed **210 JUnit tests** and covered **1,085/1,085 Entity and Use Case lines**. Swing tests cover automatic prompts, changing topics, switching modes and revising a draft. A local HTTP service verified both Gemini request formats, scoring limits and error handling.

The December 1, 2026 desktop-navigation build passed **198 JUnit tests**, including the study-home, one-click and keyboard workflows at 934×660 and 1080×780. Entity and Use Case line coverage was **967/967 (100%)**. The packaged app passed the three integrated MVP checks, and the native Windows launcher opened the Swing window using the same JAR and an existing Java profile.

The November 29, 2026 Windows/JDK 11 clean build of PR #17 passed **196 JUnit tests**
with zero failures, errors or skips. JaCoCo measured **967/967 executable Entity
and Use Case lines (100%)**. Checkstyle reported **1,259 findings** across the
configured sources. The same JAR passed the offline UC-08/09/10 smoke test,
31 package-check assertions, 18 demo-preparation assertions and silent Ogg
decoding. A packaged backup round trip also verified that a changed file is rejected,
restore ends the session, and the recovery archive brings back the preceding goal.
The automated checks use isolated accounts and files.

```sh
mvn clean verify
java tools/CheckPackage.java target/wordtrail.jar target/package-check
java -cp target/wordtrail.jar tools/CheckRecordedPronunciation.java --word glimmerphonic
```

Test reports are in `target/surefire-reports/`, course-layer coverage in
`target/site/jacoco-course-layers/`, style findings in `target/checkstyle-result.xml`
and headless Swing screenshots in `target/ui-snapshots/`. Physical speaker or
headphone playback is a manual check. [PR checks](https://github.com/fanfan170721/team-project/pull/17/checks) ·
[Earlier verification snapshots](docs/VERIFICATION.md)

## Screenshots

These are real Swing component renders from the integration test, with synthetic
demo accounts and content. Desktop fonts and window decorations vary by OS.

![Study home](docs/images/study-home.png)

![One-click answer choices](docs/images/guided-question-compact.png)

Earlier screenshots of the individual tools follow.

![Vocabulary](docs/screenshots/01-vocabulary.png)
![Flashcards](docs/screenshots/03-flashcards.png)
![Quiz](docs/screenshots/05-quiz.png)
![Progress](docs/screenshots/06-progress.png)
![Personal vocabulary](docs/screenshots/07-personal-editor.png)
![Saved personal definition and confirmation](docs/screenshots/10-personal-save-result.png)
![Review counts and sorting](docs/screenshots/08-review-counts.png)

## Project documents

- [User stories and acceptance criteria](docs/USER_STORIES.md)
- [Formal use cases and MVP ownership](docs/USE_CASES.md)
- [Guided study and placement](docs/GUIDED_STUDY.md)
- [Recorded audio, English curriculum and portable backups](docs/LEARNING_RESOURCES.md)
- [Architecture, patterns, SOLID and tradeoffs](docs/ARCHITECTURE.md)
- [UI wireframes](docs/UI_WIREFRAMES.md)
- [Development and review workflow](docs/DEVELOPMENT.md)
- [Presentation and demo guide](docs/DEMO.md)
- [Verification record](docs/VERIFICATION.md)
- [Future extensions](docs/FUTURE_WORK.md)
- [Baseline PR description](docs/PR_DESCRIPTION.md)
- [Personal vocabulary PR description](docs/PERSONAL_VOCABULARY_PR.md)
- [Course delivery checklist](docs/DELIVERY_CHECKLIST.md)
- [Signed team contract](TeamContract.md)
