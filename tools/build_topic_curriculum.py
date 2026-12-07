"""Build the shared thematic catalogue from the two pinned, licensed WordNet/ECDICT inputs."""
import argparse
import json
import re
import tarfile
from collections import defaultdict
from pathlib import Path

from wordnet_topics import POS, REVIEWED_TOPICS, SenseTopics
from import_wordnet_extension import additions, verify, WORDNET_SHA256, ECDICT_SHA256, POS_FILES

TOPICS = {
    "Description": [0, 1, 2, 7, 25, 26, 44],
    "Actions and change": [4, 11, 22, 30, 35, 36, 42],
    "Nature": [5, 17, 19, 20, 43],
    "Materials and tools": [6, 27],
    "Health and body": [8, 29, 39],
    "Ideas and learning": [9, 31],
    "Communication": [10, 32],
    "Feelings": [12, 16, 37],
    "Food and drink": [13, 34],
    "People and society": [14, 18, 41],
    "Places": [15],
    "Work and money": [21, 40],
    "Science and research": [23, 3],
    "Relationships": [24],
    "Time": [28],
    "Sport and games": [33],
    "Movement": [38],
}
DISPLAY_NAMES = {
    "Health and body": "Health and wellbeing", "Ideas and learning": "Ideas and concepts",
    "Time": "Time and calendars", "Work and money": "Ownership and exchange",
    "Science and numbers": "Science and research", "Materials and tools": "Objects and equipment",
    "Description": "Describing qualities", "Arts and media": "Art and design",
}

MORE_LEX = {
    5: "Animals", 8: "Body and anatomy", 11: "Events and occasions",
    20: "Plants and trees", 22: "Processes and cycles", 25: "Shape and geometry",
    26: "States and conditions", 27: "Materials and chemistry", 35: "Touch and handling",
    36: "Creating and building", 39: "Senses and perception", 2: "Manner and degree",
}
LEX = {number: topic for topic, numbers in TOPICS.items() for number in numbers}
LEX.update(MORE_LEX)

# Familiar classroom topics cut across WordNet's grammatical categories.
GROUPS = {
    "Technology": """algorithm app application audio battery browser byte cable calculator camera chip click code computer computing console cursor cyber database data desktop device digital disk display download electronic electronics email encode encoding engine file folder hardware icon input installation install interface internet keyboard laptop laser link login memory microphone modem monitor mouse network online output password pixel printer processor program programmer programming radar radio robot satellite scanner screen sensor server smartphone software spreadsheet storage switch system tablet technical technology telecom telephone television terminal transmit transmitter upload video virtual website wireless""",
    "Travel": """abroad accommodation airline airplane airport arrival baggage board boarding booking bus cabin cab canal canoe car carriage commute commuter cruise departure destination drive driver driving fare ferry flight fly foreign freeway fuel garage harbour harbor highway hotel itinerary journey landing lane luggage map metro motor motorway passenger passport pilot plane platform port rail railway rent reservation resort road route sail ship station subway suitcase taxi ticket tour tourism tourist traffic train transit transport transportation travel traveller traveler trip tunnel vacation vehicle visa voyage wagon wheel yacht""",
    "Daily Life": """alarm apartment appointment bathroom bed bedroom blanket bowl breakfast broom brush budget carpet chair chore clean closet clothing coat comb cook cup curtain desk dinner dish door dress errand evening family flat floor fork fridge friend furniture garden grocery home homework household house jacket kettle key kitchen lamp laundry lunch mirror morning napkin night notebook outfit oven panel pan park pencil plate pocket refrigerator routine sandwich shirt shoe shop shopping shower skirt sleep sleeping soap sock sofa spoon stairs stove street supper sweater table toilet towel trousers umbrella wardrobe wash washing watch weekend window""",
    "Arts and media": """actor actress album architecture artist artistic audience ballet band book broadcast cartoon celebrity cinema circus comedy concert creative creativity dance dancer drama drawing entertainment exhibition fiction film gallery guitar illustration instrument journalist journal literature magazine media melody movie museum music musician novel orchestra paint painter painting performance photograph photography piano poem poet poetry portrait publish publishing record rehearsal rhythm sculpture singer sketch song stage story studio symphony theatre theater violin""",
    "Work and money": """accountant accounting auction bank banking business career cash charity client commerce commercial company consumer corporation cost credit currency customer debt deposit dividend earnings economy employer employee employment enterprise entrepreneur expense finance financial fund income industry insurance interest invest investment invoice job loan loss management manager market merchant money negotiate occupation office pension price profit promotion purchase receipt recruit rent retail revenue salary sale savings share shop stock tax taxpayer trade transaction wage wealth worker workplace""",
    "Health and body": """allergy ankle antibiotic antibody anxiety artery asthma bacteria blood bone brain breast breathe breathing cancer cell chest clinic clinical cough depression diabetes diagnosis diet disease doctor dose drug emergency exercise eye fever fitness flu foot fracture gene genetic headache health healthcare heart hospital immune infection injury insulin kidney knee lung medical medicine mental muscle nerve nurse nutrition operation organ pain patient pharmacy physician pill pregnancy prescription protein pulse recovery skin skull spine stomach surgeon surgery symptom therapy therapy tissue tongue tooth treatment vaccine vein virus vitamin wound""",
    "Sport and games": """athlete athletic ball baseball basketball bat championship chess coach competition cricket cycling defeat defence defense football golf gym hockey league match medal olympic opponent pitch player racing referee rugby score skateboard soccer stadium swimming team tennis tournament trainer training trophy volleyball wrestling""",
    "Science and numbers": """acid algebra analysis atom atomic biology calculation carbon chemical chemistry coefficient cylinder density diameter ecology electron equation estimate evolution experiment experimental formula fraction frequency friction genetic geometry geology gravity hypothesis laboratory length logic magnetic mathematics measurement molecular molecule neutron nucleus numerical orbit oxygen particle percent percentage physics probability quantum radius ratio research scale science scientific solution spectrum statistic statistics temperature theorem theory variable velocity volume wavelength weight""",
}
OVERRIDE = {w: name for name, words in GROUPS.items() for w in words.split()}

# Terms such as mouse and chip have several WordNet senses. A Technology card uses
# a computing/electronics sense and carries its own synset attribution when needed.
TECH = re.compile(r"\b(computer\w*|electronic\w*|digital|microprocessor|microchip|semiconductor|software|telecommunications|computing|peripheral|internet|magnetic disk|electric current|electrical energy|electrical device|data processing|computer memory|technology)\b", re.I)
TECH_DEFAULT = set("online network interface storage camera engine satellite electronics computer technology television radio video screen radar keyboard".split())
AMBIGUOUS = {
    "Travel": r"travel|transport|vehicle|passenger|traffic|road|rail|airport|aircraft|station|journey|destination|trip|train|boat|ship|route|hotel|lodging|wheel|vacation",
    "Sport and games": r"sport|fitness|game|player|athlet|tennis|soccer|cricket|baseball|football|compete|competition|tournament|race|wager|chess|gymnast",
    "Health and body": r"body|patient|medical|disease|anatom|organic|organism|bodily|biolog|cell|health|hospital|muscle|blood|bone|pain|drug|treatment|infections?|living tissue",
    "Work and money": r"money|bank|wealth|business|employ|financ|payment|commerce|occupation|work|earn|trade|cost|pric|consumer|sell|industry|industrial|market|econom",
    "Arts and media": r"artistic|music|theater|theatre|cinema|film|artist|paint|performance|entertain|book|writ|picture|image|poet|fiction|media|dance|stage|audience",
}
CHECK_CONTEXT = set("""pitch match race bat score defence defense exercise cell organ joint foot treatment operation pulse
    trade rate interest capital stock bill share charge return bond note deposit sale issue train station board port rent
    reservation lane coach fly drive park ticket landing plane route net terminal project stage record instrument band
    play novel sketch paint brush panel club ring""".split())

def technology_senses(words, archive):
    wanted = {w["term"] for w in words if OVERRIDE.get(w["term"]) == "Technology"}
    candidates = defaultdict(list)
    with tarfile.open(archive, "r:gz") as db:
        for pos in sorted(set(POS_FILES.values())):
            with db.extractfile("dict/data." + pos) as rows:
                for line in rows:
                    if not line[:1].isdigit():
                        continue
                    data, raw_gloss = line.decode("ascii").rstrip().split(" | ", 1)
                    fields = data.split()
                    gloss = re.split(r';\s*"', raw_gloss, maxsplit=1)[0].strip()
                    if not TECH.search(gloss):
                        continue
                    lemmas = {w.partition("(")[0] for w in fields[4:4 + 2*int(fields[3], 16):2]}
                    for term in wanted & lemmas:
                        matches = TECH.findall(gloss)
                        score = (int("(computer science)" in gloss) + int("computer" in gloss), len(set(matches)), -len(gloss))
                        candidates[term].append((score, pos, fields[0], gloss))
    return {term: max(senses) for term, senses in candidates.items()}

def normalized(text):
    return re.sub(r"[^a-z0-9 ]", "", re.sub(r"^(n|v|a|adj|adv)\.\s*", "", text.lower())).strip()

def classify(words, archive, seed_topics):
    missing = {w["term"]: normalized(w["definition"]) for w in words if not w.get("senseKey")}
    matches = defaultdict(list)
    with tarfile.open(archive, "r:gz") as db:
        for pos in set(POS_FILES.values()):
            with db.extractfile("dict/data." + pos) as rows:
                for line in rows:
                    if not line[:1].isdigit():
                        continue
                    data, gloss = line.decode("ascii").rstrip().split(" | ", 1)
                    fields = data.split()
                    count = int(fields[3], 16)
                    for lemma in {w.partition("(")[0].lower() for w in fields[4:4 + count * 2:2]} & missing.keys():
                        clean = normalized(re.split(r';\s*"', gloss, maxsplit=1)[0])
                        matches[lemma].append((pos, fields[0], clean))
        ranked = {}
        with db.extractfile("dict/index.sense") as rows:
            for line in rows:
                sense, offset, order, count = line.decode("ascii").split()
                term, code = sense.split("%", 1)
                if term not in missing:
                    continue
                pos = POS_FILES[code[0]]
                for p, candidate, gloss in matches[term]:
                    if p != pos or candidate != offset:
                        continue
                    target = missing[term]
                    overlap = len(set(gloss.split()) & set(target.split())) / max(1, len(set(gloss.split()) | set(target.split())))
                    priority = (gloss == target, overlap, int(count), -int(order), sense)
                    if term not in ranked or priority > ranked[term][0]:
                        ranked[term] = (priority, int(code.split(":")[1]), (pos, offset))
    pos_codes = {filename: letter for letter, filename in POS.items()}
    hierarchy = SenseTopics(archive)
    topics = defaultdict(list)
    specialised = {}
    tech = technology_senses(words, archive)
    for word in words:
        term = word["term"]
        sense = word.get("senseKey")
        lex = int(sense.split(":")[1]) if sense else ranked.get(term, (None, -1))[1]
        base_topic = LEX.get(lex, "Language and grammar")
        topic = OVERRIDE.get(term, base_topic)
        gloss = word["definition"]
        if TECH.search(gloss):
            topic = "Technology"
        elif topic == "Technology" and term not in TECH_DEFAULT:
            if term in tech:
                _, pos, offset, meaning = tech[term]
                label = {"adj": "adjective", "adv": "adverb"}.get(pos, pos)
                specialised[word["id"]] = {"definition": meaning, "source": f"Princeton WordNet 3.0 ({label} {offset})"}
            else:
                topic = base_topic
        elif term in CHECK_CONTEXT and topic in AMBIGUOUS and not re.search(AMBIGUOUS[topic], gloss, re.I):
            topic = base_topic
        if term in seed_topics:
            topic = seed_topics[term]
        elif term in hierarchy.card_senses:
            topic, specialised[word["id"]] = hierarchy.card_senses[term]
        elif term in REVIEWED_TOPICS:
            topic = REVIEWED_TOPICS[term]
        elif topic != "Technology":
            if sense:
                pos = POS_FILES[sense.split("%")[1][0]]
                offset = word["source"].split()[-1].rstrip(")")
                topic = hierarchy.lookup((pos_codes[pos], offset)) or topic
            elif term in ranked:
                pos, offset = ranked[term][2]
                topic = hierarchy.lookup((pos_codes[pos], offset)) or topic
        if lex == 34 and topic == "Food and drink" and not re.search(
                r"\b(eat\w*|drink\w*|food|appetite|meal|swallow\w*|digest\w*|hungr\w*|thirst\w*|chew\w*|nutrition)\b", gloss, re.I):
            topic = "Actions and change"
        topics[DISPLAY_NAMES.get(topic, topic)].append(word["id"])
    return dict(sorted(topics.items())), specialised

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ecdict", type=Path)
    parser.add_argument("wordnet", type=Path)
    parser.add_argument("--resources", type=Path, default=Path(__file__).resolve().parents[1] / "src/main/resources")
    args = parser.parse_args()
    verify(args.ecdict, ECDICT_SHA256)
    verify(args.wordnet, WORDNET_SHA256)
    def read(name):
        return json.loads((args.resources / name).read_text(encoding="utf-8"))["words"]
    base = read("english-study-content.json") + read("english-study-wordnet.json")
    # The next frequency-ranked headwords extend the upper levels without moving any original word.
    extra = additions(base, args.ecdict, args.wordnet, [level for level in (13, 14, 15) for _ in range(500)])
    seed_topics = {row["term"]: row["topic"] for row in read("seed.json")}
    topics, specialised = classify(base + extra, args.wordnet, seed_topics)
    result = {"version": 1, "topics": topics, "topicSenses": specialised, "words": extra}
    (args.resources / "english-study-topics.json").write_text(json.dumps(result, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")
    print(f"{len(base)} retained, {len(extra)} added, {len(topics)} topics")
    print({topic: len(ids) for topic, ids in topics.items()})

if __name__ == "__main__":
    main()
