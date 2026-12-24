package com.purescan.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purescan.app.data.local.entity.DietGoal
import com.purescan.app.data.local.entity.ProductCacheEntity
import com.purescan.app.data.local.entity.ScanRecordEntity
import com.purescan.app.data.local.entity.UserProfileEntity
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.ui.components.DailyScoreBar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class HomeUiState(
    val records: List<ScanRecordEntity> = emptyList(),
    val profile: UserProfileEntity = UserProfileEntity(),
    val presetProducts: List<ProductCacheEntity> = emptyList(),
    val todayScore: Int? = null,
    val fallbackAvgScore: Int? = null,
    val weeklyScanCount: Int = 0,
    val weeklyRedIngredients: Int = 0,
    val weeklyDateRange: String = "",
    val activeDaysInWeek: Int = 0,
    val weeklyBars: List<DailyScoreBar> = emptyList()
)

class HomeViewModel(
    private val repository: PureScanRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeAllRecords(),
        repository.observeUserProfile(),
        repository.observePresetProducts()
    ) { records, profile, presets ->
        val dayKeyFmt = SimpleDateFormat("yyyyMMdd", Locale.CHINA)
        val todayKey = dayKeyFmt.format(Date())
        val weekStartCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        val weekStartMillis = weekStartCal.timeInMillis

        val scoredRecords = records.filter { it.healthScore >= 0 }
        val weeklyRecords = records.filter { it.scannedAt >= weekStartMillis }
        val todayScoredRecords = scoredRecords.filter { dayKeyFmt.format(Date(it.scannedAt)) == todayKey }

        val todayScore = if (todayScoredRecords.isEmpty()) null else todayScoredRecords.map { it.healthScore }.average().toInt()
        val fallbackAvg = if (scoredRecords.isEmpty()) null else scoredRecords.map { it.healthScore }.average().toInt()
        val weeklyRedCount = weeklyRecords.sumOf { it.redCount }
        val bars = buildLast7DaysBars(scoredRecords)
        val rangeText = if (bars.size >= 2) "${bars.first().dateLabel} – ${bars.last().dateLabel}" else ""
        val activeDays = bars.count { it.avgScore != null }

        HomeUiState(
            records = records,
            profile = profile,
            presetProducts = presets.take(10),
            todayScore = todayScore,
            fallbackAvgScore = fallbackAvg,
            weeklyScanCount = weeklyRecords.size,
            weeklyRedIngredients = weeklyRedCount,
            weeklyDateRange = rangeText,
            activeDaysInWeek = activeDays,
            weeklyBars = bars
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun updateDietGoal(goal: DietGoal) {
        val current = uiState.value.profile
        if (current.dietGoalEnum() == goal) return
        viewModelScope.launch {
            repository.saveUserProfile(current.copy(dietGoal = goal.name))
        }
    }

    fun analyzePresetProduct(product: ProductCacheEntity, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.analyzeAndSave(
                productName = product.name,
                brand = product.brand,
                barcode = product.barcode,
                scanMode = "BARCODE",
                rawIngredients = product.rawIngredients,
                nutritionJson = product.nutritionJson
            )
            onReady(id)
        }
    }

    private fun buildLast7DaysBars(records: List<ScanRecordEntity>): List<DailyScoreBar> {
        val weekdayFmt = SimpleDateFormat("E", Locale.CHINA)
        val dateFmt = SimpleDateFormat("MM/dd", Locale.CHINA)
        val dayKeyFmt = SimpleDateFormat("yyyyMMdd", Locale.CHINA)
        val grouped = records.groupBy { dayKeyFmt.format(Date(it.scannedAt)) }

        val result = mutableListOf<DailyScoreBar>()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        repeat(7) { idx ->
            val date = cal.time
            val key = dayKeyFmt.format(date)
            val dayRecords = grouped[key].orEmpty()
            val isToday = idx == 6
            val weekday = if (isToday) "今天" else weekdayFmt.format(date).replace("星期", "周")
            result.add(
                DailyScoreBar(
                    dayLabel = weekday,
                    dateLabel = dateFmt.format(date),
                    avgScore = if (dayRecords.isEmpty()) null else dayRecords.map { it.healthScore }.average().toInt(),
                    count = dayRecords.size,
                    isToday = isToday
                )
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }
}
