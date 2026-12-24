package com.purescan.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purescan.app.data.local.entity.ScanRecordEntity
import com.purescan.app.data.repository.PureScanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val totalCount: Int = 0,
    val filteredRecords: List<ScanRecordEntity> = emptyList(),
    val query: String = "",
    val filter: String = "ALL",
    val compareMode: Boolean = false,
    val selectedForCompare: List<Long> = emptyList()
)

class HistoryViewModel(
    private val repository: PureScanRepository,
    preselectedCompareId: Long? = null,
    startInCompareMode: Boolean = false
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _filter = MutableStateFlow("ALL")
    private val _compareMode = MutableStateFlow(startInCompareMode || preselectedCompareId != null)
    private val _selectedIds = MutableStateFlow(
        if (preselectedCompareId != null) listOf(preselectedCompareId) else emptyList()
    )

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.observeAllRecords(),
        _query,
        _filter,
        _compareMode,
        _selectedIds
    ) { records, q, f, cmp, sel ->
        val filtered = records.filter { r ->
            val matchQuery = q.isBlank() ||
                r.productName.contains(q, ignoreCase = true) ||
                r.brand.contains(q, ignoreCase = true) ||
                r.rawIngredients.contains(q, ignoreCase = true)
            val matchFilter = when (f) {
                "FAV" -> r.isFavorite
                "ALL" -> true
                else -> r.riskGrade == f
            }
            matchQuery && matchFilter
        }
        HistoryUiState(
            totalCount = records.size,
            filteredRecords = filtered,
            query = q,
            filter = f,
            compareMode = cmp,
            selectedForCompare = sel
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(
            compareMode = startInCompareMode || preselectedCompareId != null,
            selectedForCompare = if (preselectedCompareId != null) listOf(preselectedCompareId) else emptyList()
        )
    )

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setFilter(value: String) {
        _filter.value = value
    }

    fun toggleCompareMode() {
        val next = !_compareMode.value
        _compareMode.value = next
        if (!next) _selectedIds.value = emptyList()
    }

    fun toggleSelectForCompare(recordId: Long) {
        val current = _selectedIds.value
        _selectedIds.value = when {
            recordId in current -> current - recordId
            current.size < 2 -> current + recordId
            else -> listOf(current[1], recordId)
        }
    }

    fun deleteRecord(record: ScanRecordEntity) {
        viewModelScope.launch {
            repository.deleteRecord(record.id)
        }
    }

    fun restoreRecord(record: ScanRecordEntity) {
        viewModelScope.launch {
            repository.restoreRecord(record)
        }
    }
}
