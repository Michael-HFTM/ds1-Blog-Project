package ch.diamondh3art.blogui.boundary;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SearchQueryTest {

    @Test
    void blankParametersAreLeftOut() {
        SearchQuery searchQuery = new SearchQuery("  ", "", -3);

        assertThat(searchQuery.isSearch()).isFalse();
        assertThat(searchQuery.isFiltered()).isFalse();
        assertThat(searchQuery.page()).isZero();
        assertThat(searchQuery.urlForPage(0)).isEqualTo("/");
    }

    @Test
    void searchTermIsEncodedCompletely() {
        SearchQuery searchQuery = new SearchQuery(" c++ & jedi=1 ", "bob", 0);

        assertThat(searchQuery.urlForPage(2))
                .isEqualTo("/?searchString=c%2B%2B%20%26%20jedi%3D1&author=bob&page=2");
    }

    @Test
    void authorLinksKeepTheSearchAndStartOnTheFirstPage() {
        SearchQuery searchQuery = new SearchQuery("jedi", "bob", 3);

        assertThat(searchQuery.urlForAuthor("alice")).isEqualTo("/?searchString=jedi&author=alice");
        assertThat(searchQuery.urlWithoutAuthor()).isEqualTo("/?searchString=jedi");
    }
}
