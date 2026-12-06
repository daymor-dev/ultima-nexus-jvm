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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ChildrenCreatable;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ParentWithChildren;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link CliChildrenCreationDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class CliChildrenCreationDispatcherTest {

    /** The JSON body carried by the command. */
    private static final String BODY = "{\"shelf\":\"Reference\",\"books\":[\"Dune\",\"Emma\"]}";

    /** Sample tenant passed on the command line. */
    private static final String TENANT = "acme";

    /** The parent of the sample command. */
    private static final String PARENT = "Reference";

    /** The first child of the sample command. */
    private static final String DUNE = "Dune";

    /** The step recorded when the scope closes. */
    private static final String CLOSE = "close";

    /** The step recorded when the use case runs. */
    private static final String CREATE_STEP = "create";

    /** The message of the refusing check. */
    private static final String REFUSED = "refused";

    /** The second child of the sample command. */
    private static final String EMMA = "Emma";

    /** Serializer rebuilding the command from the JSON body. */
    @Mock
    private BaseSerializer<String> serializer;

    /** What the binder was asked to bind and to close, in order. */
    private final List<String> binding = new ArrayList<>();

    /** Binds the command's tenant, recording that it was bound and closed. */
    private final InboundTenantBinder tenantBinder = tenant -> {

        binding.add("bind " + tenant);
        return () -> binding.add(CLOSE);
    };

    /** The check applied to the parent. */
    @Mock
    private CommandWriteCheck<String> parentChecks;

    /** The check applied to each child. */
    @Mock
    private CommandWriteCheck<String> childChecks;

    @Test
    void shouldCreateTheParentWithItsChildrenInOrderWhenCreateCommandReceived() {

        final List<String> created = new ArrayList<>();
        given(serializer.deserialize(BODY, Command.class)).willReturn(new Command(PARENT, List.of(DUNE, EMMA)));

        dispatcher((parent, children) -> {

            created.add(parent);
            created.addAll(children);
        }).onCreate(BODY, null);

        assertThat(created).containsExactly(PARENT, DUNE, EMMA);
    }

    @Test
    void shouldCheckTheParentAndEveryChildOnCreateBeforeStoringAnything() {

        final ChildrenCreatable<String, String> useCase = mockUseCase();
        given(serializer.deserialize(BODY, Command.class)).willReturn(new Command(PARENT, List.of(DUNE, EMMA)));

        dispatcher(useCase).onCreate(BODY, null);

        then(parentChecks).should().checkCreate(PARENT);
        then(childChecks).should().checkCreate(DUNE);
        then(childChecks).should().checkCreate(EMMA);
        then(useCase).should().create(PARENT, List.of(DUNE, EMMA));
    }

    @Test
    void shouldStoreNothingWhenOneChildIsRefusedByItsCheck() {

        final ChildrenCreatable<String, String> useCase = mockUseCase();
        given(serializer.deserialize(BODY, Command.class)).willReturn(new Command(PARENT, List.of(DUNE, EMMA)));
        willThrow(new IllegalArgumentException(REFUSED)).given(childChecks).checkCreate(any());

        assertThatThrownBy(() -> dispatcher(useCase).onCreate(BODY, null)).isInstanceOf(IllegalArgumentException.class)
            .hasMessage(REFUSED);
        then(useCase).should(never()).create(PARENT, List.of(DUNE, EMMA));
    }

    @Test
    void shouldBindTheTenantForTheCommandsDuration() {

        final ChildrenCreatable<String, String> useCase = (parent, children) -> binding.add(CREATE_STEP);
        given(serializer.deserialize(BODY, Command.class)).willReturn(new Command(PARENT, List.of(DUNE)));

        dispatcher(useCase).onCreate(BODY, TENANT);

        assertThat(binding).containsExactly("bind acme", CREATE_STEP, CLOSE);
    }

    @Test
    void shouldRejectBodyThatDeserializesToNull() {

        given(serializer.deserialize(BODY, Command.class)).willReturn(null);

        assertThatThrownBy(() -> dispatcher(mockUseCase()).onCreate(BODY, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Command");
    }

    @SuppressWarnings("unchecked")
    private static ChildrenCreatable<String, String> mockUseCase() {

        return mock(ChildrenCreatable.class);
    }

    private CliChildrenCreationDispatcher<Command, String, String> dispatcher(
        final ChildrenCreatable<String, String> useCase) {

        return new CliChildrenCreationDispatcher<>(serializer, Command.class, useCase, tenantBinder, parentChecks,
            childChecks);
    }

    /**
     * A command naming a parent and its children.
     *
     * @param parent   the parent.
     * @param children the children.
     */
    private record Command(String parent, List<String> children) implements ParentWithChildren<String, String> {}
}
