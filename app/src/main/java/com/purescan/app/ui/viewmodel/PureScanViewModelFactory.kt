package com.purescan.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.purescan.app.data.repository.PureScanRepository

class PureScanViewModelFactory(
    private val repository: PureScanRepository,
    private val recordId: Long = -1L,
    private val preselectedCompareId: Long? = null,
    private val startInCompareMode: Boolean = false
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) ->
                HomeViewModel(repository) as T
            modelClass.isAssignableFrom(ScanResultViewModel::class.java) ->
                ScanResultViewModel(recordId, repository) as T
            modelClass.isAssignableFrom(HistoryViewModel::class.java) ->
                HistoryViewModel(repository, preselectedCompareId, startInCompareMode) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
