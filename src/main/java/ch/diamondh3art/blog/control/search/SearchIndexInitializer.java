package ch.diamondh3art.blog.control.search;

import ch.diamondh3art.blog.control.BlogRepository;
import ch.diamondh3art.blog.entity.Blog;
import io.quarkus.logging.Log;
import io.quarkus.runtime.StartupEvent;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.interceptor.Interceptor;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.hibernate.search.mapper.orm.mapping.SearchMapping;

/**
 * Fills the search index from the database on every start. The index is recreated empty on start
 * (schema-management drop-and-create), and Hibernate Search only indexes entities that change
 * through Hibernate ORM - blogs already stored in MySQL would otherwise never be found.
 */
@ApplicationScoped
public class SearchIndexInitializer {

    @Inject
    SearchMapping searchMapping;
    @Inject
    BlogRepository blogRepository;
    @ConfigProperty(name = "blog.search.reindex-on-start", defaultValue = "true")
    boolean reindexOnStart;

    // runs after DataInitialization (default priority APPLICATION + 500), so seeded blogs are
    // already committed and the index ends up as an exact copy of the database
    void reindex(@Observes @Priority(Interceptor.Priority.APPLICATION + 1000) StartupEvent event)
            throws InterruptedException {
        if (!reindexOnStart) {
            Log.info("Rebuilding the search index is disabled (blog.search.reindex-on-start=false)");
            return;
        }

        long start = System.currentTimeMillis();
        // blocks the start on purpose: the app is not ready before its search finds everything.
        // Comments come along through @IndexedEmbedded, so the blog scope covers them as well
        searchMapping.scope(Blog.class).massIndexer().startAndWait();
        Log.infof("Search index rebuilt from the database: %d blogs in %d ms",
                blogRepository.count(), System.currentTimeMillis() - start);
    }
}
