# Changelog

## 1.1 (from 2026-12-22)

Quality-of-life improvements on top of everything below.

- Fix (lessons): Mandarin examples could show their pinyin twice, once word by word and again in brackets ("tā zhèngzài kàn shū ne . (Tā zhèngzài kànshū ne.)"). Now shown once, as a normal sentence, also in lessons written before the fix.
- Word sheet: when you look up a word in a long passage (a Book paragraph that runs for a page, a long Rehearse or Review sentence), the sheet no longer shows the whole passage. It shows the word's sentence, and when that sentence is long, about two lines around the word, cut at a comma or between words and marked with "…". Words saved this way keep the same short context. Words saved earlier with a long passage are shown trimmed too.

## 1.0 updates (1.0.108 – 2026-12-21)

- Dictionary: picking a meaning no longer means scrolling a sideways row of cut-off chips. The chosen meaning is shown in full; ‹ › step to the previous or next one, and **n of N ▾** (or tapping the meaning) opens all of them as a list, one per line, where a tap picks one.
- Fix (widget): a Mandarin word could show the sentence it was saved from (Reader) in place of its translation, with no pinyin. The widget now reads pinyin and meaning straight from CC-CEDICT. When there's no translation in the phone's language (e.g. a Russian phone), it shows English. The saved sentence only appears in the small line below, never as the translation.
- Settings: **Backup and restore** and **App updates** are now their own sections that open and close like the others, each with a one-line summary (last backup, current version or an available update). Data packs stays a row of its own below them.
- Data packs › Translation models also lists Korean and Russian (under "Turned off"), so their on-device models can be downloaded before you turn the languages on.
- **Korean and Russian** (한국어, Русский) added as languages 7 and 8, **turned off** for now (Settings › Languages has a switch for each; new installs start with the original six). Even while off, the Dictionary searches in them and shows their translations, always **below your active languages**. Hangul is looked up as Korean and Cyrillic as Russian automatically; the source menu lists them under "Turned off". Translations show their romanization (책 chaek, кни́га kníga). Russian stress marks are kept in translations but not needed when you type. The full dictionary pack gets Korean and Russian entries (30,000 most common words each) the next time it's rebuilt; until then they come from the translation tables of words downloaded online.
- Saved word widget: larger by default (full width, about three rows tall) and every line now grows or shrinks with the widget, so a big widget gets big text instead of empty space. The other languages are back on their own line.
- Saved word widget: fits the small fixed size LockStar gives it. The word shrinks to fit instead of being cut off, ↻ moved to the corner, and the translation in the phone's language sits right under the pinyin, with the other languages after it in smaller text. If neither the dictionary nor an on-device model has a translation, Gemini translates the word once and the app keeps the result.
- Mandarin: when a word's own pinyin doesn't decide, the common reading wins (骑 qí *to ride*, not jì, a Taiwan reading).
- Saved word widget and lock-screen word: the translation **in your phone's language** now has its own line under the word (French phone → "FR l'autoroute"), even if that language is switched off in Diacritica. It changes when the phone's language changes; English is used when the phone's language isn't one of the six or is the word's own. The other languages follow in a smaller line.
- Saved word widget: bigger by default (LockStar on Samsung shows widgets at their minimum size), larger text, pinyin on its own line, and spacing that LockStar no longer strips. Mandarin phrases that aren't a dictionary entry (数字的) get pinyin and meanings from their words or characters.
- **Saved word widget:** one of your saved words with its pinyin (Mandarin) and its meaning in your other languages, a new one every 15 minutes; ↻ shows another, tapping the word opens it. For the home screen, and the lock screen on phones that allow app widgets there.
- **Saved word on the lock screen** (Settings › Review and speech, off by default): the same word as a silent notification, so it's on the lock screen when you turn the phone on; a new one every 15 minutes. Tap it to open the word.
- Library › Saved: **Make a story** has Gemini write a short Reader story, in all six languages, that uses up to 20 of the saved words on screen, so you meet them in context. Filter by language or theme first to choose what it's about. The story opens in the Reader and stays on your shelf.
- Library › Saved: **Sort into themes** groups your saved words into broad themes (Food, Travel, Feelings…) with Gemini. A chip row then filters the list by theme, and words you save later are sorted automatically when you open Library. Themes are kept in your settings, so backups include them.
- New notification icon: a small **á** (an "a" with an acute accent) for every Diacritica notification (lesson of the day, read aloud, updates), in place of the three separate icons.
- Fix: the word sheet (Library, Reader, Review, Books, other apps) dropped back to half height when you opened Stroke order or tapped another character in it. The sheet now opens at the height of its content and stays put.
- Review: **one card per word a day.** You no longer get the same word several times in a row as Meaning, Recall, Listening and so on. New cards take turns between words you haven't met yet (their Meaning card first) and the next card type of words you've already learned, so 20 new cards a day now means about 20 different words. A word's next card type comes once its earlier cards are out of learning. Cards you rate Again, Hard or Good come back with other cards in between, about when they're due, not right after. New cards per day now goes up to 100.
- Mandarin: longer words and phrases show the **words** they're made of above the Characters list, with pinyin and meaning (高速公路 → 高速 gāosù *high speed* · 公路 gōnglù *highway*; 中华人民共和国 → 中华 · 人民 · 共和国). Tap one to look it up. In the Dictionary, the full entry and the word sheet.
- Fix (Review): opening Review was slow, and got slower the more words you'd saved. Your due cards now show right away. Cards for newly saved and looked-up words are made in the background and added to the session when they're ready, and that check now takes a single database query instead of one per saved word. Leaving the tab and coming back mid-session keeps your place.
- Books: bookmarks show in the text: a small ribbon in the right margin and a faint line across the page where each one is.
- Fix (Books): closing a book and opening it again went back to the last place you had jumped to (often a bookmark) instead of where you were reading. The position is also saved right away when you leave the book.
- Books: bookmarks and the place you stopped reading now remember how far down a paragraph you were, not just which paragraph. Books with paragraphs that run for pages (Saramago's *Cecità*, for one) no longer send you back to the top of the paragraph. A bookmark is labelled with the text where it was set, and one paragraph can hold several bookmarks. Bookmarks made before this still open at the start of their paragraph.
- Fix: the Reader crashed when you looked up some words (e.g. 不复) whose translation is a phrase (“nicht mehr”) with a word that also appears earlier in the other sentence.
- Chinese characters: two more fonts under Settings › Appearance › Chinese characters, next to Sans and Serif: **WenKai · 文楷** (LXGW WenKai GB, a friendly handwritten Kai) and **Kaiti · 楷体** (AR PL UKai, the classic textbook Kai, like the flavour text on old Chinese Magic cards). They aren't in the app: tapping one downloads it (about 13 MB and 10 MB) and switches to it. They also show under Data packs, where you can remove them. Published to the data-packs release by the new *Font packs* workflow.
- Stroke order styles, chosen in Settings › Appearance › Stroke order style: **Brush** (soft pen, as before), **Kaishu** (a brush held at an angle, like 楷书 calligraphy: thin horizontals, thick verticals, pressed corners), **Pen** (an even line, like everyday handwriting) and **Print** (the Kai font's outlines). The Brush/Print chips under the animation are gone.
- Stroke order is drawn in a **brush** style: each stroke is written along its middle like a pen, landing with a little press, full in the body and tapering as it lifts off; dots swell. **Print** (the font's outlines, as before) is a tap away; the choice is remembered.
- Stroke order: at the very bottom of a Mandarin lookup. Dictionary results and the word sheet have a small *Stroke order ▸* toggle that opens it in place; the Dictionary entry shows it last. Fix: a stroke no longer appears filled in for a moment before it is drawn.
- Fix: stroke order showed "No stroke data" for every character. The build unpacks the bundled data files and renames them, so the app looked for the wrong file names.
- Stroke order: Chinese words in the Dictionary and the word sheet show each character's strokes in order, one tab per character, drawn in a practice grid. Play replays it; ‹ and › step stroke by stroke. Bundled for about 9,500 characters (simplified and traditional), offline.
- Restoring a backup keeps this phone's text size and Chinese characters size; the theme and every other setting still come from the backup.
- Fix: the selection pill's buttons (Look up, Ask, and in Books Explain, Translate, Rehearse, Highlight) only copied the text and did nothing else. They now get the selected text and open what they should; Copy still copies.
- Fix: selecting text (Grammar lessons, feedback, Translate, Ask…) showed no Look up / Ask / Copy pill; the selection ended at once and the text was copied. The pill stays now. Look up on a longer selection opens Ask with it quoted.
- Grammar: only example sentences use the larger *Chinese characters* size; explanations, patterns and titles stay at the normal text size.
- Ask: the mic and the language you speak in are now inside the question box, at its end.
- Grammar: pinyin in Mandarin lessons is colored by tone (explanations, examples and their readings, notes, practice), following Settings › Appearance › Color pinyin by tone.
- Grammar: Chinese characters in lessons (Overview, Full lessons, and every full lesson page) follow the *Chinese characters* size from Settings › Appearance, like the Reader and Books.
- Grammar: remove lessons you don't need. Quick lessons in Overview have **Remove** (they stay hidden); full lessons have a bin in Full lessons (deleted). Both can be undone for a few seconds.
- Look up selected text: select a word or short expression in Grammar lessons (quick and full), Rehearse feedback, Test reviews, Translate, explanations or Ask answers, and tap **Look up** in the pill: the word sheet opens right there (translations in your languages, listen, save, Dictionary ›), with *Ask about it* when the dictionary isn't enough. Longer selections keep Ask and Copy.
- Ask: a mic next to the question box. Speak your question in English, Spanish or any of your languages (pick it under the mic); it's typed into the box so you can fix it before sending.
- Split screen: the bottom bar hides while the keyboard is open, and Ask drops its header in a short window, so the box you type in stays visible.
- Reader: the sentence bar fits on one screen width again. Explain, Say it and Ask are icons; Rehearse this sentence, Add to Review and the sentence number moved under ⋯ (More).
- Reader: the play and stop buttons in the sentence bar are drawn icons of the same size (the ■ character came out much smaller than ▶).
- Role-play (Home tile, can go in the bottom bar): act out a scene (restaurant, flat viewing, doctor, hotel, directions, market, station, party, interview, returning something, or your own) with Gemini playing the other person, at your level. Speak or type; their lines are read aloud, with Translate and pinyin; *Not sure what to say?* suggests a line. Finish for a summary, corrections and useful phrases, all savable to Review.
- Say it: say a sentence aloud and see which words came through (green) and which were missed or misheard (red). In the Reader's sentence bar (mic), next to Rehearse references and after each Dictation sentence. Mandarin: words only, not tones.
- Ask knows your weak points (from Rehearse and Tests mistakes, as in Grammar), so it can tell you what to work on and point out when an answer touches one. Example sentences in an answer are listed under it (*Examples*) and can be saved to Review one by one.
- Reader: the ▶ language buttons in a sentence's bar turn into ■ while that sentence is being read; tap again to stop it (it used to start over).
- Drills (Home tile, can go in the bottom bar), offline:
  - **Dictation:** hear a sentence at the level you choose, replay it normally or slowly, and type it. Checked on the phone with a word diff; Mandarin in characters or pinyin. See the translation and add it to Review.
  - **Verb forms:** conjugate common verbs (or your own list) in FR, DE, IT or ES, for the tenses you pick. Pronouns are optional. Ends with a summary and *Practise the ones I missed*.
- Lesson of the day: the reminder line uses the app's own bell icon (a crossed-out bell when off) instead of the 🔔 emoji.
- Ask sticks to languages: grammar, words, pronunciation, translation, and culture or etiquette tied to a language. Other questions get a one-line redirect. Make a lesson / Make a test only appear under answers about a grammar point (not under a word translation, spelling, culture or off-topic answer); if one doesn't fit anyway, it says so instead of writing an odd lesson.
- Ask: Make a lesson and Make a test under each answer. They work out the language and grammar point from that exchange and write a full lesson (Grammar › Full lessons) or an 8-sentence test aimed at it (Tests › Your tests, at your story level). A link under the answer opens the lesson or starts the test in that language; the links are kept with the chat.
- Ask: Earlier chats (clock icon in Ask): your last 10 conversations, newest first, with their first question and when you last asked. Tap one to continue it (the current chat moves to the list); delete with the bin. New chat no longer throws the old conversation away.
- New Settings icon: a symmetric 8-tooth gear, sized like the other bar icons (the old hand-drawn one had uneven teeth).
- Smaller updates: each release now also publishes patches from the last three versions. The app downloads only the patch for the version you have (about 1–3 MB instead of the whole app), rebuilds the new APK from the installed one, checks it against the release checksum and installs it. If the patch can't be used (for example after installing from Android Studio) it downloads the full APK by itself. To make patches small, the app's code is stored uncompressed: the full APK is ~62 MB instead of ~41 MB.
- Updates without the install prompt (Android 12+): updates install through Android's package installer; once Diacritica has installed itself once, later updates skip the "Do you want to install this update?" screen. The app closes to update and a notification ("Diacritica updated · Tap to open") brings you back.
- Ask: a chat with Gemini for grammar and language questions (Home tile, can go in the bottom bar). Select text in Books, Rehearse feedback, Test reviews, full lessons, Translate or an explanation and tap **Ask** next to Copy: the chat opens with the text quoted, ready for your question (or send it alone to have it explained). The Reader's sentence bar has Ask too, and other apps' selection menu has *Ask Diacritica*. The conversation is kept until New chat; select part of an answer to ask a follow-up about it.
- Vocabulary: a set's words can be shown as a List or a Grid (chips above the words; remembered). Grid tiles show the word, pinyin and its meaning with Listen and ☆; tap a tile for the word in all your languages (each one tap to listen) and Details. All languages also works in the grid.
- Reader › New story: tapping an idea now shows progress on that card (a moving bar, what's happening — writing, writing it in all six languages, lining up the sentences — and the seconds so far); the other ideas dim while it works. Same under Write this story for your own topic. Errors appear next to the story that failed.
- Pinyin colored by tone everywhere it's shown (Dictionary, word sheet, characters list, Reader and Books pinyin above characters, Vocabulary, Review, Rehearse hint, Translate, Voice drill): 1st tone red, 2nd green, 3rd blue, 4th purple, neutral gray; brighter shades in dark mode. Works for spaced, joined (diànshì) and numbered (dian4) pinyin. Switch in Settings › Appearance › Color pinyin by tone (on by default).
- Home: Lesson of the day, a card at the top of Home (first in Customize Home, can be hidden) with an advanced grammar topic for French, German, Italian or Mandarin, the languages taking turns day by day (only the ones you study; no English or Spanish). 100 built-in topics (25 per language, B2–C1, HSK 3–5 for Mandarin); topics you've done, saved or already have a full lesson for are skipped, and recent Rehearse mistakes push related topics up. Learn it: Gemini writes the full lesson the first time (examples, pitfalls, Practise), then it's kept in Grammar › Full lessons. Another topic, Later (a Saved for later row on the card). Daily reminder: off by default; tap the line on the card to turn it on and pick a time (asks for notification permission on Android 13+); the notification opens the day's lesson.
- Voice drill, hands-free: instead of answering you can say “repeat”, “slower”, “skip” or “stop” in any of the six languages (otra vez, répète, noch mal, ripeti, 再说一遍…). Repeat says “Again.” and asks again without marking you wrong; slower repeats at a slower speed; skip gives the answer and moves on; stop ends with the summary. A right answer always wins over a command. If nothing is heard, the question is asked once more.
- Voice drill: Mandarin offline speech pack now detected and downloadable (the phone's recognizer calls it cmn-Hans-CN, not zh-CN); offline recognition uses the phone's own tag; a message when a pack can't be downloaded, and a link to the phone's voice settings.
- Voice drill: a language can be one of your languages and one you practise at the same time, so any pair works (中文 → FR, DE → IT…); a question never asks and answers in the same language, and every pair comes up before any repeats. Questions and feedback are spoken in the question's own language (French, German, Italian and Mandarin frames added).
- Translate with Gemini: optional Grammar suggestions (switch under the engine, on by default): up to 3 grammar points of the language you translate from that your text uses, each with a short explanation and Make a lesson (a full lesson in Grammar › Full lessons). A separate request, so translations don't wait for it.
- Voice drill: mix question types (pick any of Say it, Listen and translate, Repeat); more than one "your language" (questions take turns between them); Endless length.
- Review: two new card types for saved words (Settings › Review, both on): Translate a sentence (a Tatoeba sentence with the word in a language you know, else the dictionary example, else one written by Gemini) and Use it in a sentence (write your own; Gemini checks the word's use and grammar). Type your answer and Check: exact matches offline, otherwise Gemini; the check suggests a rating. Without a Gemini key you compare with the answer and rate yourself.

- Voice drill (Home tile, can go in the bottom bar): questions asked out loud, answers by voice. Say it (hear a word in your language, say it in another), Listen and translate, or Repeat; words from Saved words, Vocabulary sets or Rehearse sentences; questions take turns between the languages you pick, each answer recognized in its own language. Mandarin answers also match by sound. Check pronunciation records you and asks Gemini (per syllable and tone for Mandarin, per word otherwise). Options: next question by itself, count in Review (due cards of saved words). Shows which languages lack an offline speech pack, with a download button.

- Library filters: counts sit in a small pill apart from each label (also for sources); date periods with no words are hidden; "Saved" heading renamed "Date saved"; save dates follow the phone's date format.
- Library › Saved: search box (word or its sentence/note, accents ignored) and a Filter button with language, where it was saved from, when it was saved (today, 7 days, 30 days, this year, older) and sort (newest, oldest, A–Z). Each word shows the date it was saved.
- Library: tapping a saved word or a past search opens the word sheet over the list (meaning, translations, characters, listen, save); Open in Dictionary is still there for the full entry.
- Mandarin words: a compact Characters list under the word (Dictionary, word page and word sheet) with each character's pinyin in that word and its own short meaning; tap a character to look it up.
- Settings › Rehearse › Tap words for meanings (off by default): tap any word in Rehearse prompts, references and alternatives, Test sentences and Review sentence cards to open the word sheet. Chinese picks the longest dictionary word around the tapped character.
- Dictionary: while idle, the search box sits lower on the screen under a short prompt and glides to the top when you tap it.
- Appearance: themes are now a gallery of starting points you can change part by part — headings font, text font, Chinese characters (sans or serif), background (Cream, Sage, Slate, White, Stone, Rose), accent, corners, surfaces and spacing. Save the result as your own theme; saved themes appear in the gallery.

- Settings is always in the bottom bar, at the far right (no more going through Home). The bar fits six items.
- Look up from any app: select text in Kindle, Chrome or elsewhere and pick "Look up in Diacritica". A word opens in the word sheet on top of that app; longer text opens in Translate.
- Keyboard language: answer boxes in Rehearse, Tests, Vocabulary tests, Translate (with a source language) and the Dictionary (with a source language) tell the keyboard their language, so it switches layout and autocorrect by itself.
- One word sheet everywhere: Reader, Books, Vocabulary (Details under a word), Review (Word details on a revealed card) and the overlay share the same layout and buttons.
- Saved words: a Saved card on Home with the count; Library filters by language and by where the word was saved (Dictionary, Reader, Books, Vocabulary, Review, Other apps).
- Customize Home: reorder or hide any card (Home › Customize Home, or Settings › Home).
- Settings search: type to show only the matching sections, already open.
- Rehearse keeps the sentence and what you typed if Android closes the app in the background.
- Offline: online Rehearse paths are grayed out with "needs internet"; Gemini feedback offline shows a Retry; searches made offline are now downloaded automatically when you're back online, with a note in the Dictionary.
- Clearer empty screens (Library, Review, Rehearse archive, Progress).
- Pinyin above characters in the Reader and Books grows with the Chinese characters size.
- Compose BOM 2025.04.01 (needed for keyboard language hints).

- Vocabulary: tap a word (or All languages) to see it in every language you've set up; language chips use abbreviations (EN, FR, DE…).
- Vocabulary › More topics: a catalog of 40 more specific topics (plants, science, engineering, business, music, law…) and any topic you name; Gemini writes the set in all six languages once, and it's kept for offline use.
- Books: with text selected, tapping anywhere on the page (a word or blank space) clears the selection.
- Vocabulary: 25 word sets by topic (food, people, things, places, nature, actions, time, health and hobbies) in all six languages, with articles and pinyin. Listen, add words to Review, and finish each set with a mini test (choose or type; typed answers checked for the article and accents, Mandarin in characters or pinyin).
- German verbs show how they're used: reflexive *sich*, prepositions and the case they take (e.g. *sich freuen auf + Akk.*).
- Separate size for Chinese characters in the Reader and Books text (Settings → Appearance), on top of the general text size. Menus and the rest of the app keep the normal size.
- Full grammar lessons: Gemini expands any lesson into a complete one, with how it's formed, each use with annotated examples, common mistakes, a comparison with English and Spanish, a tip and graded practice. Kept once written, in their own tab (Grammar › Full lessons), each opening as a page; lessons made from a passage are expanded automatically.
- Ask for a lesson (Grammar › Full lessons): describe a word, a Chinese character or a structure, and Gemini writes a full lesson on it.
- Reader: Rehearse on a sentence asks which language to rehearse from, any of your languages; ones the story isn't written in are translated first.
- Lessons from test reviews and passage breakdowns are longer, with more examples.

## 1.0 — first stable version (2026-11-16)

Releases are tagged `v1.0.<build>`; the build number keeps counting from the 0.3 line, so the in-app updater offers 1.0 to phones on 0.3.x.

**Dictionary**
- Offline dictionary for English, French, German, Italian, Spanish and Mandarin (Wiktionary, CC-CEDICT), as a downloadable data pack; missing words fetched online.
- Conjugation and declension tables, inflected-form notes, false-friend warnings, synonyms and etymology, German separable verbs.
- Mandarin: pinyin search, simplified/traditional, HSK levels, handwriting input; phrasal English links so words like 起床 reach every language.

**Reader**
- Parallel stories in two languages (Gemini-written, your own text, or the Classics pack), four layouts, read aloud, tap-to-lookup, known-word shading, adaptive pinyin.

**Books**
- Import your own DRM-free EPUBs and read them in their language, with tap-to-lookup, contents, search and reading settings.
- Normal text selection with a compact toolbar: Explain (Gemini breakdown: translation, word by word, grammar points, vocabulary), Translate, Rehearse, Highlight, Copy.
- Grammar lessons from passages, notes, highlights, bookmarks, swipe between chapters.

**Practice**
- Rehearse: translate sentences or short passages into your languages, graded offline and by Gemini; paths from everyday sentences to news, formal, encyclopedic, grammar, conversation, idioms, your words, your reading and weak spots; level 1–10.
- Review: FSRS spaced repetition from saved words and sentences.
- Tests: bundled and on-demand tests with scores, corrections and grammar lessons.
- Grammar: weak points and lessons from Rehearse, Tests and Books.

**Everything else**
- Translate (on-device or Gemini), Progress (accuracy, mistakes, Review, reading), Library, configurable bottom bar, four themes, large-text support.
- Backup and restore, automatic daily backup, signed releases with in-app updates.
