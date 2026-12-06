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

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WriteValidationGroups}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WriteValidationGroupsTest {

    /** A group every write declares. */
    private static final String ON_WRITE = "com.example.groups.OnWrite";

    /** A create-only group. */
    private static final String ON_CREATE = "com.example.groups.OnCreate";

    /** A replace-only group. */
    private static final String ON_REPLACE = "com.example.groups.OnReplace";

    /** The configuration of an entity declaring every kind of group. */
    private static final ValidationGroupsConfig DECLARING
        = new ValidationGroupsConfig(List.of(ON_WRITE), List.of(ON_CREATE), List.of(ON_REPLACE));

    /** The configuration of an entity declaring none. */
    private static final ValidationGroupsConfig UNDECLARED
        = new ValidationGroupsConfig(List.of(), List.of(), List.of());

    @Test
    void shouldOrderTheDeclaredGroupsAroundTheFrameworkCreateGroup() {

        final List<ClassName> groups = WriteValidationGroups.createGroups(DECLARING);

        assertThat(groups).containsExactly(ClassName.bestGuess(ON_WRITE), ProcessorClassNames.REQUIRED_ON_CREATE,
            ClassName.bestGuess(ON_CREATE));
    }

    @Test
    void shouldReplaceTheDefaultGroupWithTheDeclaredOnesWhenReplacing() {

        final List<ClassName> groups = WriteValidationGroups.replaceGroups(DECLARING);

        assertThat(groups).containsExactly(ClassName.bestGuess(ON_WRITE), ClassName.bestGuess(ON_REPLACE));
    }

    @Test
    void shouldFallBackToTheDefaultGroupWhenTheEntityDeclaresNone() {

        assertThat(WriteValidationGroups.createGroups(UNDECLARED)).containsExactly(ProcessorClassNames.DEFAULT_GROUP,
            ProcessorClassNames.REQUIRED_ON_CREATE);
        assertThat(WriteValidationGroups.replaceGroups(UNDECLARED)).containsExactly(ProcessorClassNames.DEFAULT_GROUP);
    }

    @Test
    void shouldRenderTheGroupsAsListLiteral() {

        final String literal
            = WriteValidationGroups.listLiteral(WriteValidationGroups.replaceGroups(UNDECLARED)).toString();

        assertThat(literal).isEqualTo("java.util.List.of(jakarta.validation.groups.Default.class)");
    }
}
