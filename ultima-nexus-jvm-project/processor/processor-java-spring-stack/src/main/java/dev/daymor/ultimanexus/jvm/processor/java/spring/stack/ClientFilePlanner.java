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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileLookupControllerGenerator;

/**
 * Plans the typed-client methods for an entity's {@code @StoreFile} attachment
 * sub-resource, mirroring the generated file controller exactly.
 *
 * <p>
 * For each declared attachment the planner emits five methods under
 * {@code /{id}/<name>}: {@code uploadFile} sends a neutral {@code ClientFile} as
 * the {@code multipart/form-data} {@code file} part and returns the created
 * file's id; {@code listFiles} returns what is already attached as
 * {@code StoredFile} rows, which is how a caller learns the file ids the other
 * methods accept, and {@code listFilesByOwners} does it for many owners in one request, each row labelled with its
 * {@code ownerId}; {@code downloadFile} streams a file back as a {@code ClientFile}
 * the caller reads and closes; {@code fileUrl} resolves the same request without
 * sending it, for a client whose transport can; and {@code deleteFile} removes
 * it. A named attachment's methods carry its name ({@code uploadArtworkFile},
 * {@code artworkFileUrl}; see {@link AttachmentMethodNames}), and each operation
 * carries its {@link ClientOperationKind}, so an emitter recognises an upload or
 * a download whatever it is called. An attachment holding one file adds a
 * download and a reference needing no file id ({@code downloadCurrentArtworkFile},
 * {@code currentArtworkFileUrl}); a derived attachment offers no upload and no
 * delete — only the server writes it — and adds a download and a reference by
 * variant name ({@code downloadArtworkRenditionVariant},
 * {@code artworkRenditionVariantUrl}), the address an image component loads. An
 * attachment derived in the background adds the read of where its newest
 * derivation stands ({@code artworkBackdropDerivation}), answering a
 * {@code JobStatus}, which is how a client waits for the derived files. The bytes
 * stream across the transport both ways, so a large attachment never buffers
 * whole in memory. The owner id shares the entity's id type; the file id is a
 * {@code UUID}, as the generated file metadata row always is.
 * </p>
 *
 * {@snippet :
 *
 * List<ClientOperationDescriptor> ops = new ArrayList<>();
 * ClientFilePlanner.plan(ops, metadata, storeFileConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationPlanner
 * @since  0.9.0
 */
final class ClientFilePlanner {

    /** The owner-id path-parameter name. */
    private static final String ID = "id";

    /** The owner-ids parameter of the many-owner listing. */
    private static final String OWNER_IDS = "ownerIds";

    /** The file-id path-parameter and wire name. */
    private static final String FILE_ID = "fileId";

    /** HTTP GET. */
    private static final String GET = "GET";

    /** HTTP POST. */
    private static final String POST = "POST";

    /** HTTP DELETE. */
    private static final String DELETE = "DELETE";

    /** The files sub-resource collection path. */
    private static final String FILES_PATH = "/{id}/";

    /** The single-file path. */
    private static final String FILE_ID_SEGMENT = "/{fileId}";

    /** The path of the one file an attachment holding one file holds. */
    private static final String CURRENT_SEGMENT = "/current";

    /** The variant path-parameter and wire name. */
    private static final String VARIANT = "variant";

    /** The path of a derived file, addressed by its variant name. */
    private static final String VARIANT_SEGMENT = "/variants/{" + VARIANT + "}";

    /** The path of a background derivation's state. */
    private static final String DERIVATION_SEGMENT = "/derivation";

    /** The variant's type when its names are only known at runtime. */
    private static final ClassName STRING = ClassName.get(String.class);

    private ClientFilePlanner() {

        // Not instantiable
    }

    /**
     * Appends the file upload / download / delete client operations to
     * {@code operations} when the entity stores files.
     *
     * @param operations       the accumulating operation list.
     * @param metadata         the entity metadata supplying the id type.
     * @param storeFileConfigs the resolved store-file configurations, one per declared attachment.
     */
    static void plan(
        final List<ClientOperationDescriptor> operations, final EntityMetadata metadata,
        final StoreFileConfigs storeFileConfigs) {

        final TypeName idType = metadata.boxedIdType();

        // One set of operations per declared attachment. Planning only the first left a client that
        // could reach an entity's audio and not its cover art, while the server generated a complete
        // stack for both -- a surface the framework emitted and no client could call.
        for (final StoreFileConfig attachment: storeFileConfigs) {

            if (attachment.enabled()) {

                planAttachment(operations, idType, attachment);
            }
        }
    }

    private static void planAttachment(
        final List<ClientOperationDescriptor> operations, final TypeName idType, final StoreFileConfig attachment) {

        final String collection = FILES_PATH + attachment.name();
        final String single = collection + FILE_ID_SEGMENT;
        final AttachmentMethodNames names = AttachmentMethodNames.of(attachment);

        // A derived attachment is written by the server only, so a client is offered no upload and no
        // delete: an upload method would be one the server answers with 405.
        if (attachment.isUploadable()) {

            operations.add(new ClientOperationDescriptor(names.upload(), POST, collection, ownerParameters(idType),
                List.of(), ClientClassNames.CLIENT_FILE, fileIdType(), null, ClientOperationKind.UPLOAD,
                ClientPathBase.ENTITY));
        }
        operations.add(new ClientOperationDescriptor(names.list(), GET, collection, ownerParameters(idType), List.of(),
            null, ClientClassNames.LIST, ClientClassNames.STORED_FILE, ClientOperationKind.EXCHANGE,
            ClientPathBase.ENTITY));
        operations.add(new ClientOperationDescriptor(names.listByOwners(), GET,
            "/" + attachment.name() + "/" + FileLookupControllerGenerator.PATH_SEGMENT, List.of(),
            List.of(new ClientParameter(OWNER_IDS, ParameterizedTypeName.get(ClassName.get(List.class), idType),
                FileLookupControllerGenerator.OWNER_IDS_PARAM)),
            null, ClientClassNames.LIST, ClientClassNames.STORED_FILE, ClientOperationKind.EXCHANGE,
            ClientPathBase.ENTITY));
        addRead(operations, names.download(), names.reference(), single, fileScopedParameters(idType));

        if (attachment.role().single()) {

            addRead(operations, names.downloadCurrent(), names.currentReference(), collection + CURRENT_SEGMENT,
                ownerParameters(idType));
        }

        if (attachment.role().isDerived()) {

            final TypeName variantType
                = ClientRenditionVariants.of(attachment).map(ClientRenditionVariants::parameterType).orElse(STRING);
            addRead(operations, names.downloadVariant(), names.variantReference(), collection + VARIANT_SEGMENT,
                List.of(new ClientParameter(ID, idType, ID), new ClientParameter(VARIANT, variantType, VARIANT)));
        }

        if (attachment.role().isDerivedInBackground()) {

            operations.add(new ClientOperationDescriptor(names.derivation(), GET, collection + DERIVATION_SEGMENT,
                ownerParameters(idType), List.of(), null, ClientClassNames.JOB_STATUS, null,
                ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        }

        if (attachment.isUploadable()) {

            operations.add(new ClientOperationDescriptor(names.delete(), DELETE, single, fileScopedParameters(idType),
                List.of(), null, null, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        }
    }

    // Every read comes as a download streaming the bytes and a reference resolving the same request
    // without sending it — the address an image component or a media player loads itself.
    private static void addRead(
        final List<ClientOperationDescriptor> operations, final String download, final String reference,
        final String path, final List<ClientParameter> parameters) {

        operations.add(new ClientOperationDescriptor(download, GET, path, parameters, List.of(), null,
            ClientClassNames.CLIENT_FILE, null, ClientOperationKind.DOWNLOAD, ClientPathBase.ENTITY));
        operations.add(new ClientOperationDescriptor(reference, GET, path, parameters, List.of(), null, null, null,
            ClientOperationKind.REFERENCE, ClientPathBase.ENTITY));
    }

    private static List<ClientParameter> ownerParameters(final TypeName idType) {

        return List.of(new ClientParameter(ID, idType, ID));
    }

    private static List<ClientParameter> fileScopedParameters(final TypeName idType) {

        return List.of(new ClientParameter(ID, idType, ID), new ClientParameter(FILE_ID, fileIdType(), FILE_ID));
    }

    private static ClassName fileIdType() {

        return ClassName.get(UUID.class);
    }
}
