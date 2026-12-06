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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the patch reader over a language-neutral declaration.
 *
 * <p>
 * The narrowing rule is the subtle part: writing {@code value} alone narrows
 * {@code allowed} to that one strategy, while writing {@code allowed} too
 * suppresses the narrowing. Both directions are asserted, because getting
 * either wrong silently changes which PATCH media types an entity accepts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NeutralPatchInfoReaderTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The patch annotation's fully qualified name. */
    private static final String PATCH_FQN = "dev.daymor.ultimanexus.jvm.annotation.Patch";

    /** The attribute naming the default strategy. */
    private static final String VALUE_ATTR = "value";

    /** The attribute listing the permitted strategies. */
    private static final String ALLOWED_ATTR = "allowed";

    /** The JSON-patch strategy constant name. */
    private static final String JSON_PATCH = "JSON_PATCH";

    /** The merge-patch strategy constant name. */
    private static final String MERGE_PATCH = "MERGE_PATCH";

    /** A representative operations ceiling. */
    private static final int MAX_OPS = 50;

    /** The label naming the enclosing annotation's operations attribute. */
    private static final String OPERATIONS_LABEL = "@GenerateStack(operations)";

    private static FakeSourceType typeCarrying(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    @Test
    void shouldResolveDefaultsWhenAnnotationAbsent() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final PatchInfo info = SourcePatchInfoReader.read(typeCarrying(), PATCH_FQN, environment);

        assertThat(info).isEqualTo(PatchInfo.defaults());
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAllowEveryStrategyWhenNoAttributeWritten() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final PatchInfo info
            = SourcePatchInfoReader.read(typeCarrying(FakeSourceAnnotation.of(PATCH_FQN)), PATCH_FQN, environment);

        assertThat(info.defaultStrategy()).isEqualTo(PatchStrategy.MERGE_DTO);
        assertThat(info.allowed()).containsExactlyInAnyOrder(PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH,
            PatchStrategy.JSON_PATCH);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldNarrowAllowedToValueWhenOnlyValueWritten() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation patch = FakeSourceAnnotation.of(PATCH_FQN).with(VALUE_ATTR, JSON_PATCH);

        final PatchInfo info = SourcePatchInfoReader.read(typeCarrying(patch), PATCH_FQN, environment);

        assertThat(info.defaultStrategy()).isEqualTo(PatchStrategy.JSON_PATCH);
        assertThat(info.allowed()).containsExactly(PatchStrategy.JSON_PATCH);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldNotNarrowWhenAllowedIsWrittenToo() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation patch = FakeSourceAnnotation.of(PATCH_FQN)
            .with(VALUE_ATTR, JSON_PATCH)
            .with(ALLOWED_ATTR, List.of(JSON_PATCH, MERGE_PATCH));

        final PatchInfo info = SourcePatchInfoReader.read(typeCarrying(patch), PATCH_FQN, environment);

        assertThat(info.allowed()).containsExactlyInAnyOrder(PatchStrategy.JSON_PATCH, PatchStrategy.MERGE_PATCH);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldReportErrorWhenDefaultStrategyIsNotAllowed() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation patch
            = FakeSourceAnnotation.of(PATCH_FQN).with(VALUE_ATTR, JSON_PATCH).with(ALLOWED_ATTR, List.of(MERGE_PATCH));

        final PatchInfo info = SourcePatchInfoReader.read(typeCarrying(patch), PATCH_FQN, environment);

        assertThat(info).isEqualTo(PatchInfo.defaults());
        assertThat(environment.recorded().errors()).hasSize(1);
        assertThat(environment.recorded().errors().getFirst()).contains("must appear in @Patch.allowed");
    }

    @Test
    void shouldFallBackToEveryStrategyWhenAllowedIsWrittenEmpty() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation patch = FakeSourceAnnotation.of(PATCH_FQN).with(ALLOWED_ATTR, List.of());

        final PatchInfo info = SourcePatchInfoReader.read(typeCarrying(patch), PATCH_FQN, environment);

        assertThat(info.allowed()).containsExactlyInAnyOrder(PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH,
            PatchStrategy.JSON_PATCH);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldReadBehaviourAttributesWhenWritten() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation patch = FakeSourceAnnotation.of(PATCH_FQN)
            .with("mergeNullSemantic", "IGNORE")
            .with("pointerCheck", "LENIENT")
            .with("maxOperationsPerRequest", MAX_OPS);

        final PatchInfo info = SourcePatchInfoReader.read(typeCarrying(patch), PATCH_FQN, environment);

        assertThat(info.mergeNullSemantic()).isEqualTo(MergeNullSemantic.IGNORE);
        assertThat(info.pointerCheck()).isEqualTo(PointerCheck.LENIENT);
        assertThat(info.maxOperationsPerRequest()).isEqualTo(MAX_OPS);
        assertThat(info.maxArrayGrowthPerRequest()).isEqualTo(-1);
    }

    @Test
    void shouldNoteWhenPatchAnnotationIsOrphaned() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceType type = typeCarrying(FakeSourceAnnotation.of(PATCH_FQN));

        SourcePatchInfoReader.noteIfOrphaned(type, PATCH_FQN, environment, OPERATIONS_LABEL);

        assertThat(environment.recorded().notes()).hasSize(1);
        assertThat(environment.recorded().notes().getFirst()).contains("has no effect");
    }

    @Test
    void shouldStayQuietWhenPatchAnnotationIsAbsent() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        SourcePatchInfoReader.noteIfOrphaned(typeCarrying(), PATCH_FQN, environment, OPERATIONS_LABEL);

        assertThat(environment.recorded().notes()).isEmpty();
    }
}
