package com.smartclass.ai.data.service.ai

/**
 * Lightweight language detector for Uzbek / Russian / English.
 * No external library needed — works with simple heuristics.
 *
 * Usage:
 *   val lang = LanguageDetector.detect(userMessage)
 *   val instruction = lang.replyInstruction   // inject into AI system prompt
 */
object LanguageDetector {

    // Any Cyrillic character
    private val cyrillicRe = Regex("[\\u0400-\\u04FF]")

    // Common Uzbek words (Latin script, modern standard)
    private val uzbekLatinKeywords = setOf(
        "men", "sen", "u", "bu", "va", "bilan", "uchun", "kerak",
        "nima", "qanday", "qayerda", "ha", "yo'q", "yaxshi", "rahmat",
        "bo'l", "ham", "emas", "lekin", "chunki", "agar", "hozir",
        "xayr", "salom", "assalomu", "alaykum", "o'zbek"
    )

    // Common Russian words (Cyrillic — only checked when Cyrillic found)
    private val russianKeywords = setOf(
        "я", "ты", "он", "она", "мы", "вы", "они", "это", "что",
        "как", "где", "когда", "нет", "да", "хорошо", "спасибо",
        "привет", "пожалуйста", "можно", "нужно", "только", "уже"
    )

    // Common Uzbek Cyrillic words (Soviet-era or mixed usage)
    private val uzbekCyrillicKeywords = setOf(
        "мен", "сен", "у", "бу", "ва", "билан", "учун", "керак",
        "нима", "қандай", "қаерда", "ха", "йўқ", "яхши", "раҳмат"
    )

    fun detect(text: String): Language {
        if (text.isBlank()) return Language.ENGLISH

        val lower = text.lowercase()
        val words = lower.split(Regex("\\s+")).filter { it.length > 1 }

        val hasCyrillic = cyrillicRe.containsMatchIn(text)

        return if (hasCyrillic) {
            // Distinguish Russian vs Uzbek Cyrillic
            val uzScore = words.count { it in uzbekCyrillicKeywords }
            val ruScore = words.count { it in russianKeywords }
            // Uzbek-specific characters: қ ғ ҳ ў ъ
            val hasUzSpecific = text.contains(Regex("[қғҳўЎҚҒҲ]"))
            when {
                hasUzSpecific || uzScore > ruScore -> Language.UZBEK_CYRILLIC
                else -> Language.RUSSIAN
            }
        } else {
            // No Cyrillic — check for Uzbek Latin vs English
            val uzScore = words.count { it in uzbekLatinKeywords }
            // Uzbek-specific apostrophe characters (oʻ, gʻ)
            val hasUzApostrophe = text.contains(Regex("[ʻʼoOgG][ʻʼ']|oʻ|gʻ|Oʻ|Gʻ"))
            when {
                uzScore >= 2 || hasUzApostrophe -> Language.UZBEK_LATIN
                else -> Language.ENGLISH
            }
        }
    }
}

enum class Language(
    /** Instruction to prepend to the AI system prompt so it replies in the right language. */
    val replyInstruction: String
) {
    ENGLISH(""),   // no instruction needed — models default to English
    RUSSIAN("Отвечай на русском языке. Пиши понятно и кратко."),
    UZBEK_LATIN("Iltimos, o'zbek tilida (lotin yozuvida) javob ber. Qisqa va tushunarli yoz."),
    UZBEK_CYRILLIC("Илтимос, ўзбек тилида (кирилл ёзувида) жавоб бер.")
}
