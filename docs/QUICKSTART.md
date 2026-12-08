# Running and modifying WordTrail

## Run the application

### Windows desktop

1. Download `WordTrail-Windows-x64.zip` from the [public Gemini demo release](https://github.com/fanfan170721/team-project/releases/tag/v1.0.0-public-demo) and extract the whole ZIP.
2. Open **WordTrail.exe**. Keep the EXE, `app`, `runtime` and supporting files together. The downloadable version stores accounts and progress in `%LOCALAPPDATA%\WordTrail\profile`.
3. Create an account to start a 20-question adaptive placement at Level 8. To choose your own level, click **Skip test and choose my level** and check the example reading contexts. Save your level and goal, then click **Start studying**. Returning users see **Continue studying** for a saved round.

**Gemini on another computer.** Use the public demo download, open **Write an essay**, enter a practice paragraph, confirm the adult demo eligibility checkbox and click **Review with Gemini**. A new download uses the shared free service without a personal key or invitation. Public and private course reviews share the same limit of four requests per minute and 30 per UTC day. If the allowance runs out, keep the draft open and retry later. Your previous course invitation still works.

For an existing WordTrail profile, close its other window and launch the EXE with `--data-dir` followed by that profile folder. A Windows shortcut can keep this argument for future launches.

To explore the bank, open **Vocabulary**, **Flashcards** or **Quiz** and pick one of the 69 topics. With the topic menu focused, type the first letters to jump to a theme. For example, **Weather and climate** has 26 words and **Animals** has 76. The quiz and flashcard screens show how many words are available. A quiz can use up to 100 different questions. Click **Listen** for offline pronunciation. To hear a spelling outside the bank, open **Home → Word bank**, type the word and press **Listen**.

### Build from source

The project uses Java 11, Maven and Java Swing. CI checks JDK 11 and 17. Install JDK 11 or later and
Maven 3.9 or later before using the command-line build. From the project root, run:

```sh
mvn clean verify
java -jar target/wordtrail.jar
```

In IntelliJ IDEA, open `pom.xml`, wait for Maven import, select JDK 11 or later,
and run `src/main/java/com/wordtrail/app/Main.java`. Keep the working directory
set to the project root.

In a Windows source checkout, double-click `run.cmd` in the project root, or run this in PowerShell:

```powershell
.\run.ps1
```

The launcher uses the project root as its working directory and detects added,
changed and deleted build inputs. Use `.\run.ps1 -Build` to force a clean build and tests.
`.\run.ps1 -Check` checks the packaged entry point without opening a window or
accessing the network.

`mvn verify` creates `target/wordtrail.jar`, including runtime dependencies and
sample content. Running the packaged JAR only requires Java 11 or later. Build
artifacts and local account data are excluded from Git.

Keep persistent profiles outside `target/`: Maven's `clean` step deletes that
directory. The Windows launcher rejects an explicit data directory inside
`target/` and stops a rebuild if it finds an existing `wordtrail.json` there.
Direct Maven commands do not have this protection. If you used an older demo
command, close WordTrail, make and check a backup, then move the entire profile
directory out of `target/` to `.wordtrail/demo` (or another persistent location)
before rebuilding. Choose a new destination if it already contains a profile;
do not overwrite it. A backup alone does not clear the guard while the original
profile remains under `target/`.

To check the packaged application without opening a window or using the network:

```sh
java tools/CheckPackage.java target/wordtrail.jar target/package-check
```

This command checks packaged dependencies, seed content, personal-word
persistence, account-isolated CSV export and review planning without changing
progress, then reopens an isolated profile. It records the JAR hash and outcome;
it does not use personal account data. PR #10 was approved and merged on
November 22. An exclusive lock prevents overlapping checks from sharing evidence;
use a different output directory for a parallel check.

The November 22 shared feature base is `Emilia/project-delivery` at `924c56f`. UC-08, UC-09
and UC-10 are complete UI flows; **Export results** and **Review plan** are
available to every account. The publication candidate carries this reviewed
version to `main`; check its merge status before choosing a checkout.
See [HANDOFF.md](HANDOFF.md) for current contribution and merge status.

The first launch asks you to create an administrator. Usernames contain 3–30
English letters, digits or underscores; passwords contain 8–128 characters.
Usernames are case-insensitive. No default username or password is provided.
Setup signs in the new administrator. To create a learner, log out and click
**Register a learner account**. Administrators can also use all
learning features.

To build the self-contained Windows folder from the verified JAR, use JDK 17 or later on Windows from the project root:

```sh
java tools/PackageWindows.java target/wordtrail.jar target/windows
```

The output is `target/windows/WordTrail/WordTrail.exe`. For a local installation that should always open an existing Java profile, pass that profile directory as the optional third argument. Use a fresh output directory for each build.

## Use the screens

The home card starts or resumes a 20-word round. The overview lets you mark words you already know. Choose **Learn these words**, then **Next word** until **Start quiz** appears. Click a definition once or press **1–4** to answer. Press **0** for an unknown word. Choose **Listen** when you want to hear a recording.

The home cards open the mistake notebook, round history, review plan, word bank, achievements and backups. Choose **Set level & goal** in the footer to change your preferences. The home dashboard also has direct shortcuts to the following tools.

1. **Vocabulary:** Select a topic or search for a word or meaning. Selecting a
   table row shows its definition and example. **Save for review later** adds it
   to your private review list; online lookup calls the dictionary API.
   **Add my word** creates a personal word, and **Edit my definition** changes
   your definition of the selected word. These changes affect only the current
   account and are used by flashcards and newly started quizzes.
2. **Flashcards:** Select a topic and choose **Start deck**. Select **Use review
   list only** to study saved words. Recall the meaning, select **Reveal
   definition**, then **Complete review** to record a completed review. A card
   visit can be recorded once. After moving to another card and returning, the
   word can be reviewed again, including on the same day. Daily study totals
   still count distinct words. **Next card** wraps to the first card after the
   last one.
3. **Quiz:** Choose a topic and question count. When fewer questions are
   available, the quiz uses those available. Submit one answer, read the
   feedback and continue. Results are saved only after the final question;
   abandoned quizzes are not recorded.
4. **Review later:** View and remove words saved by the current account.
   **Reviews** shows completed-review counts and **Last reviewed** shows the
   most recent completion time. **Order** supports alphabetical order, lowest
   or highest review count, and most recent review. Column headers also sort
   the table. The Vocabulary screen offers the same ordering choices.
5. **Progress:** View distinct words studied, the study streak, daily totals for
   the last 14 days, quiz history and overall accuracy. Accuracy is weighted
   across all answered questions.
6. **Admin:** This screen is available only to administrators. Add a word, then
   use **Add quiz question** to link a question to that word, enter four distinct
   choices and select the correct answer. You can add new topics. Online
   lookup can fill a definition, which remains editable before saving.

## Writing an essay

1. Open **Home → Write an essay**. Use the assigned topic, click **New topic**, or choose **Free writing**. You can draft up to 12,000 characters offline.
2. If you are 18 or older and are evaluating the app in an eligible free-service region, confirm eligibility and click **Review with Gemini**. This sends the draft, your current WordTrail level and any assigned topic to Google. Your account name stays on your device. Google may use the material to improve its products, and human reviewers may read it. Submit practice text free of personal, sensitive or confidential details.
3. Read your original draft at the top. Red wavy underlines mark spelling and grammar errors. For suggested revisions, start with yellow (high priority), then green (medium) and blue (low). The notes below explain changes and include whole-essay advice. Feedback at lower levels focuses on the basics. Higher levels expect more precise and developed writing.
4. Check the four writing scores. Topic practice adds a fifth score for relevance. The **Your revision** box beneath the feedback starts with the draft you just submitted. Edit it there and select **Submit revision**.
5. Each new review shows what improved and what still needs work. Topic practice reassesses relevance to the original question each time. For comparison, Google also receives the most recently reviewed draft and up to 6,000 characters of its feedback. If a review fails, your current edits remain available to retry. Copy any text you want to keep before closing WordTrail or signing out.

### Configure the private course review service

The course maintainer completes this setup once. Learners receive a privately configured copy of WordTrail and use the review button directly.

1. In Google AI Studio, create a key in a project on the **Free** tier with billing unlinked. The service calls `gemini-3.1-flash-lite`. Check the project's active quota in AI Studio. [Create a key](https://aistudio.google.com/apikey) · [Model pricing](https://ai.google.dev/gemini-api/docs/pricing#gemini-3.1-flash-lite) · [Project quotas](https://ai.google.dev/gemini-api/docs/rate-limits)
2. Create a standalone Google Apps Script project using the V8 runtime. Copy the repository's `Code.gs` into its script editor. In **Project Settings → Script properties**, set `GEMINI_API_KEY` to the Google key. Generate a separate random course access value on your computer (32 random bytes encoded as 64 lowercase hex characters works). Set `WORDTRAIL_DEMO_ACCESS_SHA256` to the lowercase hexadecimal SHA-256 digest of the access value's UTF-8 text, excluding any trailing newline. [Review script](../tools/essay-service/Code.gs) · [Script properties](https://developers.google.com/apps-script/guides/properties)
3. Choose **Deploy → New deployment → Web app**, execute as the owner, and select **Anyone** so the desktop app can call it without Google sign-in. Authorize the script to connect to the external API and copy the deployment URL ending in `/exec`. The service checks the course access value on every review. It admits at most 4 review requests per minute and 30 per UTC day across the group. Google's own project limits also apply. [Web app deployment](https://developers.google.com/apps-script/guides/web#deploy_a_script_as_a_web_app)
4. Place `wordtrail-essay.properties` beside `wordtrail.jar`. In the extracted Windows download this is the `app` folder. Set `endpoint` to the deployed URL and `access` to the original random course value. Use these two lines, replacing both placeholders.

```properties
endpoint=https://script.google.com/macros/s/<deployment-id>/exec
access=<private-course-access-value>
```

5. Try an invented practice paragraph through **Review with Gemini** and confirm it returns scores. Distribute the configured copy privately to the eligible course participants. Keep the configuration file out of public releases and CI artifacts. To revoke the copies, replace the script property's access digest and issue the new access value to the group.

For the public demo, the maintainer deploys the same script project with the script property `WORDTRAIL_PUBLIC_DEMO` set to `enabled` and publishes its deployment URL in the app. The public request uses the explicit eligibility flag. The private access value and Google key stay out of the public package. Removing that property pauses the public demo and leaves the course route available.

For a maintainer testing a standalone build without the course configuration, setting `GEMINI_API_KEY` in the local launch environment also enables direct review.

## Data and APIs

For the command-line JAR and source launcher, data is stored in `.wordtrail/wordtrail.json` under the working
directory. Close the application before copying this file as a backup. Do not
commit personal account data; `.gitignore` excludes its directory. To use a
separate demonstration environment, run:

```sh
java -jar target/wordtrail.jar --data-dir .wordtrail/demo
```

Only one application instance can use a data directory at a time. If stored data
is corrupt, the application reports an error and preserves the original file
instead of clearing it. The recommended `.wordtrail/` location survives a
normal Maven rebuild; profiles stored under `target/` do not.

The primary external service is [Free Dictionary API](https://dictionaryapi.dev/).
An earlier live check encountered HTTP 530, so the implementation includes
[Datamuse](https://www.datamuse.com/api/) as a fallback. The interface displays
the responding provider's source link and keeps online results separate from
your saved definition. Looking up a word does not save a change. If both
services fail, the application reports the failure and preserves saved data.
Datamuse previously announced an API-key requirement for 2027; consult its
current documentation before continuing to use or replacing that adapter.

The course DAO served as a design reference; this project does not copy its
shared HTTP-server or plaintext-password approach. Dictionary lookup provides
the external API integration, while local JSON provides persistence. The 7,504 shared headwords and 16 original starter questions remain usable offline. Online lookup
reports a connection error when unavailable.

Existing accounts and learning records remain compatible; do not delete
`.wordtrail` when updating. Older records without review counts start counting
when completed reviews are first recorded; historical counts are not inferred.
After updating, close any older WordTrail window and restart with `run.cmd` or
`Main.main()`.

To check the live dictionary service separately, run:

```sh
java -jar target/wordtrail.jar --check-api hello
```

## Find the code to change

| Change | Main location |
| --- | --- |
| Screens, wording and layout | `src/main/java/com/wordtrail/view/` |
| Input coordination and display conversion | `src/main/java/com/wordtrail/adapter/` |
| Use-case business rules | `src/main/java/com/wordtrail/usecase/` |
| Domain data | `src/main/java/com/wordtrail/entity/` |
| Files, APIs and password hashing | `src/main/java/com/wordtrail/data/` |
| Dependency wiring and entry point | `src/main/java/com/wordtrail/app/` |
| Initial vocabulary and questions | `src/main/resources/seed.json` |
| Unit and integration tests | `src/test/java/com/wordtrail/` |

`seed.json` is imported only when a data directory is first created. To test
updated seed content, use a new `--data-dir` or add content through the
administrator forms. Do not delete useful learning records to reload seed data.

## Git and teamwork

The integration branch is `Emilia/project-delivery`. It preserves the authorship
and history of the original AI-assisted implementation and includes the signed
TeamContract from `main`. Contract PR #1 has been merged.

The README records the three complete MVP flows now merged into delivery.
Fuxuan's export flow and Xinyu's review-plan flow include their dedicated
adapters/UI/wiring and tests. [TEAM_TASKS.zh-CN.md](TEAM_TASKS.zh-CN.md) retains
the completed assignments as historical reference; do not repeat them.
Assignments, contract signatures and documentation-only changes do not establish
that an individual's use case has been implemented.

Use branches, tests and pull requests for feature changes, and retain actual
review records. `mvn verify` also generates coverage and Checkstyle reports;
see [VERIFICATION.md](VERIFICATION.md) and [DEVELOPMENT.md](DEVELOPMENT.md).

Read [ARCHITECTURE.md](ARCHITECTURE.md) and [DEMO.md](DEMO.md) before presenting,
and be able to explain the code and design choices.
