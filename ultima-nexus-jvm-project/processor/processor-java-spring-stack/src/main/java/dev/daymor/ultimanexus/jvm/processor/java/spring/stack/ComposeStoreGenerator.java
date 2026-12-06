/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Emits an entity's offline repository — the local-first half of the
 * generated multiplatform frontend.
 *
 * <p>
 * The repository is what turns generated screens that call an API into an
 * application usable with no connection. Reads are served from the local
 * store, so a screen renders immediately and keeps rendering when the network
 * is gone. Writes are accepted into the store and queued, so an edit is never
 * refused for being offline, and reaching the server becomes a background
 * cycle reported separately from loading.
 * </p>
 *
 * <p>
 * Only the two calls that touch the network are generated per entity — how to
 * push one queued change, and how to pull the current rows. Everything else is
 * the framework's sync engine, which is generic over the row type: an ordering
 * or retry rule fixed there is fixed for every entity at once, rather than
 * copied into each generated file where the copies drift.
 * </p>
 *
 * <p>
 * The generated source names the framework's store contract and never a
 * database engine, which is what lets it compile on every target the frontend
 * reaches. Which engine backs the store is a wiring decision made where the
 * repository is constructed.
 * </p>
 *
 * {@snippet :
 * ComposeStoreGenerator generator = new ComposeStoreGenerator(metadata);
 *
 * output.write(generator.packageName(), generator.fileName(), generator.generate());
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStateGenerator
 * @since  0.9.0
 */
public final class ComposeStoreGenerator {

    /** Suffix of the generated offline-repository class. */
    public static final String REPOSITORY_SUFFIX = "OfflineRepository";

    /** The multiplatform store runtime package. */
    private static final String STORE_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.kmp.store";

    /** The multiplatform client runtime package. */
    private static final String CLIENT_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.kmp.client";

    /** The file header: package declaration and the runtime imports the repository uses. */
    private static final String HEADER_TEMPLATE = """
                                                  package {package}

                                                  import kotlinx.coroutines.flow.Flow
                                                  import kotlinx.coroutines.flow.StateFlow
                                                  import kotlinx.coroutines.flow.combine
                                                  import kotlinx.coroutines.flow.map
                                                  import kotlinx.serialization.json.JsonObject
                                                  import kotlinx.serialization.json.JsonPrimitive
                                                  import kotlinx.serialization.json.decodeFromJsonElement
                                                  import kotlinx.serialization.json.encodeToJsonElement
                                                  import kotlinx.serialization.json.jsonObject
                                                  import {clientRuntime}.KmpClientException
                                                  import {clientRuntime}.KmpJson
                                                  import {store}.DEFAULT_SYNC_MAX_ATTEMPTS
                                                  import {store}.EntityStore
                                                  import {store}.InMemoryEntityStore
                                                  import {store}.InMemoryLocalIdMap
                                                  import {store}.InMemoryPendingWriteQueue
                                                  import {store}.LocalIdMap
                                                  import {store}.PendingOverlay
                                                  import {store}.PendingWrite
                                                  import {store}.PendingWriteKind
                                                  import {store}.PendingWriteQueue
                                                  import {store}.ProgressivePull
                                                  import {store}.SyncConflict
                                                  import {store}.SyncEngine
                                                  import {store}.SyncInterruption
                                                  import {store}.SyncProgress
                                                  import {store}.SyncRejection
                                                  import {store}.SyncState
                                                  import {store}.newLocalId
                                                  import {store}.resolveId
                                                  import {store}.rewrite
                                                  import {store}.targetOf
                                                  {extraImports}
                                                  """;

    /** The offline repository wrapping the store, the queue and the sync engine. */
    private static final String REPOSITORY_TEMPLATE
        = """
          /**
           * Offline-capable repository for `{entity}`.
           *
           * Do not edit; regenerated on every build.
           */
          public class {entity}{suffix}(
              private val client: {client},
              private val store: EntityStore<{model}> = InMemoryEntityStore { it.id.orEmpty() },
              private val queue: PendingWriteQueue = InMemoryPendingWriteQueue(),
              private val progressive: Boolean = false,
              private val ids: LocalIdMap = InMemoryLocalIdMap(),
              private val versionOf: ({model}) -> String? = { {versionRead} },
              private val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,
          {linkParameters}{batchParameter}) {

              private val engine = SyncEngine(
                  store = store,
                  queue = queue,
                  push = ::push,
                  pull = ::pull,
                  progressive = if (progressive) ProgressivePull({ it.id.orEmpty() }, ::pullPages) else null,
                  versionOf = versionOf,
                  maxAttempts = maxAttempts,
          {linkEngineArguments}{batchEngineArguments}    )

              private val overlay = PendingOverlay<{model}>({ it.id.orEmpty() }, ::optimistic)

              /**
               * How many rows a progressive pull has stored so far; stays idle unless the repository was built with
               * `progressive = true`.
               */
              public val progress: StateFlow<SyncProgress> = engine.progress

              /**
               * The changes the server refused because the row was changed elsewhere first. The server's version won
               * and is in the store; each conflict carries what the user wrote so it can be offered again with
               * `reapply`, or given up with `dismissConflict`.
               */
              public val conflicts: StateFlow<List<SyncConflict<{model}>>> = engine.conflicts

              // What the user sees is the store with the queue laid over it: a row created offline is a row at
              // once, an edit shows over the stored row, and a deleted row stays hidden until the server agrees.
              // Nothing is written to the store for a change the server may still refuse, so a change that leaves
              // the queue, sent or discarded, leaves the view in the same emission, and the server's row replaces
              // the local one.
              public fun observeAll(): Flow<List<{model}>> =
                  combine(store.observeAll(), queue.observePending()) { rows, pending ->
                      overlay.overlay(rows, pending, resolvedIds())
                  }

              public fun observeById(id: String): Flow<{model}?> =
                  combine(store.observeById(id), queue.observePending()) { row, pending ->
                      overlay.overlayOne(id, row, pending, resolvedIds())
                  }

              public fun observePendingCount(): Flow<Int> = queue.observePendingCount()

              // The identities of the rows with a create or an edit that has not reached the server yet, so a
              // screen can mark them; and, of those, the ones the server refused until the retry ceiling.
              public fun observeUnsyncedIds(): Flow<Set<String>> =
                  queue.observePending().map { pending -> pending.filter { it.isRowWrite() }.map { it.id }.toSet() }

              public fun observeRefusedIds(): Flow<Set<String>> =
                  queue.observePending().map { pending ->
                      pending.filter { it.isRowWrite() && it.attempts >= maxAttempts }.map { it.id }.toSet()
                  }

              public suspend fun findAll(): List<{model}> =
                  overlay.overlay(store.findAll(), queue.pending(), resolvedIds())

              public suspend fun findById(id: String): {model}? =
                  overlay.overlayOne(id, store.findById(id), queue.pending(), resolvedIds())

              // Queued, not applied locally. The request and the stored row are different types —
              // the server owns fields the request cannot carry, an assigned id among them — so
              // writing the request into the store would invent a row that does not exist yet.
              // The change is durable the moment it is queued, and the next pull brings back the
              // row the server actually made.
              //
              // The identity the create is queued under is returned, so a later write can name the
              // row before the server has seen it: the id map turns it into the server's identity
              // when that later write is pushed.
              public suspend fun save(value: {request}, id: String = newLocalId()): String {
                  ids.expect(id)
                  queue.enqueue(
                      PendingWrite(
                          entity = "{entity}",
                          id = id,
                          kind = PendingWriteKind.SAVE,
                          body = KmpJson.encodeToString(value),
                      ),
                  )
                  return id
              }

              // The server's identity for a row created here, or the given one when it needs no
              // translation; a screen holding the identity save returned asks this after a sync.
              public suspend fun resolveId(id: String): String = ids.resolveId(id)

              // Keep mine: queue the refused change again over the server's newer version.
              public suspend fun reapply(conflict: SyncConflict<{model}>) {
                  engine.reapply(conflict)
              }

              // Keep theirs: forget the refused change; the server's row stays.
              public fun dismissConflict(conflict: SyncConflict<{model}>) {
                  engine.dismissConflict(conflict)
              }
          {rejectionMembers}{updateFunction}{deleteFunction}{linkFunctions}{linkReads}
              public suspend fun sync(): SyncState = engine.sync()

              // Both halves, because either alone leaves the device holding someone's data: dropping
              // only the rows still leaks their queued edits, and dropping only the queue would push
              // them under whoever signs in next. Sign-out and account-switch are the callers.
              public suspend fun forgetLocalData() {
                  queue.clear()
                  store.clear()
                  ids.clear()
          {linkForget}        engine.clearConflicts()
              }

              // Resolving a change the server kept refusing is the user's decision, so both outcomes
              // are exposed rather than decided here: discarding gives that work up, retrying is for
              // a refusal whose cause has since been fixed.
              public suspend fun discardStuck() {
                  engine.discardStuck()
              }

              public suspend fun retryStuck() {
                  engine.retryStuck()
              }

              private fun PendingWrite.isRowWrite(): Boolean =
                  kind == PendingWriteKind.SAVE || kind == PendingWriteKind.UPDATE

              private suspend fun resolvedIds(): Set<String> = ids.entries().filterValues { it != null }.keys

              // The queued body is the request and the store holds the response, so the change is laid over
              // the row through JSON: every field the request carries lands on the field of the same name, with
              // nothing mapped by hand per entity. A field left at its default is not in the body and keeps the
              // row's value. A response that requires a field the request does not carry cannot be built, and
              // the change then has no row form: it stays queued and invisible until the server answers.
              private fun optimistic(write: PendingWrite, current: {model}?): {model}? {
                  try {
                      val patch = KmpJson.parseToJsonElement(write.body.orEmpty()).jsonObject
                      val base = current?.let { KmpJson.encodeToJsonElement(it).jsonObject } ?: JsonObject(emptyMap())
                      val merged = JsonObject(base + patch + ("id" to JsonPrimitive(write.id)))
                      return KmpJson.decodeFromJsonElement<{model}>(merged)
                  } catch (unreadable: IllegalArgumentException) {
                      return null
                  }
              }

              // Adapting the transport failure keeps the message the server sent — the part a screen
              // can show — while the cause keeps the stack trace for a log.
              private suspend fun push(write: PendingWrite) {
                  try {
                      when (write.kind) {
          {pushBranches}            }
                  } catch (failure: KmpClientException) {
                      throw SyncInterruption(failure.message, failure)
                  }
              }

              // Rewritten first: a body may name a row created on this device, whose local identity the
              // server has never heard of. The rewrite swaps in the identity the server gave it, or
              // defers the write while that create is still waiting in a queue.
              private suspend fun decodeBody(write: PendingWrite): {request} =
                  KmpJson.decodeFromString(ids.rewrite(write.body.orEmpty())){linkPush}{batchPush}{linkPull}

              // A server answers one page at a time, so a single call stores only the first page of a
              // longer list and the rest silently never reaches the device. Every page is read: the
              // all-at-once pull collects them before returning, because the engine replaces the store
              // with the result and a pull that stopped half way must fail instead of replacing the rows
              // with a partial list. The progressive pull hands each page over as it arrives instead.
              //
              // The end is an empty page or a page with nothing new, never a short page: a server may
              // cap the size it was asked for, which makes every page look short. A page with nothing
              // new is a server that ignores paging and repeats its first answer.
              //
              // A row the server returned with no id has nothing to be keyed, updated, or deleted
              // by, so it is not a storable row; keying it by an empty string would collapse every
              // such row onto one entry that silently overwrites the others.
              private suspend fun pullPages(emit: suspend (List<{model}>) -> Unit) {
                  val seen = HashSet<String>()
                  var page = FIRST_PAGE
                  try {
                      while (page <= MAX_PAGES) {
                          val received = client.findAll(page = page, size = PAGE_SIZE)
                          val fresh = received.filter { row -> row.id?.let { id -> seen.add(id) } == true }
                          if (fresh.isEmpty()) {
                              return
                          }
                          emit(fresh)
                          page++
                      }
                  } catch (failure: KmpClientException) {
                      throw SyncInterruption(failure.message, failure)
                  }
                  throw SyncInterruption("The server kept returning new rows past " + MAX_PAGES + " pages")
              }

              private suspend fun pull(): List<{model}> {
                  val rows = ArrayList<{model}>()
                  pullPages { page -> rows.addAll(page) }
                  return rows
              }

              private companion object {
                  const val FIRST_PAGE = 1
                  const val PAGE_SIZE = 500
                  const val MAX_PAGES = 1000
              }
          }
          """;

    /** The update function, emitted only when the entity exposes an update operation. */
    private static final String UPDATE_TEMPLATE
        = """

              // Queued rather than applied for the same reason a create is: the request cannot say
              // what the whole row will become, and the next pull brings back what the server made
              // of it.
              //
              // The change records the version the row had when it was edited, so the push can ask the
              // server to refuse it if someone else saved the row first. An edit of a row created on
              // this device is addressed by the identity the server gave it once there is one.
              public suspend fun update(value: {request}, id: String, baseVersion: String? = null) {
                  val target = ids.resolveId(id)
                  queue.enqueue(
                      PendingWrite(
                          entity = "{entity}",
                          id = target,
                          kind = PendingWriteKind.UPDATE,
                          body = KmpJson.encodeToString(value),
                          baseVersion = baseVersion ?: store.findById(target)?.let(versionOf),
                      ),
                  )
              }
          """;

    /** The delete function, emitted only when the entity exposes a delete operation. */
    private static final String DELETE_TEMPLATE
        = """

              // A delete is applied locally at once, because unlike a create it needs nothing from
              // the server to be shown: the row is already there, and hiding it immediately is what
              // the user asked for.
              public suspend fun delete(id: String, baseVersion: String? = null) {
                  val target = ids.resolveId(id)
                  val version = baseVersion ?: store.findById(target)?.let(versionOf)
                  store.removeById(target)
                  queue.enqueue(
                      PendingWrite(
                          entity = "{entity}",
                          id = target,
                          kind = PendingWriteKind.DELETE,
                          baseVersion = version,
                      ),
                  )
              }
          """;

    /** The file header of the queue-only repository. */
    private static final String QUEUE_HEADER_TEMPLATE = """
                                                        package {package}

                                                        import kotlinx.coroutines.flow.Flow
                                                        import kotlinx.coroutines.flow.StateFlow
                                                        import {clientRuntime}.KmpClientException
                                                        import {clientRuntime}.KmpJson
                                                        import {store}.DEFAULT_SYNC_MAX_ATTEMPTS
                                                        import {store}.DiscardingEntityStore
                                                        import {store}.InMemoryLocalIdMap
                                                        import {store}.InMemoryPendingWriteQueue
                                                        import {store}.LocalIdMap
                                                        import {store}.PendingWrite
                                                        import {store}.PendingWriteKind
                                                        import {store}.PendingWriteQueue
                                                        import {store}.SyncEngine
                                                        import {store}.SyncInterruption
                                                        import {store}.SyncRejection
                                                        import {store}.SyncState
                                                        import {store}.newLocalId
                                                        import {store}.resolveId
                                                        import {store}.rewrite
                                                        {extraImports}
                                                        """;

    /** The write-only repository: the durable queue and the push, with no pull and no local store. */
    private static final String QUEUE_ONLY_TEMPLATE
        = """
          /**
           * Queue-only offline repository for `{entity}`.
           *
           * The entity is written and never read back: a create is queued, durable the moment it is accepted, and
           * sent when a connection allows. Nothing is pulled and no row is kept on the device.
           *
           * Do not edit; regenerated on every build.
           */
          public class {entity}{suffix}(
              private val client: {client},
              private val queue: PendingWriteQueue = InMemoryPendingWriteQueue(),
              private val ids: LocalIdMap = InMemoryLocalIdMap(),
              private val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,
          {batchParameter}) {

              // The engine is the same one the full repository runs, with nothing to read and nowhere to
              // keep it, so the push, the retry ceiling and the deferral of a dependent create behave alike.
              private val engine = SyncEngine<Unit>(
                  store = DiscardingEntityStore(),
                  queue = queue,
                  push = ::push,
                  pull = { emptyList() },
                  maxAttempts = maxAttempts,
          {batchEngineArguments}    )

              public fun observePendingCount(): Flow<Int> = queue.observePendingCount()
          {rejectionMembers}
              // The change is durable the moment it is queued. The identity it is queued under is returned,
              // so a later write can name the row before the server has seen it.
              public suspend fun save(value: {request}, id: String = newLocalId()): String {
                  ids.expect(id)
                  queue.enqueue(
                      PendingWrite(
                          entity = "{entity}",
                          id = id,
                          kind = PendingWriteKind.SAVE,
                          body = KmpJson.encodeToString(value),
                      ),
                  )
                  return id
              }

              // The server's identity for a row created here, or the given one when it needs no
              // translation; a screen holding the identity save returned asks this after a sync.
              public suspend fun resolveId(id: String): String = ids.resolveId(id)

              public suspend fun sync(): SyncState = engine.sync()

              // Dropping the queue is dropping the data: a queued row is the only copy until it is sent.
              // Sign-out and account-switch are the callers.
              public suspend fun forgetLocalData() {
                  queue.clear()
                  ids.clear()
                  engine.clearConflicts()
              }

              // Resolving a change the server kept refusing is the user's decision, so both outcomes
              // are exposed rather than decided here: discarding gives that work up, retrying is for
              // a refusal whose cause has since been fixed.
              public suspend fun discardStuck() {
                  engine.discardStuck()
              }

              public suspend fun retryStuck() {
                  engine.retryStuck()
              }

              // Adapting the transport failure keeps the message the server sent — the part a screen
              // can show — while the cause keeps the stack trace for a log.
              private suspend fun push(write: PendingWrite) {
                  try {
                      when (write.kind) {
          {pushBranches}            }
                  } catch (failure: KmpClientException) {
                      throw SyncInterruption(failure.message, failure)
                  }
              }

              // Rewritten first: a body may name a row created on this device, whose local identity the
              // server has never heard of. The rewrite swaps in the identity the server gave it, or
              // defers the write while that create is still waiting in a queue.
              private suspend fun decodeBody(write: PendingWrite): {request} =
                  KmpJson.decodeFromString(ids.rewrite(write.body.orEmpty())){batchPush}
          }
          """;

    /** The members exposing the changes the server will never accept, shared by both repository variants. */
    private static final String REJECTION_MEMBERS
        = """

              // A change the server will never accept as it stands (its idempotency key was already used for
              // another body) is dropped from the queue and reported here instead of retried; the user's work is
              // in the rejection, to queue again under a new key or to give up.
              public val rejections: StateFlow<List<SyncRejection>> = engine.rejections

              public suspend fun retryRejected(rejection: SyncRejection) {
                  engine.retryRejected(rejection)
              }

              public fun dismissRejection(rejection: SyncRejection) {
                  engine.dismissRejection(rejection)
              }
          """;

    /** The indentation of one branch inside the push dispatch. */
    private static final String BRANCH_INDENT = "                ";

    /** Which repository is generated. */
    public enum Mode {

        /** The repository with a local store, a pull and every write the entity exposes. */
        SYNCED,

        /** The write-only repository: the durable queue and the push. */
        QUEUE_ONLY
    }

    /** The entity the repository is generated for. */
    private final EntityMetadata metadata;

    /** Whether the client offers a bulk create, so runs of queued creates are sent in one request. */
    private final boolean bulkSave;

    /** Whether the repository only queues creates, with no pull and no local store. */
    private final boolean queueing;

    /**
     * Creates a generator for an entity's offline repository.
     *
     * @param metadata the entity the repository is generated for.
     */
    public ComposeStoreGenerator(final EntityMetadata metadata) {

        this(metadata, false, false);
    }

    private ComposeStoreGenerator(final EntityMetadata metadata, final boolean bulkSave, final boolean queueing) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.bulkSave = bulkSave;
        this.queueing = queueing;
    }

    /**
     * Creates a generator for one of the repository variants.
     *
     * <p>
     * A client offering a bulk create ({@link KmpBulkSave#offered}) makes the repository send runs of queued creates
     * through {@code saveAll}; the generated call would not compile against a client without it. The queue-only mode
     * generates the write-only repository of an append-only entity: the durable queue and the push, with no pull, no
     * local store, no update, delete or link.
     * </p>
     *
     * {@snippet :
     *
     * ComposeStoreGenerator generator
     *     = ComposeStoreGenerator.of(metadata, capabilities, ComposeStoreGenerator.Mode.QUEUE_ONLY);
     *
     * String source = generator.generate();
     * }
     *
     * @param  metadata     the entity the repository is generated for.
     * @param  capabilities what the entity's client offers.
     * @param  mode         which repository to generate.
     * @return              the generator.
     */
    public static ComposeStoreGenerator of(
        final EntityMetadata metadata, final ClientCapabilities capabilities, final Mode mode) {

        return new ComposeStoreGenerator(metadata, capabilities.bulkSave(), mode == Mode.QUEUE_ONLY);
    }

    /**
     * Returns the package the generated repository is emitted into.
     *
     * @return the multiplatform frontend package.
     */
    public String packageName() {

        return metadata.packageName() + ComposeStateGenerator.COMPOSE_SUBPACKAGE;
    }

    /**
     * Returns the generated file name.
     *
     * @return the Kotlin file name.
     */
    public String fileName() {

        return metadata.entitySimpleName() + REPOSITORY_SUFFIX + ".kt";
    }

    /**
     * Renders the offline repository.
     *
     * <p>
     * The update and delete halves are emitted only when the entity's
     * operation set exposes them: the generated client then has no
     * {@code updateById} or {@code deleteById} to call, so emitting the path
     * anyway would not compile — and offering a UI action the server rejects
     * would not help if it did. Link functions are emitted for each to-many
     * relationship the client links, for the same reason.
     * </p>
     *
     * @return the generated Kotlin source.
     */
    public String generate() {

        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        final Map<String, String> fragments = new LinkedHashMap<>();
        final List<String> links = linkableFields();
        final List<String> readable = readableLinkFields();
        fragments.put("{extraImports}",
            ComposeStoreBatch.imports(bulkSave)
                + ComposeStoreLinks.imports(links)
                + ComposeStoreLinks.readImport(readable));
        fragments.put("{linkParameters}", ComposeStoreLinks.parameters(links));
        fragments.put("{linkEngineArguments}", ComposeStoreLinks.engineArgument(links));
        fragments.put("{linkReads}", ComposeStoreLinks.reads(links));
        fragments.put("{linkPull}", ComposeStoreLinks.pull(links, readable));
        fragments.put("{linkForget}", ComposeStoreLinks.forget(links));
        fragments.put("{batchPush}", ComposeStoreBatch.push(bulkSave));
        fragments.put("{batchParameter}", ComposeStoreBatch.parameter(bulkSave));
        fragments.put("{batchEngineArguments}", ComposeStoreBatch.engineArguments(bulkSave));
        fragments.put("{pushBranches}", pushBranches());
        fragments.put("{linkFunctions}", ComposeStoreLinks.functions(links));
        fragments.put("{linkPush}", ComposeStoreLinks.push(links));
        fragments.put("{updateFunction}",
            GeneratedFragments.onlyIf(metadata.operations().hasUpdateById(), UPDATE_TEMPLATE));
        fragments.put("{deleteFunction}",
            GeneratedFragments.onlyIf(metadata.operations().hasDeleteById(), DELETE_TEMPLATE));
        fragments.put("{versionRead}", versionRead());
        fragments.put("{rejectionMembers}", REJECTION_MEMBERS);

        if (queueing) {

            return withCommon(render(QUEUE_HEADER_TEMPLATE + QUEUE_ONLY_TEMPLATE, fragments));
        }
        return withCommon(render(HEADER_TEMPLATE + REPOSITORY_TEMPLATE, fragments));
    }

    private static String render(final String template, final Map<String, String> fragments) {

        String source = template;

        for (final Map.Entry<String, String> fragment: fragments.entrySet()) {

            source = source.replace(fragment.getKey(), fragment.getValue());
        }
        return source;
    }

    // The placeholders both variants share, applied last so a placeholder inside a substituted fragment is
    // still resolved.
    private String withCommon(final String source) {

        return source.replace("{package}", packageName())
            .replace("{clientRuntime}", CLIENT_RUNTIME_PACKAGE)
            .replace("{store}", STORE_RUNTIME_PACKAGE)
            .replace("{suffix}", REPOSITORY_SUFFIX)
            .replace("{model}", KotlinTypeNames.render(DomainTypes.responseOf(metadata)))
            .replace("{request}", KotlinTypeNames.render(DomainTypes.requestOf(metadata)))
            .replace("{client}", clientType())
            .replace("{entity}", metadata.entitySimpleName());
    }

    private List<String> readableLinkFields() {

        if (queueing) {

            return List.of();
        }
        return ClientRelationshipPlanner.readableLinkFields(metadata);
    }

    private List<String> linkableFields() {

        if (queueing) {

            return List.of();
        }
        return ComposeStoreLinks.fieldsOf(metadata);
    }

    // The dispatch names only the kinds this repository can enqueue. Kotlin requires a when over
    // an enum to be exhaustive, so when an operation is gated off an else branch covers the kinds
    // nothing here ever queues.
    private String pushBranches() {

        final StringBuilder branches = new StringBuilder(640);
        final String ifMatch = GeneratedFragments.either(metadata.versioned(), ", ifMatch = write.baseVersion", "")
            + ", idempotencyKey = write.idempotencyKey";
        // The create's answer carries the identity the server assigned; remembering it is what lets
        // a write queued behind the create name the row.
        branches.append(BRANCH_INDENT)
            .append("PendingWriteKind.SAVE -> {\n")
            .append(BRANCH_INDENT)
            .append("    val created = client.save(decodeBody(write), idempotencyKey = write.idempotencyKey)\n")
            .append(BRANCH_INDENT)
            .append("    created?.id?.let { ids.resolve(write.id, it) }\n")
            .append(GeneratedFragments.onlyIf(!queueing, BRANCH_INDENT + "    created?.let { store.put(it) }\n"))
            .append(BRANCH_INDENT)
            .append("}\n");
        boolean exhaustive = !queueing;

        if (!queueing && metadata.operations().hasUpdateById()) {

            branches.append(BRANCH_INDENT)
                .append("PendingWriteKind.UPDATE -> client.updateById(ids.targetOf(write.id), decodeBody(write)")
                .append(ifMatch)
                .append(")\n");
        } else {

            exhaustive = false;
        }

        if (!queueing && metadata.operations().hasDeleteById()) {

            branches.append(BRANCH_INDENT)
                .append("PendingWriteKind.DELETE -> client.deleteById(ids.targetOf(write.id)")
                .append(ifMatch)
                .append(")\n");
        } else {

            exhaustive = false;
        }

        if (linkableFields().isEmpty()) {

            exhaustive = false;
        } else {

            branches.append(BRANCH_INDENT)
                .append("PendingWriteKind.LINK, PendingWriteKind.UNLINK -> pushLink(write)\n");
        }

        if (!exhaustive) {

            branches.append(BRANCH_INDENT)
                .append("// Never queued: the entity does not expose the operation, or only creates are queued.\n")
                .append(BRANCH_INDENT)
                .append("else -> Unit\n");
        }
        return branches.toString();
    }

    // A versioned entity with a separate response record publishes its version, and a record may declare
    // one of its own; either way the generated response model has a property of that name to read it from.
    private boolean carriesVersion() {

        return VersionExposure.modelCarriesVersion(metadata);
    }

    /**
     * Describes the repository to the module's bundle, which opens it over the shared stores.
     *
     * @param  entity the entity's simple name.
     * @return        the bundle's view of the repository.
     */
    ComposeOfflineDataGenerator.Entry bundleEntry(final String entity) {

        return new ComposeOfflineDataGenerator.Entry(entity,
            packageName() + '.' + metadata.entitySimpleName() + REPOSITORY_SUFFIX, clientType(),
            KotlinTypeNames.render(DomainTypes.responseOf(metadata)), versionRead(),
            new ComposeOfflineDataGenerator.Shape(queueing, !linkableFields().isEmpty(), bulkSave));
    }

    // The expression over `it` as the stored row that reads the version a write is based on.
    private String versionRead() {

        return GeneratedFragments.either(carriesVersion(), "it.version?.toString()", "null");
    }

    /**
     * Returns the qualified name of the generated client the repository calls.
     *
     * @return the Kotlin type name.
     */
    String clientType() {

        return metadata.packageName()
            + KmpClientGenerator.CLIENT_SUBPACKAGE
            + '.'
            + metadata.entitySimpleName()
            + KmpClientGenerator.CLIENT_SUFFIX;
    }
}
