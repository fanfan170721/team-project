"""Build the frequency-graded WordNet extension for WordTrail using only Python's standard library."""

import argparse
import csv
import hashlib
import json
import os
import re
import tarfile
import tempfile
from collections import Counter
from pathlib import Path

WORDNET_URL = "https://wordnetcode.princeton.edu/3.0/WNdb-3.0.tar.gz"
WORDNET_SHA256 = "658b1ba191f5f98c2e9bae3e25c186013158f30ef779f191d2a44e5d25046dc8"
ECDICT_REVISION = "ab22ad36302cafc6349a050e2b60894855208055"
ECDICT_SHA256 = "d1ecbdf9ee2b920afb6f430ca6b6bb9f559588cf0dff86e04bd255f9390843cc"
LEVELS = 15
WORDS_PER_LEVEL = 400
POS_FILES = {"1": "noun", "2": "verb", "3": "adj", "4": "adv", "5": "adj"}
POS_NAMES = {"noun": "noun", "verb": "verb", "adj": "adjective", "adv": "adverb"}
# WordNet indexes content-word senses. Some common grammatical words also name letters or other objects.
FUNCTION_WORDS = set("""
    am an and are as at be been but by can could did do does for from had has have he her
    hers him his how in into is it its may me might must my nor of on or our ours per shall
    she should so than that the their theirs them then there these they this those to upon us
    was we were what when where whether which while who whom whose why will with would you your yours
""".split())

# The tagged corpora sometimes favor a specialist sense over the ordinary learner-facing one.
# These choices point to original WordNet senses after inspecting the competing definitions.
REVIEWED_SENSES = {
    "bill": "bill%1:10:01::", "breadth": "breadth%1:07:00::", "brush": "brush%1:06:00::",
    "call": "call%2:32:01::", "client": "client%1:18:01::", "clip": "clip%1:06:01::",
    "club": "club%1:14:00::", "commute": "commute%2:38:00::", "commuter": "commuter%1:18:00::",
    "consume": "consume%2:34:01::", "cushion": "cushion%1:06:00::", "feedback": "feedback%1:10:00::",
    "glass": "glass%1:06:00::", "hover": "hover%2:38:00::", "library": "library%1:14:00::",
    "off": "off%3:00:00::", "pretty": "pretty%5:00:00:beautiful:00",
    "reservoir": "reservoir%1:06:01::", "video": "video%1:06:00::",
}


def verify(path, expected):
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    if digest.hexdigest() != expected:
        raise ValueError(f"Checksum mismatch for {path.name}. Use the pinned source in docs/CONTENT_CREDITS.md.")


def frequency_ranks(path, known):
    ranks = {}
    with path.open(encoding="utf-8-sig", newline="") as stream:
        for row in csv.DictReader(stream):
            term = row["word"]
            if not re.fullmatch(r"[a-z]{3,22}", term) or term in known or term in FUNCTION_WORDS:
                continue
            if any(part.startswith("0:") for part in row["exchange"].split("/")):
                continue
            bnc, frq = int(row["bnc"] or 0), int(row["frq"] or 0)
            if bnc > 0 and frq > 0:
                ranks[term] = (bnc, frq)
    return ranks


def synsets(archive, wanted):
    records = {}
    for pos in POS_NAMES:
        with archive.extractfile("dict/data." + pos) as stream:
            for raw in stream:
                if not raw[:1].isdigit():
                    continue
                data, gloss = raw.decode("ascii").rstrip().split(" | ", 1)
                fields = data.split()
                if "@i" in fields:  # An instance such as a named person or place.
                    continue
                word_count = int(fields[3], 16)
                lemmas = {word.partition("(")[0] for word in fields[4:4 + 2 * word_count:2]}
                terms = {lemma for lemma in lemmas if lemma in wanted}
                if terms:
                    # The gloss may be followed by quoted usage examples.
                    definition = re.split(r';\s*"', gloss, maxsplit=1)[0].strip()
                    records[pos, fields[0]] = (terms, definition)
    return records


def preferred_senses(path, ranks):
    selected = {}
    with tarfile.open(path, "r:gz") as archive:
        definitions = synsets(archive, ranks.keys())
        with archive.extractfile("dict/index.sense") as stream:
            for raw in stream:
                sense, offset, order, count = raw.decode("ascii").split()
                term, sense_code = sense.split("%", 1)
                reviewed = sense == REVIEWED_SENSES.get(term)
                if term not in ranks or (not reviewed and int(count) == 0):
                    continue
                pos = POS_FILES[sense_code[0]]
                record = definitions.get((pos, offset))
                if not record or term not in record[0]:
                    continue
                # Prefer the most frequently tagged eligible sense, with reproducible tie breakers.
                priority = (not reviewed, -int(count), int(order), sense)
                if term not in selected or priority < selected[term][0]:
                    selected[term] = (priority, record[1], pos, offset, sense)
    return selected


def additions(base, ecdict, wordnet, levels=None):
    known = {row["term"].casefold() for row in base}
    used_glosses = {row["definition"].casefold() for row in base}
    if levels is None:
        counts = Counter(row["level"] for row in base)
        if any(level not in range(1, LEVELS + 1) or count > WORDS_PER_LEVEL for level, count in counts.items()):
            raise ValueError("Base vocabulary exceeds a learning level's capacity.")
        levels = [level for level in range(1, LEVELS + 1) for _ in range(WORDS_PER_LEVEL - counts[level])]
    if not levels:
        return []
    ranks = frequency_ranks(ecdict, known)
    senses = preferred_senses(wordnet, ranks)
    words = []
    for term in sorted(senses, key=lambda word: (sum(ranks[word]), max(ranks[word]), word)):
        _, gloss, pos, offset, sense = senses[term]
        if not 8 <= len(gloss) <= 180 or term in re.findall("[a-z]+", gloss.lower()):
            continue
        if gloss.casefold() in used_glosses:
            continue
        used_glosses.add(gloss.casefold())
        bnc, frq = ranks[term]
        words.append({"id": "wordnet30-" + term, "term": term, "definition": gloss,
                      "level": levels[len(words)], "source": f"Princeton WordNet 3.0 ({POS_NAMES[pos]} {offset})",
                      "senseKey": sense, "bncRank": bnc, "frqRank": frq})
        if len(words) == len(levels):
            break
    if len(words) != len(levels):
        raise ValueError(f"Only {len(words)} terms qualified for {len(levels)} places.")
    return words


def save(output, words):
    metadata = {"version": 1, "wordnetArchive": WORDNET_URL, "wordnetSha256": WORDNET_SHA256,
                "ecdictRevision": ECDICT_REVISION, "ecdictSha256": ECDICT_SHA256}
    lines = ["{"] + [f"  {json.dumps(key)}: {json.dumps(value)}," for key, value in metadata.items()]
    lines.append('  "words": [')
    lines.append(",\n".join("    " + json.dumps(row, ensure_ascii=False) for row in words))
    lines.extend(["  ]", "}", ""])
    stream = tempfile.NamedTemporaryFile("w", dir=output.parent, delete=False, encoding="utf-8", newline="\n")
    temporary = Path(stream.name)
    try:
        with stream:
            stream.write("\n".join(lines))
        os.replace(temporary, output)
    finally:
        temporary.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ecdict", type=Path)
    parser.add_argument("wordnet", type=Path)
    resources = Path(__file__).resolve().parents[1] / "src/main/resources"
    parser.add_argument("--base", type=Path, default=resources / "english-study-content.json")
    parser.add_argument("--output", type=Path, default=resources / "english-study-wordnet.json")
    args = parser.parse_args()
    verify(args.ecdict, ECDICT_SHA256)
    verify(args.wordnet, WORDNET_SHA256)
    original = json.loads(args.base.read_text(encoding="utf-8"))["words"]
    words = additions(original, args.ecdict, args.wordnet)
    save(args.output, words)
    print(f"{len(original)} existing + {len(words)} new = {len(original) + len(words)} words.")


if __name__ == "__main__":
    main()
