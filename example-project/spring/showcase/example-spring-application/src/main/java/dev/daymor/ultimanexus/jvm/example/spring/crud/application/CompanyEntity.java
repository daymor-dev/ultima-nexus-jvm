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
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.proxy.HibernateProxy;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * JPA entity representing a company persisted in the database.
 *
 * <p>
 * {@code CompanyEntity} is the persistence model for the company
 * resource. It implements the framework's {@link Identifiable}
 * contract and provides a builder pattern for convenient
 * construction. Hibernate's {@code @SoftDelete} converts physical
 * deletes into logical deletes. The identity methods
 * ({@code equals}, {@code hashCode}, {@code compareTo}) are
 * Hibernate-proxy-aware to handle lazy-loading correctly.
 * </p>
 *
 * {@snippet :
 *
 * Address address = new Address("123 Main St", "Springfield", "62704");
 *
 * CompanyEntity entity
 *     = CompanyEntity.builder().name("Acme Corporation").status(CompanyStatus.ACTIVE).address(address).build();
 *
 * // Use toBuilder for modified copies
 * CompanyEntity renamed = entity.toBuilder().name("Acme International").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyRepository
 * @see    Identifiable
 * @since  0.9.0
 */
@Entity
@Table(name = "company")
@EntityListeners(AuditingEntityListener.class)
@SoftDelete
public class CompanyEntity implements Identifiable<UUID> {

    @Serial
    private static final long serialVersionUID = -6305835702163984261L;

    /** The unique identifier of the company. */
    @Id
    @Nullable
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false)
    private UUID id;

    /** The name of the company (non-nullable). */
    @Column(nullable = false)
    @NotBlank
    private String name;

    /** The operational status of the company. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CompanyStatus status;

    /** Optimistic lock version. */
    @Version
    @Nullable
    private Long version;

    /** Creation timestamp (set once, never updated). */
    @CreatedDate
    @Column(updatable = false)
    @Nullable
    private Instant createdAt;

    /** Last modification timestamp. */
    @LastModifiedDate
    @Nullable
    private Instant lastModifiedAt;

    /** The postal address (embedded value object). */
    @Embedded
    @Nullable
    private Address address;

    /** Tags associated with this company (ManyToMany via @JoinTable). */
    @ManyToMany
    @JoinTable(
        name = "company_tag",
        joinColumns = @JoinColumn(name = "company_id"),
        inverseJoinColumns = @JoinColumn(name = "tag_id"))
    @Nullable
    private Set<TagEntity> tags;

    CompanyEntity() {}

    private CompanyEntity(
        @Nullable final UUID id, final String name, final CompanyStatus status, @Nullable final Long version,
        @Nullable final Instant createdAt, @Nullable final Instant lastModifiedAt, @Nullable final Address address) {

        this.id = id;
        this.name = name;
        this.status = status;
        this.version = version;
        this.createdAt = createdAt;
        this.lastModifiedAt = lastModifiedAt;
        this.address = address;
    }

    /**
     * Creates a new builder for constructing {@code CompanyEntity}
     * instances.
     *
     * @return a new builder
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Creates a builder pre-populated with this entity's current
     * field values.
     *
     * @return a pre-populated builder
     */
    public Builder toBuilder() {

        return new Builder().id(this.id)
            .name(this.name)
            .status(this.status)
            .version(this.version)
            .createdAt(this.createdAt)
            .lastModifiedAt(this.lastModifiedAt)
            .address(this.address)
            .tags(this.tags);
    }

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }

    /**
     * Returns the name of the company.
     *
     * @return the company name
     */
    public String getName() {

        return name;
    }

    /**
     * Returns the operational status of the company.
     *
     * @return the company status
     */
    public CompanyStatus getStatus() {

        return status;
    }

    /**
     * Returns the optimistic lock version.
     *
     * @return the version, or {@code null} for new entities
     */
    @Nullable
    public Long getVersion() {

        return version;
    }

    /**
     * Returns the creation timestamp.
     *
     * @return the creation time, or {@code null} before persist
     */
    @Nullable
    public Instant getCreatedAt() {

        return createdAt;
    }

    /**
     * Returns the last modification timestamp.
     *
     * @return the last modification time, or {@code null}
     */
    @Nullable
    public Instant getLastModifiedAt() {

        return lastModifiedAt;
    }

    /**
     * Returns the postal address.
     *
     * @return the address, or {@code null} if not set
     */
    @Nullable
    public Address getAddress() {

        return address;
    }

    /**
     * Returns the tags associated with this company.
     *
     * @return the tags, or {@code null} if not loaded
     */
    @JsonIgnore
    @Nullable
    public Set<TagEntity> getTags() {

        return tags;
    }

    @Override
    public final boolean equals(final Object obj) {

        if (obj == null) {

            return false;
        }
        final Class<?> thisEffectiveClass;

        if (this instanceof final HibernateProxy hibernateProxy) {

            thisEffectiveClass = hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
        } else {

            thisEffectiveClass = this.getClass();
        }
        final Class<?> oEffectiveClass;

        if (obj instanceof final HibernateProxy hibernateProxy) {

            oEffectiveClass = hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
        } else {

            oEffectiveClass = obj.getClass();
        }

        if (thisEffectiveClass != oEffectiveClass) {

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

        if (this instanceof final HibernateProxy hibernateProxy) {

            return Objects.hash(getId(), hibernateProxy.getHibernateLazyInitializer().getPersistentClass().hashCode(),
                notNull);
        }
        return Objects.hash(getId(), getClass().hashCode(), notNull);
    }

    @Override
    public final int compareTo(final Identifiable<UUID> object) {

        Objects.requireNonNull(object, "The object to be compared to mustn't be null.");
        final Class<?> thisEffectiveClass;

        if (this instanceof final HibernateProxy hibernateProxy) {

            thisEffectiveClass = hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
        } else {

            thisEffectiveClass = this.getClass();
        }
        final Class<?> oEffectiveClass;

        if (object instanceof final HibernateProxy hibernateProxy) {

            oEffectiveClass = hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
        } else {

            oEffectiveClass = object.getClass();
        }

        if (thisEffectiveClass != oEffectiveClass) {

            throw new ClassCastException("The object to be compared to must be of the same type.");
        }
        Objects.requireNonNull(object.getId(), "The object to be compared must have an ID.");

        if (getId() == null) {

            return -1;
        }
        return getId().compareTo(object.getId());
    }

    /**
     * Builder for constructing {@link CompanyEntity} instances.
     */
    public static final class Builder {

        /** The unique identifier. */
        @Nullable
        private UUID id;

        /** The company name. */
        @Nullable
        private String name;

        /** The company status. */
        @Nullable
        private CompanyStatus status;

        /** The optimistic lock version. */
        @Nullable
        private Long version;

        /** The creation timestamp. */
        @Nullable
        private Instant createdAt;

        /** The last modification timestamp. */
        @Nullable
        private Instant lastModifiedAt;

        /** The postal address. */
        @Nullable
        private Address address;

        /** The company tags. */
        @Nullable
        private Set<TagEntity> tags;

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
         * Sets the company name.
         *
         * @param  name the name
         * @return      this builder
         */
        public Builder name(@Nullable final String name) {

            this.name = name;
            return this;
        }

        /**
         * Sets the company status.
         *
         * @param  status the status
         * @return        this builder
         */
        public Builder status(@Nullable final CompanyStatus status) {

            this.status = status;
            return this;
        }

        /**
         * Sets the optimistic lock version.
         *
         * @param  version the version
         * @return         this builder
         */
        public Builder version(@Nullable final Long version) {

            this.version = version;
            return this;
        }

        /**
         * Sets the creation timestamp.
         *
         * @param  createdAt the timestamp
         * @return           this builder
         */
        public Builder createdAt(@Nullable final Instant createdAt) {

            this.createdAt = createdAt;
            return this;
        }

        /**
         * Sets the last modification timestamp.
         *
         * @param  lastModifiedAt the timestamp
         * @return                this builder
         */
        public Builder lastModifiedAt(@Nullable final Instant lastModifiedAt) {

            this.lastModifiedAt = lastModifiedAt;
            return this;
        }

        /**
         * Sets the postal address.
         *
         * @param  address the address
         * @return         this builder
         */
        public Builder address(@Nullable final Address address) {

            this.address = address;
            return this;
        }

        /**
         * Sets the company tags.
         *
         * @param  tags the tags
         * @return      this builder
         */
        public Builder tags(@Nullable final Set<TagEntity> tags) {

            this.tags = tags;
            return this;
        }

        /**
         * Builds a new {@link CompanyEntity} from the configured
         * values.
         *
         * @return a new entity instance
         */
        public CompanyEntity build() {

            final CompanyEntity entity
                = new CompanyEntity(id, name, status, version, createdAt, lastModifiedAt, address);
            entity.tags = this.tags;
            return entity;
        }
    }
}
