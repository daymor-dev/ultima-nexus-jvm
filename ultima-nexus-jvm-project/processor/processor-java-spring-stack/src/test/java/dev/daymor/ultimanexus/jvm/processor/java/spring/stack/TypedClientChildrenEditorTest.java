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
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the methods the typed Java client of a parent gets for its ordered-children editors, in the typed records of
 * the client contract.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TypedClientChildrenEditorTest {

    @Test
    void shouldReadTheEditorAsTypedRecord() {

        final String source = client(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(source).contains("public ClientChildEditor readBooksEditor(final UUID id)")
            .contains("ClientRequest.builder(ClientMethod.GET, \"shelves\", \"/shelves/{id}/books-editor\")")
            .contains(".pathVariable(\"id\", id)")
            .contains(".responseType(ClientChildEditor.class)");
    }

    @Test
    void shouldReplaceTheListWithTypedRowsAsTheBody() {

        final String source = client(ChildrenEditorFixtures.shelfWithEditor());

        assertThat(source).contains("public ClientChildEditor replaceBooksEditor(final UUID id,")
            .contains("final List<ClientChildRow> body)")
            .contains("ClientRequest.builder(ClientMethod.PUT, \"shelves\", \"/shelves/{id}/books-editor\")")
            .contains(".body(body)");
    }

    @Test
    void shouldAddNoEditorMethodToParentDeclaringNoEditor() {

        assertThat(client(ChildrenEditorFixtures.shelfWithoutEditor())).doesNotContain("Editor")
            .doesNotContain("ClientChild");
    }

    private static String client(final EntityMetadata metadata) {

        return new TypedClientGenerator(metadata, "test.Processor", "shelves", "", QueryConfig.disabled(),
            ProjectionConfig.disabled(), StoreFileConfigs.none()).generate().toString();
    }
}
