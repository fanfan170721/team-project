# Content and audio credits

## English curriculum

WordTrail ships 6,000 distinct English words, with 400 in each of 15 learning levels.

### WordNet expansion

**English definitions.** Princeton University's WordNet 3.0 supplies one English
sense for each of the 4,872 added headwords. WordTrail displays the part of
speech and synset offset under the definition. For example, `commute` uses the
verb sense `commute%2:38:00::`, stored at offset `02061846` in `dict/data.verb`.
[WordNet 3.0 database archive](https://wordnetcode.princeton.edu/3.0/WNdb-3.0.tar.gz) ·
[Database format](https://wordnet.princeton.edu/documentation/wndb5wn) ·
[Princeton license](https://wordnet.princeton.edu/license-and-commercial-use) ·
[Bundled notice](../src/main/resources/licenses/WORDNET-LICENSE.txt)

**Word selection and difficulty.** WordTrail combines the `bnc` and `frq`
frequency rankings from ECDICT revision `ab22ad36302cafc6349a050e2b60894855208055`.
Added terms with lower combined ranks fill the earlier available places.
Levels are project-defined learning groups. Each added row in
[`english-study-wordnet.json`](../src/main/resources/english-study-wordnet.json)
records its WordNet sense key and both source ranks.
[ECDICT field descriptions](https://github.com/skywind3000/ECDICT/blob/ab22ad36302cafc6349a050e2b60894855208055/README.md) ·
[Pinned source CSV](https://raw.githubusercontent.com/skywind3000/ECDICT/ab22ad36302cafc6349a050e2b60894855208055/ecdict.csv) ·
[ECDICT MIT license](../src/main/resources/licenses/ECDICT-LICENSE.txt)

| Input used by the importer | SHA-256 |
| --- | --- |
| Princeton `WNdb-3.0.tar.gz` | `658b1ba191f5f98c2e9bae3e25c186013158f30ef779f191d2a44e5d25046dc8` |
| ECDICT `ecdict.csv` | `d1ecbdf9ee2b920afb6f430ca6b6bb9f559588cf0dff86e04bd255f9390843cc` |

### Original 1,128 entries

The original Python application supplied a selection of 1,080 terms. Combining
it with the 60-word Java reference, removing duplicate terms and omitting the
proper name `erika` yielded 1,128 entries. Of these, 1,016 use English glosses
from the pinned ECDICT revision above, 52 use project-authored glosses and 60
retain their Java curriculum definitions. Their IDs, terms, levels and meanings
are preserved. Some upstream ECDICT English glosses derive from WordNet. Both
license notices ship with the app.
[Original selection](../tools/english-word-selection.json) ·
[Project glosses](../tools/english-gloss-overrides.json) ·
[Rebuild instructions](LEARNING_RESOURCES.md#expanded-english-bank)

## Recordings

The [Dictionary API](https://dictionaryapi.dev/) returns audio URLs and attribution.
Recordings are fetched only after a user chooses Listen. The UI retains provider
source/license details and the actual available accent. Commons recovery reads
the stated source page's metadata. A recording's license is separate from the API
and from the application's code license. Runtime recordings are not bundled.

English Wiktionary also indexes original Wikimedia Commons recordings. WordTrail verifies the English filename against the selected headword, and displays the file's speaker or source page and license. [Wiktionary entry for escalate](https://en.wiktionary.org/wiki/escalate) · [Commons recording by Vealhurl](https://commons.wikimedia.org/wiki/File:LL-Q1860_%28eng%29-Vealhurl-escalate.wav)

The unmodified test fixture has its own
[creator, source and CC BY 3.0 US attribution](../src/test/resources/audio/ATTRIBUTION.txt).
It is used for silent decoder verification and is not auto-played.

## Audio libraries

- JLayer 1.0.1 (javazoom): LGPL. [Source artifact](https://repo.maven.apache.org/maven2/javazoom/jlayer/1.0.1/jlayer-1.0.1-sources.jar).
- VorbisSPI 1.0.3.3, JOrbis and Tritonus Share: LGPL.
  [VorbisSPI source artifact](https://repo.maven.apache.org/maven2/com/googlecode/soundlibs/vorbisspi/1.0.3.3/vorbisspi-1.0.3.3-sources.jar).
- Jackson Databind/Core/Annotations 2.17.2: Apache 2.0.
  [Jackson source and license](https://github.com/FasterXML/jackson-databind/tree/jackson-databind-2.17.2).

The dependency implementations are unmodified. The Maven build and source are
available so users can replace/relink the audio libraries. Packaged service
descriptors are merged to retain the Ogg Java Sound decoder.

Full LGPL 2.1 and Apache 2.0 license texts are bundled under src/main/resources/licenses.
