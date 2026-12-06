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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link KotlinImportOrganizer}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinImportOrganizerTest {

    /** The package line every fixture opens with, followed by the blank line the organizer keeps. */
    private static final String HEADER = "package com.example.dto\n\n";

    /** A type in another package, the case that needs an import. */
    private static final String REFERENCE = "dev.daymor.ultimanexus.kmp.client.KmpReference";

    /** The keyword an import line starts with. */
    private static final String IMPORT = "import ";

    /** A property declaration awaiting its type. */
    private static final String TEAM = "val team: ";

    /** The nullable default the fixture properties end with. */
    private static final String NULLABLE_DEFAULT = "? = null\n";

    /** The first of two property declarations. */
    private static final String FIRST = "val a: ";

    /** The second of two property declarations. */
    private static final String SECOND = "val b: ";

    /** The end of a property line typed by the simple name. */
    private static final String SIMPLE_TYPE_LINE = "KmpReference\n";

    /** Both properties typed by the simple name. */
    private static final String BOTH_SIMPLE = FIRST + SIMPLE_TYPE_LINE + SECOND + SIMPLE_TYPE_LINE;

    /** The import {@link #REFERENCE} gets. */
    private static final String REFERENCE_IMPORT = IMPORT + REFERENCE + "\n\n";

    @Test
    void shouldImportQualifiedTypeAndNameItSimply() {

        final String organized = KotlinImportOrganizer.organize(HEADER + TEAM + REFERENCE + NULLABLE_DEFAULT);

        assertThat(organized).isEqualTo(HEADER + REFERENCE_IMPORT + "val team: KmpReference? = null\n");
    }

    @Test
    void shouldNameTypeOfSamePackageSimplyWithoutImport() {

        final String organized = KotlinImportOrganizer.organize(HEADER + "val order: com.example.dto.OrderDto\n");

        assertThat(organized).isEqualTo(HEADER + "val order: OrderDto\n");
    }

    @Test
    void shouldNameDefaultImportedTypeSimplyWithoutImport() {

        final String organized = KotlinImportOrganizer.organize(HEADER + "val ids: kotlin.collections.List<Int>\n");

        assertThat(organized).isEqualTo(HEADER + "val ids: List<Int>\n");
    }

    @Test
    void shouldImportTypeOnceHoweverOftenItIsNamed() {

        final String organized
            = KotlinImportOrganizer.organize(HEADER + FIRST + REFERENCE + "\nval b: " + REFERENCE + "\n");

        assertThat(organized).isEqualTo(HEADER + REFERENCE_IMPORT + BOTH_SIMPLE);
    }

    @Test
    void shouldReuseAnImportTheSourceAlreadyHas() {

        final String organized = KotlinImportOrganizer
            .organize(HEADER + IMPORT + REFERENCE + "\n\nval a: KmpReference\nval b: " + REFERENCE + "\n");

        assertThat(organized).isEqualTo(HEADER + REFERENCE_IMPORT + BOTH_SIMPLE);
    }

    @Test
    void shouldKeepTheQualifiedNameWhenAnImportAlreadyTakesTheSimpleOne() {

        final String organized
            = KotlinImportOrganizer.organize(HEADER + "import com.other.KmpReference\n\nval b: " + REFERENCE + "\n");

        assertThat(organized).contains(SECOND + REFERENCE).doesNotContain(IMPORT + REFERENCE);
    }

    @Test
    void shouldKeepTheQualifiedNameWhenTheSimpleOneIsAlreadyUsedUnqualified() {

        final String organized
            = KotlinImportOrganizer.organize(HEADER + "class KmpReference\n\nval b: " + REFERENCE + "\n");

        assertThat(organized).contains(SECOND + REFERENCE).doesNotContain(IMPORT);
    }

    @Test
    void shouldImportOnlyFirstOfTwoTypesSharingSimpleName() {

        final String organized
            = KotlinImportOrganizer.organize(HEADER + FIRST + REFERENCE + "\nval b: com.other.KmpReference\n");

        assertThat(organized)
            .isEqualTo(HEADER + REFERENCE_IMPORT + "val a: KmpReference\nval b: com.other.KmpReference\n");
    }

    @Test
    void shouldLeaveCommentsAndStringsAsWritten() {

        final String body = "// see "
            + REFERENCE
            + "\n/* and "
            + REFERENCE
            + " */\nval s = \""
            + REFERENCE
            + " ${\""
            + REFERENCE
            + "\"}\"\n";

        assertThat(KotlinImportOrganizer.organize(HEADER + body)).isEqualTo(HEADER + body);
    }

    @Test
    void shouldNormalizeAnIndentedAndOverSpacedHeader() {

        final String organized = KotlinImportOrganizer
            .organize("package com.example.dto\n\n\n    import b.c.Second\nimport a.b.First\n\n\n\nval x = 1\n");

        assertThat(organized).isEqualTo(HEADER + "import a.b.First\nimport b.c.Second\n\nval x = 1\n");
    }

    @Test
    void shouldImportOuterTypeOfNestedOne() {

        final String organized = KotlinImportOrganizer.organize(HEADER + "val s: dev.daymor.store.SyncState.Pending\n");

        assertThat(organized).isEqualTo(HEADER + "import dev.daymor.store.SyncState\n\nval s: SyncState.Pending\n");
    }

    @Test
    void shouldLeaveSourceWithoutPackageAsRendered() {

        final String script = TEAM + REFERENCE + NULLABLE_DEFAULT;

        assertThat(KotlinImportOrganizer.organize(script)).isEqualTo(script);
    }
}
