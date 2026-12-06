# Content and audio credits

## English curriculum

The graded curriculum has 7,500 unique English words. The first 6,000 keep their original levels. A further 1,500 less frequent headwords extend Levels 13–15. Four additional starter words bring the shared vocabulary, flashcard and topic quiz pool to 7,504 distinct headwords.

### WordNet expansion

**English definitions.** Princeton University's WordNet 3.0 supplies one English
sense for each of the 6,372 added headwords. WordTrail displays the part of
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
records its WordNet sense key and both source ranks. The next 1,500 rows and the complete topic index are in [english-study-topics.json](../src/main/resources/english-study-topics.json). The theme builder maps each headword to one of 69 reading topics. It matches older glosses to WordNet senses, follows the closest matching semantic category in the WordNet hierarchy and uses reviewed assignments for classroom words. The 16 original starter cards keep their topics and IDs. For 18 multi-sense words, a topic card uses a matching WordNet definition and cites its source synset. For example the technology card for *mouse* describes a pointing device. The education card for *teach* uses the verb sense. The original graded definitions remain available in the word bank. [Topic rules and reviewed words](../tools/wordnet_topics.py) · [WordNet database relations](https://wordnet.princeton.edu/documentation/wndb5wn) · [WordNet lexicographer files](https://wordnet.princeton.edu/documentation/lexnames5wn)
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

## Offline voices

The Windows build uses the existing Piper engine. The American voice is LJ Speech, trained on a public-domain English speech corpus. The British voice is Southern English Female, trained on OpenSLR 83 (CC BY-SA 4.0). Each pronunciation is synthesized locally from its spelling. The standalone Java app uses the FreeTTS CMU Kevin voice. The application displays the accent and engine actually used.

[Piper release](https://github.com/rhasspy/piper/releases/tag/2023.11.14-2) · [US model card](https://huggingface.co/rhasspy/piper-voices/blob/a6a610ca99eea18a5730d7db5b46ad129b80d5ac/en/en_US/ljspeech/medium/MODEL_CARD) · [UK model card](https://huggingface.co/rhasspy/piper-voices/blob/a6a610ca99eea18a5730d7db5b46ad129b80d5ac/en/en_GB/southern_english_female/low/MODEL_CARD) · [FreeTTS](https://freetts.sourceforge.io/) · [Distributed notices](../src/main/resources/licenses/speech/NOTICE.txt)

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
