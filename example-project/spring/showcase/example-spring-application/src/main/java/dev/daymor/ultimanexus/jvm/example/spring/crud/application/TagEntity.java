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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.proxy.HibernateProxy;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * JPA entity representing a tag for categorizing companies.
 *
 * <p>
 * {@code TagEntity} demonstrates a simple entity used as the
 * target of a {@code @ManyToMany} relationship from
 * {@link CompanyEntity}. In the manual example, the association
 * uses a direct {@code @JoinTable} mapping.
 * </p>
 *
 * {@snippet :
 *
 * TagEntity tag = TagEntity.builder().label("tech").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyEntity
 * @since  0.9.0
 */
@Entity
@Table(name = "tag")
public class TagEntity implements Identifiable<UUID> {

    @Serial
    private static final long serialVersionUID = 4821057639102847365L;

    /** The unique identifier. */
    @Id
    @Nullable
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false)
    private UUID id;

    /** The tag label (non-nullable). */
    @Column(nullable = false)
    private String label;

    TagEntity() {}

    private TagEntity(@Nullable final UUID id, final String label) {

        this.id = id;
        this.label = label;
    }

    /**
     * Creates a new builder.
     *
     * @return a new builder
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Creates a builder pre-populated with current values.
     *
     * @return a pre-populated builder
     */
    public Builder toBuilder() {

        return new Builder().id(this.id).label(this.label);
    }

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }

    /**
     * Returns the tag label.
     *
     * @return the label
     */
    public String getLabel() {

        return label;
    }

    @Override
    public final boolean equals(final Object obj) {

        if (obj == null) {

            return false;
        }
        final Class<?> thisClass;

        if (this instanceof final HibernateProxy hp) {

            thisClass = hp.getHibernateLazyInitializer().getPersistentClass();
        } else {

            thisClass = this.getClass();
        }
        final Class<?> oClass;

        if (obj instanceof final HibernateProxy hp) {

            oClass = hp.getHibernateLazyInitializer().getPersistentClass();
        } else {

            oClass = obj.getClass();
        }

        if (thisClass != oClass) {

            return false;
        }
        return this == obj || (getId() != null && getId().equals(((Identifiable<?>) obj).getId()));
    }

    @Override
    public final int hashCode() {

        int notNull = 0;

        if (getId() != null) {

            notNull = 1;
        }

        if (this instanceof final HibernateProxy hp) {

            return Objects.hash(getId(), hp.getHibernateLazyInitializer().getPersistentClass().hashCode(), notNull);
        }
        return Objects.hash(getId(), getClass().hashCode(), notNull);
    }

    @Override
    public final int compareTo(final Identifiable<UUID> object) {

        Objects.requireNonNull(object, "The object to be compared to mustn't be null.");

        if (getId() == null) {

            return -1;
        }
        return getId().compareTo(object.getId());
    }

    /**
     * Builder for {@link TagEntity}.
     */
    public static final class Builder {

        /** The unique identifier. */
        @Nullable
        private UUID id;

        /** The tag label. */
        @Nullable
        private String label;

        private Builder() {}

        /**
         * Sets the unique identifier.
         *
         * @param  id the identifier
         * @return    this builder
         */
        public Builder id(@Nullable final UUID id) {

            this.id = id;
            return this;
        }

        /**
         * Sets the tag label.
         *
         * @param  label the label
         * @return       this builder
         */
        public Builder label(@Nullable final String label) {

            this.label = label;
            return this;
        }

        /**
         * Builds a new {@link TagEntity}.
         *
         * @return a new entity instance
         */
        public TagEntity build() {

            return new TagEntity(id, label);
        }
    }
}
