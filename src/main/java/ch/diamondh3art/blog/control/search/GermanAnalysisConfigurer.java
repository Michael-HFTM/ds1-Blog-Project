package ch.diamondh3art.blog.control.search;

import io.quarkus.hibernate.search.orm.elasticsearch.SearchExtension;
import org.hibernate.search.backend.elasticsearch.analysis.ElasticsearchAnalysisConfigurationContext;
import org.hibernate.search.backend.elasticsearch.analysis.ElasticsearchAnalysisConfigurer;

/**
 * Defines the analyzers that the mapping in {@code Blog} and {@code Comment} refers to by name.
 * Elasticsearch creates them in the index settings when Hibernate Search builds the index.
 */
@SearchExtension
public class GermanAnalysisConfigurer implements ElasticsearchAnalysisConfigurer {

    /** Full-text analyzer for German prose, see {@link #configure}. */
    public static final String GERMAN = "german";
    /** Normalizer for keyword fields that should match regardless of case and accents. */
    public static final String LOWERCASE = "lowercase";

    @Override
    public void configure(ElasticsearchAnalysisConfigurationContext context) {
        // Same chain as the built-in "german" analyzer of Elasticsearch, but with the light
        // stemmer: it only strips inflection endings ("Häuser" -> "haus") instead of cutting
        // words down aggressively, which keeps fuzzy matches on the stem meaningful.
        context.analyzer(GERMAN).custom()
                .tokenizer("standard")
                .tokenFilters("lowercase", "german_stop", "german_normalization", "german_stemmer");

        // drops "der", "und", "ist" ... so they neither match nor inflate the score
        context.tokenFilter("german_stop")
                .type("stop")
                .param("stopwords", "_german_");

        // light_german stems words, german_normalization above already folded ä/ö/ü/ß and ae/oe/ue
        context.tokenFilter("german_stemmer")
                .type("stemmer")
                .param("language", "light_german");

        context.normalizer(LOWERCASE).custom()
                .tokenFilters("lowercase", "asciifolding");
    }
}
