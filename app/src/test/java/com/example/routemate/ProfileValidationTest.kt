package com.example.routemate

import com.example.routemate.viewmodel.ProfileState
import com.example.routemate.viewmodel.ProfileViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileValidationTest {

    @Test
    fun blankProfileHasZeroPercentAndRejectsDefaults() {
        val empty = ProfileState()
        assertEquals("", empty.ridingExperience)
        assertEquals("", empty.yearsExperience)
        assertEquals("", empty.motorcycleCc)
        assertTrue(empty.ridingStyles.isEmpty())
        assertTrue(empty.preferredDestinations.isEmpty())
        assertEquals(0, empty.completionPercentage)

        val errors = ProfileViewModel.validateProfileInput(empty)
        assertEquals(11, errors.size)
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_FULL_NAME))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_EMAIL))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_PHONE_NUMBER))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_AVATAR_URL))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_CITY_STATE))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_MOTORCYCLE_BRAND))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_MOTORCYCLE_MODEL))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_MOTORCYCLE_CC))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_RIDING_EXPERIENCE))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_YEARS_EXPERIENCE))
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_RIDING_STYLES))
    }

    @Test
    fun placeholderAvatarDoesNotCountAsUploadedPhoto() {
        assertFalse(ProfileViewModel.isRealUploadedAvatar("ic_avatar_1", false))
        assertFalse(ProfileViewModel.isRealUploadedAvatar(null, false))
        assertTrue(ProfileViewModel.isRealUploadedAvatar("uploads/avatars/avatar_12.jpg", false))
    }

    @Test
    fun phoneAndRegistrationValidationWorkCorrectly() {
        assertTrue(ProfileViewModel.isValidPhone("+91 98765 43210"))
        assertEquals("9876543210", ProfileViewModel.normalizePhone("+91 98765 43210"))
        assertFalse(ProfileViewModel.isValidPhone("12345"))
        assertFalse(ProfileViewModel.isValidPhone("0000000000"))

        assertTrue(ProfileViewModel.isValidRegistrationNumber("tn 01 ab 1234"))
        assertTrue(ProfileViewModel.isValidRegistrationNumber("KA03MG4521"))
        assertFalse(ProfileViewModel.isValidRegistrationNumber("ABC"))
        assertFalse(ProfileViewModel.isValidRegistrationNumber("1234567"))
    }

    @Test
    fun completeValidProfilePassesWithOptionalTravelPrefsEmpty() {
        val valid = ProfileState(
            fullName = "Karthik Raja",
            email = "karthik.test@routemate.dev",
            phoneNumber = "9876543210",
            avatarUrl = "uploads/avatars/avatar_100.jpg",
            cityState = "Coimbatore, Tamil Nadu",
            motorcycleBrand = "Royal Enfield",
            motorcycleModel = "Himalayan 450",
            motorcycleCc = "452",
            motorcycleRegistrationNumber = "TN 37 AB 4501",
            numberPlateImageUrl = "verification/documents/1/file",
            numberPlateStatus = "verified",
            ridingExperience = "Experienced",
            yearsExperience = "5",
            ridingStyles = listOf("Touring", "Adventure")
        )
        val errors = ProfileViewModel.validateProfileInput(valid)
        assertTrue("Expected zero validation errors, got: $errors", errors.isEmpty())
        assertEquals(100, valid.completionPercentage)
    }

    @Test
    fun budgetRangeErrorFlaggedOnlyWhenMaxLessThanMin() {
        val badBudget = ProfileState(
            fullName = "Karthik Raja",
            email = "karthik.test@routemate.dev",
            phoneNumber = "9876543210",
            avatarUrl = "uploads/avatars/avatar_100.jpg",
            cityState = "Coimbatore, Tamil Nadu",
            motorcycleBrand = "Royal Enfield",
            motorcycleModel = "Himalayan 450",
            motorcycleCc = "452",
            motorcycleRegistrationNumber = "TN 37 AB 4501",
            numberPlateImageUrl = "verification/documents/1/file",
            numberPlateStatus = "verified",
            ridingExperience = "Experienced",
            yearsExperience = "5",
            ridingStyles = listOf("Touring"),
            minBudget = "5000",
            maxBudget = "2000"
        )
        val errors = ProfileViewModel.validateProfileInput(badBudget)
        assertTrue(errors.containsKey(ProfileViewModel.FIELD_MAX_BUDGET))
    }

    @Test
    fun destinationOptionsHaveNoDuplicates() {
        val distinct = ProfileViewModel.DESTINATION_OPTIONS.map { it.lowercase() }.distinct()
        assertEquals(ProfileViewModel.DESTINATION_OPTIONS.size, distinct.size)
    }
}
