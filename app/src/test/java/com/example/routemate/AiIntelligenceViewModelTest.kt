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
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.RIDER_MATCHING))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.BEST_TIME_TO_RIDE))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.TRIP_COST_PREDICTOR))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.RIDING_BEHAVIOUR))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.AUTO_TEAM_BUILDER))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.TRUST_AND_SAFETY))
        assertTrue(AiIntelligenceModule.entries.contains(AiIntelligenceModule.MEETING_POINT_ETA))
    }

    @Test
    fun testInitialStateDefaults() {
        val state = AiIntelligenceUiState()
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertNull(state.compatibilityData)
        assertNull(state.bestTimeData)
        assertNull(state.costPredictionData)
        assertNull(state.behaviourData)
        assertNull(state.autoTeamData)
        assertNull(state.trustProfile)
        assertNull(state.moderationData)
        assertNull(state.meetingPointPrediction)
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

        val mp = MeetingPointPredictionResponseDto()
        assertFalse(mp.hasMeetingPoint)
        assertFalse(mp.groupSplitWarning)
    }
}
