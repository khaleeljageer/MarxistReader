package org.cpimtn.marxist.android.app

import com.jskaleel.epub.EpubLibrary
import org.cpimtn.marxist.android.domain.repository.ReaderLibrary
import javax.inject.Inject

/**
 * Implements the [ReaderLibrary] port against the epub reader library's [EpubLibrary] (bound by
 * the library's own Hilt modules). Lives in `:app` for the same reason [OpenBookViewModel] does —
 * it is the only module wired to both the catalog and the reader.
 */
class ReaderLibraryImpl @Inject constructor(
    private val epubLibrary: EpubLibrary,
) : ReaderLibrary {

    override suspend fun removeBook(bookId: String) {
        epubLibrary.delete(bookId)
    }
}
