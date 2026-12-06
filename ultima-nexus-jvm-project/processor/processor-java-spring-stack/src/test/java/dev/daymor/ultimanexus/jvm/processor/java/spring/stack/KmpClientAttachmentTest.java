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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the file operations of {@link KmpClientGenerator} on an entity
 * declaring two attachments, the unnamed one and one named {@code artwork}.
 *
 * <p>
 * The second attachment's methods are named after it, and a generator that
 * recognised an upload or a download by the plain name {@code uploadFile}
 * rendered them as JSON calls: an upload that sent an encoded body instead of
 * a multipart file, and a download that decoded image bytes as JSON.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpClientAttachmentTest {

    /** Source package of the entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The return of a listing method. */
    private static final String LIST_RETURN = "): List<KmpStoredFile> {";

    /** The transport call of a listing method. */
    private static final String SEND_FOR_LIST = "transport.sendForList<KmpStoredFile>(request)";

    /** Source simple name of the entity. */
    private static final String ENTITY_NAME = "Track";

    /** The UUID id type the entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The name the second attachment is declared under. */
    private static final String ARTWORK = "artwork";

    /** The send a streamed download ends on. */
    private static final String STREAMED_SEND = "transport.sendForStream(request, consume)";

    /** The end of every emitted function body at one level of indentation. */
    private static final String FUNCTION_END = "\n    }\n";

    @Test
    void shouldUploadTheNamedAttachmentAsMultipartFile() {

        final String upload
            = functionNamed(generate(ClientCapabilities.ofStoreFiles(attachments())), "uploadArtworkFile(");

        assertThat(upload).as("a JSON body would send the file's metadata, not its bytes")
            .contains("file: KmpFileUpload", "file = file,", "pathTemplate = \"/tracks/{id}/artwork\"")
            .doesNotContain("encodedBody");
    }

    @Test
    void shouldStreamTheNamedAttachmentDownload() {

        final String download
            = functionNamed(generate(ClientCapabilities.ofStoreFiles(attachments())), "<T> downloadArtworkFile(");

        assertThat(download).as("decoding the download would read image bytes as JSON")
            .contains("consume: suspend (KmpByteStream) -> T", "): T {", STREAMED_SEND);
    }

    @Test
    void shouldListTheNamedAttachmentAsStoredFiles() {

        final String list
            = functionNamed(generate(ClientCapabilities.ofStoreFiles(attachments())), "listArtworkFiles(");

        assertThat(list).contains(LIST_RETURN, SEND_FOR_LIST);
    }

    @Test
    void shouldListManyOwnersInOneRequestSendingEveryOwnerAsRepeatedKey() {

        final String bulk
            = functionNamed(generate(ClientCapabilities.ofStoreFiles(attachments())), "listArtworkFilesByOwners(");

        assertThat(bulk).contains("ownerIds: List<", LIST_RETURN, "\"ownerIds\" to it", SEND_FOR_LIST);
    }

    @Test
    void shouldEmitReferenceCompanionForEveryAttachment() {

        final String source = generate(ClientCapabilities.ofStoreFiles(attachments()));

        assertThat(functionNamed(source, "artworkFileUrl("))
            .as("a platform image view fetches the artwork itself and needs its address")
            .contains("): KmpResolvedRequest {", "pathTemplate = \"/tracks/{id}/artwork/{fileId}\"",
                "transport.resolve(request)");
    }

    @Test
    void shouldKeepThePlainNamesForTheUnnamedAttachment() {

        final String source = generate(ClientCapabilities.ofStoreFiles(attachments()));

        assertThat(source).contains("public suspend fun uploadFile(", "public suspend fun <T> downloadFile(",
            "public suspend fun fileUrl(", "public suspend fun listFiles(");
    }

    @Test
    void shouldStreamAnExportRatherThanDecodeIt() {

        final ClientCapabilities exporting = new ClientCapabilities(StoreFileConfigs.none(),
            new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", -1), HistoryConfig.disabled(),
            PersonalDataConfig.disabled(), WebhookSubscribableConfig.disabled());

        assertThat(functionNamed(generate(exporting), "<T> exportCsv(")).contains(STREAMED_SEND);
    }

    private static String functionNamed(final String source, final String signatureStart) {

        final int start = source.indexOf("public suspend fun " + signatureStart);

        assertThat(start).as("the client declares %s", signatureStart).isNotNegative();

        return source.substring(start, source.indexOf(FUNCTION_END, start) + FUNCTION_END.length());
    }

    private static String generate(final ClientCapabilities capabilities) {

        return new KmpClientGenerator(metadata(), "tracks", "", QueryConfig.disabled(), ProjectionConfig.disabled(),
            capabilities).generate();
    }

    private static StoreFileConfigs attachments() {

        return new StoreFileConfigs(List.of(StoreFileConfig.single("", "", List.of(), FileDisposition.AUTO),
            new StoreFileConfig(true, ARTWORK, "", "", List.of(), FileDisposition.AUTO)));
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "TrackEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/tracks")
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
