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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the screens scaffolded once and then owned by the user.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeScreenOwnerGeneratorTest {

    /** The generated package. */
    private static final String PACKAGE_NAME = "com.example.company";

    /** The entity name. */
    private static final String ENTITY_NAME = "Company";

    /** The REST path. */
    private static final String PATH = "companies";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The generated multiplatform frontend subpackage. */
    private static final String COMPOSE_PACKAGE = ".frontend.compose";

    /** Prefix distinguishing a default screen from the scaffolded one delegating to it. */
    private static final String DEFAULT = "Default";

    /** The edit callback the gated screens must not offer. */
    private static final String ON_EDIT = "onEdit";

    /** The form screen's record identity, present only when the entity exposes an update. */
    private static final String FORM_ID_PARAMETER = "id: String? = null";

    @Test
    void shouldScaffoldTheOwnedScreensBesideTheStateHolder() {

        final ComposeScreenOwnerGenerator generator
            = new ComposeScreenOwnerGenerator(metadata(), StoreFileConfigs.none());

        assertThat(generator.packageName()).isEqualTo(PACKAGE_NAME + COMPOSE_PACKAGE);
        assertThat(generator.fileName()).isEqualTo("CompanyScreens.kt");
    }

    @Test
    void shouldDelegateEveryScaffoldedScreenToItsRegeneratedDefault() {

        final String source = new ComposeScreenOwnerGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(source).as("delegating keeps a screen tracking the entity until the user replaces its body")
            .contains("public fun CompanyListScreen(")
            .contains(DEFAULT + "CompanyListScreen(")
            .contains("public fun CompanyDetailScreen(")
            .contains(DEFAULT + "CompanyDetailScreen(")
            .contains("public fun CompanyFormScreen(")
            .contains(DEFAULT + "CompanyFormScreen(");
    }

    @Test
    void shouldImportEveryDefaultItDelegatesToFromTheGeneratedSubpackage() {

        final String source = new ComposeScreenOwnerGenerator(metadata(), StoreFileConfigs.none()).generate();

        final String prefix
            = "import " + PACKAGE_NAME + COMPOSE_PACKAGE + ComposeScreenGenerator.GENERATED_SUBPACKAGE + '.' + DEFAULT;

        assertThat(source).contains(prefix + "CompanyListScreen")
            .contains(prefix + "CompanyDetailScreen")
            .contains(prefix + "CompanyFormScreen");
    }

    @Test
    void shouldTellTheReaderTheScaffoldedFileIsTheirsToEdit() {

        final String source = new ComposeScreenOwnerGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(source).as("a file that is never regenerated must say so, or a reader assumes the opposite")
            .contains("written once and never regenerated")
            .doesNotContain("Do not edit");
    }

    @Test
    void shouldMatchTheDefaultSignatureWhenTheEntityExposesAnUpdate() {

        final String source = new ComposeScreenOwnerGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(source).as("a delegation whose signature differs from what it forwards to would not compile")
            .contains("onEdit: (String) -> Unit = {},")
            .contains("onEdit = onEdit,")
            .contains(FORM_ID_PARAMETER + ",")
            .contains("id = id,");
    }

    @Test
    void shouldOmitTheEditSeamFromTheScaffoldWhenTheEntityExposesNoUpdate() {

        final String source
            = new ComposeScreenOwnerGenerator(readOnlyWriteMetadata(), StoreFileConfigs.none()).generate();

        assertThat(source).doesNotContain(ON_EDIT).doesNotContain(FORM_ID_PARAMETER);
    }

    @Test
    void shouldHoldNoPresentationSoTheDefaultRemainsTheSingleSource() {

        final String source = new ComposeScreenOwnerGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(source).as("copying the default bodies here would freeze them at scaffold time")
            .doesNotContain("LazyColumn")
            .doesNotContain("OutlinedTextField")
            .doesNotContain("LoadState");
    }

    private static EntityMetadata metadata() {

        return metadata(CrudOperationSet.all());
    }

    private static EntityMetadata metadata(final CrudOperationSet operations) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(operations, PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static EntityMetadata readOnlyWriteMetadata() {

        return metadata(CrudOperationSet.of("SAVE", "FIND_BY_ID", "FIND_ALL"));
    }
}
