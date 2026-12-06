"""Assign specific reading topics using the hierarchy of the selected WordNet 3.0 sense."""
import tarfile

# Each reference names a lemma, part of speech and sense number in WordNet 3.0.
# A nearer ancestor wins. Declaration order only resolves equal distances.
ROOTS = {
    "Animals": "animal.n.01",
    "Plants and trees": "plant.n.02 plant_part.n.01",
    "Weather and climate": "weather.n.01 atmospheric_phenomenon.n.01 climate.n.01",
    "Land and water": "geological_formation.n.01 body_of_water.n.01 soil.n.02",
    "Buildings and rooms": "building.n.01 room.n.01 building_material.n.01",
    "Clothing and accessories": "clothing.n.01 footwear.n.02 headdress.n.01 jewelry.n.01",
    "Furniture and home": "furniture.n.01 home_appliance.n.01 furnishing.n.02 household_linen.n.01",
    "Tools and machinery": "tool.n.01 machine.n.01 implement.n.01",
    "Vehicles and transport": (
        "motor_vehicle.n.01 wheeled_vehicle.n.01 road.n.01 railway.n.02 vessel.n.02 "
        "aircraft.n.01 air_travel.n.01 voyage.n.02"
    ),
    "Food and drink": "food.n.02 foodstuff.n.02 vegetable.n.01 fruit.n.01 meat.n.01",
    "Cooking and meals": "cooking.n.01 meal.n.01 cook.v.02 kitchen_utensil.n.01",
    "Body and anatomy": "body_part.n.01 bodily_fluid.n.01",
    "Illness and treatment": (
        "illness.n.01 symptom.n.01 medical_care.n.01 drug.n.01 injury.n.01 "
        "medical_instrument.n.01"
    ),
    "Education and teaching": (
        "education.n.01 teaching.n.01 educational_institution.n.01 educator.n.01 "
        "student.n.01 teach.v.01"
    ),
    "Books and publishing": "publication.n.01 literary_composition.n.01 author.n.01 writing.n.04",
    "Music and performance": "music.n.01 musical_instrument.n.01 performing_arts.n.01 performer.n.01",
    "Art and design": "fine_arts.n.01 graphic_art.n.01 design.n.04",
    "Speech and conversation": "speech_act.n.01 discussion.n.01 talk.v.02 utter.v.02",
    "Messages and documents": "document.n.01 written_communication.n.01 message.n.02",
    "Law and justice": "law.n.02 legal_action.n.01 legal_document.n.01 court.n.01 crime.n.01 lawyer.n.01",
    "Government and politics": (
        "government.n.01 political_orientation.n.01 political_unit.n.01 statesman.n.01 "
        "election.n.01"
    ),
    "Military and defence": "military_unit.n.01 serviceman.n.01 military_action.n.01 weapon.n.01",
    "Religion and belief": "religion.n.01 deity.n.01 clergyman.n.01 religious_ceremony.n.01",
    "Family and kinship": "relative.n.01 kinship.n.02 family.n.04",
    "Jobs and careers": "worker.n.01 occupation.n.01 professional.n.01 employer.n.01",
    "Money and banking": (
        "money.n.01 monetary_unit.n.01 payment.n.01 financial_institution.n.01 debt.n.02"
    ),
    "Business and trade": (
        "commerce.n.01 business_enterprise.n.01 commercial_enterprise.n.02 transaction.n.01 "
        "merchant.n.01"
    ),
    "Numbers and measures": "number.n.02 unit_of_measurement.n.01 magnitude.n.01 measure.v.01",
    "Shape and geometry": "shape.n.02 plane_figure.n.01",
    "Materials and chemistry": "chemical_element.n.01 compound.n.02 material.n.01",
    "Light and sound": "sound.n.01 light.n.01 color.n.01 noise.n.01",
    "Space and position": "position.n.01 direction.n.02 distance.n.01 spatial_relation.n.01",
    "Thinking and decisions": "reasoning.n.01 deciding.n.01 decide.v.01 think.v.03",
    "Memory and knowledge": "memory.n.01 knowledge_domain.n.01 information.n.02 learn.v.01 know.v.01",
    "Feelings": "emotion.n.01 mood.n.01 feel.v.01",
    "Movement": "walk.v.01 run.v.01 step.n.03",
    "Growth and decline": "increase.v.01 decrease.v.01 increase.n.03 decrease.n.01",
    "Creating and building": "create.v.02 make.v.03 construction.n.01",
    "Ownership and exchange": "give.v.03 get.v.01 transfer.n.01",
    "Touch and handling": "touch.v.01 move.v.02 manipulate.v.02",
    "Disputes and conflict": "contend.v.06 competition.n.03 dispute.n.01 fight.v.02",
    "Size and scale": (
        "size.n.01 largeness.n.01 smallness.n.01 large.a.01 small.a.01 broad.a.01 "
        "narrow.a.01"
    ),
    "Quality and accuracy": "accuracy.n.01 correctness.n.01 accurate.a.01 inaccurate.a.01 precise.a.01",
    "Effort and ability": (
        "ability.n.02 skill.n.01 difficulty.n.02 easy.a.01 difficult.a.01 competent.a.01"
    ),
    "Character and behaviour": (
        "character.n.03 personality.n.01 temperament.n.02 honest.a.01 loyal.a.01 "
        "selfish.a.01"
    ),
    "Time and frequency": "frequency.n.01 periodicity.n.01 frequent.a.01 infrequent.a.01 periodic.a.01",
    "Safety and danger": "danger.n.01 protection.n.01 safety.n.01 protect.v.01",
}

# Classroom words are assigned using their displayed definitions. A bank is a riverbank
# in the graded catalogue, while May is the month and a chapter is part of a book.
REVIEWED = {
    "Language and grammar": (
        "language grammar noun verb accent syllable syntax phrase idiom vocabulary dialect "
        "linguistic pronoun lexicon semantics metaphor adjective bilingual translation "
        "grammatical"
    ),
    "Creating and building": "make",
    "Actions and change": "do",
    "Ownership and exchange": "get give take",
    "Law and justice": "legitimization",
    "Processes and cycles": "suburbanization",
    "Buildings and rooms": "plant",
    "Shape and geometry": "homeomorphism",
    "Numbers and measures": "photogrammetry cohomology differentiability",
    "Tools and machinery": "microfabrication micromachining",
    "Materials and chemistry": (
        "magnetoresistance magnetostriction microencapsulation stereochemistry "
        "polycondensation transesterification hydroxyapatite"
    ),
    "Science and research": (
        "biomechanics oceanographic electrophysiology electrodynamics spectrophotometry "
        "spectrofluorometry renormalization"
    ),
    "Illness and treatment": "electroencephalography pathophysiology histopathology bronchoscopy",
    "People and society": "inclusiveness indigenization communality",
    "Feelings": "sad",
    "Furniture and home": "cupboard drawer shelf cushion blanket pillow",
    "Business and trade": (
        "business corporation commerce retail retailer company customer industry sell "
        "consumer firm manufacturer"
    ),
    "Weather and climate": (
        "fog drizzle rainfall tornado weather windy drought rainbow humidity blizzard "
        "meteorology breeze sky mist haze"
    ),
    "Government and politics": (
        "political parliament parliamentary senator senate presidential mayor governor "
        "election electoral elect ballot voter democracy democratic republic socialist "
        "socialism communist liberalism legislative legislature sovereignty diplomatic "
        "diplomacy politician government federal municipal embassy constitution campaign "
        "politicization depoliticize revolutionise"
    ),
    "Religion and belief": (
        "chapel monk nun biblical sacred church temple parish prayer pray worship shrine "
        "missionary religious divine cathedral pope faith theology theological cult priest "
        "monastery preach collect"
    ),
    "Money and banking": (
        "cash currency wallet coin dividend mortgage loan fiscal finance treasury income "
        "expenditure pension reimbursement refund fee owe tax scholarship debt "
        "securitization investor expensive"
    ),
    "Cooking and meals": (
        "cook bake roast oven kitchen kettle pan pot peel chop dine dinner snack supper "
        "lunch breakfast meal simmer toast butcher menu dessert sauce butter sugar"
    ),
    "Art and design": (
        "artistic artist paint painter sketch portrait illustration sculpture designer "
        "decorate decorative museum graphics graphical pictorial motif mosaic cartoon "
        "photographic photograph photography palette animation"
    ),
    "Safety and danger": (
        "safely hazard risk risky threat threaten rescue emergency precaution cautious "
        "caution guard danger dangerous protect protective protection vulnerability "
        "vulnerable safeguard security safety shield prevention crashworthiness"
    ),
    "Disputes and conflict": (
        "quarrel conflict aggression oppose opposition hostile hostility dispute controversy "
        "controversial debate argue confrontation rebellion revolt invasion invade defy "
        "wrestle adversary disagreement dissent strife grievance criticize"
    ),
    "Technology": (
        "backup setting controller presenter persistence transaction validate export import "
        "feature entity data format record optoelectronics"
    ),
    "Books and publishing": (
        "chapter edition epic publisher publish publication paperback novelist editor "
        "editorial fiction literature literary poem poet poetry novel text page library "
        "librarian book preface magazine"
    ),
    "Health and wellbeing": (
        "clinic pharmacy doctor patient therapy health nutrition hygiene hospital surgeon "
        "medical clinical medicine rehydrate"
    ),
    "Time and calendars": "may tomorrow yesterday session",
    "Education and teaching": (
        "teacher student school classroom pupil curriculum tuition tutorial campus "
        "undergraduate academic educational academy assessment review read"
    ),
    "Memory and knowledge": "remember forget learn recollection knowledge domain",
    "Speech and conversation": (
        "hello speak answer question reply farewell verbal dialogue greet aloud utter "
        "conversation whisper yell"
    ),
    "Senses and perception": "listen sensory audible perceive perception smell sniff",
    "Jobs and careers": "farmer carpenter accountant gardener plumber broker",
    "Thinking and decisions": "choice recommendation decide deliberate",
    "Growth and decline": "improve diminish expansion deteriorate progress",
    "Time and frequency": (
        "always occasionally once often usually quarterly rarely sometimes permanent "
        "temporary intermittent occasional frequency frequent repeatedly annual periodically "
        "current contemporary periodic chronicity"
    ),
    "Size and scale": (
        "tall enormous bulky gigantic height size length massive giant large tiny wide "
        "narrow shallow thick magnitude width overweight spacious huge"
    ),
    "Character and behaviour": (
        "arrogant selfish cheerful sincere rude courteous honest bold generous friendly "
        "cruel polite stubborn modest timid brave conscientious loyal confident gentle harsh "
        "frank deviancy"
    ),
    "Quality and accuracy": (
        "accurate accuracy correct wrong quality reliable unreliable precise precision "
        "excellence perfect adequate suitable perfection truth correctness excellent "
        "appropriate credible defective valid false good"
    ),
    "Effort and ability": (
        "challenge difficulty easy impossible capability able capable unable effort skill "
        "skilled competent incompetent proficiency expertise inability clumsy hard potential "
        "practice attempt master achievement workability"
    ),
    "Land and water": (
        "continent island earth hill marsh swamp mountain ocean peninsula boulder pebble "
        "glacier volcano canyon cliff pond stream coast gulf valley"
    ),
    "Sport and games": (
        "athletic basketball baseball football tennis tournament referee opponent stadium "
        "sportsman game athlete"
    ),
    "Military and defence": "militarize soldier military demilitarization",
    "Light and sound": "thunder electroluminescence thermoluminescence",
    "Messages and documents": "write",
    "Events and occasions": "celebration",
    "Ideas and concepts": "goal meaning example design",
}
REVIEWED_TOPICS = {term: topic for topic, terms in REVIEWED.items() for term in terms.split()}

# These everyday card senses replace ambiguous legacy glosses only in thematic study.
# Offsets refer to the checksum-pinned WordNet 3.0 data files.
CARD_SENSES = {
    ("adv", "00022131"): ("as", "Manner and degree"),
    ("adv", "00099341"): ("more", "Language and grammar"),
    ("adv", "00007015"): ("about", "Numbers and measures"),
    ("noun", "09983572"): ("pastor", "Religion and belief"),
    ("verb", "00829107"): ("teach", "Education and teaching"),
}

POS = {"n": "noun", "v": "verb", "a": "adj", "r": "adv"}


class SenseTopics:
    def __init__(self, archive):
        refs = {}
        for order, (topic, names) in enumerate(ROOTS.items()):
            for name in names.split():
                term, pos, sense = name.split(".")
                refs[term, pos, int(sense)] = (order, topic)

        self.card_senses = {}
        self.parents = {}
        self.roots = {}
        unmatched = set(refs)
        with tarfile.open(archive, "r:gz") as db:
            with db.extractfile("dict/index.sense") as rows:
                for row in rows:
                    sense, offset, order, _ = row.decode("ascii").split()
                    term, code = sense.split("%")
                    pos = {"1": "n", "2": "v", "3": "a", "4": "r", "5": "a"}[code[0]]
                    ref = (term, pos, int(order))
                    if ref in refs:
                        key = (pos, offset)
                        self.roots[key] = min(refs[ref], self.roots.get(key, refs[ref]))
                        unmatched.discard(ref)
            if unmatched:
                raise ValueError("Unknown WordNet topic anchors: " + repr(sorted(unmatched)))
            for pos, filename in POS.items():
                with db.extractfile("dict/data." + filename) as rows:
                    for raw in rows:
                        if not raw[:1].isdigit():
                            continue
                        data, _, gloss = raw.partition(b" | ")
                        fields = data.decode("ascii").split()
                        choice = CARD_SENSES.get((filename, fields[0]))
                        if choice:
                            term, topic = choice
                            lemmas = fields[4:4 + 2 * int(fields[3], 16):2]
                            if term not in lemmas:
                                raise ValueError(f"Missing lemma {term} in {filename} {fields[0]}")
                            definition = gloss.decode("ascii").partition('; "')[0].strip()
                            source = "adverb" if pos == "r" else filename
                            self.card_senses[term] = (topic, {"definition": definition,
                                                              "source": f"Princeton WordNet 3.0 ({source} {fields[0]})"})
                        start = 4 + 2 * int(fields[3], 16)
                        end = start + 1 + 4 * int(fields[start])
                        parents = []
                        for i in range(start + 1, end, 4):
                            relation, offset, parent_pos = fields[i:i + 3]
                            # Follow semantic parents. From adjectives/adverbs also follow
                            # their attribute, related form or similar adjective head.
                            if (relation in {"@", "@i"} or (pos in {"a", "r"} and relation in {"=", "\\"})
                                    or (fields[2] == "s" and relation == "&")):
                                parents.append((parent_pos.replace("s", "a"), offset))
                        if parents:
                            self.parents[pos, fields[0]] = parents
        if len(self.card_senses) != len(CARD_SENSES):
            raise ValueError("A reviewed card sense is missing from the WordNet archive")
        self.cache = {}

    def lookup(self, key):
        if key not in self.cache:
            frontier = {key}
            seen = set()
            while frontier:
                hits = [self.roots[k] for k in frontier if k in self.roots]
                if hits:
                    self.cache[key] = min(hits)[1]
                    break
                seen.update(frontier)
                frontier = {p for k in frontier for p in self.parents.get(k, ()) if p not in seen}
            else:
                self.cache[key] = None
        return self.cache[key]
