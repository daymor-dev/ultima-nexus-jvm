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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link KmpOutput}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpOutputTest {

    /** The multiplatform source root fixture. */
    private static final String ROOT = "build/kmp/commonMain/kotlin";

    /** The generated package fixture. */
    private static final String PACKAGE = "com.example.client";

    /** The generated file-name fixture. */
    private static final String FILE = "CompanyClient.kt";

    /** The rendered source fixture, already in the shape the output writes. */
    private static final String SOURCE = "package com.example.client\n\npublic class CompanyClient\n";

    /** The user-owned source root fixture scaffolds go to. */
    private static final String SCAFFOLD_ROOT = "client/src/commonMain/kotlin";

    /** The root package segment of {@link #PACKAGE}, as a directory name. */
    private static final String COM = "com";

    /** An absolute source root. */
    private static final String ANDROID_ROOT = "/android/src/main/kotlin";

    /** The desktop source set. */
    private static final String JVM_MAIN = "jvmMain";

    /** The middle package segment of {@link #PACKAGE}, as a directory name. */
    private static final String EXAMPLE = "example";

    /** The last package segment of {@link #PACKAGE}, as a directory name. */
    private static final String CLIENT = "client";

    @Test
    void shouldBeInactiveWhenOptionIsAbsent() {

        final KmpOutput output = KmpOutput.forOptions(Map.of());

        assertThat(output.isActive()).isFalse();
        assertThat(output.root()).isEmpty();
    }

    @Test
    void shouldBeInactiveWhenOptionIsBlank() {

        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, "   "));

        assertThat(output.isActive()).isFalse();
    }

    @Test
    void shouldBeActiveWhenOptionNamesTheRoot() {

        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT));

        assertThat(output.isActive()).isTrue();
        assertThat(output.root()).contains(Path.of(ROOT));
    }

    @Test
    void shouldWriteNothingWhenInactive() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(), writer);

        assertThat(output.write(PACKAGE, FILE, SOURCE)).isEmpty();
        assertThat(writer.writes()).isEmpty();
    }

    @Test
    void shouldWriteUnderThePackageDirectoryWhenActive() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT), writer);

        final Path expected = Path.of(ROOT, COM, EXAMPLE, CLIENT, FILE);

        assertThat(output.write(PACKAGE, FILE, SOURCE)).contains(expected);
        assertThat(writer.writes()).containsExactly(Map.entry(expected, SOURCE));
    }

    @Test
    void shouldWriteAtTheRootWhenPackageIsEmpty() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT), writer);

        assertThat(output.write("", FILE, SOURCE)).contains(Path.of(ROOT, FILE));
    }

    @Test
    void shouldScaffoldTheFileWhenNothingOccupiesThePath() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT), writer);

        final Path expected = Path.of(ROOT, COM, EXAMPLE, CLIENT, FILE);

        assertThat(output.writeOnce(PACKAGE, FILE, SOURCE)).contains(expected);
        assertThat(writer.writes()).containsExactly(Map.entry(expected, SOURCE));
    }

    @Test
    void shouldLeaveTheFileUntouchedWhenItAlreadyExists() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT), writer);
        output.writeOnce(PACKAGE, FILE, SOURCE);

        final String edited = SOURCE + "\n// hand-written\n";

        assertThat(output.writeOnce(PACKAGE, FILE, edited)).isEmpty();
        assertThat(writer.writes()).containsExactly(Map.entry(Path.of(ROOT, COM, EXAMPLE, CLIENT, FILE), SOURCE));
    }

    @Test
    void shouldOverwriteTheFileWhenWrittenThroughThePlainWrite() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT), writer);
        output.write(PACKAGE, FILE, SOURCE);

        final String regenerated = SOURCE + "\n// regenerated\n";
        output.write(PACKAGE, FILE, regenerated);

        assertThat(writer.writes()).containsExactly(Map.entry(Path.of(ROOT, COM, EXAMPLE, CLIENT, FILE), regenerated));
    }

    @Test
    void shouldScaffoldNothingWhenInactive() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(), writer);

        assertThat(output.writeOnce(PACKAGE, FILE, SOURCE)).isEmpty();
        assertThat(writer.writes()).isEmpty();
    }

    @Test
    void shouldScaffoldUnderTheScaffoldRootWhenOneIsNamed() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output
            = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT, KmpOutput.SCAFFOLD_OPTION, SCAFFOLD_ROOT), writer);

        assertThat(output.writeOnce(PACKAGE, FILE, SOURCE))
            .contains(Path.of(SCAFFOLD_ROOT, COM, EXAMPLE, CLIENT, FILE));
        assertThat(output.write(PACKAGE, FILE, SOURCE)).contains(Path.of(ROOT, COM, EXAMPLE, CLIENT, FILE));
    }

    @Test
    void shouldImportTheQualifiedTypesOfKotlinSource() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT), writer);

        output.write(PACKAGE, FILE, "package com.example.client\n\nval team: com.example.dto.TeamDto? = null\n");

        assertThat(writer.writes().values()).containsExactly(
            "package com.example.client\n\nimport com.example.dto.TeamDto\n\nval team: TeamDto? = null\n");
    }

    @Test
    void shouldLeaveSourceThatIsNotKotlinAsRendered() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT), writer);
        final String notes = "package com.example.client\nsee com.example.dto.TeamDto\n";

        output.write(PACKAGE, "notes.txt", notes);

        assertThat(writer.writes().values()).containsExactly(notes);
    }

    @Test
    void shouldTrimSurroundingWhitespaceFromTheOption() {

        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, "  " + ROOT + "  "));

        assertThat(output.root()).contains(Path.of(ROOT));
    }

    @Test
    void shouldScaffoldIntoSiblingSourceSetOfCommonScaffoldRoot() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output
            = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT, KmpOutput.SCAFFOLD_OPTION, SCAFFOLD_ROOT), writer);

        final Path expected = Path.of("client/src/jvmMain/kotlin", COM, EXAMPLE, CLIENT, FILE);

        assertThat(output.writeOnceInSourceSet(JVM_MAIN, new KmpOutput.Scaffold(PACKAGE, FILE, SOURCE)))
            .contains(expected);
        assertThat(output.writeOnceInSourceSet(JVM_MAIN, new KmpOutput.Scaffold(PACKAGE, FILE, "other"))).isEmpty();
    }

    @Test
    void shouldScaffoldNoSiblingWhenScaffoldRootIsNotCommonSourceSet() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput
            .forOptions(Map.of(KmpOutput.OPTION, ROOT, KmpOutput.SCAFFOLD_OPTION, "client/elsewhere"), writer);

        assertThat(output.sourceSetRoot(JVM_MAIN)).isNull();
        assertThat(output.writeOnceInSourceSet(JVM_MAIN, new KmpOutput.Scaffold(PACKAGE, FILE, SOURCE))).isEmpty();
        assertThat(writer.writes()).isEmpty();
    }

    @Test
    void shouldRefuseSourceSetNameThatIsNotIdentifier() {

        final KmpOutput output = KmpOutput.forOptions(
            Map.of(KmpOutput.OPTION, ROOT, KmpOutput.SCAFFOLD_OPTION, SCAFFOLD_ROOT), new RecordingKmpOutputWriter());
        final KmpOutput.Scaffold file = new KmpOutput.Scaffold(PACKAGE, FILE, SOURCE);

        assertThatThrownBy(() -> output.writeOnceInSourceSet("../etc", file))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldScaffoldUnderAnExplicitRoot() {

        final RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
        final KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, ROOT), writer);

        assertThat(output.writeOnceAt(Path.of(ANDROID_ROOT), new KmpOutput.Scaffold(PACKAGE, FILE, SOURCE)))
            .contains(Path.of(ANDROID_ROOT, COM, EXAMPLE, CLIENT, FILE));
    }
}
