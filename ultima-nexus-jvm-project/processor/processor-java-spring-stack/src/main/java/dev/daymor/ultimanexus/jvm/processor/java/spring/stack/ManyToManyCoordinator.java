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
import java.util.function.Consumer;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.JoinEntityClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.JoinEntityGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.JoinSide;
import dev.daymor.ultimanexus.jvm.processor.java.spring.JpaLinkOutputPortEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkOutputPortEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ManyToManyControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ManyToManyStackGenerator;

/**
 * Emits the full many-to-many stack (join entity, composite key,
 * join repository, link service / adapter chain, and controller)
 * for every {@code @ManyToMany(link = true, joinTable = false)}
 * relationship in the entity.
 *
 * <p>
 * The coordinator produces these files per qualifying relationship:
 * </p>
 * <ul>
 * <li>Join entity and its composite-key record (via
 * {@link JoinEntityClassGenerator}).</li>
 * <li>A pure {@code RepositoryLink} fragment for the join entity
 * (no derived queries — the read-side find / count / exists
 * sub-resource endpoints all route through the target entity's
 * filtered repository via the inline {@code linkedTo(ownerId)}
 * {@link org.springframework.data.jpa.domain.Specification} —
 * see {@link ManyToManyStackGenerator}).</li>
 * <li>Service, output port, and input adapter for the link
 * operations (via {@link ManyToManyStackGenerator}).</li>
 * <li>The link controller (via
 * {@link ManyToManyControllerGenerator}).</li>
 * </ul>
 *
 * {@snippet :
 *
 * final List<JavaFile> files = new ArrayList<>();
 *
 * new ManyToManyCoordinator(metadata, processorName, identityMethodBuilder, tablesPackage, surfaces, notes)
 *     .appendTo(files);
 * }
 *
 * @param  metadata              the entity metadata scanned for link relationships
 * @param  processorName         the canonical processor name forwarded to each generator
 * @param  identityMethodBuilder the identity-method builder applied to the generated join
 *                               entity's {@code equals} / {@code hashCode} /
 *                               {@code compareTo} methods so they share the same
 *                               proxy-aware identity logic as the main generated
 *                               entities
 * @param  jooqTablesPackage     the package holding the jOOQ code generator's
 *                               {@code Tables} class, used when the entity is
 *                               persisted by the jOOQ backend
 * @param  surfaces              the read surfaces this entity's stack generates,
 *                               which serve a read declared on the inverse side
 * @param  notes                 receives each inverse read that cannot be served,
 *                               and why
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
record ManyToManyCoordinator(
    EntityMetadata metadata, String processorName, AbstractIdentityMethodBuilder identityMethodBuilder,
    String jooqTablesPackage, QuerySurfaces surfaces, Consumer<String> notes) {

    /** The repository suffix. */
    private static final String REPO_SUFFIX = "Repository";

    /** The annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The indent string for generated code. */
    private static final String INDENT = "    ";

    /** Spring Data link repository package. */
    private static final String SPRING_DATA_LINK_PKG = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.link";

    /**
     * Appends every many-to-many file to {@code sink} in canonical
     * order: join entity + composite key, join repository, link
     * service/port/adapter, link controller — repeated per qualifying
     * relationship.
     *
     * @param sink the destination list of Java files
     */
    void appendTo(final List<JavaFile> sink) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }

            final RelationshipDescriptor rel = property.relationship();

            if (rel.type() != RelationshipDescriptor.Type.MANY_TO_MANY) {

                continue;
            }
            final ClassName linkService;

            if (rel.link() && !rel.joinTable()) {

                linkService = appendStack(rel, sink);
            } else {

                linkService = null;
            }
            appendInverseReads(property.fieldName(), rel, linkService, sink);
        }
    }

    /**
     * Appends the controller serving the read the target declared on its
     * inverse side, when it declared one this entity can serve.
     *
     * <p>
     * JPA walks the association in its own criteria, so it serves the read
     * whatever else was declared. A store that cannot join correlates
     * through the join table, which it writes only when the owning side
     * declares {@code LINK}; without it there is nothing to read the owner
     * ids from, and that is reported rather than generated as a {@code 404}.
     * </p>
     *
     * @param field       this side's field.
     * @param rel         this side's many-to-many.
     * @param linkService the generated link service, or {@code null} when no
     *                    link stack was generated.
     * @param sink        the destination list of Java files.
     */
    private void appendInverseReads(
        final String field, final RelationshipDescriptor rel, final @Nullable ClassName linkService,
        final List<JavaFile> sink) {

        final InverseReads inverse = rel.inverseReads();

        if (!inverse.declared()) {

            return;
        }
        final UnservedReads unserved = new UnservedReads(metadata, surfaces, notes);
        final String declared = rel.targetSourceType().simpleName() + '.' + inverse.fieldName();
        final boolean joins = metadata.adapterPlan().hasJpaOutput();

        if (!joins && linkService == null) {

            unserved.noJoinTable(declared, field);
            return;
        }
        unserved.checkFind(declared, field, inverse.find());
        unserved.checkCount(declared, field, inverse.count());
        final SubResourceEndpoints endpoints
            = SubResourceEndpoints.forInverseLink(rel, surfaces, metadata.operations().hasFindAll());

        if (!endpoints.any()) {

            return;
        }
        final ClassName correlatedThrough;

        if (joins) {

            correlatedThrough = null;
        } else {

            correlatedThrough = linkService;
        }
        sink.add(
            new InverseLinkControllerGenerator(metadata, rel, correlatedThrough, processorName, endpoints).generate());
    }

    private ClassName appendStack(final RelationshipDescriptor rel, final List<JavaFile> sink) {

        final String ownerSimple = metadata.entitySimpleName();
        final String targetSimple = rel.targetSourceType().simpleName();
        final String prefix = ownerSimple + targetSimple;

        // Only the JPA backend maps the join entity, so only it can carry the JPA mapping on the
        // generated join class and be reached through a Spring Data repository over it. Every other
        // backend writes the join table with its own statements.
        final boolean jpaMapped = metadata.adapterPlan().hasJpaOutput();
        final JoinEntityClassGenerator joinGen
            = new JoinEntityClassGenerator(new JoinEntityGeneratorConfig(metadata.packageName(),
                new JoinSide(ownerSimple, metadata.entityTypeName(), metadata.boxedIdType(), metadata.softDelete()),
                new JoinSide(targetSimple, rel.targetEntityType(), metadata.boxedIdType(), rel.targetSoftDelete()),
                processorName, identityMethodBuilder, jpaMapped));

        sink.addAll(joinGen.generate());

        final ClassName joinEntityType = joinGen.joinEntityClassName();
        final ClassName compositeKeyType = joinGen.compositeKeyClassName();
        final ClassName joinRepoType = ClassName.get(metadata.packageName(), prefix + REPO_SUFFIX);

        if (jpaMapped) {

            // A non-JPA link port writes the join table directly, so a Spring Data repository over
            // it would be an unimplementable interface asking for a JPA entity that is not mapped.
            sink.add(generateJoinRepository(joinRepoType, joinEntityType, compositeKeyType));
        }

        final ManyToManyStackGenerator stackGen = new ManyToManyStackGenerator(metadata, rel, joinRepoType,
            joinEntityType, compositeKeyType, processorName, linkOutputPortEmitter());
        sink.addAll(stackGen.generate());

        sink.add(new ManyToManyControllerGenerator(metadata, rel, stackGen.inputAdapterClassName(), joinEntityType,
            compositeKeyType, processorName).generate());
        return stackGen.serviceClassName();
    }

    /**
     * Returns the emitter that writes the link output port for this
     * entity's persistence backend.
     *
     * @return the backend's link output-port emitter.
     */
    private LinkOutputPortEmitter linkOutputPortEmitter() {

        final AdapterPlan plan = metadata.adapterPlan();
        final LinkOutputPortEmitter emitter;

        if (plan.hasJooqOutput()) {

            emitter = new JooqLinkOutputPortEmitter(jooqTablesPackage);
        } else if (plan.hasJdbcOutput()) {

            emitter = new JdbcLinkOutputPortEmitter();
        } else if (plan.hasR2dbcOutput()) {

            emitter = new R2dbcLinkOutputPortEmitter();
        } else {

            emitter = new JpaLinkOutputPortEmitter();
        }
        return emitter;
    }

    private JavaFile generateJoinRepository(
        final ClassName repoType, final ClassName joinEntityType, final ClassName compositeKeyType) {

        final ClassName repositoryLink = ClassName.get(SPRING_DATA_LINK_PKG, "RepositoryLink");

        final TypeSpec.Builder builder = TypeSpec.interfaceBuilder(repoType.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(ClassName.get("org.springframework.stereotype", REPO_SUFFIX)).build())
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", processorName)
                .build())
            .addSuperinterface(ParameterizedTypeName.get(repositoryLink, joinEntityType, compositeKeyType));

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }
}
