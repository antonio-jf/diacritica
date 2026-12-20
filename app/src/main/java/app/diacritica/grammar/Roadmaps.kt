package app.diacritica.grammar

import app.diacritica.data.Lang

/**
 * One step of a grammar roadmap: a structure to learn, in order, with a built-in summary and example that work
 * offline. The full lesson is written by Gemini the first time it's opened (at this lesson's level) and kept.
 */
data class RoadmapLesson(
    /** Stable id, e.g. "zh-h2-07" (progress is stored by id: never renumber existing lessons). */
    val id: String,
    val lang: Lang,
    /** 1-based level (HSK 1… for Mandarin). */
    val level: Int,
    val title: String,
    /** The structure, as a compact formula in the language itself. */
    val pattern: String,
    /** What it's for, one or two lines in English. */
    val blurb: String,
    val example: String,
    /** Pinyin (Mandarin) or empty. */
    val reading: String,
    val translation: String,
) {
    /** What Gemini is asked to write the full lesson about. */
    fun request(levelName: String): String =
        "$title ($pattern). $blurb This is a lesson of a $levelName grammar course: keep the examples within " +
            "$levelName vocabulary where possible, and mention how it connects to what comes before and after."
}

/** A language's roadmap: lessons in order, grouped by level. */
data class Roadmap(val lang: Lang, val levelNames: List<String>, val lessons: List<RoadmapLesson>) {
    val levels: List<Int> get() = levelNames.indices.map { it + 1 }
    fun levelName(level: Int): String = levelNames.getOrElse(level - 1) { "Level $level" }
    fun inLevel(level: Int): List<RoadmapLesson> = lessons.filter { it.level == level }

    /** The first lesson not learned yet (in roadmap order), or null when everything is done. */
    fun next(done: Set<String>): RoadmapLesson? = lessons.firstOrNull { it.id !in done }

    /** The lesson after [id] in roadmap order (across levels). */
    fun after(id: String): RoadmapLesson? = lessons.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { lessons.getOrNull(it + 1) }

    /** Position within its level, 1-based. */
    fun numberInLevel(l: RoadmapLesson): Int = inLevel(l.level).indexOfFirst { it.id == l.id } + 1
}

/** The built-in roadmaps. Mandarin first (HSK 1–6); other languages can be added as CEFR levels. */
object Roadmaps {
    private fun zh(level: Int, n: Int, title: String, pattern: String, blurb: String, example: String, reading: String, translation: String) =
        RoadmapLesson("zh-h$level-%02d".format(n), Lang.ZH, level, title, pattern, blurb, example, reading, translation)

    val mandarin = Roadmap(
        Lang.ZH,
        levelNames = (1..6).map { "HSK $it" },
        lessons = listOf(
            // ------------------------------------------------------------ HSK 1: the basic sentence
            zh(1, 1, "是 sentences", "A 是 B", "Links two nouns (“A is B”). Never put 是 before an adjective.",
                "我是学生。", "Wǒ shì xuésheng.", "I'm a student."),
            zh(1, 2, "Negation with 不", "不 + verb / adjective", "Negates habits, wishes, the present and the future. 不 becomes bú before a fourth tone.",
                "我不喝咖啡。", "Wǒ bù hē kāfēi.", "I don't drink coffee."),
            zh(1, 3, "Yes/no questions with 吗", "statement + 吗？", "Turn any statement into a yes/no question by adding 吗; the word order doesn't change.",
                "你是老师吗？", "Nǐ shì lǎoshī ma?", "Are you a teacher?"),
            zh(1, 4, "Question words", "什么 · 谁 · 哪儿 · 几 · 多少", "Question words go where the answer will go, not at the front. 几 for small numbers, 多少 for any amount.",
                "你叫什么名字？", "Nǐ jiào shénme míngzi?", "What's your name?"),
            zh(1, 5, "Possession with 的", "A 的 B", "Marks “A's B”. Often dropped with family and close relations (我妈妈).",
                "这是我的书。", "Zhè shì wǒ de shū.", "This is my book."),
            zh(1, 6, "Adjectives as predicates with 很", "subject + 很 + adjective", "Adjectives work like verbs: no 是. A plain 很 is usually just the link, not “very”.",
                "今天很冷。", "Jīntiān hěn lěng.", "It's cold today."),
            zh(1, 7, "Measure words", "number / 这 / 那 + measure word + noun", "A number or 这/那 needs a measure word before the noun: 个 is the general one; 本 for books, 口 for family members.",
                "我有三本书。", "Wǒ yǒu sān běn shū.", "I have three books."),
            zh(1, 8, "有 and 没有", "A 有 B · place + 有 + thing", "“To have” and “there is”. 有 is negated only with 没, never 不.",
                "桌子上有一个杯子。", "Zhuōzi shang yǒu yí ge bēizi.", "There's a cup on the table."),
            zh(1, 9, "Where something is: 在", "subject + 在 + place", "Says where someone or something is.",
                "他在家。", "Tā zài jiā.", "He's at home."),
            zh(1, 10, "Where you do something: 在 + place + verb", "subject + 在 + place + verb", "The place comes before the verb, unlike English.",
                "我在学校学习汉语。", "Wǒ zài xuéxiào xuéxí Hànyǔ.", "I study Chinese at school."),
            zh(1, 11, "Time words before the verb", "subject + time + verb · time + subject + verb", "When something happens goes before the verb, never at the end.",
                "我明天去北京。", "Wǒ míngtiān qù Běijīng.", "I'm going to Beijing tomorrow."),
            zh(1, 12, "Dates and clock time", "年 · 月 · 号 · 星期 · 点 · 分", "From big to small: year, month, day, weekday, hour, minute.",
                "今天是三月五号。", "Jīntiān shì sān yuè wǔ hào.", "Today is March 5th."),
            zh(1, 13, "Follow-up questions with 呢", "…，noun + 呢？", "“And you?” / “What about…?” without repeating the question.",
                "我很好，你呢？", "Wǒ hěn hǎo, nǐ ne?", "I'm fine, and you?"),
            zh(1, 14, "想, 会 and 能", "subject + 想 / 会 / 能 + verb", "想 “would like to”, 会 “can” (a learned skill), 能 “can” (able or allowed).",
                "我会说汉语。", "Wǒ huì shuō Hànyǔ.", "I can speak Chinese."),
            zh(1, 15, "和 joining nouns", "A 和 B", "“And” between nouns only; it doesn't join clauses or verbs.",
                "我和我朋友去吃饭。", "Wǒ hé wǒ péngyou qù chīfàn.", "My friend and I are going to eat."),
            zh(1, 16, "都 and 也", "subject + 也 / 都 + verb", "“Also” and “all” go right before the verb, never at the end.",
                "我们都是学生。", "Wǒmen dōu shì xuésheng.", "We're all students."),
            zh(1, 17, "了 for completed actions", "verb + 了 (+ object)", "Marks that an action happened. In the negative use 没 and drop 了.",
                "我买了一个苹果。", "Wǒ mǎi le yí ge píngguǒ.", "I bought an apple."),
            zh(1, 18, "不 versus 没", "不 + verb · 没 (有) + verb", "不 for habits and intentions; 没 for things that didn't happen and for 有.",
                "他昨天没来。", "Tā zuótiān méi lái.", "He didn't come yesterday."),
            zh(1, 19, "太……了", "太 + adjective + 了", "“Too…” or an excited “so…!”.",
                "太贵了！", "Tài guì le!", "It's too expensive!"),

            // ------------------------------------------------------------ HSK 2: time, comparison, complements
            zh(2, 1, "是……的 for past details", "subject + 是 + when / where / how + verb + 的", "Stresses when, where or how something already happened.",
                "我是坐飞机来的。", "Wǒ shì zuò fēijī lái de.", "I came by plane."),
            zh(2, 2, "Actions in progress: 正在……呢", "subject + (正)在 + verb (+ 呢)", "Something happening right now.",
                "他正在吃饭呢。", "Tā zhèngzài chīfàn ne.", "He's eating right now."),
            zh(2, 3, "Experience with 过", "verb + 过 · 没 + verb + 过", "“Have ever done”: an experience at some time in the past.",
                "我去过中国。", "Wǒ qùguo Zhōngguó.", "I've been to China."),
            zh(2, 4, "了 for a change of situation", "sentence + 了", "At the end of a sentence, 了 says something is now different.",
                "下雨了。", "Xià yǔ le.", "It's started raining."),
            zh(2, 5, "About to happen: 要……了", "(快 / 就) 要 + verb + 了", "Something that will happen very soon.",
                "火车快要开了。", "Huǒchē kuài yào kāi le.", "The train is about to leave."),
            zh(2, 6, "Comparisons with 比", "A 比 B + adjective (+ amount)", "“A is more … than B”. No 很 in front of the adjective; 多了 / 一点儿 go after it.",
                "他比我高。", "Tā bǐ wǒ gāo.", "He's taller than me."),
            zh(2, 7, "Degree complements with 得", "verb + 得 + description", "How well or how fast something is done. With an object, repeat the verb: 说汉语说得很好.",
                "她跑得很快。", "Tā pǎo de hěn kuài.", "She runs fast."),
            zh(2, 8, "Result complements", "verb + 完 / 到 / 懂 / 好 / 错", "A second word says what the action achieved.",
                "我听懂了。", "Wǒ tīngdǒng le.", "I understood (what I heard)."),
            zh(2, 9, "How long something lasts", "verb + 了 + time span (+ object)", "Duration goes after the verb.",
                "我学了两年汉语。", "Wǒ xué le liǎng nián Hànyǔ.", "I studied Chinese for two years."),
            zh(2, 10, "因为……所以……", "因为 + cause，所以 + result", "“Because…, so…” — Chinese happily uses both halves.",
                "因为下雨，所以我没去。", "Yīnwèi xià yǔ, suǒyǐ wǒ méi qù.", "Because it rained, I didn't go."),
            zh(2, 11, "虽然……但是……", "虽然 + A，但是 + B", "“Although…, (but)…” — again both halves are normal.",
                "虽然很累，但是我很高兴。", "Suīrán hěn lèi, dànshì wǒ hěn gāoxìng.", "Although I'm tired, I'm happy."),
            zh(2, 12, "Doing something briefly", "verb + verb · verb + 一下", "Softens a verb: “have a quick look”, “give it a try”.",
                "你尝尝这个菜。", "Nǐ chángchang zhège cài.", "Have a taste of this dish."),
            zh(2, 13, "From… to…: 从……到……", "从 + A + 到 + B", "Ranges in time and space.",
                "我从九点到五点工作。", "Wǒ cóng jiǔ diǎn dào wǔ diǎn gōngzuò.", "I work from nine to five."),
            zh(2, 14, "Distance with 离", "A 离 B + 远 / 近", "How far A is from B.",
                "我家离公司很近。", "Wǒ jiā lí gōngsī hěn jìn.", "My home is close to the office."),
            zh(2, 15, "还是 versus 或者", "A 还是 B？ · A 或者 B", "Both mean “or”: 还是 in questions, 或者 in statements.",
                "你喝茶还是喝咖啡？", "Nǐ hē chá háishi hē kāfēi?", "Will you have tea or coffee?"),
            zh(2, 16, "Already: 已经……了", "已经 + verb + 了", "Something has already happened.",
                "我已经吃饭了。", "Wǒ yǐjīng chīfàn le.", "I've already eaten."),
            zh(2, 17, "就 and 才 with time", "time + 就 + verb + 了 · time + 才 + verb", "就: sooner or easier than expected; 才: later or harder.",
                "他八点就来了，我十点才到。", "Tā bā diǎn jiù lái le, wǒ shí diǎn cái dào.", "He came at eight already; I only got there at ten."),
            zh(2, 18, "Don't: 别 and 不要", "别 / 不要 + verb", "Negative commands.",
                "别说话！", "Bié shuōhuà!", "Don't talk!"),
            zh(2, 19, "给, 对 and 跟 before the verb", "subject + 给 / 对 / 跟 + person + verb", "Who the action is for, towards or with comes before the verb.",
                "我给妈妈打电话。", "Wǒ gěi māma dǎ diànhuà.", "I'm calling my mum."),
            zh(2, 20, "Every: 每……都", "每 + measure word + noun + 都 + verb", "每 usually comes with 都 before the verb.",
                "我每天都跑步。", "Wǒ měi tiān dōu pǎobù.", "I run every day."),

            // ------------------------------------------------------------ HSK 3: 把, 被 and complements
            zh(3, 1, "把 sentences", "subject + 把 + object + verb + result", "What you do to something and what happens to it. The verb never stands alone.",
                "请把门关上。", "Qǐng bǎ mén guānshang.", "Please close the door."),
            zh(3, 2, "Passive with 被", "subject + 被 (+ doer) + verb + result", "Something was done to the subject — often something unwelcome.",
                "我的自行车被偷了。", "Wǒ de zìxíngchē bèi tōu le.", "My bike was stolen."),
            zh(3, 3, "Simple direction complements", "verb + 来 / 去", "来 towards the speaker, 去 away from them.",
                "你上来吧。", "Nǐ shànglai ba.", "Come on up."),
            zh(3, 4, "Compound direction complements", "verb + 上 / 下 / 进 / 出 / 回 / 过 / 起 + 来 / 去", "The full direction of a movement: up, in, out, back… and towards or away.",
                "他从房间里跑出来了。", "Tā cóng fángjiān li pǎo chūlai le.", "He ran out of the room."),
            zh(3, 5, "Potential complements", "verb + 得 / 不 + result", "Whether you can manage something: 听得懂 “can understand”, 看不见 “can't see”.",
                "我听不懂。", "Wǒ tīng bu dǒng.", "I can't understand (what I hear)."),
            zh(3, 6, "着 for ongoing states", "verb + 着", "A state that lasts: a door that is open, someone sitting.",
                "门开着。", "Mén kāizhe.", "The door is open."),
            zh(3, 7, "越来越 and 越……越……", "越来越 + adjective · 越 A 越 B", "“More and more” and “the more…, the more…”.",
                "天气越来越热了。", "Tiānqì yuè lái yuè rè le.", "It's getting hotter and hotter."),
            zh(3, 8, "Two actions at once: 一边……一边……", "一边 + verb，一边 + verb", "Doing two things at the same time.",
                "他一边吃饭一边看电视。", "Tā yìbiān chīfàn yìbiān kàn diànshì.", "He watches TV while he eats."),
            zh(3, 9, "如果……就……", "如果 + condition，(subject) 就 + result", "“If…, then…”. 就 goes after the subject of the second half.",
                "如果明天下雨，我们就不去了。", "Rúguǒ míngtiān xià yǔ, wǒmen jiù bú qù le.", "If it rains tomorrow, we won't go."),
            zh(3, 10, "先……再 / 然后……", "先 + A，再 / 然后 + B", "Putting actions in order.",
                "我们先吃饭，再去看电影。", "Wǒmen xiān chīfàn, zài qù kàn diànyǐng.", "Let's eat first, then go to the cinema."),
            zh(3, 11, "As soon as: 一……就……", "subject + 一 + A，就 + B", "B happens right after A.",
                "我一到家就睡觉了。", "Wǒ yí dào jiā jiù shuìjiào le.", "I went to bed as soon as I got home."),
            zh(3, 12, "As long as: 只要……就……", "只要 + condition，就 + result", "One condition is enough.",
                "只要你努力，就能学好。", "Zhǐyào nǐ nǔlì, jiù néng xuéhǎo.", "As long as you work hard, you'll learn it well."),
            zh(3, 13, "Not only… but also: 不但……而且……", "不但 + A，而且 + B", "Adds a second, stronger point.",
                "他不但会说英语，而且会说法语。", "Tā búdàn huì shuō Yīngyǔ, érqiě huì shuō Fǎyǔ.", "He speaks not only English but also French."),
            zh(3, 14, "Except / besides: 除了……以外", "除了 A 以外，都 / 还 / 也……", "With 都: “except A”. With 还 / 也: “besides A, also…”.",
                "除了他以外，大家都来了。", "Chúle tā yǐwài, dàjiā dōu lái le.", "Everyone came except him."),
            zh(3, 15, "As… as and not as… as", "A 跟 B 一样 + adjective · A 没有 B (那么) + adjective", "Equal and lesser comparisons.",
                "我没有他那么高。", "Wǒ méiyǒu tā nàme gāo.", "I'm not as tall as him."),
            zh(3, 16, "又 versus 再", "又 + verb + 了 · 再 + verb", "Both mean “again”: 又 for repeats that already happened, 再 for ones still to come.",
                "他昨天又迟到了。", "Tā zuótiān yòu chídào le.", "He was late again yesterday."),
            zh(3, 17, "In order to: 为了", "为了 + goal，subject + verb", "The purpose comes first.",
                "为了学好汉语，他每天都练习。", "Wèile xuéhǎo Hànyǔ, tā měi tiān dōu liànxí.", "He practises every day to get good at Chinese."),
            zh(3, 18, "Question words meaning “any”", "什么 / 谁 / 哪儿 + 都 / 也", "“Anything”, “anyone”, “anywhere” (and with a negative: nothing, no one…).",
                "我什么都不想吃。", "Wǒ shénme dōu bù xiǎng chī.", "I don't feel like eating anything."),
            zh(3, 19, "的, 得 and 地", "adjective + 的 + noun · verb + 得 · adverb + 地 + verb", "Three particles that all sound like “de”: before nouns, after verbs, before verbs.",
                "他高兴地笑了。", "Tā gāoxìng de xiào le.", "He smiled happily."),
            zh(3, 20, "Separable verbs", "见面 · 睡觉 · 帮忙 → 见过一次面", "Verb–object words that split: aspect markers and amounts go in the middle.",
                "我跟他见过一次面。", "Wǒ gēn tā jiànguo yí cì miàn.", "I've met him once."),
            zh(3, 21, "Extremely: 极了", "adjective + 极了", "A strong, colloquial “extremely”.",
                "这个菜好吃极了。", "Zhège cài hǎochī jí le.", "This dish is absolutely delicious."),
            zh(3, 22, "How many times: 次, 遍, 趟", "verb + number + 次 / 遍 / 趟", "Counting actions: 次 times, 遍 from start to finish, 趟 trips.",
                "这本书我看了三遍。", "Zhè běn shū wǒ kàn le sān biàn.", "I've read this book three times."),

            // ------------------------------------------------------------ HSK 4: connectors and nuance
            zh(4, 1, "Even: 连……都 / 也", "连 + A + 都 / 也 + verb", "“Even A…”, for something surprising.",
                "他连一个字都不认识。", "Tā lián yí ge zì dōu bú rènshi.", "He can't even read a single character."),
            zh(4, 2, "No matter: 不管 / 无论……都", "不管 + question form，都……", "Whatever the case, the result is the same. The first half contains a question word or A不A.",
                "不管多忙，他都每天锻炼。", "Bùguǎn duō máng, tā dōu měi tiān duànliàn.", "However busy he is, he exercises every day."),
            zh(4, 3, "Even if: 即使……也", "即使 + supposition，也 + result", "The result holds even in that case.",
                "即使下雨，比赛也会继续。", "Jíshǐ xià yǔ, bǐsài yě huì jìxù.", "Even if it rains, the match will go on."),
            zh(4, 4, "Since: 既然……就", "既然 + known fact，就 + conclusion", "Draws a conclusion from something both sides accept.",
                "既然你病了，就在家休息吧。", "Jìrán nǐ bìng le, jiù zài jiā xiūxi ba.", "Since you're ill, stay home and rest."),
            zh(4, 5, "Only if: 只有……才", "只有 + condition，才 + result", "The one condition that's required (stronger than 只要……就).",
                "只有努力学习，才能通过考试。", "Zhǐyǒu nǔlì xuéxí, cái néng tōngguò kǎoshì.", "Only by studying hard can you pass the exam."),
            zh(4, 6, "Otherwise: 否则", "A，否则 + B", "“Do A, or else B.”",
                "快点儿走，否则我们会迟到。", "Kuài diǎnr zǒu, fǒuzé wǒmen huì chídào.", "Hurry up, or we'll be late."),
            zh(4, 7, "Formal cause and effect: 由于, 因此", "由于 + cause，因此 + result", "The written counterpart of 因为……所以.",
                "由于天气不好，航班推迟了。", "Yóuyú tiānqì bù hǎo, hángbān tuīchí le.", "The flight was delayed because of bad weather."),
            zh(4, 8, "But unexpectedly: 却", "subject + 却 + verb", "An adverb (after the subject) for a contrast with what you'd expect.",
                "他很聪明，却不努力。", "Tā hěn cōngming, què bù nǔlì.", "He's clever, but he doesn't work hard."),
            zh(4, 9, "Despite: 尽管……还是", "尽管 + fact，还是 + result", "“Despite…, still…”.",
                "尽管很累，他还是坚持工作。", "Jǐnguǎn hěn lèi, tā háishi jiānchí gōngzuò.", "Tired as he was, he kept on working."),
            zh(4, 10, "Even (to the point of): 甚至", "……，甚至……", "Pushes a statement to an extreme.",
                "他忙得甚至没时间吃饭。", "Tā máng de shènzhì méi shíjiān chīfàn.", "He's so busy he doesn't even have time to eat."),
            zh(4, 11, "Figurative 起来", "verb + 起来", "Starting (笑起来), seeming (看起来), remembering (想起来).",
                "看起来要下雨了。", "Kàn qǐlai yào xià yǔ le.", "It looks like it's going to rain."),
            zh(4, 12, "Figurative 下去, 下来 and 出来", "说下去 · 停下来 · 想出来", "Continuing, coming to rest, and coming up with something.",
                "请你说下去。", "Qǐng nǐ shuō xiàqu.", "Please go on."),
            zh(4, 13, "把 with 在, 到, 给 and 成", "把 + object + verb + 在 / 到 / 给 / 成 + …", "Where something ends up, who gets it, what it turns into.",
                "我把书放在桌子上了。", "Wǒ bǎ shū fàng zài zhuōzi shang le.", "I put the book on the table."),
            zh(4, 14, "Colloquial passive with 让 and 叫", "subject + 让 / 叫 + doer + verb + result", "Like 被 but spoken, and the doer must be named.",
                "我的钱包让小偷偷走了。", "Wǒ de qiánbāo ràng xiǎotōu tōuzǒu le.", "My wallet was stolen by a thief."),
            zh(4, 15, "Rhetorical questions", "难道……吗？ · 不是……吗？", "Questions that really make a point (“Surely you know?”).",
                "难道你不知道吗？", "Nándào nǐ bù zhīdào ma?", "Don't tell me you didn't know?"),
            zh(4, 16, "Double negatives", "不得不 · 非……不可 · 没有……不", "Two negatives for a strong “must”.",
                "我不得不走了。", "Wǒ bùdébù zǒu le.", "I have to go now."),
            zh(4, 17, "As far as … is concerned: 对……来说", "对 + person + 来说", "From someone's point of view.",
                "对我来说，汉字最难。", "Duì wǒ lái shuō, Hànzì zuì nán.", "For me, characters are the hardest."),
            zh(4, 18, "Not at all (contrary to belief): 并", "并 + 不 / 没", "Denies what someone might assume.",
                "事情并不简单。", "Shìqing bìng bù jiǎndān.", "It isn't as simple as it looks."),
            zh(4, 19, "Approximate numbers", "number + 多 / 左右 · 几 + measure word", "“Over twenty”, “about five o'clock”, “a few”.",
                "来了二十多个人。", "Lái le èrshí duō ge rén.", "Over twenty people came."),
            zh(4, 20, "Pressing questions with 到底", "到底 + question", "“So what exactly…?” — insisting on an answer.",
                "你到底去不去？", "Nǐ dàodǐ qù bu qù?", "So are you going or not?"),
            zh(4, 21, "Along with: 随着", "随着 + change，……", "One change brings another.",
                "随着经济的发展，人们的生活越来越好。", "Suízhe jīngjì de fāzhǎn, rénmen de shēnghuó yuè lái yuè hǎo.", "As the economy develops, people's lives keep getting better."),
            zh(4, 22, "以为 versus 认为", "以为 + (wrong) belief · 认为 + opinion", "以为 is usually a belief that turned out wrong; 认为 states an opinion.",
                "我以为你走了。", "Wǒ yǐwéi nǐ zǒu le.", "I thought you'd left."),

            // ------------------------------------------------------------ HSK 5: preference, concession, attitude
            zh(5, 1, "Rather than: 与其……不如", "与其 A，不如 B", "B is the better choice.",
                "与其在家等，不如出去找。", "Yǔqí zài jiā děng, bùrú chūqu zhǎo.", "Rather than wait at home, we'd better go out and look."),
            zh(5, 2, "Would rather: 宁可……也不", "宁可 A，也不 B", "Accepting A to avoid B.",
                "我宁可走路，也不坐他的车。", "Wǒ nìngkě zǒulù, yě bú zuò tā de chē.", "I'd rather walk than ride in his car."),
            zh(5, 3, "Even if (only): 哪怕……也", "哪怕 + extreme case，也……", "A spoken, emphatic “even if”.",
                "哪怕只有一点希望，我们也不放弃。", "Nǎpà zhǐyǒu yìdiǎn xīwàng, wǒmen yě bú fàngqì.", "Even if there's only a little hope, we won't give up."),
            zh(5, 4, "不是……而是 and 不是……就是", "不是 A，而是 B · 不是 A，就是 B", "“Not A but B” versus “either A or B”.",
                "他不是不想来，而是没时间。", "Tā bú shì bù xiǎng lái, ér shì méi shíjiān.", "It's not that he doesn't want to come; he just has no time."),
            zh(5, 5, "Let alone: 何况", "A 都……，何况 B (呢)", "If even A is true, B certainly is.",
                "大人都搬不动，何况孩子呢？", "Dàrén dōu bān bu dòng, hékuàng háizi ne?", "Even adults can't move it, let alone children."),
            zh(5, 6, "So as to / so as not to: 以便, 以免", "A，以便 / 以免 + B", "Formal purpose and prevention.",
                "早点出发，以免堵车。", "Zǎo diǎn chūfā, yǐmiǎn dǔchē.", "Leave early so you don't get stuck in traffic."),
            zh(5, 7, "Once: 一旦……就", "一旦 + event，就 + consequence", "As soon as something (often decisive) happens.",
                "一旦决定了，就不要后悔。", "Yídàn juédìng le, jiù búyào hòuhuǐ.", "Once you've decided, don't regret it."),
            zh(5, 8, "All without exception: 凡是……都", "凡是 + group，都……", "Everything that fits the description.",
                "凡是去过那里的人都说好。", "Fánshì qùguo nàli de rén dōu shuō hǎo.", "Everyone who has been there says it's great."),
            zh(5, 9, "The reason why: 之所以……是因为", "之所以 + result，是因为 + cause", "Puts the result first and the reason last, for emphasis.",
                "我之所以学汉语，是因为喜欢中国文化。", "Wǒ zhīsuǒyǐ xué Hànyǔ, shì yīnwèi xǐhuan Zhōngguó wénhuà.", "The reason I study Chinese is that I love Chinese culture."),
            zh(5, 10, "Attitude adverbs: 难怪, 毕竟, 反正", "难怪 · 毕竟 · 反正 + clause", "“No wonder”, “after all”, “anyway” — the speaker's view of the facts.",
                "难怪他这么高兴，原来考上大学了。", "Nánguài tā zhème gāoxìng, yuánlái kǎoshang dàxué le.", "No wonder he's so happy: he got into university."),
            zh(5, 11, "Surprise: 居然, 竟然, 简直", "subject + 居然 / 竟然 + verb · 简直 + exaggeration", "Something you didn't expect, or can hardly believe.",
                "他居然忘了我的生日。", "Tā jūrán wàng le wǒ de shēngrì.", "He actually forgot my birthday."),
            zh(5, 12, "No matter how: 再……也", "再 + adjective / verb，也……", "However much, the result doesn't change.",
                "再忙也要吃饭。", "Zài máng yě yào chīfàn.", "However busy you are, you still have to eat."),
            zh(5, 13, "In case: 万一", "万一 + unlikely event，……", "Planning for something unlikely.",
                "万一下雨怎么办？", "Wànyī xià yǔ zěnme bàn?", "What if it rains?"),
            zh(5, 14, "Formal 所 and 为……所", "所 + verb + 的 · 为 + doer + 所 + verb", "Written relative clauses and passives.",
                "这是大家所关心的问题。", "Zhè shì dàjiā suǒ guānxīn de wèntí.", "This is an issue everyone cares about."),
            zh(5, 15, "Topic–comment sentences", "topic，comment", "Start with what you're talking about, then say something about it.",
                "这件事，我已经知道了。", "Zhè jiàn shì, wǒ yǐjīng zhīdào le.", "I already know about this."),
            zh(5, 16, "Result complements 住, 掉, 开", "记住 · 扔掉 · 打开", "Holding fast, getting rid of, opening up.",
                "把这些旧衣服扔掉吧。", "Bǎ zhèxiē jiù yīfu rēngdiào ba.", "Throw these old clothes away."),
            zh(5, 17, "以……为……", "以 A 为 B", "“Take A as B”: 以……为主 “mainly”, 以……为例 “for example”.",
                "他们的饮食以米饭为主。", "Tāmen de yǐnshí yǐ mǐfàn wéi zhǔ.", "Their diet is mainly rice."),
            zh(5, 18, "Not necessarily: 未必, 不至于", "未必 + verb · 不至于 + extreme", "Softening a claim: “not necessarily”, “not so bad as to”.",
                "他未必知道这件事。", "Tā wèibì zhīdào zhè jiàn shì.", "He doesn't necessarily know about it."),

            // ------------------------------------------------------------ HSK 6: written and formal Chinese
            zh(6, 1, "To the extent that: 以至于", "A，以至于 + B", "A was so strong that B happened.",
                "他太紧张了，以至于忘了要说什么。", "Tā tài jǐnzhāng le, yǐzhìyú wàng le yào shuō shénme.", "He was so nervous he forgot what he wanted to say."),
            zh(6, 2, "In view of: 鉴于", "鉴于 + situation，……", "Formal grounds for a decision.",
                "鉴于目前的情况，会议推迟举行。", "Jiànyú mùqián de qíngkuàng, huìyì tuīchí jǔxíng.", "In view of the current situation, the meeting has been postponed."),
            zh(6, 3, "Admittedly…, but: 固然……但", "A 固然……，但 B", "Grants one point to stress another.",
                "钱固然重要，但健康更重要。", "Qián gùrán zhòngyào, dàn jiànkāng gèng zhòngyào.", "Money matters, of course, but health matters more."),
            zh(6, 4, "Formal conditions: 倘若", "倘若 + condition，……", "A literary “if”.",
                "倘若你不同意，可以提出来。", "Tǎngruò nǐ bù tóngyì, kěyǐ tí chūlai.", "If you disagree, you can say so."),
            zh(6, 5, "Rather too: 未免", "未免 + 太 / 有点 + adjective", "A polite criticism: “that's a bit much”.",
                "这样做未免太过分了。", "Zhèyàng zuò wèimiǎn tài guòfèn le.", "Doing that is going rather too far."),
            zh(6, 6, "Rhetorical 何必 and 何尝", "何必 + verb + 呢 · 何尝 + 不 / 没", "“Why bother…?” and “It's not as if… not”.",
                "你何必生气呢？", "Nǐ hébì shēngqì ne?", "Why get angry?"),
            zh(6, 7, "Better described as: 与其说……不如说", "与其说 A，不如说 B", "B describes it better than A.",
                "与其说他是老师，不如说他是朋友。", "Yǔqí shuō tā shì lǎoshī, bùrú shuō tā shì péngyou.", "He's more a friend than a teacher."),
            zh(6, 8, "之 in written Chinese", "……之一 · ……之间 · 总之", "The classical 的, alive in set phrases.",
                "这是世界上最长的河流之一。", "Zhè shì shìjiè shang zuì cháng de héliú zhīyī.", "It's one of the longest rivers in the world."),
            zh(6, 9, "其 as a pronoun", "其 + noun · 其中 · 其他", "“Its / his / their” and “of them” in formal writing.",
                "每个城市都有其特点。", "Měi ge chéngshì dōu yǒu qí tèdiǎn.", "Every city has its own character."),
            zh(6, 10, "And even: 乃至", "A，乃至 B", "Extends a list to its widest point.",
                "这影响了全国乃至全世界。", "Zhè yǐngxiǎng le quánguó nǎizhì quán shìjiè.", "It affected the whole country and even the world."),
            zh(6, 11, "Formal adverbs: 务必, 势必, 一味", "务必 + verb · 势必 + result · 一味 + verb", "“Be sure to”, “bound to”, “blindly keep on”.",
                "请务必准时参加。", "Qǐng wùbì zhǔnshí cānjiā.", "Please be sure to arrive on time."),
            zh(6, 12, "Chengyu in a sentence", "four-character idiom as verb, adjective or adverb", "Idioms fill normal grammatical slots.",
                "他半途而废了。", "Tā bàntú ér fèi le.", "He gave up halfway."),
            zh(6, 13, "加以 and 予以", "加以 / 予以 + two-syllable verb", "Formal “carry out / give” in front of an abstract verb.",
                "这个问题需要加以研究。", "Zhège wèntí xūyào jiāyǐ yánjiū.", "This problem needs to be studied."),
            zh(6, 14, "As far as … goes: 就……而言", "就 + aspect + 而言", "Limits a statement to one aspect.",
                "就质量而言，这个产品很好。", "Jiù zhìliàng ér yán, zhège chǎnpǐn hěn hǎo.", "In terms of quality, this product is very good."),
            zh(6, 15, "Not only not… but on the contrary: 非但……反而", "非但 + 不 / 没 A，反而 B", "The opposite of what you'd expect happened.",
                "他非但没有生气，反而笑了。", "Tā fēidàn méiyǒu shēngqì, fǎn'ér xiào le.", "Far from getting angry, he laughed."),
            zh(6, 16, "At any cost: 不惜", "不惜 + cost，也要……", "Willing to pay any price.",
                "他不惜一切代价也要成功。", "Tā bùxī yíqiè dàijià yě yào chénggōng.", "He wants to succeed at any cost."),
        ),
    )

    val all: Map<Lang, Roadmap> = mapOf(Lang.ZH to mandarin)

    fun lesson(id: String): RoadmapLesson? = all.values.firstNotNullOfOrNull { r -> r.lessons.firstOrNull { it.id == id } }
    fun of(lang: Lang): Roadmap? = all[lang]
}
