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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * Builds the strongly-typed-identifier companion artefacts shared
 * by every processor tier: the JPA {@code @Embeddable} wrapper
 * ({@code {Entity}IdEmbeddable}) and — in explicit
 * ({@code @Id(stronglyTyped = true)}) mode — the plain
 * {@code {Entity}Id} domain record.
 *
 * <p>
 * A strongly-typed id is, from the persistence layer's
 * perspective, a single-component embedded key: the JPA
 * specification forbids {@code AttributeConverter} on {@code @Id}
 * fields, so the framework maps the typed id as an
 * {@code @EmbeddedId} wrapper around a single column. This is the
 * current Hibernate-recommended approach. The inner column carries
 * no id-generation annotation — an {@code @EmbeddedId} identifier
 * is assigned by the caller, not generated, so the tier-1
 * {@code @GenerateEntity} pipeline and the tier-2 / tier-3
 * {@code @GenerateStack} / {@code @GenerateApplication} pipelines all
 * emit the same client-assigned shape.
 * </p>
 *
 * {@snippet :
 *
 * StronglyTypedIdCompanions.Result result
 *     = StronglyTypedIdCompanions.build("com.example", "Ticket", detection, idStrategyConfig, processorName);
 *
 * String embeddableSource = result.embeddableSource();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StronglyTypedIdCompanions {

    /** Suffix appended to the entity name for the domain record. */
    private static final String DOMAIN_RECORD_SUFFIX = "Id";

    /** Suffix appended to the entity name for the embeddable. */
    private static final String EMBEDDABLE_SUFFIX = "IdEmbeddable";

    /**
     * The entity's identifier field name — and therefore the default
     * primary-key column the strongly-typed embeddable maps to. The
     * embeddable's inner component name (e.g. {@code value}) must not
     * leak into the column name, or it collides with an entity scalar
     * of the same name.
     */
    private static final String ID_FIELD_NAME = "id";

    private StronglyTypedIdCompanions() {

        // Not instantiable
    }

    /**
     * Builds the strongly-typed-id companions for the given
     * detection.
     *
     * @param  packageName      the entity package
     * @param  entityName       the entity simple name
     * @param  detection        the strongly-typed detection
     * @param  idStrategyConfig the {@code @Id} strategy config (drives
     *                          only the inner column name)
     * @param  processorName    the canonical invoking-processor name
     * @return                  the companion bundle, or {@code null}
     *                          when the detection carries no inner
     *                          type
     */
    @Nullable
    public static Result build(
        final String packageName, final String entityName, final StronglyTypedIdDetector.Detection detection,
        final IdStrategyConfig idStrategyConfig, final String processorName) {

        final TypeName innerType = detection.innerValueType();
        final String innerFieldName = detection.innerFieldName();

        if (innerType == null || innerFieldName == null) {

            return null;
        }

        final String columnName
            = StronglyTypedIdEmbeddableGenerator.resolveColumnName(ID_FIELD_NAME, idStrategyConfig.columnName());
        final StronglyTypedIdEmbeddableGenerator embeddableGen = new StronglyTypedIdEmbeddableGenerator(packageName,
            entityName + EMBEDDABLE_SUFFIX, innerFieldName, innerType, columnName, processorName);

        String domainRecordSource = null;
        String domainRecordQualifiedName = null;

        if (detection.mode() == StronglyTypedIdDetector.Mode.EXPLICIT) {

            final StronglyTypedIdRecordGenerator recordGen = new StronglyTypedIdRecordGenerator(packageName,
                entityName + DOMAIN_RECORD_SUFFIX, innerFieldName, innerType, processorName);
            domainRecordSource = recordGen.generate();
            domainRecordQualifiedName = recordGen.qualifiedName();
        }
        return new Result(embeddableGen.embeddableClassName(), embeddableGen.generate(), embeddableGen.qualifiedName(),
            new CompositeKeyClassGenerator.KeyComponent(innerFieldName, innerType), domainRecordSource,
            domainRecordQualifiedName);
    }

    /**
     * The strongly-typed-id companion artefacts.
     *
     * @param embeddableType            the generated
     *                                  {@code {Entity}IdEmbeddable}
     *                                  type
     * @param embeddableSource          the embeddable record raw
     *                                  source (emitted as text because
     *                                  JavaPoet cannot model records)
     * @param embeddableQualifiedName   the embeddable FQN
     * @param component                 the single key component
     *                                  (inner field name plus type)
     * @param domainRecordSource        the plain domain-record raw
     *                                  source, or {@code null} when
     *                                  the id type is user-supplied
     *                                  (zero-annotation mode)
     * @param domainRecordQualifiedName the domain-record FQN, or
     *                                  {@code null} when no domain
     *                                  record is generated
     */
    public record Result(
        ClassName embeddableType, String embeddableSource, String embeddableQualifiedName,
        CompositeKeyClassGenerator.KeyComponent component, @Nullable String domainRecordSource,
        @Nullable String domainRecordQualifiedName) {}
}
