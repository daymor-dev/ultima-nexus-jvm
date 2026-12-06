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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.NotificationChannel;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.NotificationDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link NotificationOutputAdapterGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NotificationOutputAdapterGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Alert";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "AlertEntity";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The request path the entity is exposed at. */
    private static final String PATH = "/alerts";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The recipient template referencing an entity field. */
    private static final String TO_TEMPLATE = "{email}";

    /** The subject template. */
    private static final String SUBJECT_TEMPLATE = "Alert raised";

    /** The body template referencing an entity field. */
    private static final String BODY_TEMPLATE = "Severity: {message}";

    /** The generated mail-channel selector. */
    private static final String MAIL_CHANNEL = "NotificationChannel.MAIL";

    /** The generated SMS-channel selector. */
    private static final String SMS_CHANNEL = "NotificationChannel.SMS";

    @Test
    void shouldImplementWritePortsWhenGenerating() {

        final String code = generate(EnumSet.of(NotificationChannel.MAIL));

        assertThat(code).as("class").contains("class AlertPersistenceAdapter");
        assertThat(code).as("stereotype").contains("@Component");
        assertThat(code).as("injected port").contains("NotificationPort notificationPort");
        assertThat(code).as("save port").contains("OutputPortSave<AlertEntity>");
        assertThat(code).as("exists port").contains("OutputPortExistsById<UUID>");
        assertThat(code).as("update port").contains("OutputPortUpdateById<UUID, AlertEntity>");
        assertThat(code).as("delete port").contains("OutputPortDeleteById<UUID>");
    }

    @Test
    void shouldRenderTemplatesFromEntityFieldsWhenGenerating() {

        final String code = generate(EnumSet.of(NotificationChannel.MAIL));

        assertThat(code).as("assigns identity on save").contains("UUID.randomUUID()");
        assertThat(code).as("sends through the neutral port").contains("notificationPort.notify(");
        assertThat(code).as("selects the declared channel").contains(MAIL_CHANNEL);
        assertThat(code).as("renders the recipient from a field").contains("withId.getEmail()");
        assertThat(code).as("renders the subject").contains(".subject(\"" + SUBJECT_TEMPLATE + "\")");
        assertThat(code).as("renders the body from a field").contains("withId.getMessage()");
    }

    @Test
    void shouldFanOutInDeclarationOrderWhenSeveralChannelsDeclared() {

        final Set<NotificationChannel> channels = new LinkedHashSet<>();
        channels.add(NotificationChannel.MAIL);
        channels.add(NotificationChannel.SMS);

        final String code = generate(channels);

        assertThat(code).as("mail leg").contains(MAIL_CHANNEL);
        assertThat(code).as("sms leg").contains(SMS_CHANNEL);
        assertThat(code.indexOf(MAIL_CHANNEL)).as("fans out in declaration order")
            .isLessThan(code.indexOf(SMS_CHANNEL));
    }

    private static String generate(final Set<NotificationChannel> channels) {

        final NotificationDirective directive
            = new NotificationDirective(channels, TO_TEMPLATE, SUBJECT_TEMPLATE, BODY_TEMPLATE, "");
        final List<JavaFile> files
            = new NotificationOutputAdapterGenerator(metadata(directive), PROCESSOR_NAME, directive).generate();
        final StringBuilder sb = new StringBuilder();

        for (final JavaFile file: files) {

            sb.append(file.toString());
        }
        return sb.toString();
    }

    private static EntityMetadata metadata(final NotificationDirective directive) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST),
            EnumSet.of(OutputAdapterKind.NOTIFICATION), EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, directive);
        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor("email", STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor("message", STRING_TYPE, List.of(), false, false, false, null));
        final TypeName idType = UUID_TYPE;
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all().writeOpsOnly(), PATH)
            .persistence("alert", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
