package com.crateo.platform.core.persistence;

import com.crateo.platform.core.tenant.TenantContext;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactoryBean;
import org.springframework.data.repository.Repository;

/**
 * Builds a module's Spring Data repositories in a system tenant scope. Every module sets it as
 * {@code repositoryFactoryBeanClass} on its {@code @EnableJpaRepositories}.
 *
 * <p>Building a repository resolves each {@code @Query} method, and Spring Data opens a short-lived session to look for
 * a named count query. Module persistence units are multi-tenant and {@code TenantIdentifierResolver} returns
 * {@code null} outside a tenant scope, so at startup Hibernate would refuse that session ("no tenant identifier
 * specified") and the context would fail. The scope covers only this startup work: queries still run in whatever
 * scope their caller sets, and a malformed {@code @Query} still fails at startup.
 *
 * @param <T>  the repository type
 * @param <S>  the entity type
 * @param <ID> the entity's id type
 */
public class SystemScopedJpaRepositoryFactoryBean<T extends Repository<S, ID>, S, ID>
        extends JpaRepositoryFactoryBean<T, S, ID> {

    /**
     * Creates the factory bean for {@code repositoryInterface}, as Spring Data does for each repository it finds.
     *
     * @param repositoryInterface the repository interface
     */
    public SystemScopedJpaRepositoryFactoryBean(Class<? extends T> repositoryInterface) {
        super(repositoryInterface);
    }

    /**
     * Builds the repository, and resolves its query methods, in a system tenant scope.
     */
    @Override
    public void afterPropertiesSet() {
        TenantContext.runAsSystem(super::afterPropertiesSet);
    }
}
