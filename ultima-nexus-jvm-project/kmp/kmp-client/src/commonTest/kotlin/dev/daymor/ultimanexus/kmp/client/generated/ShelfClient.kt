package dev.daymor.ultimanexus.kmp.client.generated

import dev.daymor.ultimanexus.kmp.client.KmpAggregateProjection
import dev.daymor.ultimanexus.kmp.client.KmpAggregateQuery
import dev.daymor.ultimanexus.kmp.client.KmpAggregateRow
import dev.daymor.ultimanexus.kmp.client.KmpByteStream
import dev.daymor.ultimanexus.kmp.client.KmpChildEditor
import dev.daymor.ultimanexus.kmp.client.KmpChildRow
import dev.daymor.ultimanexus.kmp.client.KmpClientRequest
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import dev.daymor.ultimanexus.kmp.client.KmpHttpMethod
import dev.daymor.ultimanexus.kmp.client.KmpResolvedRequest
import dev.daymor.ultimanexus.kmp.client.KmpStoredFile
import dev.daymor.ultimanexus.kmp.client.encodedBody
import dev.daymor.ultimanexus.kmp.client.idempotencyKeyHeaders
import dev.daymor.ultimanexus.kmp.client.sendForAggregate
import dev.daymor.ultimanexus.kmp.client.sendForList
import dev.daymor.ultimanexus.kmp.client.sendForObject

/**
 * Generated multiplatform client for `Shelf`.
 *
 * Do not edit; regenerated on every build.
 */
public class ShelfClient(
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
        public const val SERVICE: String = "shelves"
    }

    public suspend fun findById(
        id: String,
    ): ShelfEntity? {
        val request = KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/shelves/{id}",
            pathVariables = mapOf("id" to id),
        )
        return transport.sendForObject<ShelfEntity>(request)
    }

    public suspend fun existsById(
        id: String,
    ): Boolean? {
        val request = KmpClientRequest(
            method = KmpHttpMethod.HEAD,
            service = SERVICE,
            pathTemplate = "/shelves/{id}",
            pathVariables = mapOf("id" to id),
        )
        return transport.sendForObject<Boolean>(request)
    }

    public suspend fun findAll(
        or: Boolean? = null,
        page: Int? = null,
        size: Int? = null,
        sort: String? = null,
    ): List<ShelfEntity> {
        val request = KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/shelves",
            queryParameters = listOfNotNull(or?.let { "or" to it.toString() }) + listOfNotNull(page?.let { "page" to it.toString() }) + listOfNotNull(size?.let { "size" to it.toString() }) + listOfNotNull(sort?.let { "sort" to it }),
        )
        return transport.sendForList<ShelfEntity>(request)
    }

    public suspend fun count(
        or: Boolean? = null,
    ): Long? {
        val request = KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/shelves/count",
            queryParameters = listOfNotNull(or?.let { "or" to it.toString() }),
        )
        return transport.sendForObject<Long>(request)
    }

    public suspend fun save(
        body: ShelfEntity,
        idempotencyKey: String? = null,
    ): ShelfEntity? {
        val request = KmpClientRequest(
            method = KmpHttpMethod.POST,
            service = SERVICE,
            pathTemplate = "/shelves",
            headers = idempotencyKeyHeaders(idempotencyKey),
            body = encodedBody(body),
        )
        return transport.sendForObject<ShelfEntity>(request)
    }

    public suspend fun updateById(
        id: String,
        body: ShelfEntity,
        idempotencyKey: String? = null,
    ): ShelfEntity? {
        val request = KmpClientRequest(
            method = KmpHttpMethod.PUT,
            service = SERVICE,
            pathTemplate = "/shelves/{id}",
            pathVariables = mapOf("id" to id),
            headers = idempotencyKeyHeaders(idempotencyKey),
            body = encodedBody(body),
        )
        return transport.sendForObject<ShelfEntity>(request)
    }

    public suspend fun patchById(
        id: String,
        body: ShelfEntity,
        idempotencyKey: String? = null,
    ): ShelfEntity? {
        val request = KmpClientRequest(
            method = KmpHttpMethod.PATCH,
            service = SERVICE,
            pathTemplate = "/shelves/{id}",
            pathVariables = mapOf("id" to id),
            headers = idempotencyKeyHeaders(idempotencyKey),
            body = encodedBody(body),
        )
        return transport.sendForObject<ShelfEntity>(request)
    }

    public suspend fun deleteById(
        id: String,
        idempotencyKey: String? = null,
    ): Unit {
        val request = KmpClientRequest(
            method = KmpHttpMethod.DELETE,
            service = SERVICE,
            pathTemplate = "/shelves/{id}",
            pathVariables = mapOf("id" to id),
            headers = idempotencyKeyHeaders(idempotencyKey),
        )
        transport.send(request)
    }

    public suspend fun findBooks(
        id: String,
        page: Int? = null,
        size: Int? = null,
    ): List<dev.daymor.ultimanexus.kmp.client.KmpReference> {
        val request = KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/shelves/{id}/books",
            pathVariables = mapOf("id" to id),
            queryParameters = listOfNotNull(page?.let { "page" to it.toString() }) + listOfNotNull(size?.let { "size" to it.toString() }),
        )
        return transport.sendForList<dev.daymor.ultimanexus.kmp.client.KmpReference>(request)
    }

    /**
     * Computes the projections over the rows the filters match, one row per distinct group-by value.
     *
     * Network only: the server computes the answer when called and nothing is cached or queued,
     * so without a network the call throws a KmpClientException whose failure is OFFLINE.
     */
    public suspend fun aggregate(
        projections: List<KmpAggregateProjection<Nothing>>,
        or: Boolean? = null,
    ): List<KmpAggregateRow> {
        val query = KmpAggregateQuery(projections)
        val request = KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/shelves/aggregate",
            queryParameters = query.parameters + listOfNotNull(or?.let { "or" to it.toString() }),
        )
        return transport.sendForAggregate(request, query)
    }

    public suspend fun readBooksEditor(
        id: String,
    ): KmpChildEditor? {
        val request = KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/shelves/{id}/books-editor",
            pathVariables = mapOf("id" to id),
        )
        return transport.sendForObject<KmpChildEditor>(request)
    }

    public suspend fun replaceBooksEditor(
        id: String,
        rows: List<KmpChildRow>,
    ): KmpChildEditor? {
        val request = KmpClientRequest(
            method = KmpHttpMethod.PUT,
            service = SERVICE,
            pathTemplate = "/shelves/{id}/books-editor",
            pathVariables = mapOf("id" to id),
            body = encodedBody(rows),
        )
        return transport.sendForObject<KmpChildEditor>(request)
    }
}
