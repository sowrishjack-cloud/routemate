package com.example.routemate.data.remote

import com.google.gson.annotations.SerializedName

// ==========================================
// RIDER VERIFICATION DTOs
// ==========================================

data class VerificationDocumentDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("doc_slot") val docSlot: String = "",
    @SerializedName("document_type") val documentType: String = "",
    @SerializedName("original_filename") val originalFilename: String = "",
    @SerializedName("mime_type") val mimeType: String = "",
    @SerializedName("file_size") val fileSize: Long = 0L,
    @SerializedName("status") val status: String = "uploaded",
    @SerializedName("file_url") val fileUrl: String = "",
    @SerializedName("uploaded_at") val uploadedAt: String? = null
)

data class VehicleVerificationDto(
    @SerializedName("verification_id") val verificationId: Int? = null,
    @SerializedName("number_plate_status") val numberPlateStatus: String = "not_uploaded",
    @SerializedName("vehicle_number") val vehicleNumber: String? = null,
    @SerializedName("normalized_vehicle_number") val normalizedVehicleNumber: String? = null,
    @SerializedName("ocr_extracted_number") val ocrExtractedNumber: String? = null,
    @SerializedName("number_plate_image") val numberPlateImage: String? = null,
    @SerializedName("verified_at") val verifiedAt: String? = null
)

data class CheckVehicleNumberRequest(
    @SerializedName("vehicle_number") val vehicleNumber: String
)

data class CheckVehicleNumberResponseDto(
    @SerializedName("available") val available: Boolean = true,
    @SerializedName("normalized_vehicle_number") val normalizedVehicleNumber: String = "",
    @SerializedName("formatted_vehicle_number") val formattedVehicleNumber: String = ""
)

data class VerifyNumberPlateRequest(
    @SerializedName("vehicle_number") val vehicleNumber: String,
    @SerializedName("ocr_extracted_number") val ocrExtractedNumber: String? = null,
    @SerializedName("document_id") val documentId: Int? = null,
    @SerializedName("number_plate_image") val numberPlateImage: String? = null,
    @SerializedName("manual_review") val manualReview: Boolean = false
)

data class VerifyNumberPlateResponseDto(
    @SerializedName("verification_id") val verificationId: Int = 0,
    @SerializedName("vehicle_number") val vehicleNumber: String = "",
    @SerializedName("normalized_vehicle_number") val normalizedVehicleNumber: String = "",
    @SerializedName("ocr_extracted_number") val ocrExtractedNumber: String? = null,
    @SerializedName("number_plate_image") val numberPlateImage: String? = null,
    @SerializedName("verification_status") val verificationStatus: String = "text_detected",
    @SerializedName("status_label") val statusLabel: String = "Number Plate Text Detected",
    @SerializedName("message") val message: String? = null
)

data class VerificationStatusDto(
    @SerializedName("verification_id") val verificationId: Int? = null,
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("is_admin") val isAdmin: Boolean = false,
    @SerializedName("email_verified") val emailVerified: Boolean = false,
    @SerializedName("email_verification_status") val emailVerificationStatus: String = "not_verified",
    @SerializedName("number_plate_status") val numberPlateStatus: String = "not_uploaded",
    @SerializedName("vehicle_verification") val vehicleVerification: VehicleVerificationDto? = null,
    @SerializedName("full_name") val fullName: String? = null,
    @SerializedName("verification_status") val verificationStatus: String = "unverified", // "unverified", "pending", "approved", "rejected"
    @SerializedName("document_type") val documentType: String? = null,
    @SerializedName("masked_license") val maskedLicense: String? = null,
    @SerializedName("rejection_reason") val rejectionReason: String? = null,
    @SerializedName("submitted_at") val submittedAt: String? = null,
    @SerializedName("reviewed_at") val reviewedAt: String? = null,
    @SerializedName("documents") val documents: List<VerificationDocumentDto> = emptyList()
)

data class SubmitVerificationRequest(
    @SerializedName("full_name") val fullName: String,
    @SerializedName("document_type") val documentType: String = "Driving Licence",
    @SerializedName("license_number") val licenseNumber: String? = null,
    @SerializedName("id_document_path") val idDocumentPath: String? = null,
    @SerializedName("vehicle_rc_path") val vehicleRcPath: String? = null,
    @SerializedName("selfie_path") val selfiePath: String? = null,
    @SerializedName("id_document_id") val idDocumentId: Int? = null,
    @SerializedName("vehicle_rc_id") val vehicleRcId: Int? = null,
    @SerializedName("selfie_id") val selfieId: Int? = null,
    @SerializedName("face_check_status") val faceCheckStatus: String = "not_run",
    @SerializedName("face_similarity_score") val faceSimilarityScore: Double? = null,
    @SerializedName("consent_given") val consentGiven: Boolean = false
)

data class AdminVerificationSubmissionDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("document_type") val documentType: String = "",
    @SerializedName("masked_license") val maskedLicense: String? = null,
    @SerializedName("verification_status") val verificationStatus: String = "pending",
    @SerializedName("rejection_reason") val rejectionReason: String? = null,
    @SerializedName("face_check_status") val faceCheckStatus: String? = null,
    @SerializedName("face_similarity_score") val faceSimilarityScore: Double? = null,
    @SerializedName("submitted_at") val submittedAt: String = "",
    @SerializedName("reviewed_at") val reviewedAt: String? = null,
    @SerializedName("email") val email: String = "",
    @SerializedName("phone_number") val phoneNumber: String? = null,
    @SerializedName("documents") val documents: List<VerificationDocumentDto> = emptyList()
)

data class AdminVerificationsResponseDto(
    @SerializedName("total_pending") val totalPending: Int = 0,
    @SerializedName("submissions") val submissions: List<AdminVerificationSubmissionDto> = emptyList()
)

data class AdminRejectRequest(
    @SerializedName("rejection_reason") val rejectionReason: String
)

// ==========================================
// RATINGS & REVIEWS DTOs
// ==========================================

data class ReviewedRiderProfileDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("motorcycle") val motorcycle: String? = null,
    @SerializedName("motorcycle_cc") val motorcycleCc: Int? = null,
    @SerializedName("location") val location: String? = null,
    @SerializedName("experience") val experience: String? = null,
    @SerializedName("trust_score") val trustScore: Double? = null,
    @SerializedName("trust_label") val trustLabel: String? = null,
    @SerializedName("has_sufficient_feedback") val hasSufficientFeedback: Boolean = false
)

data class RiderReviewDto(
    @SerializedName("id") val id: Int,
    @SerializedName("reviewer_id") val reviewerId: Int,
    @SerializedName("reviewer_name") val reviewerName: String,
    @SerializedName("reviewer_avatar") val reviewerAvatar: String? = null,
    @SerializedName("reviewer_is_verified") val reviewerIsVerified: Boolean = false,
    @SerializedName("rating") val rating: Double,
    @SerializedName("review_text") val reviewText: String = "",
    @SerializedName("sentiment") val sentiment: String? = null,
    @SerializedName("feedback_type") val feedbackType: String? = null,
    @SerializedName("trip_reference") val tripReference: String = "RouteMate Ride",
    @SerializedName("created_at") val createdAt: String
)

data class ReviewsListResponseDto(
    @SerializedName("user_id") val userId: Int,
    @SerializedName("rider_profile") val riderProfile: ReviewedRiderProfileDto? = null,
    @SerializedName("reviews_count") val reviewsCount: Int,
    @SerializedName("reviews") val reviews: List<RiderReviewDto> = emptyList()
)

data class RatingSummaryDto(
    @SerializedName("user_id") val userId: Int,
    @SerializedName("average_rating") val averageRating: Double = 0.0,
    @SerializedName("total_reviews") val totalReviews: Int = 0,
    @SerializedName("breakdown") val breakdown: Map<String, Int> = emptyMap(),
    @SerializedName("trust_score") val trustScore: Double? = null,
    @SerializedName("trust_label") val trustLabel: String? = null
)

data class CreateReviewRequest(
    @SerializedName("reviewed_user_id") val reviewedUserId: Int,
    @SerializedName("trip_id") val tripId: Int? = null,
    @SerializedName("rating") val rating: Double,
    @SerializedName("review_text") val reviewText: String? = null
)

data class ReportReviewRequest(
    @SerializedName("reason") val reason: String
)

// ==========================================
// EMERGENCY CONTACTS DTOs
// ==========================================

data class EmergencyContactDto(
    @SerializedName("id") val id: Int,
    @SerializedName("user_id") val userId: Int,
    @SerializedName("contact_name") val contactName: String,
    @SerializedName("phone") val phone: String,
    @SerializedName("relationship") val relationship: String = "Family",
    @SerializedName("is_primary") val isPrimary: Boolean = false,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class EmergencyContactsResponseDto(
    @SerializedName("total_contacts") val totalContacts: Int,
    @SerializedName("contacts") val contacts: List<EmergencyContactDto> = emptyList()
)

data class SaveEmergencyContactRequest(
    @SerializedName("contact_name") val contactName: String,
    @SerializedName("phone") val phone: String,
    @SerializedName("relationship") val relationship: String,
    @SerializedName("is_primary") val isPrimary: Boolean = false
)

// ==========================================
// EMERGENCY SOS ALERTS DTOs
// ==========================================

data class EmergencyRecipientDto(
    @SerializedName("contact_id") val contactId: Int? = null,
    @SerializedName("name") val name: String,
    @SerializedName("phone") val phone: String,
    @SerializedName("delivery_status") val deliveryStatus: String = "delivered"
)

data class EmergencyAlertDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("alert_id") val alertId: Int? = null,
    @SerializedName("user_id") val userId: Int? = null,
    @SerializedName("user_name") val userName: String? = null,
    @SerializedName("emergency_type") val emergencyType: String = "General SOS",
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("maps_url") val mapsUrl: String? = null,
    @SerializedName("address") val address: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("standard_message") val standardMessage: String? = null,
    @SerializedName("alert_status") val alertStatus: String = "active", // "active", "cancelled", "resolved"
    @SerializedName("contacts_alerted") val contactsAlerted: Int = 0,
    @SerializedName("team_members_notified") val teamMembersNotified: Int = 0,
    @SerializedName("sms_provider_status") val smsProviderStatus: String? = null,
    @SerializedName("recipients_count") val recipientsCount: Int = 0,
    @SerializedName("recipients") val recipients: List<EmergencyRecipientDto> = emptyList(),
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("cancelled_at") val cancelledAt: String? = null
)

data class EmergencyHistoryResponseDto(
    @SerializedName("total_alerts") val totalAlerts: Int,
    @SerializedName("history") val history: List<EmergencyAlertDto> = emptyList()
)

data class CreateEmergencyAlertRequest(
    @SerializedName("emergency_type") val emergencyType: String,
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("address") val address: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("notify_team") val notifyTeam: Boolean = true
)

