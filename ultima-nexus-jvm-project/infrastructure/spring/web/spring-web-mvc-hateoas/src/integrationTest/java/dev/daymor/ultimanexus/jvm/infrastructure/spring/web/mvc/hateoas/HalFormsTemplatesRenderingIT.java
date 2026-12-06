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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.hateoas.config.EnableHypermediaSupport.HypermediaType;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Verifies that the framework's tier-3 affordance attachment
 * pattern — {@code Affordances.of(link).afford(method).withInput(class).withName(name)
 * .andAfford(method).withInput(class).withName(name).build().toLink()} —
 * results in a fully-rendered HAL-FORMS {@code _templates} block
 * when the client requests {@code application/prs.hal-forms+json}.
 *
 * <p>
 * The framework's generated controllers (per {@code HateoasControllerSupport}
 * in {@code processor-java-spring}) emit affordances via this exact
 * pattern; this test pins the contract independent of any
 * generated code by attaching three affordances (PUT update, PATCH
 * update, DELETE) to the self link of an EntityModel and asserting
 * the resulting {@code _templates} entries by name and method.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration
class HalFormsTemplatesRenderingIT {

    /** REST resource path for the {@link Author} entity. */
    private static final String AUTHORS_PATH = "/authors/1";

    /** Affordance name for the PUT (update) operation. */
    private static final String UPDATE_AFFORDANCE_NAME = "updateAuthor";

    /** Affordance name for the PATCH (partial update) operation. */
    private static final String PATCH_AFFORDANCE_NAME = "patchAuthor";

    /** Affordance name for the DELETE operation. */
    private static final String DELETE_AFFORDANCE_NAME = "deleteAuthor";

    /** HTTP status code for OK responses. */
    private static final int HTTP_OK = 200;

    /** Spring web application context the test boots. */
    @Autowired
    private WebApplicationContext context;

    /** {@link MockMvc} the test exercises against the controller wired below. */
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void shouldRenderHalFormsTemplatesForFrameworkAffordancePattern() throws Exception {

        final MvcResult result = mockMvc.perform(get(AUTHORS_PATH).accept(MediaTypes.HAL_FORMS_JSON)).andReturn();

        final String body = result.getResponse().getContentAsString();
        assertThat(result.getResponse().getStatus()).isEqualTo(HTTP_OK);
        assertThat(body).as("HAL-FORMS response body").isNotEmpty();
        assertThat(body).as("Response should contain _templates block emitted by HAL-FORMS module")
            .contains("\"_templates\"")
            .contains("\"" + UPDATE_AFFORDANCE_NAME + "\"")
            .contains("\"" + PATCH_AFFORDANCE_NAME + "\"")
            .contains("\"" + DELETE_AFFORDANCE_NAME + "\"")
            .contains("\"PUT\"")
            .contains("\"PATCH\"")
            .contains("\"DELETE\"");
    }

    /**
     * Plain entity used to expose a {@code name} property in the affordance template.
     *
     * @param name The author's display name.
     */
    public record Author(String name) {

        /** Default no-args constructor for HAL-FORMS property introspection. */
        Author() {

            this("");
        }
    }

    /** Test controller emitting the framework's exact tier-3 affordance pattern. */
    @RestController
    public static class AuthorTestController {

        @GetMapping("/authors/{id}")
        public EntityModel<Author> findById(@PathVariable final long id) {

            final Author author = new Author("Alice");
            final Link selfLink = Affordances.of(Link.of("/authors/" + id))
                .afford(HttpMethod.PUT)
                .withInput(Author.class)
                .withName(UPDATE_AFFORDANCE_NAME)
                .andAfford(HttpMethod.PATCH)
                .withInput(Author.class)
                .withName(PATCH_AFFORDANCE_NAME)
                .andAfford(HttpMethod.DELETE)
                .withName(DELETE_AFFORDANCE_NAME)
                .build()
                .toLink();
            return EntityModel.of(author).add(selfLink);
        }
    }

    /** Minimal Spring MVC config enabling HAL + HAL-FORMS hypermedia support. */
    @Configuration
    @EnableWebMvc
    @EnableHypermediaSupport(type = {
        HypermediaType.HAL, HypermediaType.HAL_FORMS
    })
    static class HalFormsRenderingFixture {

        @Bean
        AuthorTestController authorTestController() {

            return new AuthorTestController();
        }
    }
}
