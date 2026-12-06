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
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Emits the one offline bundle of a module: every generated offline repository opened over one set of stores.
 *
 * <p>
 * Each repository is generated per entity, but what makes them work together is shared: one local-identity map, because
 * a queued write names rows of other entities, and one decision where the data lives. Wiring that by hand per
 * application repeated the same lines everywhere and went stale each time an entity was added. The bundle is that
 * wiring, generated from the same list of entities that produced the repositories, so a new entity appears in
 * {@code syncAll}, {@code dismissConflicts} and {@code forgetLocalData} without anyone remembering to add it.
 * </p>
 *
 * <p>
 * {@code syncAll} sends referenced rows first without knowing which reference which: it runs another pass while a pass
 * still leaves less waiting than before, and the number of repositories bounds a chain of references, so it is also the
 * bound on the passes.
 * </p>
 *
 * {@snippet :
 *
 * ComposeOfflineDataGenerator generator = new ComposeOfflineDataGenerator(packageName, entries);
 *
 * String source = generator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStoreGenerator
 * @since  0.9.0
 */
final class ComposeOfflineDataGenerator {

    /** The generated class and file stem. */
    static final String BUNDLE_NAME = "OfflineData";

    /** The Kotlin hard keywords, which a property named after an entity must be quoted for. */
    private static final Set<String> HARD_KEYWORDS = Set.of("as", "break", "class", "continue", "do", "else", "false",
        "for", "fun", "if", "in", "interface", "is", "null", "object", "package", "return", "super", "this", "throw",
        "true", "try", "typealias", "typeof", "val", "var", "when", "while");

    /** The bundle: the class, its three operations, and the factory function that wires the repositories. */
    private static final String TEMPLATE
        = """
          package {package}

          import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
          {imports}import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory
          import dev.daymor.ultimanexus.kmp.store.SyncState
          import dev.daymor.ultimanexus.kmp.store.settle

          /**
           * Every offline repository of this module, opened over one set of stores.
           *
           * The repositories share one local-identity map, because a queued write names rows of other entities, and one
           * [OfflineStoreFactory], which decides where the data lives. Build it with [open], which takes each
           * repository's own settings as one options object per entity.
           *
           * Do not edit; regenerated on every build.
           */
          public class {bundle}(
          {parameters}) {

              /**
               * Sends what is queued and pulls what changed, repository by repository.
               *
               * A write naming a create that is still waiting is postponed, not failed, so another pass runs while a
               * pass still leaves less waiting than the one before; the number of repositories bounds a chain of such
               * references.
               *
               * @return the worst outcome of the last pass: a lost conflict, then a failure, then work still waiting.
               */
              public suspend fun syncAll(): SyncState =
                  settle({passes}) {
                      listOf(
          {syncs}            )
                  }

              /**
               * Gives up every change the server refused because another device changed the row first.
               *
               * The server's row is already the one the device holds, so this keeps it.
               */
              public fun dismissConflicts() {
          {dismissals}    }

              /**
               * Drops every row and every queued write.
               *
               * Both halves, because a store left behind shows the previous person's data and a queue left behind
               * pushes their edits under whoever signs in next. Sign-out and account switch are the callers.
               */
              public suspend fun forgetLocalData() {
          {forgets}    }

              public companion object {

                  /**
                   * Opens the stores of this platform and builds the repositories over them.
                   *
                   * @param transport where the generated clients send their requests.
                   * @param factory opens the stores, queues and identity map, see `platformOfflineStores`.
                   * @param progressive whether a pull stores each page as it arrives, so a long list paints with its
                   *   first page.
          {optionDocs}         * @return the bundle, ready to observe and sync.
                   */
                  public suspend fun open(
                      transport: KmpClientTransport,
                      factory: OfflineStoreFactory,
                      progressive: Boolean = false,
          {optionParameters}        ): {bundle} {
                      val ids = factory.localIds()

                      return {bundle}(
          {repositories}            )
                  }
              }
          }
          {options}""";

    /** One repository as the bundle's factory function builds it; the store, progress and links are per mode. */
    private static final String REPOSITORY_TEMPLATE = """
                                                                      {property} = {repository}(
                                                                          client = {client}(transport),
                                                      {store}                    queue = factory.pendingWrites({name}),
                                                      {progressive}                    ids = ids,
                                                      {links}{settings}                ),
                                                      """;

    /** The row store a repository that keeps rows is given. */
    private static final String STORE_LINE
        = "                    store = factory.store({name}, {model}.serializer()) { it.id.orEmpty() },\n";

    /** The progressive-pull switch a repository that pulls is given. */
    private static final String PROGRESSIVE_LINE = "                    progressive = progressive,\n";

    /** The link store a repository that keeps links is given. */
    private static final String LINKS_LINE = "                    links = factory.links({name}),\n";

    /** The placeholder for the type of the rows a repository keeps. */
    private static final String MODEL = "{model}";

    /** The version-read setting of a repository that keeps rows. */
    private static final String VERSION_SETTING
        = "    public val versionOf: ({model}) -> String? = { {versionRead} },\n";

    /** The documentation of the version-read setting. */
    private static final String VERSION_DOC
        = " * @property versionOf reads the version a change to a stored row is based on, `null` for none.\n";

    /** The retry-ceiling setting every repository has. */
    private static final String ATTEMPTS_SETTING = "    public val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,\n";

    /** The documentation of the retry-ceiling setting. */
    private static final String ATTEMPTS_DOC
        = " * @property maxAttempts how many times a refused change is sent before it counts as abandoned.\n";

    /** The bulk-read setting of a repository that keeps links. */
    private static final String LINK_PULL_SETTING = "    public val linkPull: LinkPull? = null,\n";

    /** The documentation of the bulk-read setting. */
    private static final String LINK_PULL_DOC
        = " * @property linkPull reads the links of many rows in one call, replacing one request per row; `null`\n"
            + " *   reads them per row.\n";

    /** The batch-size setting of a repository that sends creates in bulk. */
    private static final String BATCH_SETTING = "    public val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,\n";

    /** The documentation of the batch-size setting. */
    private static final String BATCH_DOC
        = " * @property batchSize how many queued creates one bulk request carries at most.\n";

    /** The indentation of an argument of a repository the bundle builds. */
    private static final String SETTING_INDENT = "                    ";

    /** What every import of the store runtime starts with. */
    private static final String STORE_IMPORT_PREFIX = "import dev.daymor.ultimanexus.kmp.store.";

    /** The indentation of a statement inside one of the bundle's functions. */
    private static final String BODY_INDENT = "        ";

    /** The package the bundle is emitted into. */
    private final String target;

    /** The repositories, in the order they are listed. */
    private final List<Entry> entries;

    /**
     * Creates a generator for a module's bundle.
     *
     * @param packageName the package the bundle is emitted into.
     * @param entries     the module's offline repositories, at least one.
     */
    ComposeOfflineDataGenerator(final String packageName, final List<Entry> entries) {

        this.target = Objects.requireNonNull(packageName, "packageName");
        this.entries = List.copyOf(Objects.requireNonNull(entries, "entries"));

        if (this.entries.isEmpty()) {

            throw new IllegalArgumentException("A bundle needs at least one repository");
        }
    }

    /**
     * Returns the package the bundle is emitted into.
     *
     * @return the package name.
     */
    String packageName() {

        return target;
    }

    /**
     * Returns the generated file name.
     *
     * @return the Kotlin file name.
     */
    String fileName() {

        return BUNDLE_NAME + ".kt";
    }

    /**
     * Renders the bundle.
     *
     * @return the generated Kotlin source.
     */
    String generate() {

        return TEMPLATE
            .replace("{parameters}",
                lines(entry -> "    public val " + entry.property() + ": " + entry.repositoryType() + ",\n"))
            .replace("{passes}", Integer.toString(entries.size()))
            .replace("{syncs}", lines(entry -> "                " + entry.property() + ".sync(),\n"))
            .replace("{dismissals}", lines(ComposeOfflineDataGenerator::dismissal))
            .replace("{forgets}", lines(entry -> BODY_INDENT + entry.property() + ".forgetLocalData()\n"))
            .replace("{repositories}", lines(ComposeOfflineDataGenerator::repository))
            .replace("{optionDocs}",
                lines(entry -> "         * @param "
                    + entry.optionsParameter()
                    + " the settings of the "
                    + entry.entity()
                    + " repository, see ["
                    + entry.optionsType()
                    + "].\n"))
            .replace("{optionParameters}",
                lines(entry -> "            "
                    + entry.optionsParameter()
                    + ": "
                    + entry.optionsType()
                    + " = "
                    + entry.optionsType()
                    + "(),\n"))
            .replace("{options}", lines(ComposeOfflineDataGenerator::options))
            .replace("{imports}", imports())
            .replace("{package}", target)
            .replace("{bundle}", BUNDLE_NAME);
    }

    private String lines(final Function<Entry, String> line) {

        return entries.stream().map(line).collect(Collectors.joining());
    }

    // The store runtime's names the settings default to, imported only when some repository has the setting.
    private String imports() {

        final StringBuilder imports = new StringBuilder(160);

        if (entries.stream().anyMatch(Entry::batched)) {

            imports.append(STORE_IMPORT_PREFIX).append("DEFAULT_SYNC_BATCH_SIZE\n");
        }
        imports.append(STORE_IMPORT_PREFIX).append("DEFAULT_SYNC_MAX_ATTEMPTS\n");

        if (entries.stream().anyMatch(Entry::linked)) {

            imports.append(STORE_IMPORT_PREFIX).append("LinkPull\n");
        }
        return imports.toString();
    }

    // One settings class: a blank line, its documentation, and a property per setting the repository has.
    private static String options(final Entry entry) {

        final StringBuilder docs = new StringBuilder(512);
        final StringBuilder settings = new StringBuilder(512);

        if (!entry.queueOnly()) {

            docs.append(VERSION_DOC);
            settings.append(
                VERSION_SETTING.replace(MODEL, entry.modelType()).replace("{versionRead}", entry.versionRead()));
        }
        docs.append(ATTEMPTS_DOC);
        settings.append(ATTEMPTS_SETTING);
        docs.append(GeneratedFragments.onlyIf(entry.linked(), LINK_PULL_DOC));
        settings.append(GeneratedFragments.onlyIf(entry.linked(), LINK_PULL_SETTING));
        docs.append(GeneratedFragments.onlyIf(entry.batched(), BATCH_DOC));
        settings.append(GeneratedFragments.onlyIf(entry.batched(), BATCH_SETTING));
        return "\n/**\n * The settings of the `"
            + entry.entity()
            + "` repository, passed to ["
            + BUNDLE_NAME
            + ".open] as `"
            + entry.optionsParameter()
            + "`.\n *\n"
            + " * Every setting defaults to what the repository does without it, so naming none changes nothing.\n"
            + " *\n"
            + docs
            + " */\npublic class "
            + entry.optionsType()
            + "(\n"
            + settings
            + ")\n";
    }

    private static String dismissal(final Entry entry) {

        if (entry.queueOnly()) {

            return "";
        }
        return BODY_INDENT + entry.property() + ".conflicts.value.forEach(" + entry.property() + "::dismissConflict)\n";
    }

    private static String repository(final Entry entry) {

        final String name = '"' + entry.entity() + '"';
        final String store
            = GeneratedFragments.onlyIf(!entry.queueOnly(), STORE_LINE.replace(MODEL, entry.modelType()));
        final String progressive = GeneratedFragments.onlyIf(!entry.queueOnly(), PROGRESSIVE_LINE);
        final String links = GeneratedFragments.onlyIf(entry.linked(), LINKS_LINE);
        final String settings = settings(entry);

        return REPOSITORY_TEMPLATE.replace("{store}", store)
            .replace("{progressive}", progressive)
            .replace("{links}", links)
            .replace("{settings}", settings)
            .replace("{property}", entry.property())
            .replace("{repository}", entry.repositoryType())
            .replace("{client}", entry.clientType())
            .replace("{name}", name);
    }

    // The settings the caller's options object hands the repository, named after the repository's own parameters.
    private static String settings(final Entry entry) {

        final String options = entry.optionsParameter() + '.';
        final StringBuilder settings = new StringBuilder(256);

        if (!entry.queueOnly()) {

            settings.append(SETTING_INDENT).append("versionOf = ").append(options).append("versionOf,\n");
        }
        settings.append(SETTING_INDENT).append("maxAttempts = ").append(options).append("maxAttempts,\n");

        if (entry.linked()) {

            settings.append(SETTING_INDENT).append("linkPull = ").append(options).append("linkPull,\n");
        }

        if (entry.batched()) {

            settings.append(SETTING_INDENT).append("batchSize = ").append(options).append("batchSize,\n");
        }
        return settings.toString();
    }

    /**
     * The property of the bundle that holds an entity's repository.
     *
     * @param  entity the entity's simple name.
     * @return        the name with a lower-case first letter, quoted when it is a Kotlin keyword.
     */
    static String propertyName(final String entity) {

        final String name = entity.substring(0, 1).toLowerCase(Locale.ROOT) + entity.substring(1);

        if (HARD_KEYWORDS.contains(name)) {

            return '`' + name + '`';
        }
        return name;
    }

    /**
     * One entity's repository as the bundle needs to know it.
     *
     * @param entity         the entity's simple name, which its rows and queue are filed under.
     * @param repositoryType the qualified name of the generated repository class.
     * @param clientType     the qualified name of the generated client.
     * @param modelType      the qualified name of the response type the repository stores.
     * @param versionRead    the Kotlin expression, over {@code it} as a stored row, that reads its version.
     * @param shape          which parts the repository has.
     */
    record Entry(
        String entity, String repositoryType, String clientType, String modelType, String versionRead, Shape shape) {

        /**
         * Describes the repository a store generator emits.
         *
         * @param  entity    the entity's simple name.
         * @param  generator the generator of the repository.
         * @return           the entry.
         */
        static Entry of(final String entity, final ComposeStoreGenerator generator) {

            return generator.bundleEntry(entity);
        }

        /**
         * Whether the repository only queues writes, with no rows and no conflicts.
         *
         * @return {@code true} for the queue-only repository.
         */
        boolean queueOnly() {

            return shape.queueOnly();
        }

        /**
         * Whether the repository keeps relationship links.
         *
         * @return {@code true} when the repository takes a link store.
         */
        boolean linked() {

            return shape.linked();
        }

        /**
         * Whether the repository sends its creates in bulk requests.
         *
         * @return {@code true} when the repository takes a batch size.
         */
        boolean batched() {

            return shape.batched();
        }

        /**
         * The name of the class holding the repository's settings.
         *
         * @return the entity name followed by {@code OfflineOptions}.
         */
        String optionsType() {

            return entity + "OfflineOptions";
        }

        /**
         * The name of the parameter of {@code open} that takes the repository's settings.
         *
         * @return the entity name with a lower-case first letter, followed by {@code Options}; never a keyword.
         */
        String optionsParameter() {

            return entity.substring(0, 1).toLowerCase(Locale.ROOT) + entity.substring(1) + "Options";
        }

        /**
         * The name the bundle exposes the repository under.
         *
         * @return the entity name with a lower-case first letter, quoted when it is a Kotlin keyword.
         */
        String property() {

            return propertyName(entity);
        }
    }

    /**
     * Which parts of a repository the bundle must wire and offer settings for.
     *
     * @param queueOnly whether the repository only queues writes, with no rows and no conflicts.
     * @param linked    whether the repository keeps relationship links.
     * @param batched   whether the repository sends its creates in bulk requests.
     */
    record Shape(boolean queueOnly, boolean linked, boolean batched) {}
}
