package org.cpimtn.marxist.android.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jskaleel.epub.EpubReaderConfig
import com.jskaleel.epub.EpubSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import org.cpimtn.marxist.android.domain.usecase.GetBookFilePathUseCase
import javax.inject.Inject

/**
 * Hands a downloaded book off to the epub reader library (`com.jskaleel.epub:reader`). Lives in
 * :app since it's the only module wired to both the catalog (:use-cases/:domain) and the reader.
 *
 * The catalog book id is passed to the reader as its `bookId`, so the reader stores the reading
 * position, bookmarks and highlights under the same id the catalog uses — no id mapping to keep.
 */
@HiltViewModel
class OpenBookViewModel @Inject constructor(
    private val getBookFilePathUseCase: GetBookFilePathUseCase,
) : ViewModel() {

    private val _readerReady = MutableSharedFlow<EpubReaderConfig>(extraBufferCapacity = 1)
    val readerReady: SharedFlow<EpubReaderConfig> = _readerReady.asSharedFlow()

    fun openBook(bookId: String) {
        viewModelScope.launch {
            val filePath = getBookFilePathUseCase(bookId) ?: return@launch
            _readerReady.emit(
                EpubReaderConfig(source = EpubSource.FromFile(filePath), bookId = bookId)
            )
        }
    }
}
