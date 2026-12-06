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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import com.squareup.javapoet.ClassName;

/**
 * Common {@link ClassName} constants used across annotation
 * processors for framework-neutral annotations.
 *
 * <p>
 * These constants avoid adding compile-time dependencies on
 * annotation libraries by using string-based
 * {@link ClassName#get(String, String, String...)} lookups.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec field = FieldSpec.builder(type, name).addAnnotation(ProcessorClassNames.NULLABLE).build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The class is by design a constants holder. The duplicated package literal is intentional —
// centralising it forces a nested helper that itself trips PMD's DataClass / UnnecessaryConstructor.
@SuppressWarnings({
    "checkstyle:MultipleStringLiterals", "PMD.DataClass", "PMD.AvoidDuplicateLiterals"
})
public final class ProcessorClassNames {

    /**
     * The {@code @Generated} annotation from
     * {@code javax.annotation.processing}.
     */
    public static final ClassName GENERATED = ClassName.get("javax.annotation.processing", "Generated");

    /**
     * The {@code @Nullable} annotation from
     * {@code org.jspecify.annotations}.
     */
    public static final ClassName NULLABLE = ClassName.get("org.jspecify.annotations", "Nullable");

    /** The {@code @NotNull} presence constraint. */
    public static final ClassName NOT_NULL = ClassName.get("jakarta.validation.constraints", "NotNull");

    /** The {@code @NotBlank} presence constraint. */
    public static final ClassName NOT_BLANK = NOT_NULL.peerClass("NotBlank");

    /** The {@code @NotEmpty} presence constraint. */
    public static final ClassName NOT_EMPTY = NOT_NULL.peerClass("NotEmpty");

    /** The Bean Validation {@code Default} group. */
    public static final ClassName DEFAULT_GROUP = ClassName.get("jakarta.validation.groups", "Default");

    /** The framework's validation group of the constraints only a create checks. */
    public static final ClassName REQUIRED_ON_CREATE
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.writable", "RequiredOnCreate");

    /** The Bean Validation {@code Validator} a transport outside REST validates its payload with. */
    public static final ClassName VALIDATOR = ClassName.get("jakarta.validation", "Validator");

    /** Builds the constraint check a command transport runs on its model, the peer of a REST body's validation. */
    public static final ClassName COMMAND_VALIDATOR = REQUIRED_ON_CREATE.peerClass("CommandValidator");

    /** A check a transport outside REST runs on the model it is about to write. */
    public static final ClassName COMMAND_WRITE_CHECK = REQUIRED_ON_CREATE.peerClass("CommandWriteCheck");

    /** Refuses a command's create that leaves out a field every new record needs. */
    public static final ClassName REQUIRED_ON_CREATE_CHECK = REQUIRED_ON_CREATE.peerClass("RequiredOnCreateCheck");

    /** The framework's transport-neutral Bean Validation helper. */
    public static final ClassName BEAN_VALIDATION
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.validation", "BeanValidation");

    /**
     * The framework's {@code Identifiable} interface every generated
     * entity implements.
     */
    public static final ClassName IDENTIFIABLE
        = ClassName.get("dev.daymor.ultimanexus.jvm.domain.identifiable", "Identifiable");

    /**
     * The {@code @Masked} annotation from the framework's
     * annotation-jvm module — drives masking in generated
     * {@code toString}, logs, and error responses.
     */
    public static final ClassName MASKED = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "Masked");

    /**
     * The {@code MaskStrategy} enum from the framework's
     * annotation-jvm module — built-in masking strategies.
     */
    public static final ClassName MASK_STRATEGY
        = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "MaskStrategy");

    /**
     * The {@code MaskFunction} interface from the framework's
     * annotation-jvm module — masking SPI.
     */
    public static final ClassName MASK_FUNCTION
        = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "MaskFunction");

    /**
     * The {@code SafeToStringWriter} fluent builder from the
     * framework's application-tostring module — runtime backbone
     * of generated {@code toString} methods.
     */
    public static final ClassName SAFE_TO_STRING_WRITER
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.tostring", "SafeToStringWriter");

    /**
     * Micrometer's {@code @Observed} annotation, emitted at class
     * level on generated services carrying the framework
     * {@code @Observed}.
     */
    public static final ClassName MICROMETER_OBSERVED
        = ClassName.get("io.micrometer.observation.annotation", "Observed");

    /**
     * The framework's {@code @Logged} annotation, emitted at class
     * level on generated services so the framework's observation
     * convention can read the per-entity logging policy at runtime.
     */
    public static final ClassName FRAMEWORK_LOGGED = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "Logged");

    /** The framework's {@code LogLevel} enum. */
    public static final ClassName FRAMEWORK_LOG_LEVEL
        = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "LogLevel");

    /** The framework's {@code LoggedOperation} enum. */
    public static final ClassName FRAMEWORK_LOGGED_OPERATION
        = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "LoggedOperation");

    /**
     * The framework's {@code @InSecondaryTable} marker, routing a field's
     * column to one of the entity's declared secondary tables.
     */
    public static final ClassName FRAMEWORK_IN_SECONDARY_TABLE
        = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "InSecondaryTable");

    private ProcessorClassNames() {}
}
