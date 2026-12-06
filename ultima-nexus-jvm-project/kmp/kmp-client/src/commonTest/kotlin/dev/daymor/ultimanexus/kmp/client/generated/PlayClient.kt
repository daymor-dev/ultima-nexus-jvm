package dev.daymor.ultimanexus.kmp.client.generated

import dev.daymor.ultimanexus.kmp.client.KmpAggregateProjection
import dev.daymor.ultimanexus.kmp.client.KmpAggregateQuery
import dev.daymor.ultimanexus.kmp.client.KmpAggregateRow
import dev.daymor.ultimanexus.kmp.client.KmpByteStream
import dev.daymor.ultimanexus.kmp.client.KmpClientRequest
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import dev.daymor.ultimanexus.kmp.client.KmpHttpMethod
import dev.daymor.ultimanexus.kmp.client.KmpResolvedRequest
import dev.daymor.ultimanexus.kmp.client.KmpStoredFile
import dev.daymor.ultimanexus.kmp.client.encodedBody
import dev.daymor.ultimanexus.kmp.client.sendForAggregate
import dev.daymor.ultimanexus.kmp.client.sendForList
import dev.daymor.ultimanexus.kmp.client.sendForObject

/**
 * Generated multiplatform client for `Play`.
 *
 * Do not edit; regenerated on every build.
 */
public class PlayClient(
    private val transport: KmpClientTransport,
) {

    public companion object {

        /**
         * The logical service this client sends through.
         *
         * Register a base URL under this name when
         * constructing the transport; naming it here is
         * what stops the two sides drifting apart.
         */
        public const val SERVICE: String = "plays"
    }

    public suspend fun findAll(
        trackEq: String? = null,
        or: Boolean? = null,
        page: Int? = null,
        size: Int? = null,
        sort: String? = null,
    ): List<PlayEntity> {
        val request = KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/plays",
            queryParameters = listOfNotNull(trackEq?.let { "trackEq" to it }) + listOfNotNull(or?.let { "or" to it.toString() }) + listOfNotNull(page?.let { "page" to it.toString() }) + listOfNotNull(size?.let { "size" to it.toString() }) + listOfNotNull(sort?.let { "sort" to it }),
        )
        return transport.sendForList<PlayEntity>(request)
    }

    /**
     * Computes the projections over the rows the filters match, one row per distinct group-by value.
     *
     * Network only: the server computes the answer when called and nothing is cached or queued,
     * so without a network the call throws a KmpClientException whose failure is OFFLINE.
     */
    public suspend fun aggregate(
        projections: List<KmpAggregateProjection<PlayAggregateField>>,
        groupBy: List<PlayGroupField> = emptyList(),
        trackEq: String? = null,
        or: Boolean? = null,
    ): List<KmpAggregateRow> {
        val query = KmpAggregateQuery(projections, groupBy)
        val request = KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/plays/aggregate",
            queryParameters = query.parameters + listOfNotNull(trackEq?.let { "trackEq" to it }) + listOfNotNull(or?.let { "or" to it.toString() }),
        )
        return transport.sendForAggregate(request, query)
    }
}
