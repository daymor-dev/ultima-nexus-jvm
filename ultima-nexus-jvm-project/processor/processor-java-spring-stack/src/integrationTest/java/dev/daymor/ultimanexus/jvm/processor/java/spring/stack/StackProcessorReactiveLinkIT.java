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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the link surface a reactive stack generates.
 *
 * <p>
 * The reactive backend streams rows and has the controller assemble the page
 * envelope, which is a different shape from the blocking backends and has its own
 * failure modes: a total taken from the slice rather than from the set, and an
 * empty id list rendered into SQL as {@code IN ()}. Both are properties of the
 * emitted source, so both are pinned against the real compiler here.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorReactiveLinkIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PKG_PATH = "test/model";

    /** Test package name. */
    private static final String PKG = "test.model";

    /** Java file extension. */
    private static final String JAVA = ".java";

    /** The owning source type. */
    private static final String TRACK = "TestTrack";

    /** The related source type. */
    private static final String TAG = "TestTag";

    /** The generated reactive link controller. */
    private static final String LINK_CONTROLLER = "/TestTrackTestTagLinkController";

    /** The generated reactive link output port. */
    private static final String OUTPUT_PORT = "/TestTrackTestTagOutputPort";

    /** The count backing a linked page's reported total. */
    private static final String COUNT_LINKED = "countAllLinked";

    /** A filter on a collection member, which needs a join. */
    private static final String TAGS_ID_EQ = "tagsIdEq";

    /** A filter on a collection's size, which needs an aggregate subquery. */
    private static final String TAGS_SIZE_EQ = "tagsSizeEq";

    /** The generated reactive link service. */
    private static final String SERVICE = "/TestTrackTestTagService";

    @Test
    void shouldReportTheWholeLinkedSetAsTheTotalNotThePageSize() throws IOException {

        final String controller = generateAndRead(LINK_CONTROLLER);

        // A total equal to the slice's length makes totalPages 1 always, which stops every pager —
        // the HATEOAS links and the generated list alike — at the first page of a larger set.
        assertThat(controller).contains(COUNT_LINKED + "(id)")
            .contains("both.getT2()")
            .doesNotContain("(long) rows.size()");
    }

    @Test
    void shouldCarryTheCountThroughTheServiceToTheOutputPort() throws IOException {

        assertThat(generateAndRead(SERVICE)).contains(COUNT_LINKED);
        assertThat(generateAndRead(OUTPUT_PORT)).contains(COUNT_LINKED);
    }

    @Test
    void shouldAnswerEmptyRatherThanRenderAnEmptyInListIntoSql() throws IOException {

        final String outputPort = generateAndRead(OUTPUT_PORT);

        // Postgres rejects "IN ()" outright, and a freshly created record with no links is the
        // common case rather than an edge one.
        assertThat(outputPort).contains("ids.isEmpty()").contains("Flux.empty()").contains("Mono.just(0L)");
    }

    @Test
    void shouldOmitEveryFilterTheReactiveBackendCannotRender() throws IOException {

        final String filterRequest = generateAndRead("/TestTrackFilterRequest");

        // R2DBC issues no joins and its criteria have no subquery form, so a criterion on a
        // collection, on its size, or reached through an inverse side has nothing to render into.
        // Offering it made a filtered read answer the whole table on one path and name a column that
        // does not exist on another.
        assertThat(filterRequest).doesNotContain(TAGS_ID_EQ)
            .doesNotContain(TAGS_SIZE_EQ)
            .doesNotContain("tagsIsEmpty")
            .contains("titleEq");
    }

    @Test
    void shouldNotOfferTheClientFiltersTheServerNeverBinds() throws IOException {

        final String client = generateAndRead("/client/TestTrackClient");

        // A parameter the server never binds is a filter the client believes it applied, and an
        // unfiltered 200 is indistinguishable from a filtered one.
        assertThat(client).doesNotContain(TAGS_ID_EQ).doesNotContain(TAGS_SIZE_EQ);
    }

    private static String generateAndRead(final String generatedSimpleName) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(Files.createTempDirectory("reactive-link-it"));
        STACK.compile(paths, writeSource(paths, TRACK, trackSource()), writeSource(paths, TAG, tagSource()));
        final Path generated = paths.generated(PKG_PATH + generatedSimpleName + JAVA);
        assertThat(generated).exists();
        return Files.readString(generated);
    }

    private static String trackSource() {

        final String relImport = "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;\n"
            + "import java.util.Set;\n";

        return reactiveRecord(TRACK,
            "    @Nullable UUID id,\n"
                + "    @Nullable String title,\n"
                + "    @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {"
                + "RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT})\n"
                + "    @Nullable Set<"
                + TAG
                + "> tags\n",
            relImport);
    }

    private static String tagSource() {

        return reactiveRecord(TAG, "    @Nullable UUID id,\n    @Nullable String label\n", "");
    }

    private static String reactiveRecord(final String name, final String components, final String extraImports) {

        return "package "
            + PKG
            + ";\n\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;\n"
            + extraImports
            + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n"
            + "@GenerateStack\n@PersistR2dbc\n@ExposeReactiveRest\n@Queryable(filterable = true)\n"
            + "@GenerateClient(service = \"library\")\n"
            + "public record "
            + name
            + "(\n"
            + components
            + ") implements Identifiable<UUID> {\n\n"
            + "    @Override\n"
            + "    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n    }\n}\n";
    }

    private static Path writeSource(final CompilationPaths paths, final String name, final String source)
        throws IOException {

        return paths.writeSource(PKG_PATH + "/" + name + JAVA, source);
    }
}
