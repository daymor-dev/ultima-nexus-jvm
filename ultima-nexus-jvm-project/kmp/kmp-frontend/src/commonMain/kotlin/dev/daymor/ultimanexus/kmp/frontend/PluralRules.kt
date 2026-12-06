/*
 * Copyright (C) 2026 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.kmp.frontend

/**
 * Which plural form of a message a count takes, by the Unicode CLDR cardinal rules.
 *
 * Counts are whole numbers, which is what a screen counts (tracks, results, plays). For those the rules of the
 * languages below are exact; a language that is not listed answers `other` for every count, which is never wrong, only
 * less specific, and the translation generator refuses a bundle that ships a plural message in a language whose rules
 * are missing here.
 *
 * *Checked (November 2026):* the CLDR language plural rules chart
 * (unicode.org/cldr/charts/latest/supplemental/language_plural_rules.html). Of the categories, `many` of French,
 * Portuguese, Spanish and Italian applies only to whole millions, so it is optional in a bundle; the generator requires
 * the others a language needs for counts below a million ([required]).
 *
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public object PluralRules {

    /** The category of exactly one thing, in the languages that single it out. */
    public const val ONE: String = "one"

    /** The category every language has. */
    public const val OTHER: String = "other"

    /** The category of zero, in Arabic. */
    public const val ZERO: String = "zero"

    /** The category of two, in Arabic. */
    public const val TWO: String = "two"

    /** A small count, in the Slavic languages and Arabic. */
    public const val FEW: String = "few"

    /** A large count, in the Slavic languages and Arabic; a whole million in the Romance languages. */
    public const val MANY: String = "many"

    /** Every category name, as a bundle key suffix. */
    public val categories: List<String> = listOf(ZERO, ONE, TWO, FEW, MANY, OTHER)

    private const val MILLION = 1_000_000L
    private const val TEN = 10L
    private const val HUNDRED = 100L

    private val otherOnly = setOf("ja", "zh", "ko", "vi", "th", "id", "ms")
    private val oneOther = setOf("en", "de", "nl", "sv", "nb", "da", "fi", "hu", "tr", "el", "bg", "ca", "eu")
    private val zeroOrOneIsOne = setOf("fr", "pt")
    private val oneIsOneMillionIsMany = setOf("es", "it")
    private val eastSlavic = setOf("ru", "uk")
    private val westSlavic = setOf("cs", "sk")

    /**
     * Whether the rules of a language are known.
     *
     * @param tag a BCP 47 tag; only its primary subtag counts.
     * @return `true` when [categoryOf] applies a rule rather than answering `other`.
     */
    public fun knows(tag: String): Boolean = required(tag) != null

    /**
     * The categories a language's bundle must provide for a plural message, so that every count below a million finds
     * its form.
     *
     * @param tag a BCP 47 tag; only its primary subtag counts.
     * @return the categories, or `null` when the language's rules are unknown.
     */
    public fun required(tag: String): Set<String>? =
        when (val language = primary(tag)) {
            in otherOnly -> setOf(OTHER)
            in oneOther,
            in zeroOrOneIsOne,
            in oneIsOneMillionIsMany -> setOf(ONE, OTHER)
            in eastSlavic -> setOf(ONE, FEW, MANY, OTHER)
            in westSlavic -> setOf(ONE, FEW, OTHER)
            "pl" -> setOf(ONE, FEW, MANY, OTHER)
            "ar" -> setOf(ZERO, ONE, TWO, FEW, MANY, OTHER)
            else -> null
        }

    /**
     * The form a count takes.
     *
     * @param tag a BCP 47 tag; only its primary subtag counts.
     * @param count the number of things; the sign is ignored.
     * @return one of [categories].
     */
    public fun categoryOf(tag: String, count: Long): String {
        val n = if (count < 0) -count else count
        val language = primary(tag)
        val lastDigit = n % TEN
        val lastTwo = n % HUNDRED

        return when (language) {
            in oneOther -> if (n == 1L) ONE else OTHER
            in zeroOrOneIsOne -> if (n <= 1L) ONE else millions(n)
            in oneIsOneMillionIsMany -> if (n == 1L) ONE else millions(n)
            in eastSlavic ->
                when {
                    lastDigit == 1L && lastTwo != ELEVEN -> ONE
                    lastDigit in 2L..4L && lastTwo !in 12L..14L -> FEW
                    else -> MANY
                }
            in westSlavic ->
                when (n) {
                    1L -> ONE
                    in 2L..4L -> FEW
                    else -> OTHER
                }
            "pl" ->
                when {
                    n == 1L -> ONE
                    lastDigit in 2L..4L && lastTwo !in 12L..14L -> FEW
                    else -> MANY
                }
            "ar" ->
                when {
                    n == 0L -> ZERO
                    n == 1L -> ONE
                    n == 2L -> TWO
                    lastTwo in 3L..10L -> FEW
                    lastTwo in 11L..99L -> MANY
                    else -> OTHER
                }
            else -> OTHER
        }
    }

    private fun millions(n: Long): String = if (n != 0L && n % MILLION == 0L) MANY else OTHER

    private fun primary(tag: String): String = tag.substringBefore('-').substringBefore('_').lowercase()

    private const val ELEVEN = 11L
}
