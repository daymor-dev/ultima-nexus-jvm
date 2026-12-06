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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * The tables the framework's own modules write through and the migration scripts that create them, so a generated
 * migration chain holds every table the application's modules need and no application copies framework DDL.
 *
 * <p>
 * A module that keeps its state in a table no entity describes — the pgvector store, the feature-flag override
 * store, the state-machine transition history, the background-job queue, the webhook registry, the saga log, the
 * entity audit trail, the subject keys, the AI usage quota, the event outbox and the local account module — is listed
 * here under an
 * identifier. The
 * {@value #OPTION} processor option names the modules the application uses, comma-separated:
 * </p>
 * <ul>
 * <li>an identifier selects that module's table;</li>
 * <li>{@code auto} selects the table of every module whose store class is on the compilation classpath, which
 * suits an application that declares the module as an {@code implementation} dependency; a module that only the
 * runtime classpath carries is named by its identifier;</li>
 * <li>{@code -} followed by an identifier removes a table, for an application that creates it by hand;</li>
 * <li>{@code none}, or an absent option, selects nothing.</li>
 * </ul>
 *
 * <p>
 * Each script is idempotent, with the table and index names the module itself uses, so a database that already
 * holds a hand-copied table takes the generated script as a no-op. The pgvector table depends on build-time
 * choices — the dimension is required, the table name, the distance and the index have the module's defaults —
 * given through the {@code ultimanexus.migration.pgvector.*} options.
 * </p>
 *
 * {@snippet :
 *
 * FrameworkSelection selection = FrameworkTables.select(environment);
 *
 * List<FrameworkScript> scripts = selection.scripts();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrameworkTables {

    /** The processor option naming the framework tables the migration holds. */
    public static final String OPTION = "ultimanexus.migration.frameworkTables";

    /** The processor option naming the pgvector table; {@code embedding_store} when absent. */
    public static final String PGVECTOR_TABLE_OPTION = PgVectorScript.TABLE_OPTION;

    /** The processor option giving the pgvector dimension; required when the pgvector table is selected. */
    public static final String PGVECTOR_DIMENSION_OPTION = PgVectorScript.DIMENSION_OPTION;

    /** The processor option naming the pgvector distance; {@code cosine} when absent. */
    public static final String PGVECTOR_METRIC_OPTION = PgVectorScript.METRIC_OPTION;

    /** The processor option naming the pgvector index; {@code hnsw} when absent. */
    public static final String PGVECTOR_INDEX_OPTION = PgVectorScript.INDEX_OPTION;

    /**
     * The resource listing the {@code initialize-schema} switches of the modules whose tables the migration chain
     * creates; the runtime reads it from the classpath and turns each switch off by default.
     */
    public static final String SWITCHES_RESOURCE = "META-INF/db/framework-tables.properties";

    /** The identifier of the pgvector embedding store. */
    static final String PGVECTOR = "pgvector";

    /** The identifier of the feature-flag override store. */
    static final String FEATURE_FLAGS = "feature-flags";

    /** The identifier of the state-machine transition history. */
    static final String TRANSITION_HISTORY = "transition-history";

    /** The identifier of the background-job queue. */
    static final String BACKGROUND_JOBS = "background-jobs";

    /** The identifier of the managed-webhook subscriptions and deliveries. */
    static final String WEBHOOKS = "webhooks";

    /** The identifier of the saga log. */
    static final String SAGAS = "sagas";

    /** The identifier of the entity audit trail. */
    static final String ENTITY_HISTORY = "entity-history";

    /** The identifier of the per-subject encryption keys. */
    static final String SUBJECT_KEYS = "subject-keys";

    /** The identifier of the AI usage quota. */
    static final String AI_USAGE = "ai-usage";

    /** The identifier of the transactional event outbox. */
    static final String EVENT_OUTBOX = "event-outbox";

    /** The identifier of the local account module's tables. */
    static final String ACCOUNT = "account";

    /** Opens {@value #SWITCHES_RESOURCE}, saying where the lines come from. */
    private static final String SWITCHES_HEADER
        = "# Written by the migration processor: the framework tables this application's migration chain creates,\n"
            + "# so the modules do not create them again at startup. An explicit setting overrides each line.\n";

    /** The token selecting every module found on the compilation classpath. */
    private static final String AUTO = "auto";

    /** The token selecting nothing. */
    private static final String NONE = "none";

    /** Opens the token removing a table. */
    private static final String REMOVE = "-";

    /** The extension of a shipped script. */
    private static final String SQL = ".sql";

    /** Opens the name of a shipped script in a diagnostic. */
    private static final String SCRIPT_PREFIX = "The framework script ";

    /** Opens a diagnostic about the option naming the tables. */
    private static final String OPTION_PREFIX = "The processor option '" + OPTION + "' ";

    /** The table of the sign-ins, whose purge index a follow-up script adds. */
    private static final String SIGN_IN_TABLE = "account_sign_in";

    /** The background-job queue's table, which its creating script and the script adding its tenant both name. */
    private static final String JOB_TABLE = "background_job";

    /** The directory of the script texts, inside the jar. */
    private static final String RESOURCE_DIRECTORY
        = "/dev/daymor/ultimanexus/jvm/processor/common/migration/framework/";

    /** The identifiers in the order their scripts are versioned. */
    private static final List<String> ORDER = List.of(PGVECTOR, FEATURE_FLAGS, TRANSITION_HISTORY, BACKGROUND_JOBS,
        WEBHOOKS, SAGAS, ENTITY_HISTORY, SUBJECT_KEYS, AI_USAGE, EVENT_OUTBOX, ACCOUNT);

    /** The module stores whose presence on the classpath selects each table under {@code auto}. */
    private static final Map<String,
        List<String>> STORE_CLASSES = Map.ofEntries(
            Map.entry(PGVECTOR, List.of("dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSchema")),
            Map.entry(FEATURE_FLAGS,
                List.of("dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store.JdbcFlagStore",
                    "dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store.R2dbcFlagStore")),
            Map.entry(TRANSITION_HISTORY,
                List.of("dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine.JdbcTransitionHistoryPort",
                    "dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine.R2dbcTransitionHistoryPort")),
            Map.entry(BACKGROUND_JOBS, List.of("dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobSchemaScript")),
            Map.entry(WEBHOOKS,
                List.of("dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookSchemaScript")),
            Map.entry(SAGAS,
                List.of("dev.daymor.ultimanexus.jvm.infrastructure.spring.saga.jpa.SagaLogSchemaInitializer")),
            Map.entry(ENTITY_HISTORY,
                List.of("dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa.HistorySchemaInitializer",
                    "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history.ReactiveHistorySchemaInitializer")),
            Map.entry(SUBJECT_KEYS,
                List.of("dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.SubjectKeySchemaInitializer",
                    "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.R2dbcSubjectKeyStore")),
            Map.entry(AI_USAGE, List.of("dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.aiquota.AiUsageSchemaScript")),
            Map.entry(EVENT_OUTBOX,
                List.of("dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxSchemaInitializer")),
            Map.entry(ACCOUNT, List.of("dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcAccountDirectory",
                "dev.daymor.ultimanexus.jvm.infrastructure.account.store.R2dbcAccountDirectory")));

    /** The scripts whose text is shipped as it is, by identifier. */
    private static final Map<String,
        FixedScript> FIXED = Map.of(FEATURE_FLAGS, FixedScript.single("feature_flag_override"), TRANSITION_HISTORY,
            FixedScript.single("transition_history"), BACKGROUND_JOBS, FixedScript.single(JOB_TABLE), WEBHOOKS,
            new FixedScript("webhook", Set.of("webhook_subscription", "webhook_delivery")), SAGAS,
            FixedScript.withExtra("saga_log", "saga_log_step"), ENTITY_HISTORY, FixedScript.single("entity_history"),
            SUBJECT_KEYS, FixedScript.single("subject_key"), AI_USAGE, FixedScript.single("ultima_ai_usage"),
            EVENT_OUTBOX, FixedScript.single("un_event_outbox"), ACCOUNT,
            new FixedScript(ACCOUNT,
                Set.of("local_account", "local_account_role", "account_sign_in_state", SIGN_IN_TABLE,
                    "account_refresh_token", "account_one_time_token", "account_federated_link",
                    "account_federated_code")));

    /**
     * The scripts that follow a module's creating script because its tables changed after that script shipped, by
     * identifier. A shipped script is never edited: a database that applied it keeps it, so each change is a script
     * of its own, versioned after the one it follows.
     */
    private static final Map<String,
        List<FixedScript>> FOLLOW_UPS = Map.of(ACCOUNT,
            List.of(new FixedScript("account_sign_in_index", "add_account_sign_in_index", Set.of(SIGN_IN_TABLE))),
            BACKGROUND_JOBS,
            List.of(new FixedScript("background_job_tenant", "add_background_job_tenant", Set.of(JOB_TABLE))));

    /**
     * The property that makes each module create its table at startup, by identifier. The state-machine transition
     * history has none: the module ships its DDL as text and never runs it.
     */
    private static final Map<String,
        String> INITIALIZE_SCHEMA = Map.of(PGVECTOR, "ultima-nexus.ai.pgvector.initialize-schema", FEATURE_FLAGS,
            "ultima-nexus.feature-flags.store.initialize-schema", BACKGROUND_JOBS, "ultima-nexus.job.initialize-schema",
            WEBHOOKS, "ultima-nexus.webhook.initialize-schema", SAGAS, "ultima-nexus.saga.initialize-schema",
            ENTITY_HISTORY, "ultima-nexus.history.initialize-schema", SUBJECT_KEYS,
            "ultima-nexus.privacy.initialize-schema", AI_USAGE, "ultima-nexus.ai.quota.initialize-schema", EVENT_OUTBOX,
            "ultima-nexus.events.outbox.initialize-schema");

    private FrameworkTables() {

        // Not instantiable
    }

    /**
     * The processor options this class reads, for a processor to declare as its own.
     *
     * {@snippet :
     *
     * Set<String> declared = FrameworkTables.options();
     * }
     *
     * @return the option names.
     */
    public static Set<String> options() {

        return Set.of(OPTION, PGVECTOR_TABLE_OPTION, PGVECTOR_DIMENSION_OPTION, PGVECTOR_METRIC_OPTION,
            PGVECTOR_INDEX_OPTION);
    }

    /**
     * The property that makes a module create its table at startup.
     *
     * @param  identifier the table's identifier.
     * @return            the property name, or {@code null} for a module that never creates its table itself.
     */
    static @Nullable String initializeSchemaProperty(final String identifier) {

        return INITIALIZE_SCHEMA.get(identifier);
    }

    /**
     * Writes {@value #SWITCHES_RESOURCE} when a selected module creates its table at startup.
     *
     * {@snippet :
     *
     * FrameworkTables.writeSchemaSwitches(environment, scripts);
     * }
     *
     * @param environment the host compiler services.
     * @param scripts     the scripts that joined the chain.
     */
    static void writeSchemaSwitches(final SourceEnvironment environment, final List<FrameworkScript> scripts) {

        final String switches = schemaSwitches(scripts);

        if (!switches.isEmpty()) {

            environment.output().writeRequiredAggregateResource(SWITCHES_RESOURCE, switches);
        }
    }

    /**
     * The text of {@value #SWITCHES_RESOURCE}: one line turning off the start-up creation of each selected module's
     * table, because the migration chain creates it. A module whose table later scripts change still has one line.
     *
     * {@snippet :
     *
     * String properties = FrameworkTables.schemaSwitches(scripts);
     * }
     *
     * @param  scripts the scripts that joined the chain.
     * @return         the properties, or an empty text when no selected module creates its table at startup.
     */
    static String schemaSwitches(final List<FrameworkScript> scripts) {

        final Set<String> properties = new LinkedHashSet<>();

        for (final FrameworkScript script: scripts) {

            final String property = initializeSchemaProperty(script.module());

            if (property != null) {

                properties.add(property);
            }
        }

        final StringBuilder lines = new StringBuilder();

        properties.forEach(property -> lines.append(property).append("=false\n"));

        if (lines.isEmpty()) {

            return "";
        }
        return SWITCHES_HEADER + lines;
    }

    /**
     * Every identifier a build may name.
     *
     * @return the identifiers, in versioning order.
     */
    static List<String> identifiers() {

        return ORDER;
    }

    /**
     * The classes whose presence on the compilation classpath selects a table under {@code auto}.
     *
     * @param  identifier the table's identifier.
     * @return            the qualified class names; any one of them selects the table.
     */
    static List<String> storeClasses(final String identifier) {

        return STORE_CLASSES.get(identifier);
    }

    /**
     * Resolves the tables the build selected.
     *
     * @param  environment the host compiler services, giving the options and the classpath.
     * @return             the selection.
     */
    static FrameworkSelection select(final SourceEnvironment environment) {

        return select(environment.options(), name -> environment.findType(name).isPresent());
    }

    /**
     * Resolves the tables the build selected.
     *
     * @param  options     the processor options.
     * @param  onClasspath tells whether a class is on the compilation classpath.
     * @return             the selection.
     */
    static FrameworkSelection select(final Map<String, String> options, final Predicate<String> onClasspath) {

        final List<String> problems = new ArrayList<>();
        final Set<String> chosen = chosen(options.get(OPTION), onClasspath, problems);
        final List<FrameworkScript> scripts = new ArrayList<>();

        for (final String identifier: ORDER) {

            if (chosen.contains(identifier)) {

                final FrameworkScript built = script(identifier, options, problems);

                if (built != null) {

                    scripts.add(built);
                    followUps(identifier, built).forEach(scripts::add);
                }
            }
        }
        return new FrameworkSelection(scripts, problems);
    }

    private static List<FrameworkScript> followUps(final String identifier, final FrameworkScript created) {

        if (PGVECTOR.equals(identifier)) {

            return List.of(PgVectorScript.tenantColumn(created));
        }
        return FOLLOW_UPS.getOrDefault(identifier, List.of())
            .stream()
            .map(fixed -> new FrameworkScript(identifier, fixed.description(), read(fixed.resource()), fixed.tables()))
            .toList();
    }

    private static Set<String> chosen(
        final @Nullable String option, final Predicate<String> onClasspath, final List<String> problems) {

        final Set<String> chosen = new LinkedHashSet<>();

        if (option != null) {

            for (final String raw: option.split(",")) {

                apply(raw.strip().toLowerCase(Locale.ROOT), chosen, onClasspath, problems);
            }
        }
        return chosen;
    }

    private static void apply(
        final String token, final Set<String> chosen, final Predicate<String> onClasspath,
        final List<String> problems) {

        if (AUTO.equals(token)) {

            ORDER.stream().filter(id -> STORE_CLASSES.get(id).stream().anyMatch(onClasspath)).forEach(chosen::add);
        } else if (token.startsWith(REMOVE)) {

            final String identifier = token.substring(REMOVE.length());

            if (known(identifier, problems)) {

                chosen.remove(identifier);
            }
        } else if (!token.isEmpty() && !NONE.equals(token) && known(token, problems)) {

            chosen.add(token);
        }
    }

    private static boolean known(final String identifier, final List<String> problems) {

        if (ORDER.contains(identifier)) {

            return true;
        }
        problems.add(OPTION_PREFIX
            + "names the framework table '"
            + identifier
            + "', which does not exist. The tables are "
            + String.join(", ", ORDER)
            + "; use auto for every module on the classpath, a leading '-' to remove one, or none.");
        return false;
    }

    private static @Nullable FrameworkScript script(
        final String identifier, final Map<String, String> options, final List<String> problems) {

        if (PGVECTOR.equals(identifier)) {

            return PgVectorScript.of(options, problems);
        }
        final FixedScript fixed = FIXED.get(identifier);

        return new FrameworkScript(identifier, fixed.description(), read(fixed.resource()), fixed.tables());
    }

    /**
     * The text of a script as the framework ships it.
     *
     * @param  resource the script's file name without its extension.
     * @return          the text, with a template's placeholders unresolved.
     */
    static String read(final String resource) {

        final String file = resource + SQL;
        final String name = SCRIPT_PREFIX + file;

        try (InputStream stream = FrameworkTables.class.getResourceAsStream(RESOURCE_DIRECTORY + file)) {

            if (stream == null) {

                throw new IllegalStateException(name + " is missing from the jar");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (final IOException unreadable) {

            throw new UncheckedIOException(name + " cannot be read", unreadable);
        }
    }

    /**
     * A script whose text is shipped as it is; its description is {@code create_} and the resource's name unless it
     * is given.
     *
     * @param  resource    the script's file name without its extension.
     * @param  description the script's name in the chain and in the lock.
     * @param  tables      the tables the script creates or changes.
     * @author             Malcolm Rozé
     * @since              0.9.0
     */
    private record FixedScript(String resource, String description, Set<String> tables) {

        /**
         * A script that creates its tables, named {@code create_} and the resource.
         *
         * @param resource the script's file name without its extension.
         * @param tables   the tables the script creates.
         */
        FixedScript(final String resource, final Set<String> tables) {

            this(resource, "create_" + resource, tables);
        }

        /**
         * A script creating the one table named like its resource.
         *
         * @param  resource the script's file name without its extension, also its table.
         * @return          the script.
         */
        static FixedScript single(final String resource) {

            return new FixedScript(resource, Set.of(resource));
        }

        /**
         * A script creating the table named like its resource and others.
         *
         * @param  resource the script's file name without its extension, also one of its tables.
         * @param  others   the other tables the script creates.
         * @return          the script.
         */
        static FixedScript withExtra(final String resource, final String... others) {

            final Set<String> tables = new HashSet<>(Set.of(others));
            tables.add(resource);

            return new FixedScript(resource, tables);
        }
    }
}
