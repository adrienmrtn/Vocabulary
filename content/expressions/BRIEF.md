# Expressions: brief for writers

Bovary teaches the words of a language to its own native speakers (a French
user learns rare French words, a Japanese user rare Japanese words). We are
adding **idiomatic expressions with their real story**.

For each language you are given, write `Bovary/expressions_<code>.json`
(the code is the app's: en fr es it de pt-BR pt-PT nl sv da nb fi pl cs sk sl hr
hu ro el ru tr ar he ja). Everything inside a file is written **in that language
only**, as a cultured native writer would, warm and vivid, never a translation.

## Choosing expressions
- 24 expressions per language, all genuinely idiomatic **in that language**,
  born from its own history (e.g. fr "tomber en quenouille", "faire long feu",
  "payer en monnaie de singe"; de "Schwein haben", "auf dem Holzweg sein";
  en "bite the bullet", "red herring"; ja "猫に小判"; tr "dünden beri";…).
  Never take an expression from another language and translate it.
  pt-BR and pt-PT must differ where usage differs (Brazilian vs European idioms).
- Only expressions whose origin is **well documented**. If historians disagree,
  say so in the story ("deux explications circulent…") instead of inventing.
  No invented dates, names or anecdotes. Precision over flourish.
- Mix of levels: 8 level 1 (common, everyone has heard it but few know why),
  8 level 2, 8 level 3 (rarer, literary).
- Mix of themes.

## JSON format (an array; UTF-8; 1-space indent; keys exactly as below)
```json
[
 {
  "id": "fr-tomber-en-quenouille",          // <code>-<ascii slug>, unique
  "expression": "Tomber en quenouille",
  "meaning": "Passer sous l'autorité d'une femme ; par extension, tomber en décadence.",
  "level": 2,                                // 1, 2 or 3
  "theme": "court",                          // one of: sea war farm kitchen court stage church trade
  "era": "Moyen Âge",                        // short, when it was born
  "hook": "Pourquoi une quenouille ferait-elle tomber un royaume ?",  // the question shown on the card, <= 70 chars
  "story": [                                 // 3 or 4 short chapters, told in order
   {"title": "L'outil des femmes", "text": "…2 to 3 sentences, <= 320 chars…"},
   {"title": "…", "text": "…"},
   {"title": "…", "text": "…"}
  ],
  "today": "Aujourd'hui, on l'emploie surtout pour un bien ou une affaire laissée à l'abandon.",  // <= 200 chars
  "examples": ["Une phrase naturelle d'aujourd'hui.", "Une deuxième."],
  "quiz": {"question": "D'où vient la quenouille de l'expression ?",
           "choices": ["Du filage de la laine", "D'un jeu de cartes", "De la marine"],
           "answer": 0}                      // index of the right choice; vary its position across entries
 }
]
```
Constraints: plain text only (no markdown), typographic conventions of the
language (French « » and non-breaking spaces before ; : ! ?, German „…“,
Japanese 「」 etc.), no emoji. Validate with `python3 -c "import json;json.load(open(path))"`.
Do not touch any other file.
