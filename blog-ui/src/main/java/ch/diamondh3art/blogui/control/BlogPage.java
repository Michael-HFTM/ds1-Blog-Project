package ch.diamondh3art.blogui.control;

import java.util.List;

/**
 * One page of GET /blogs: the hits in {@code data}, everything for the pager in {@code meta}.
 * Mirrors {@code PagedResponse} of the backend.
 */
public record BlogPage(List<BlogHit> data, PageMeta meta) {

    /**
     * @param totalCount hits across all pages
     * @param pageCount  number of pages for the requested size
     * @param page       zero-based index of this page
     * @param count      hits on this page
     */
    public record PageMeta(long totalCount, int pageCount, int page, int size, int count) {

        public boolean hasPrevious() {
            return page > 0;
        }

        public boolean hasNext() {
            return page + 1 < pageCount;
        }
    }

    public boolean isEmpty() {
        return data == null || data.isEmpty();
    }
}
