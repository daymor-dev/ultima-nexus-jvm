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

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Renders the relationship links of an entity's offline repository.
 *
 * <p>
 * A link or unlink is queued as a change of its own and replayed on the generated client's {@code link} and
 * {@code unlink} methods, so the repository offers exactly the relationships the client links and no more.
 * </p>
 *
 * {@snippet :
 *
 * List<String> fields = ComposeStoreLinks.fieldsOf(metadata);
 *
 * // public suspend fun linkLabels(id: String, targetId: String) { ... }
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStoreGenerator
 * @since  0.9.0
 */
final class ComposeStoreLinks {

    /** The link and unlink functions of one to-many relationship, emitted for each relationship the client links. */
    static final String LINK_TEMPLATE
        = """

              {comment}public suspend fun link{relation}(id: String, targetId: String) {
                  queue.enqueue(
                      linkWrite(
                          "{entity}", PendingWriteKind.LINK, "{field}", ids.resolveId(id), ids.resolveId(targetId),
                      ),
                  )
              }

              public suspend fun unlink{relation}(id: String, targetId: String) {
                  queue.enqueue(
                      linkWrite(
                          "{entity}", PendingWriteKind.UNLINK, "{field}", ids.resolveId(id), ids.resolveId(targetId),
                      ),
                  )
              }
          """;

    /** The note above the first link function; the continuation lines carry the member indent. */
    static final String LINK_COMMENT
        = "// A link is queued like any other change and sent in order, after the creates ahead of it.\n"
            + "    // Both ends are named by the identity the caller holds, local or the server's, and are translated\n"
            + "    // when the change is pushed, so a row created here can be linked before the server has seen it.\n"
            + "    // A link is not a change to a row, so it never merges with the row's own queued change.\n"
            + "    ";

    /** The push of a queued link, emitted when the entity has relationships the client links. */
    static final String LINK_PUSH_TEMPLATE
        = """


              // The relationship and both ends travel in the body, so the rewrite that serves a create's
              // references turns a local identity into the server's, or defers the change while that
              // create is still queued. A relationship this build does not know is a failure the user can
              // discard, not a change to drop silently.
              private suspend fun pushLink(write: PendingWrite) {
                  val link: LinkBody = KmpJson.decodeFromString(ids.rewrite(write.body.orEmpty()))
                  val linking = write.kind == PendingWriteKind.LINK
                  val key = write.idempotencyKey
                  when (link.relation) {
          {linkBranches}            else -> error("Unknown relationship " + link.relation + " in a queued link")
                  }
              }
          """;

    /** The push branch of one relationship, inside the dispatch on the relationship name. */
    static final String LINK_BRANCH_TEMPLATE = "            \"{field}\" ->\n"
        + "                if (linking) {\n"
        + "                    client.link{relation}(link.owner, link.target, idempotencyKey = key)\n"
        + "                    links.add(link.relation, link.owner, link.target)\n"
        + "                } else {\n"
        + "                    client.unlink{relation}(link.owner, link.target, idempotencyKey = key)\n"
        + "                    links.remove(link.relation, link.owner, link.target)\n"
        + "                }\n";

    /** The reads of one to-many relationship's links, emitted for each relationship the client links. */
    static final String READ_TEMPLATE
        = """

              // Read from the device: the links the server last said, with the queued links and unlinks laid
              // over them, so a link made offline reads back at once. Each owner maps to the identities of its
              // targets, and a link enters the stored links as it leaves the queue, so a reader never sees it twice.
              public fun observeAllLinked{relation}(): Flow<Map<String, Set<String>>> =
                  combine(links.observeAll("{field}"), queue.observePending()) { stored, pending ->
                      PendingLinks.overlay(stored, "{field}", pending, ids.resolver())
                  }

              public suspend fun allLinked{relation}(): Map<String, Set<String>> =
                  PendingLinks.overlay(links.all("{field}"), "{field}", queue.pending(), ids.resolver())

              public fun observeLinked{relation}(id: String): Flow<Set<String>> =
                  observeAllLinked{relation}().map { all -> all.targetsOf(ids.resolveId(id)) }

              public suspend fun linked{relation}(id: String): Set<String> =
                  allLinked{relation}().targetsOf(ids.resolveId(id))

              public fun observeRowsLinkedTo{relation}(targetId: String): Flow<List<{model}>> =
                  combine(observeAll(), observeAllLinked{relation}()) { rows, all ->
                      val owners = all.ownersOf(ids.resolveId(targetId))
                      rows.filter { it.id.orEmpty() in owners }
                  }

              public suspend fun findRowsLinkedTo{relation}(targetId: String): List<{model}> {
                  val owners = allLinked{relation}().ownersOf(ids.resolveId(targetId))
                  return findAll().filter { it.id.orEmpty() in owners }
              }
          """;

    /** The pull of the links, run after the rows; the branches read the relationships the client can read. */
    static final String PULL_TEMPLATE
        = """


              // The links are read after the rows, because the server answers a relationship one row at a time.
              // A relationship the client cannot read keeps only the links accepted on this device, and `linkPull`
              // replaces the per-row reads with one call when the server offers it. The links are replaced as a
              // whole, so one someone else removed disappears.
              private suspend fun pullLinks() {
                  val owners = store.findAll().mapNotNull { it.id }
                  for (relation in listOf({relations})) {
                      val read = linkPull?.invoke(relation, owners) ?: readLinks(relation, owners) ?: continue
                      links.replaceAll(relation, read)
                  }
              }

              private suspend fun readLinks(relation: String, owners: List<String>): Map<String, Set<String>>? =
                  when (relation) {
          {readBranches}            else -> null
                  }
          """;

    /** The paged read of one relationship's targets, emitted when the client can read any. */
    static final String READ_TARGETS_TEMPLATE
        = """

              // Paged like the rows, and ended the same way: by a page with nothing new, never by a short page.
              private suspend fun readTargets(read: suspend (page: Int) -> List<KmpReference>): Set<String> {
                  val seen = LinkedHashSet<String>()
                  var page = FIRST_PAGE
                  try {
                      while (page <= MAX_PAGES) {
                          val fresh = read(page).count { reference -> reference.id?.let { seen.add(it) } == true }
                          if (fresh == 0) {
                              return seen
                          }
                          page++
                      }
                  } catch (failure: KmpClientException) {
                      throw SyncInterruption(failure.message, failure)
                  }
                  throw SyncInterruption("The server kept returning new links past " + MAX_PAGES + " pages")
              }
          """;

    /** The constructor parameters holding the link store and the optional bulk read of links. */
    static final String PARAMETER_LINES = """
                                              private val links: LinkStore = InMemoryLinkStore(),
                                              private val linkPull: LinkPull? = null,
                                          """;

    /** The push branch of one readable relationship, inside the dispatch on the relationship name. */
    static final String READ_BRANCH_TEMPLATE = "            \"{field}\" -> owners.associateWith { owner ->\n"
        + "                readTargets { page -> client.find{relation}(owner, page = page, size = PAGE_SIZE) }\n"
        + "            }\n";

    /** The engine argument running the link pull after the rows are pulled. */
    static final String ENGINE_ARGUMENT = "        afterPull = ::pullLinks,\n";

    /** The line dropping the links with the rest of the local data. */
    static final String FORGET_LINE = "        links.clear()\n";

    /** The imports of the link step. */
    static final String LINK_IMPORTS = """
                                       import {store}.InMemoryLinkStore
                                       import {store}.LinkBody
                                       import {store}.LinkPull
                                       import {store}.LinkStore
                                       import {store}.PendingLinks
                                       import {store}.linkWrite
                                       import {store}.ownersOf
                                       import {store}.resolver
                                       import {store}.targetsOf
                                       """;

    /** The import of the reference type the paged read of targets returns. */
    static final String READ_IMPORT = "import {clientRuntime}.KmpReference\n";

    private ComposeStoreLinks() {

        // Not instantiable
    }

    /**
     * The to-many relationships the client links.
     *
     * @param  metadata the entity.
     * @return          the field names, in declaration order.
     */
    static List<String> fieldsOf(final EntityMetadata metadata) {

        return ClientRelationshipPlanner.linkableFields(metadata);
    }

    /**
     * The imports the link functions need.
     *
     * @param  fields the linkable fields.
     * @return        the import lines, empty when there are none.
     */
    static String imports(final List<String> fields) {

        return GeneratedFragments.onlyIf(!fields.isEmpty(), LINK_IMPORTS);
    }

    /**
     * The link and unlink functions of every linkable relationship.
     *
     * @param  fields the linkable fields.
     * @return        the functions, empty when there are none.
     */
    static String functions(final List<String> fields) {

        final StringBuilder functions = new StringBuilder(512);

        for (int index = 0; index < fields.size(); index++) {

            final String comment = GeneratedFragments.onlyIf(index == 0, LINK_COMMENT);
            functions.append(forRelation(LINK_TEMPLATE.replace("{comment}", comment), fields.get(index)));
        }
        return functions.toString();
    }

    /**
     * The push of a queued link, dispatching on the relationship.
     *
     * @param  fields the linkable fields.
     * @return        the function, empty when there are none.
     */
    static String push(final List<String> fields) {

        final StringBuilder branches = new StringBuilder(256);

        for (final String field: fields) {

            branches.append(forRelation(LINK_BRANCH_TEMPLATE, field));
        }
        return GeneratedFragments.onlyIf(!fields.isEmpty(),
            LINK_PUSH_TEMPLATE.stripTrailing().replace("{linkBranches}", branches.toString()));
    }

    /**
     * The constructor parameters of the link store and the optional bulk read of links.
     *
     * @param  fields the linkable fields.
     * @return        the parameter lines, empty when there are none.
     */
    static String parameters(final List<String> fields) {

        return GeneratedFragments.onlyIf(!fields.isEmpty(), PARAMETER_LINES);
    }

    /**
     * The engine argument running the link pull.
     *
     * @param  fields the linkable fields.
     * @return        the argument line, empty when there are none.
     */
    static String engineArgument(final List<String> fields) {

        return GeneratedFragments.onlyIf(!fields.isEmpty(), ENGINE_ARGUMENT);
    }

    /**
     * The line that drops the stored links with the rest of the local data.
     *
     * @param  fields the linkable fields.
     * @return        the line, empty when there are none.
     */
    static String forget(final List<String> fields) {

        return GeneratedFragments.onlyIf(!fields.isEmpty(), FORGET_LINE);
    }

    /**
     * The functions reading every linkable relationship's links.
     *
     * @param  fields the linkable fields.
     * @return        the functions, empty when there are none.
     */
    static String reads(final List<String> fields) {

        final StringBuilder reads = new StringBuilder(512);

        for (final String field: fields) {

            reads.append(forRelation(READ_TEMPLATE, field));
        }
        return reads.toString();
    }

    /**
     * The pull of the links, with the read of every relationship the client can read.
     *
     * @param  fields   the linkable fields.
     * @param  readable the linkable fields the client can read.
     * @return          the functions, empty when there are no linkable fields.
     */
    static String pull(final List<String> fields, final List<String> readable) {

        if (fields.isEmpty()) {

            return "";
        }
        final StringBuilder branches = new StringBuilder(256);

        for (final String field: readable) {

            branches.append(forRelation(READ_BRANCH_TEMPLATE, field));
        }
        final List<String> quoted = fields.stream().map(field -> '"' + field + '"').toList();
        final String pull = PULL_TEMPLATE.stripTrailing()
            .replace("{relations}", String.join(", ", quoted))
            .replace("{readBranches}", branches.toString());
        return pull + GeneratedFragments.onlyIf(!readable.isEmpty(), '\n' + READ_TARGETS_TEMPLATE.stripTrailing());
    }

    /**
     * The import of the reference type the paged read returns.
     *
     * @param  readable the linkable fields the client can read.
     * @return          the import line, empty when none can be read.
     */
    static String readImport(final List<String> readable) {

        return GeneratedFragments.onlyIf(!readable.isEmpty(), READ_IMPORT);
    }

    private static String forRelation(final String template, final String field) {

        return template.replace("{field}", field).replace("{relation}", NamingConventions.capitalize(field));
    }
}
