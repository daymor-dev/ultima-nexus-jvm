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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@code files reconcile} command: its defaults do nothing destructive, its options reach the
 * reconciler, and its exit status tells a script what happened.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReconcileCommandTest {

    /** The instant "now" is fixed at. */
    private static final Instant NOW = Instant.parse("2026-10-31T12:00:00Z");

    /** A file written long before any grace period. */
    private static final Instant OLD = NOW.minus(Duration.ofDays(30));

    /** A file written five minutes ago. */
    private static final Instant JUST_NOW = NOW.minus(Duration.ofMinutes(5));

    /** The bucket of the tests. */
    private static final String BUCKET = "track";

    /** A key no row records. */
    private static final String ORPHAN = "orphan";

    /** A key a row records. */
    private static final String KEPT = "kept";

    /** A key some other file has. */
    private static final String ELSEWHERE = "elsewhere";

    /** The option removing orphans. */
    private static final String DELETE = "--delete";

    /** The option naming the grace period. */
    private static final String GRACE_OPTION = "--grace-period";

    /** The option naming the report format. */
    private static final String FORMAT_OPTION = "--format";

    /** A bucket nobody declares. */
    private static final String NOPE = "nope";

    /** The attachment's name in reports. */
    private static final String TRACK_NAME = "Track";

    /** Why the store cannot be read. */
    private static final String UNREACHABLE = "store unreachable";

    /** The subcommand word. */
    private static final String RECONCILE = "reconcile";

    /** The table of the bucket. */
    private static final FileKeyTable TABLE = AttachmentDeclarations.table("track_file");

    /** The store. */
    private final FakeInventory inventory = new FakeInventory();

    /** The tables. */
    private final FakeReferences references = new FakeReferences();

    /** Standard output of the command. */
    private final StringWriter out = new StringWriter();

    /** Standard error of the command. */
    private final StringWriter err = new StringWriter();

    @Test
    void withoutAnyOptionItOnlyReportsAndExitsWithOneWhenOrphansRemain() {

        inventory.put(BUCKET, ORPHAN, OLD).put(BUCKET, KEPT, OLD);
        references.row(TABLE, "1", KEPT);

        final int status = execute(RECONCILE);

        assertThat(status).isEqualTo(ReconcileCommand.FINDINGS);
        assertThat(out.toString()).contains("dry run").contains("orphan reported track/orphan");
        assertThat(inventory.removed()).isEmpty();
    }

    @Test
    void exitsWithZeroWhenTheStoreAndTheTablesAgree() {

        inventory.put(BUCKET, KEPT, OLD);
        references.row(TABLE, "1", KEPT);

        assertThat(execute(RECONCILE)).isEqualTo(ReconcileCommand.CLEAN);
    }

    @Test
    void deleteRemovesTheOrphansOlderThanTheDefaultGracePeriodOnly() {

        inventory.put(BUCKET, ORPHAN, OLD).put(BUCKET, "inflight", JUST_NOW).put(BUCKET, KEPT, OLD);
        references.row(TABLE, "1", KEPT);

        final int status = execute(RECONCILE, DELETE);

        assertThat(inventory.removed()).containsExactly(BUCKET + "/" + ORPHAN);
        assertThat(status).isEqualTo(ReconcileCommand.CLEAN);
        assertThat(out.toString()).contains("orphan deleted track/orphan").contains("DELETE orphans older than PT24H");
    }

    @Test
    void theGracePeriodIsConfigurable() {

        inventory.put(BUCKET, "recent", JUST_NOW);
        references.row(TABLE, "1", ELSEWHERE);

        execute(RECONCILE, DELETE, GRACE_OPTION, "PT1H");
        assertThat(inventory.removed()).isEmpty();

        execute(RECONCILE, DELETE, "--grace-period=PT2M");
        assertThat(inventory.removed()).containsExactly(BUCKET + "/recent");
    }

    @Test
    void badGracePeriodsAreUsageErrors() {

        assertThat(execute(RECONCILE, GRACE_OPTION, "tomorrow")).isEqualTo(2);
        assertThat(err.toString()).contains("not an ISO-8601 duration");
        assertThat(execute(RECONCILE, DELETE, GRACE_OPTION, "PT0S")).isEqualTo(2);
        assertThat(err.toString()).contains("at least PT1M");
        assertThat(inventory.removed()).isEmpty();
    }

    @Test
    void unknownBucketsAreUsageErrors() {

        assertThat(execute(RECONCILE, "--bucket", NOPE)).isEqualTo(2);
        assertThat(err.toString()).contains(NOPE);
    }

    @Test
    void jsonFormatWritesJsonOnly() {

        inventory.put(BUCKET, ORPHAN, OLD);
        references.row(TABLE, "1", ELSEWHERE);

        execute(RECONCILE, FORMAT_OPTION, "JSON");

        assertThat(out.toString()).startsWith("{\"dryRun\":true").contains("\"key\":\"orphan\"");
        assertThat(execute(RECONCILE, FORMAT_OPTION, "yaml")).isEqualTo(2);
    }

    @Test
    void aRefusedBucketOrFailedRemovalExitsWithThree() {

        inventory.put(BUCKET, ORPHAN, OLD);

        assertThat(execute(RECONCILE, DELETE)).isEqualTo(ReconcileCommand.FAILED);
        assertThat(out.toString()).contains("refused track");
        assertThat(inventory.removed()).isEmpty();

        assertThat(execute(RECONCILE, DELETE, "--allow-empty-tables")).isEqualTo(ReconcileCommand.CLEAN);
        assertThat(inventory.removed()).containsExactly(BUCKET + "/" + ORPHAN);
    }

    @Test
    void aStoreFailureExitsWithThreeAndSaysWhy() {

        final FailingInventory failing = new FailingInventory();
        final FileReconciler reconciler = new FileReconciler(failing, references,
            List.of(AttachmentDeclarations.attachment(TRACK_NAME, BUCKET, TABLE)), Clock.fixed(NOW, ZoneOffset.UTC));
        final CommandLine line = commandLine(reconciler);

        assertThat(line.execute(RECONCILE)).isEqualTo(ReconcileCommand.FAILED);
        assertThat(err.toString()).contains(UNREACHABLE);
    }

    @Test
    void theGroupAloneShowsUsageAndExitsWithTwo() {

        assertThat(execute()).isEqualTo(2);
        assertThat(out.toString()).contains(RECONCILE);
    }

    private int execute(final String... arguments) {

        final FileReconciler reconciler = new FileReconciler(inventory, references,
            List.of(AttachmentDeclarations.attachment(TRACK_NAME, BUCKET, TABLE)), Clock.fixed(NOW, ZoneOffset.UTC));

        return commandLine(reconciler).execute(arguments);
    }

    private CommandLine commandLine(final FileReconciler reconciler) {

        final CommandLine.IFactory factory = new CommandLine.IFactory() {

            @Override
            public <K> K create(final Class<K> type) throws Exception {

                if (type == ReconcileCommand.class) {

                    return type.cast(new ReconcileCommand(reconciler));
                }
                return CommandLine.defaultFactory().create(type);
            }
        };
        final CommandLine line = new CommandLine(new FilesCommand(), factory);

        line.setOut(new PrintWriter(out));
        line.setErr(new PrintWriter(err));
        return line;
    }

    /** A store that cannot be read. */
    private static final class FailingInventory extends FakeInventory {

        @Override
        public java.util.stream.Stream<StoredObject> list(final String bucket) {

            throw new FileStorageException(UNREACHABLE);
        }
    }
}
