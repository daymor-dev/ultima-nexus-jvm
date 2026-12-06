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

package dev.daymor.ultimanexus.kmp.client

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/** The functions the server's aggregate endpoint computes. */
public enum class KmpAggregateFunction(public val wireName: String) {

    /** The number of rows, or of the rows whose field is set when a field is named. */
    COUNT("count"),

    /** The sum of a numeric field. */
    SUM("sum"),

    /** The average of a numeric field. */
    AVG("avg"),

    /** The smallest value of a field. */
    MIN("min"),

    /** The largest value of a field. */
    MAX("max"),
}

/**
 * A field an entity lets an aggregate request total.
 *
 * Implemented by the `<Entity>AggregateField` enum the processor generates beside the client, so a request can only
 * name the fields the server's allowlist holds.
 */
public interface KmpAggregateField {

    /** The field's name as the server reads it. */
    public val wireName: String
}

/**
 * A field an entity lets an aggregate request group by.
 *
 * Implemented by the `<Entity>GroupField` enum the processor generates beside the client.
 */
public interface KmpGroupField {

    /** The field's name as the server reads it, and the key its value comes back under. */
    public val wireName: String
}

/**
 * One value an aggregate request asks the server to compute, and the handle its answer is read back with.
 *
 * The type parameter is the entity's field enum, so a projection built for one entity cannot be sent to another and a
 * field outside the server's allowlist cannot be named. A field-less [count] fits every entity.
 *
 * ```kotlin
 * val plays = KmpAggregateProjection.count()
 * val lastPlayed = KmpAggregateProjection.max(PlayEventAggregateField.PLAYED_AT, alias = "lastPlayed")
 * val rows = client.aggregate(listOf(plays, lastPlayed), groupBy = listOf(PlayEventGroupField.TRACK))
 * rows.first().long(plays)
 * ```
 *
 * @param F the entity's aggregate field enum.
 * @property function what the server computes.
 * @property field the field it is computed over, or `null` for the row count.
 * @property alias the key the answer comes back under instead of the derived one, or `null`.
 */
public data class KmpAggregateProjection<out F : KmpAggregateField>(
    val function: KmpAggregateFunction,
    val field: F?,
    val alias: String? = null,
) {

    init {
        require(field != null || function == KmpAggregateFunction.COUNT) {
            "${function.wireName}() needs a field; only count() counts rows without one."
        }
        require(alias == null || ALIAS.matches(alias)) {
            "The alias '$alias' must start with a letter or '_' and hold only letters, digits and '_'."
        }
    }

    /**
     * The projection as the `aggregate` query parameter carries it: `alias:field.function()`, alias and field optional.
     */
    public val wireValue: String
        get() {
            val named = alias?.let { "$it:" }.orEmpty()
            val over = fieldName()?.let { "$it." }.orEmpty()

            return named + over + function.wireName + "()"
        }

    /** The key the server answers this projection under: the alias, else `<field>_<function>`, else the function. */
    public val responseKey: String
        get() = alias ?: fieldName()?.let { it.replace('.', '_') + '_' + function.wireName } ?: function.wireName

    // A function rather than a getter: inside a property accessor `field` names the backing field, not this property.
    private fun fieldName(): String? = field?.wireName

    /** Builds the projections, one factory per function. */
    public companion object {

        private val ALIAS = Regex("[A-Za-z_][A-Za-z0-9_]*")

        /**
         * Counts the rows of each group.
         *
         * @param alias the key to answer under instead of `count`.
         * @return the projection, valid for every entity.
         */
        public fun count(alias: String? = null): KmpAggregateProjection<Nothing> =
            KmpAggregateProjection(KmpAggregateFunction.COUNT, null, alias)

        /**
         * Counts the rows of each group whose field is set.
         *
         * @param field the field that must be set.
         * @param alias the key to answer under instead of `<field>_count`.
         * @return the projection.
         */
        public fun <F : KmpAggregateField> count(field: F, alias: String? = null): KmpAggregateProjection<F> =
            KmpAggregateProjection(KmpAggregateFunction.COUNT, field, alias)

        /**
         * Sums a numeric field over each group.
         *
         * @param field the field to sum.
         * @param alias the key to answer under instead of `<field>_sum`.
         * @return the projection.
         */
        public fun <F : KmpAggregateField> sum(field: F, alias: String? = null): KmpAggregateProjection<F> =
            KmpAggregateProjection(KmpAggregateFunction.SUM, field, alias)

        /**
         * Averages a numeric field over each group.
         *
         * @param field the field to average.
         * @param alias the key to answer under instead of `<field>_avg`.
         * @return the projection.
         */
        public fun <F : KmpAggregateField> avg(field: F, alias: String? = null): KmpAggregateProjection<F> =
            KmpAggregateProjection(KmpAggregateFunction.AVG, field, alias)

        /**
         * Takes the smallest value of a field in each group.
         *
         * @param field the field to read.
         * @param alias the key to answer under instead of `<field>_min`.
         * @return the projection.
         */
        public fun <F : KmpAggregateField> min(field: F, alias: String? = null): KmpAggregateProjection<F> =
            KmpAggregateProjection(KmpAggregateFunction.MIN, field, alias)

        /**
         * Takes the largest value of a field in each group.
         *
         * @param field the field to read.
         * @param alias the key to answer under instead of `<field>_max`.
         * @return the projection.
         */
        public fun <F : KmpAggregateField> max(field: F, alias: String? = null): KmpAggregateProjection<F> =
            KmpAggregateProjection(KmpAggregateFunction.MAX, field, alias)
    }
}

/**
 * A checked aggregate request: what to compute and what to group by.
 *
 * Checked before anything is sent, so a request the server would refuse, or whose answer could not be read back, fails
 * on the device with the reason rather than as a round trip ending in 400.
 *
 * @param projections what to compute; at least one, because the server refuses a request without one.
 * @param groupBy the fields to group by, in order; empty for one row over every matching row.
 * @throws IllegalArgumentException when no projection is given, or when two columns of the answer would share a key.
 */
public class KmpAggregateQuery(
    projections: List<KmpAggregateProjection<*>>,
    groupBy: List<KmpGroupField> = emptyList(),
) {

    /** What to compute, in the order the request names it. */
    public val projections: List<KmpAggregateProjection<*>> = projections.toList()

    /** The fields to group by, in order. */
    public val groupBy: List<KmpGroupField> = groupBy.toList()

    /** The keys every row of the answer is read by: the group-by fields, then the projections. */
    public val keys: Set<String>

    init {
        require(this.projections.isNotEmpty()) { "An aggregate request needs at least one projection." }
        val columns = this.groupBy.map { it.wireName } + this.projections.map { it.responseKey }
        val shared = columns.groupingBy { it }.eachCount().filterValues { it > 1 }.keys

        require(shared.isEmpty()) {
            "Two columns of the aggregate answer would share the key $shared; give one of them an alias."
        }
        keys = columns.toSet()
    }

    /** The request as query parameters: `aggregate` once per projection, `groupBy` once per field. */
    public val parameters: List<Pair<String, String>>
        get() = projections.map { AGGREGATE to it.wireValue } + groupBy.map { GROUP_BY to it.wireName }

    private companion object {

        private const val AGGREGATE = "aggregate"

        private const val GROUP_BY = "groupBy"
    }
}

/**
 * One row of an aggregate answer, read by the projections and group-by fields of the request that produced it.
 *
 * The server answers each row as an object keyed by those names; a value the server left null, or omitted because it
 * writes no nulls, reads as `null`. Asking for a key the request did not name is a mistake in the calling code, so it
 * throws instead of reading as `null`.
 *
 * @property values the row as the server answered it.
 * @property keys the keys the request asked for.
 */
public data class KmpAggregateRow(val values: JsonObject, val keys: Set<String>) {

    /**
     * Reads a projection as a whole number: a count, or the sum, minimum or maximum of a whole-number field.
     *
     * @param projection a projection of the request.
     * @return the value, or `null` when the server computed none (a sum over no set values).
     * @throws KmpClientException when the server answered something that is not a whole number.
     */
    public fun long(projection: KmpAggregateProjection<*>): Long? =
        primitive(projection.responseKey)?.let { wholeNumber(projection.responseKey, it) }

    /**
     * Reads a projection as a number: an average, or any numeric result.
     *
     * @param projection a projection of the request.
     * @return the value, or `null` when the server computed none.
     * @throws KmpClientException when the server answered something that is not a number.
     */
    public fun double(projection: KmpAggregateProjection<*>): Double? =
        primitive(projection.responseKey)?.let { number(projection.responseKey, it) }

    /**
     * Reads a projection as text: the minimum or maximum of a text, date or time field, as it travels on the wire.
     *
     * @param projection a projection of the request.
     * @return the value, or `null` when the server computed none.
     */
    public fun text(projection: KmpAggregateProjection<*>): String? = primitive(projection.responseKey)?.content

    /**
     * Reads the value a row is grouped under, as it travels on the wire.
     *
     * @param field a group-by field of the request.
     * @return the value, or `null` for the group of rows whose field is not set.
     */
    public fun group(field: KmpGroupField): String? = primitive(field.wireName)?.content

    private fun primitive(key: String): JsonPrimitive? {
        require(key in keys) { "The aggregate answer has no column '$key': the request did not ask for it." }

        return when (val value = values[key]) {
            null,
            JsonNull -> null
            is JsonPrimitive -> value
            else -> throw KmpClientException("The aggregate column '$key' holds $value rather than one value.")
        }
    }

    private fun number(key: String, value: JsonPrimitive): Double =
        value.doubleOrNull ?: throw KmpClientException("The aggregate column '$key' is not a number: $value")

    private fun wholeNumber(key: String, value: JsonPrimitive): Long =
        value.longOrNull
            ?: value.doubleOrNull?.takeIf { it % 1.0 == 0.0 && it in WHOLE_RANGE }?.toLong()
            ?: throw KmpClientException("The aggregate column '$key' is not a whole number: $value")

    private companion object {

        // A database may answer a whole-number sum as a decimal (12.0); within this range it converts exactly enough.
        private val WHOLE_RANGE = Long.MIN_VALUE.toDouble()..Long.MAX_VALUE.toDouble()
    }
}

/**
 * Sends an aggregate request and reads its rows.
 *
 * The answer is computed by the server over its own rows when the call is made: it is never cached on the device nor
 * queued for later, so without a network the call fails with a [KmpClientException] whose failure is
 * [KmpFailureKind.OFFLINE], and the caller decides whether to show nothing, a previous answer it kept, or a retry.
 *
 * @param request the request, whose query parameters already carry [KmpAggregateQuery.parameters].
 * @param query the checked request the rows are read by.
 * @return the rows, in the order the server answered them; empty when no row matched.
 * @throws KmpClientException when the server refuses the request or cannot be reached.
 */
public suspend fun KmpClientTransport.sendForAggregate(
    request: KmpClientRequest,
    query: KmpAggregateQuery,
): List<KmpAggregateRow> =
    sendForObject(request, ListSerializer(JsonObject.serializer())).orEmpty().map { KmpAggregateRow(it, query.keys) }
