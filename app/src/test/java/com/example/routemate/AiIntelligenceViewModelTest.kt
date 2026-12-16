package com.example.routemate

import com.example.routemate.data.remote.*
import com.example.routemate.viewmodel.AiIntelligenceModule
import com.example.routemate.viewmodel.AiIntelligenceUiState
import com.example.routemate.viewmodel.AiIntelligenceViewModel
import org.junit.Assert.*
import org.junit.Test

class AiIntelligenceViewModelTest {

    @Test
    fun testAllSevenModulesExist() {
        assertEquals(7, AiIntelligenceModule.entries.size)
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.FUEL_CALCULATOR))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.PRE_RIDE_CHECKLIST))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.WEATHER_ADVISOR))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.TRIP_COST_PREDICTOR))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.RIDER_TRUST_COMPATIBILITY))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.BEST_SEASON_TO_TRAVEL))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.RIDING_GEAR_ADVISOR))
    }

    @Test
    fun testInitialStateDefaults() {
        val state = AiIntelligenceUiState()
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertNull(state.actionSuccess)
        assertNull(state.compatibilityData)
        assertNull(state.bestTimeData)
        assertNull(state.costPredictionData)
        assertNull(state.behaviourData)
        assertNull(state.trustProfile)
        assertNull(state.moderationData)
        assertNull(state.fuelCalculatorData)
        assertNull(state.preRideChecklistData)
        assertNull(state.weatherAdvisorData)
        assertNull(state.bestSeasonData)
        assertNull(state.gearAdvisorData)
    }

    @Test
    fun testBlankDestinationBestTimeSetsValidationError() {
        val vm = AiIntelligenceViewModel()
        vm.loadBestTime("   ")
        assertEquals("Please enter a destination name", vm.uiState.value.errorMessage)
        vm.clearFeedback()
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun testDtoFallbackDefaultsAndBehaviourDetailsAreSafe() {
        val compat = LearnedCompatibilityResponseDto()
        assertEquals("rule_based_fallback", compat.modelInfo.modelMode)
        assertEquals(0, compat.matches.size)

        val behaviour = RidingBehaviourScoreDto()
        assertFalse(behaviour.reliableData)
        assertNull(behaviour.overallScore)
        assertTrue(behaviour.speedSeries.isEmpty())
        assertTrue(behaviour.insights.isEmpty())

        val histItem = RidingBehaviourHistoryItemDto(
            id = 1,
            tripId = 25,
            rideTitle = "Chennai to Ooty",
            overallScore = 86,
            smoothnessScore = 88,
            speedDisciplineScore = 92,
            accelerationScore = 82,
            brakingScore = 84,
            distanceKm = 128.4,
            durationMinutes = 145,
            speedSeries = listOf(SpeedSampleDto("07:10", 48.0), SpeedSampleDto("07:20", 62.5))
        )
        assertEquals("Chennai to Ooty", histItem.rideTitle)
        assertEquals(2, histItem.speedSeries.size)
    }
}
