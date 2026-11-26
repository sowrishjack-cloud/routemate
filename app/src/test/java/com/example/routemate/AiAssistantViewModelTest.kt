package com.example.routemate

import com.example.routemate.data.remote.*
import com.example.routemate.viewmodel.AiAssistantViewModel
import com.example.routemate.viewmodel.ChatMessageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AiAssistantViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testInitialUiState() {
        val viewModel = AiAssistantViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        val state = viewModel.uiState.value

        assertFalse(state.isLoading)
        assertNull(state.conversationId)
        assertEquals("", state.currentQuery)
        assertTrue(state.messages.isNotEmpty())
        assertEquals("assistant", state.messages.first().sender)
        assertTrue(state.suggestions.isNotEmpty())
    }

    @Test
    fun testOnQueryChange() {
        val viewModel = AiAssistantViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onQueryChange("Chennai to Ooty")
        assertEquals("Chennai to Ooty", viewModel.uiState.value.currentQuery)
    }

    @Test
    fun testClearChat() {
        val viewModel = AiAssistantViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onQueryChange("Pending query")
        viewModel.clearChat()

        val state = viewModel.uiState.value
        assertEquals("", state.currentQuery)
        assertNull(state.conversationId)
        assertNull(state.errorMessage)
        assertEquals(1, state.messages.size)
    }

    @Test
    fun testToggleChecklistItem() {
        val viewModel = AiAssistantViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        val msgId = viewModel.uiState.value.messages.first().id

        viewModel.toggleChecklistItem(msgId, "Riding Jacket")
        val updatedMsg = viewModel.uiState.value.messages.first { it.id == msgId }
        assertTrue(updatedMsg.checkedItems.contains("Riding Jacket"))

        // Toggle again to uncheck
        viewModel.toggleChecklistItem(msgId, "Riding Jacket")
        val uncheckMsg = viewModel.uiState.value.messages.first { it.id == msgId }
        assertFalse(uncheckMsg.checkedItems.contains("Riding Jacket"))
    }

    @Test
    fun testToggleRouteStop() {
        val viewModel = AiAssistantViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        val stop = RouteStopItemDto(id = "stop_1", name = "Scenic Viewpoint", isAddedToRoute = false)
        val customMsg = ChatMessageItem(
            id = "custom_msg",
            sender = "assistant",
            text = "Here are stops",
            routeStops = listOf(stop)
        )

        viewModel.toggleRouteStop("custom_msg", "stop_1")
        assertEquals("", viewModel.uiState.value.currentQuery)
    }

    @Test
    fun testAiAskResponseDataSafeGetters() {
        val emptyResponse = AiAskResponseData(message = null, intent = null)
        assertEquals("No response generated", emptyResponse.safeMessage)
        assertEquals("GENERAL", emptyResponse.safeIntent)

        val validResponse = AiAskResponseData(message = "Hello Rider", intent = "PLAN_TRIP")
        assertEquals("Hello Rider", validResponse.safeMessage)
        assertEquals("PLAN_TRIP", validResponse.safeIntent)
    }

    @Test
    fun testRouteStopDtoHelpers() {
        val highwayStop = RouteStopItemDto(distanceFromRouteKm = 1.5, detourDistanceKm = 0.0)
        assertTrue(highwayStop.isOnRoute)
        assertEquals("Directly on Highway", highwayStop.detourDisplay)

        val detourStop = RouteStopItemDto(distanceFromRouteKm = 8.0, detourDistanceKm = 12.0, detourTimeMinutes = 15)
        assertFalse(detourStop.isOnRoute)
        assertTrue(detourStop.detourDisplay.contains("+12.0 km detour"))
    }

    @Test
    fun testTripSummaryDtoSafeDefaults() {
        val summary = TripSummaryDto(origin = null, destination = null, primaryDurationFormatted = null)
        assertEquals("Chennai", summary.safeOrigin)
        assertEquals("Ooty", summary.safeDestination)
        assertEquals("N/A", summary.safeDuration)
        assertEquals("Favorable", summary.safeWeatherRating)
    }

    @Test
    fun testChecklistItemDtoSafeItem() {
        val itemNull = ChecklistItemDto(item = null, required = true)
        assertEquals("", itemNull.safeItem)

        val itemValid = ChecklistItemDto(item = "Riding Gloves", required = true)
        assertEquals("Riding Gloves", itemValid.safeItem)
    }
}
