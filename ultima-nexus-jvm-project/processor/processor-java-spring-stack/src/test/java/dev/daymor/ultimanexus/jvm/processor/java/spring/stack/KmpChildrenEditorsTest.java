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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link KmpChildrenEditors} and the client it adds to a parent that declared the editor.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpChildrenEditorsTest {

    @Test
    void shouldFindTheCollectionsDeclaringTheEditor() {

        assertThat(KmpChildrenEditors.of(ChildrenEditorFixtures.shelfWithEditor()))
            .containsExactly(new KmpChildrenEditors("books"));
        assertThat(KmpChildrenEditors.of(ChildrenEditorFixtures.shelfWithoutEditor())).isEmpty();
    }

    @Test
    void shouldReadTheWholeEditorFromTheEndpointTheChildStackServes() {

        final String source = client(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(source).contains("public suspend fun readBooksEditor(")
            .contains("): KmpChildEditor? {")
            .contains("method = KmpHttpMethod.GET,")
            .contains("pathTemplate = \"/shelves/{id}/books-editor\",")
            .contains("pathVariables = mapOf(\"id\" to id),")
            .contains("return transport.sendForObject<KmpChildEditor>(request)");
    }

    @Test
    void shouldReplaceTheListWithRowsAsTheBody() {

        final String source = client(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(source).contains("public suspend fun replaceBooksEditor(")
            .contains("rows: List<KmpChildRow>,")
            .contains("method = KmpHttpMethod.PUT,")
            .contains("body = encodedBody(rows),");
    }

    @Test
    void shouldImportTheEditorTypesOnlyWhenTheEntityHasAnEditor() {

        assertThat(client(ChildrenEditorFixtures.shelfWithEditor()))
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpChildEditor\n")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpChildRow\n");
        assertThat(client(ChildrenEditorFixtures.shelfWithoutEditor())).doesNotContain("KmpChild")
            .doesNotContain("-editor");
    }

    @Test
    void shouldRenderOneReadAndOneReplacePerEditor() {

        final String source = client(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(source.split("public suspend fun ")).filteredOn(part -> part.contains("Editor(")).hasSize(2);
    }

    private static String client(final EntityMetadata metadata) {

        return new KmpClientGenerator(metadata, "shelves", "", QueryConfig.disabled(), ProjectionConfig.disabled(),
            ClientCapabilities.none()).generate();
    }
}
