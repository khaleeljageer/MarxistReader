package org.cpimtn.marxist.android.domain.repository

/**
 * Seam onto the epub reader library's own book list, which keeps a separate database. Books are
 * opened in the reader under their catalog id, so the same id addresses them here. Implemented in
 * `:app` — the only module wired to both the catalog and the reader — so use cases can clean up
 * after a book without any module below `:app` knowing the reader exists.
 */
interface ReaderLibrary {
    /**
     * Drops [bookId] from the reader's library, discarding its reading position, bookmarks and
     * highlights. A no-op for a book that was never opened in the reader.
     */
    suspend fun removeBook(bookId: String)
}
