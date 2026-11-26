package com.wiffles.edupage.data

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataExporter @Inject constructor(
    private val homeworkStore: LocalHomeworkStore,
    private val quizStore: AiQuizStore,
    private val quizAttemptStore: QuizAttemptStore,
    private val flashcardStore: FlashcardStore,
) {

    fun exportAsJson(): String {
        val root = JsonObject()
        root.addProperty("app", "Edupage2")
        root.addProperty("exportedAt", System.currentTimeMillis())
        root.addProperty(
            "exportedAtIso",
            DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(java.time.LocalDateTime.now())
        )
        root.addProperty("schemaVersion", 3)

        val homework = JsonArray()
        homeworkStore.getAll().forEach { item ->
            val o = JsonObject()
            o.addProperty("id", item.id)
            o.addProperty("title", item.title)
            o.addProperty("date", item.date)
            o.addProperty("subject", item.subject)
            o.addProperty("notes", item.notes)
            o.addProperty("done", item.done)
            o.addProperty("createdAtMs", item.createdAtMs)
            homework.add(o)
        }
        root.add("homework", homework)

        val quizzes = JsonArray()
        quizStore.quizzes.value.forEach { quiz ->
            val q = JsonObject()
            q.addProperty("id", quiz.id)
            q.addProperty("topic", quiz.topic)
            q.addProperty("difficulty", quiz.difficulty)
            q.addProperty("createdAtMs", quiz.createdAtMs)
            q.addProperty("bestScore", quiz.bestScore)
            q.addProperty("bestTotal", quiz.bestTotal)
            q.addProperty("subjectTag", quiz.subjectTag)
            q.addProperty("isGrammar", quiz.isGrammar)
            val types = JsonArray()
            quiz.questionTypes.forEach { types.add(it.name.lowercase()) }
            q.add("questionTypes", types)
            val questions = JsonArray()
            quiz.questions.forEach { question ->
                val qo = JsonObject()
                qo.addProperty("question", question.question)
                qo.addProperty("type", question.type.name.lowercase())
                val options = JsonArray()
                question.options.forEach { options.add(it) }
                qo.add("options", options)
                qo.addProperty("correctIndex", question.correctIndex)
                qo.addProperty("answer", question.answer)
                qo.addProperty("explanation", question.explanation)
                questions.add(qo)
            }
            q.add("questions", questions)
            quizzes.add(q)
        }
        root.add("quizzes", quizzes)

        val sessions = JsonArray()
        quizAttemptStore.all.value.forEach { (quizId, attempts) ->
            attempts.forEach { attempt ->
                val s = JsonObject()
                s.addProperty("id", attempt.id)
                s.addProperty("quizId", quizId)
                s.addProperty("timestampMs", attempt.timestampMs)
                s.addProperty("subjectTag", attempt.subjectTag)
                s.addProperty("quizTopic", attempt.quizTopic)
                s.addProperty("score", attempt.score)
                s.addProperty("total", attempt.total)
                s.addProperty("durationMs", attempt.durationMs)
                val wrong = JsonArray()
                attempt.wrongQuestions.forEach { wrong.add(it) }
                s.add("wrongQuestions", wrong)
                val answers = JsonArray()
                attempt.answers.forEach { answer ->
                    val a = JsonObject()
                    a.addProperty("question", answer.question)
                    a.addProperty("given", answer.given)
                    a.addProperty("correctAnswer", answer.correctAnswer)
                    a.addProperty("correct", answer.correct)
                    a.addProperty("feedback", answer.feedback)
                    answers.add(a)
                }
                s.add("answers", answers)
                sessions.add(s)
            }
        }
        root.add("quizSessions", sessions)

        val decks = JsonArray()
        flashcardStore.all().forEach { deck ->
            val d = JsonObject()
            d.addProperty("id", deck.id)
            d.addProperty("topic", deck.topic)
            d.addProperty("createdAtMs", deck.createdAtMs)
            d.addProperty("lastStudiedMs", deck.lastStudiedMs)
            d.addProperty("reviewCount", deck.reviewCount)
            val cards = JsonArray()
            deck.cards.forEach { card ->
                val c = JsonObject()
                c.addProperty("front", card.front)
                c.addProperty("back", card.back)
                c.addProperty("hint", card.hint)
                cards.add(c)
            }
            d.add("cards", cards)
            val known = JsonArray()
            deck.knownIndices.forEach { known.add(it) }
            d.add("knownIndices", known)
            decks.add(d)
        }
        root.add("flashcards", decks)

        return GsonBuilder().setPrettyPrinting().create().toJson(root)
    }

    data class ImportSummary(
        val homework: Int,
        val quizzes: Int,
        val flashcards: Int,
        val sessions: Int,
    )

    /** Parses a backup into local data models without touching stored data. */
    private fun parseBackup(json: String): ParsedBackup {
        val root = JsonParser.parseString(json).asJsonObject
        val app = root.get("app")?.takeIf { !it.isJsonNull }?.asString
        require(app == null || app == "Edupage2") { "Not an EduPage2 backup" }

        val homework = root.getAsJsonArray("homework").orEmpty().mapNotNull { element ->
            val o = element.asJsonObject
            val title = o.stringOrNull("title") ?: return@mapNotNull null
            HomeworkItem(
                id = o.stringOrNull("id") ?: java.util.UUID.randomUUID().toString(),
                title = title,
                date = o.stringOrNull("date") ?: java.time.LocalDate.now().toString(),
                subject = o.stringOrNull("subject").orEmpty(),
                notes = o.stringOrNull("notes").orEmpty(),
                done = o.booleanOrFalse("done"),
                createdAtMs = o.longOrZero("createdAtMs").takeIf { it > 0 } ?: System.currentTimeMillis(),
            )
        }

        val quizzes = root.getAsJsonArray("quizzes").orEmpty().mapNotNull { element ->
            val o = element.asJsonObject
            val topic = o.stringOrNull("topic") ?: return@mapNotNull null
            val questions = o.getAsJsonArray("questions").orEmpty().map { q ->
                parseQuestion(q.asJsonObject)
            }
            AiQuiz(
                id = o.stringOrNull("id") ?: java.util.UUID.randomUUID().toString(),
                topic = topic,
                createdAtMs = o.longOrZero("createdAtMs").takeIf { it > 0 } ?: System.currentTimeMillis(),
                difficulty = o.stringOrNull("difficulty") ?: "medium",
                questions = questions,
                bestScore = o.intOrZero("bestScore"),
                bestTotal = o.intOrZero("bestTotal"),
                kind = if (o.booleanOrFalse("isGrammar")) QuizKind.GRAMMAR else QuizKind.QUIZ,
                subjectTag = o.stringOrNull("subjectTag"),
            )
        }

        val sessions = mutableMapOf<String, MutableList<QuizAttempt>>()
        root.getAsJsonArray("quizSessions").orEmpty().forEach { element ->
            val o = element.asJsonObject
            val quizId = o.stringOrNull("quizId") ?: return@forEach
            val answers = o.getAsJsonArray("answers").orEmpty().map { a ->
                val ao = a.asJsonObject
                SessionAnswer(
                    question = ao.stringOrNull("question").orEmpty(),
                    given = ao.stringOrNull("given").orEmpty(),
                    correctAnswer = ao.stringOrNull("correctAnswer").orEmpty(),
                    correct = ao.booleanOrFalse("correct"),
                    feedback = ao.stringOrNull("feedback"),
                )
            }
            sessions.getOrPut(quizId) { mutableListOf() }.add(
                QuizAttempt(
                    id = o.stringOrNull("id") ?: java.util.UUID.randomUUID().toString(),
                    timestampMs = o.longOrZero("timestampMs").takeIf { it > 0 } ?: System.currentTimeMillis(),
                    subjectTag = o.stringOrNull("subjectTag"),
                    quizTopic = o.stringOrNull("quizTopic"),
                    score = o.intOrZero("score"),
                    total = o.intOrZero("total"),
                    wrongQuestions = o.getAsJsonArray("wrongQuestions").orEmpty().map { it.asString },
                    answers = answers,
                    durationMs = o.longOrZero("durationMs"),
                ),
            )
        }

        val decks = root.getAsJsonArray("flashcards").orEmpty().mapNotNull { element ->
            val o = element.asJsonObject
            val topic = o.stringOrNull("topic") ?: return@mapNotNull null
            val cards = o.getAsJsonArray("cards").orEmpty().mapNotNull { c ->
                val co = c.asJsonObject
                val front = co.stringOrNull("front") ?: return@mapNotNull null
                Flashcard(
                    front = front,
                    back = co.stringOrNull("back").orEmpty(),
                    hint = co.stringOrNull("hint"),
                )
            }
            FlashcardDeck(
                id = o.stringOrNull("id") ?: java.util.UUID.randomUUID().toString(),
                topic = topic,
                createdAtMs = o.longOrZero("createdAtMs").takeIf { it > 0 } ?: System.currentTimeMillis(),
                cards = cards,
                knownIndices = o.getAsJsonArray("knownIndices").orEmpty().map { it.asInt },
                lastStudiedMs = o.longOrZero("lastStudiedMs"),
                reviewCount = o.intOrZero("reviewCount"),
            )
        }

        return ParsedBackup(
            homework = homework,
            quizzes = quizzes,
            sessions = sessions.mapValues { it.value.toList() },
            flashcards = decks,
        )
    }

    /** Reads a backup and reports what it contains without touching local data. */
    fun previewImport(json: String): ImportSummary = parseBackup(json).counts()

    /**
     * Restores a backup produced by [exportAsJson]. Replaces local study data; settings and
     * credentials are intentionally not part of the backup.
     */
    fun importAsJson(json: String): ImportSummary {
        val parsed = parseBackup(json)
        homeworkStore.replaceAll(parsed.homework)
        quizStore.replaceAll(parsed.quizzes)
        quizAttemptStore.replaceAll(parsed.sessions)
        flashcardStore.replaceAll(parsed.flashcards)
        return parsed.counts()
    }

    private data class ParsedBackup(
        val homework: List<HomeworkItem>,
        val quizzes: List<AiQuiz>,
        val sessions: Map<String, List<QuizAttempt>>,
        val flashcards: List<FlashcardDeck>,
    ) {
        fun counts(): ImportSummary = ImportSummary(
            homework = homework.size,
            quizzes = quizzes.size,
            flashcards = flashcards.size,
            sessions = sessions.values.sumOf { it.size },
        )
    }

    private fun parseQuestion(o: JsonObject): QuizQuestion {
        val raw = o.stringOrNull("type")?.uppercase()?.replace("-", "_") ?: "MULTIPLE_CHOICE"
        val type = QuizQuestionType.entries.firstOrNull {
            it.name == raw || it.name.replace("_", "") == raw.replace("_", "")
        } ?: QuizQuestionType.MULTIPLE_CHOICE
        return QuizQuestion(
            question = o.stringOrNull("question").orEmpty(),
            options = o.getAsJsonArray("options").orEmpty().map { it.asString },
            correctIndex = o.intOrZero("correctIndex"),
            explanation = o.stringOrNull("explanation"),
            type = type,
            answer = o.stringOrNull("answer"),
        )
    }

    private fun JsonArray?.orEmpty(): List<com.google.gson.JsonElement> =
        this?.filter { !it.isJsonNull }.orEmpty()

    private fun JsonObject.stringOrNull(key: String): String? =
        get(key)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }

    private fun JsonObject.booleanOrFalse(key: String): Boolean =
        get(key)?.takeIf { !it.isJsonNull }?.asBoolean ?: false

    private fun JsonObject.intOrZero(key: String): Int =
        get(key)?.takeIf { !it.isJsonNull }?.asInt ?: 0

    private fun JsonObject.longOrZero(key: String): Long =
        get(key)?.takeIf { !it.isJsonNull }?.asLong ?: 0L
}
