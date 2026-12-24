package com.purescan.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purescan.app.data.local.entity.ScanRecordEntity
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.domain.model.IngredientAnalysisResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class NutritionFacts(
    @SerialName("energy_kj")
    val energyKj: Double? = null,
    @SerialName("sugar_g")
    val sugarG: Double? = null,
    @SerialName("fat_g")
    val fatG: Double? = null,
    @SerialName("sodium_mg")
    val sodiumMg: Double? = null
) {
    fun hasAnyValue(): Boolean = energyKj != null || sugarG != null || fatG != null || sodiumMg != null
}

data class ScanResultUiState(
    val record: ScanRecordEntity? = null,
    val analysis: IngredientAnalysisResult? = null,
    val nutrition: NutritionFacts? = null,
    val aiText: String = "",
    val isStreamingAi: Boolean = false
)

class ScanResultViewModel(
    private val recordId: Long,
    private val repository: PureScanRepository
) : ViewModel() {

    private val nutritionJsonParser = Json { ignoreUnknownKeys = true }
    private val _aiStreamingText = MutableStateFlow("")
    private val _isStreamingAi = MutableStateFlow(false)
    private var aiJob: Job? = null

    val uiState: StateFlow<ScanResultUiState> = combine(
        repository.observeRecordById(recordId),
        _aiStreamingText,
        _isStreamingAi
    ) { record, streamingText, isStreaming ->
        val analysis = record?.let { repository.decodeAnalysis(it) }
        val nutrition = record?.nutritionJson
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { nutritionJsonParser.decodeFromString<NutritionFacts>(raw) }.getOrNull() }
            ?.takeIf { it.hasAnyValue() }

        ScanResultUiState(
            record = record,
            analysis = analysis,
            nutrition = nutrition,
            aiText = streamingText.ifBlank { record?.aiSummary.orEmpty() },
            isStreamingAi = isStreaming
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScanResultUiState()
    )

    fun toggleFavorite() {
        val current = uiState.value.record ?: return
        viewModelScope.launch {
            repository.toggleFavorite(current.id, !current.isFavorite)
        }
    }

    fun requestAiCommentary() {
        val current = uiState.value.record ?: return
        if (_isStreamingAi.value) return
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _isStreamingAi.value = true
            _aiStreamingText.value = ""
            val sb = StringBuilder()
            try {
                repository.streamAiCommentary(current).collect { chunk ->
                    sb.append(chunk)
                    _aiStreamingText.value = sb.toString()
                }
                if (sb.isNotEmpty()) {
                    repository.saveAiSummary(current.id, sb.toString())
                }
            } finally {
                _isStreamingAi.value = false
            }
        }
    }
}
