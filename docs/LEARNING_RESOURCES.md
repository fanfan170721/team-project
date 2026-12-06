# Learning resources and portable backups

This extension is led by Zidong Yuan and builds on the guided-study work in PR #17.
It preserves the existing UC-09 CSV-export and UC-10 review-plan implementations.

## Offline pronunciation

Press **Listen** on a vocabulary entry, flashcard, quiz question, guided question or word-bank entry. In **Home → Word bank**, typing a spelling without selecting a row also enables **Listen**. The word can be new or personally added. Playback starts only on request. **Stop**, signing out and changing screens cancel playback.

The Windows package includes Piper neural US and UK voices. The standalone Java JAR has a built-in US English FreeTTS voice, which also covers incomplete native installations. Generation happens on the audio worker. The UI displays the voice and accent actually used. The English dictionary lookup is a separate, optional network feature. [Model cards, engine and notices](CONTENT_CREDITS.md#offline-voices)

## Expanded English bank

From **Home → Word bank**, search by English word or definition. Select a row
to read the full definition and its source. For example, search `commute` and
select that exact word to see its verb sense for travelling between home and
work. The source line shows **Princeton WordNet 3.0 (verb 02061846)**. The
catalog works offline. Browsing a word leaves personal study progress unchanged.

There are 7,500 graded headwords and four additional starter words. Vocabulary, Flashcards and Quiz expose the complete 7,504-word pool in 69 themes, each with at least 25 different words. The drop-down lists them alphabetically and supports typing the start of a name. For example, **Cooking and meals** has 25 terms, **Weather and climate** has 26, **Technology** has 64 and **Animals** has 76. Starting a topic deck draws from all words in that theme. A quiz draws up to 100 questions per round. Authored questions retain their choices. Each generated definition question uses distractors from the wider pool. New shared words enter a learner's personal review plan once they are saved, edited or studied. Existing saved questions and account records remain usable.

![A topic quiz using the shared weather and climate pool](images/topic-quiz.png)

To reproduce the extension from the repository root, download `ecdict.csv` and
`WNdb-3.0.tar.gz` from the [pinned dictionary sources](CONTENT_CREDITS.md#wordnet-expansion).
With Python 3.10 or later, run the following command with the paths to those files.

```text
python tools/import_wordnet_extension.py /path/to/ecdict.csv /path/to/WNdb-3.0.tar.gz
python tools/build_topic_curriculum.py /path/to/ecdict.csv /path/to/WNdb-3.0.tar.gz
```

The importer verifies both downloads by SHA-256. It reads the checked-in
`english-study-content.json` and writes the new rows to
`src/main/resources/english-study-wordnet.json`. To reconstruct the original
1,128 entries as well, run the original importer before the extension.

```text
python tools/import_english_content.py tools/english-word-selection.json /path/to/ecdict.csv
```

## Backup and restore

UC-14: As a signed-in learner, I want to move my learning data to another computer
and recover an earlier checkpoint.

1. From Home, open **Backup & restore → Export learning backup** and choose a new JSON filename.
2. On the destination computer, create or sign into the intended account.
3. Choose **Choose and validate backup**. Inspect the source owner and destination
   account. The source username is informational and never determines account access.
4. Check **Replace my learning records with this validated backup**, then choose
   **Restore and sign out**. Sign back in to continue the restored round.

The archive contains that learner's private vocabulary, definition edits, review
list/counts/dates, study days, quiz results, goals, mistakes, mastery, history,
assessment and unfinished guided round. Referenced shared words travel with it.
Conflicting shared vocabulary is restored as private content, leaving the shared
catalog and other accounts unchanged. Accounts, password hashes, roles and the
administrator's shared question bank are not exported.

Validation checks the format/version, SHA-256 checksum, integer counters,
references and guided snapshots before writing. Input is capped at 16 MiB.
The file digest is checked again on restore, so a changed file must be revalidated.
The checksum detects accidental changes; it is not an authenticity signature.

Before replacement, the app writes a validated account recovery archive under
`<data-dir>/backups/before-restore-<id>.json`. If that fails, restore stops.
The existing atomic store then commits the complete replacement. Recovery uses
the same import workflow. Other accounts and credentials remain untouched.
Current question tokens are renewed and a successful restore ends the session.
Export/cancel and failed validation do not change learning data. Existing export
files are never overwritten; choose a different name. These JSON archives contain
personal learning history and should be kept private.

The [UC-14 specification](USE_CASES.md#uc-14-back-up-and-restore-learning) includes
undo and recovery failures. `BackupRepository` returns a `BackupInspection` containing
the selected file, digest, archive owner and destination account. `BackupInteractor`
checks confirmation and account identity, calls the repository and ends the
session after a successful write. `BackupPresenter` formats the output for the
screen. The controller keeps the typed inspection with the preview returned to it
at confirmation. The JSON store rechecks the digest and saves the recovery archive
before atomically committing the destination data.

## Verification on November 29, 2026

- A clean Maven build passed 196 tests. JaCoCo measured 967/967 Entity and Use
  Case lines (100%). See the [build and report commands](../README.md#validation).
- Real JSON tests cover another-account restore, password/role isolation, active
  checkpoint recovery, recovery-file round trip, shared-word collisions, invalid
  references/checksum, changed-after-preview files, oversize input and recovery-write failure.
- Silent audio tests cover actual Ogg decoding, HTTP fixtures, source attribution,
  host rejection, limits, cancellation during lookup or playback, and already
  queued messages after a word change, Stop or close.
- Real Swing tests cover backup selection, cancellation, confirmation, sign-out
  and a file changed between validation and restore. They also cover
  word-bank search and the existing learning workflows at 934×660 and 1080×780.
- Packaged JAR: existing UC-08/09/10 smoke test passed. Both the bundled Ogg fixture
  and a live `world` recording downloaded through the declared Commons source
  decoded silently. No audio device was opened.
- Native sound-device and listening acceptance remains a human review step.

```text
mvn verify
java tools/CheckPackage.java target/wordtrail.jar target/package-check
java -cp target/wordtrail.jar tools/CheckRecordedPronunciation.java src/test/resources/audio/hello-uk.ogg
java -jar target/wordtrail.jar --data-dir .wordtrail/resources-preview
```

Use a separate preview account/data folder until the PR is reviewed.

![Search the English word bank](images/english-word-bank.png)
![Explicit backup restore confirmation](images/backup-restore.png)
