package ch.diamondh3art.blog.control.search;

import ch.diamondh3art.blog.entity.Blog;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Readiness;
import org.hibernate.search.mapper.orm.session.SearchSession;

/**
 * Hibernate Search brings no health check of its own, so without this the backend would report
 * ready while every search fails. Runs a real count query against the index, which covers the
 * connection to Elasticsearch as well as the existence of the index.
 */
@Readiness
@ApplicationScoped
public class SearchIndexHealthCheck implements HealthCheck {

    static final String NAME = "Elasticsearch search index health check";

    @Inject
    SearchSession searchSession;

    @Override
    // the search session is bound to a request, health probes do not have one by themselves
    @ActivateRequestContext
    public HealthCheckResponse call() {
        try {
            long indexedBlogs = searchSession.search(Blog.class)
                    .where(predicate -> predicate.matchAll())
                    .fetchTotalHitCount();
            return HealthCheckResponse.named(NAME).up()
                    .withData("indexedBlogs", indexedBlogs)
                    .build();
        } catch (RuntimeException exception) {
            return HealthCheckResponse.named(NAME).down()
                    .withData("error", exception.getMessage())
                    .build();
        }
    }
}
