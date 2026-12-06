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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ClientFilePlanner}, verifying that a {@code @StoreFile}
 * entity contributes the upload / download / delete file operations and a
 * store-free entity contributes none.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientFilePlannerTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the entity. */
    private static final String ENTITY_NAME = "Dossier";

    /** The UUID id type the entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The REST path the entity is exposed at. */
    private static final String PATH = "/dossiers";

    /** The upload client-method name. */
    private static final String UPLOAD = "uploadFile";

    /** The attachment-listing client-method name. */
    private static final String LIST = "listFiles";

    /** The listing's element type. */
    private static final String STORED_FILE = "dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile";

    /** The many-owner attachment-listing client-method name. */
    private static final String LIST_BY_OWNERS = "listFilesByOwners";

    /** The files sub-resource collection path. */
    private static final String FILES_PATH = "/{id}/files";

    /** The download client-method name. */
    private static final String DOWNLOAD = "downloadFile";

    /** The delete client-method name. */
    private static final String DELETE = "deleteFile";

    /** The resolve-only companion of the download. */
    private static final String FILE_URL = "fileUrl";

    /** The name the second attachment is declared under. */
    private static final String ARTWORK = "artwork";

    /** That attachment's own collection path. */
    private static final String ARTWORK_PATH = "/{id}/" + ARTWORK;

    /** And the path addressing one of its files. */
    private static final String ARTWORK_FILE_PATH = ARTWORK_PATH + "/{fileId}";

    @Test
    void shouldPlanUploadListDownloadDeleteWhenStoreFileEnabled() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientFilePlanner.plan(operations, metadata(), StoreFileConfigs.of(defaultAttachment()));

        assertThat(operations).extracting(ClientOperationDescriptor::methodName)
            .containsExactly(UPLOAD, LIST, LIST_BY_OWNERS, DOWNLOAD, FILE_URL, DELETE);
    }

    @Test
    void shouldPlanTheListingAsAnAttachmentCollection() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientFilePlanner.plan(operations, metadata(), StoreFileConfigs.of(defaultAttachment()));

        final ClientOperationDescriptor list
            = operations.stream().filter(operation -> LIST.equals(operation.methodName())).findFirst().orElseThrow();
        assertThat(list.method()).as("the listing reads").isEqualTo("GET");
        assertThat(list.pathTemplate()).as("the listing targets the files collection").isEqualTo(FILES_PATH);
        assertThat(list.requestBodyType()).as("a listing sends no body").isNull();
        assertThat(list.elementType()).as("the listing decodes StoredFile rows").hasToString(STORED_FILE);
        assertThat(list.pathParameters()).as("the listing is scoped to the owner only").hasSize(1);
    }

    @Test
    void shouldPlanTheManyOwnerListingAsOneRequestWithRepeatedQueryKey() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientFilePlanner.plan(operations, metadata(), StoreFileConfigs.of(defaultAttachment()));

        final ClientOperationDescriptor bulk = operations.stream()
            .filter(operation -> LIST_BY_OWNERS.equals(operation.methodName()))
            .findFirst()
            .orElseThrow();
        assertThat(bulk.pathTemplate()).as("beside the collection, not under an owner id")
            .isEqualTo("/files/by-owners");
        assertThat(bulk.pathParameters()).isEmpty();
        assertThat(bulk.queryParameters()).extracting(ClientParameter::wireName).containsExactly("ownerIds");
        assertThat(bulk.queryParameters().getFirst().type().toString()).startsWith("java.util.List<");
        assertThat(bulk.elementType()).hasToString(STORED_FILE);
    }

    @Test
    void shouldPlanUploadAsMultipartFileBodyReturningTheFileId() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientFilePlanner.plan(operations, metadata(), StoreFileConfigs.of(defaultAttachment()));

        final ClientOperationDescriptor upload
            = operations.stream().filter(operation -> UPLOAD.equals(operation.methodName())).findFirst().orElseThrow();
        assertThat(upload.method()).as("upload posts").isEqualTo("POST");
        assertThat(upload.pathTemplate()).as("upload targets the files collection").isEqualTo(FILES_PATH);
        assertThat(upload.requestBodyType()).as("upload sends a neutral ClientFile")
            .hasToString("dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile");
        assertThat(upload.responseType()).as("upload returns the created file id").isEqualTo(UUID_TYPE);
    }

    @Test
    void shouldPlanNothingWhenStoreFileDisabled() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientFilePlanner.plan(operations, metadata(), StoreFileConfigs.none());

        assertThat(operations).isEmpty();
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "DossierEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("dossier", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static StoreFileConfig defaultAttachment() {

        return StoreFileConfig.single("", "", List.of(), FileDisposition.AUTO);
    }

    private static StoreFileConfig namedAttachment(final String name) {

        return new StoreFileConfig(true, name, "", "", List.of(), FileDisposition.AUTO);
    }

    /**
     * The gap this planner had: the server generates a complete stack per declared attachment, and the
     * client planned only the first — so an entity's cover art had endpoints no client could call.
     */
    @Test
    void shouldPlanOneSetOfMethodsForEachDeclaredAttachment() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientFilePlanner.plan(operations, metadata(),
            new StoreFileConfigs(List.of(defaultAttachment(), namedAttachment(ARTWORK))));

        assertThat(operations).extracting(ClientOperationDescriptor::methodName)
            .as("the second attachment was generated on the server and left unreachable from the client")
            .containsExactly(UPLOAD, LIST, LIST_BY_OWNERS, DOWNLOAD, FILE_URL, DELETE, "uploadArtworkFile",
                "listArtworkFiles", "listArtworkFilesByOwners", "downloadArtworkFile", "artworkFileUrl",
                "deleteArtworkFile");
    }

    // The named attachment's own path, not the default one: two attachments sharing /files would make
    // the client's artwork methods call the audio endpoint.
    @Test
    void shouldGiveEachAttachmentItsOwnPath() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientFilePlanner.plan(operations, metadata(), StoreFileConfigs.of(namedAttachment(ARTWORK)));

        assertThat(operations).extracting(ClientOperationDescriptor::pathTemplate)
            .containsExactly(ARTWORK_PATH, ARTWORK_PATH, "/artwork/by-owners", ARTWORK_FILE_PATH, ARTWORK_FILE_PATH,
                ARTWORK_FILE_PATH);
    }

    // The kind, not the name, is what an emitter reads: a named attachment's upload is spelled
    // uploadArtworkFile, and an emitter matching "uploadFile" sent it as a JSON body.
    @Test
    void shouldMarkTheTransferKindOfNamedAttachmentOperations() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientFilePlanner.plan(operations, metadata(), StoreFileConfigs.of(namedAttachment(ARTWORK)));

        assertThat(operations).extracting(ClientOperationDescriptor::kind)
            .containsExactly(ClientOperationKind.UPLOAD, ClientOperationKind.EXCHANGE, ClientOperationKind.EXCHANGE,
                ClientOperationKind.DOWNLOAD, ClientOperationKind.REFERENCE, ClientOperationKind.EXCHANGE);
    }
}
