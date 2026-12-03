package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BloodGroup(
    val label: String,
    val canDonateTo: String
) {
    O_POS("O+", "O+, A+, B+, AB+"),
    O_NEG("O-", "All blood types (Universal Donor)"),
    A_POS("A+", "A+, AB+"),
    A_NEG("A-", "A+, A-, AB+, AB-"),
    B_POS("B+", "B+, AB+"),
    B_NEG("B-", "B+, B-, AB+, AB-"),
    AB_POS("AB+", "AB+ (Universal Recipient)"),
    AB_NEG("AB-", "AB+, AB-");

    companion object {
        fun fromLabel(raw: String?): BloodGroup {
            return entries.firstOrNull { it.label == raw } ?: O_POS
        }
    }
}

enum class DonorGender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other"),
    PREFER_NOT_TO_SAY("Prefer not to say");

    companion object {
        fun fromLabel(raw: String?): DonorGender {
            return entries.firstOrNull { it.label == raw } ?: PREFER_NOT_TO_SAY
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Donor(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val bloodGroup: String = BloodGroup.O_POS.label,
    val phone: String = "",
    val alternatePhone: String? = null,
    val email: String? = null,
    val city: String = "",
    val address: String? = null,
    val age: Long = 25L,
    val gender: String = DonorGender.PREFER_NOT_TO_SAY.label,
    val available: Boolean = true,
    val lastDonationDate: String? = null,
    val donationCount: Long = 0L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun bloodGroupEnum(): BloodGroup = BloodGroup.fromLabel(bloodGroup)
    fun genderEnum(): DonorGender = DonorGender.fromLabel(gender)
}

data class DonorFormInput(
    val fullName: String,
    val bloodGroup: BloodGroup,
    val phone: String,
    val alternatePhone: String,
    val email: String,
    val city: String,
    val address: String,
    val age: Int,
    val gender: DonorGender,
    val available: Boolean,
    val lastDonationDate: String,
    val donationCount: Int,
    val notes: String
) {
    fun validate(): String? {
        val trimmedName = fullName.trim()
        val trimmedPhone = phone.trim()
        val trimmedAltPhone = alternatePhone.trim()
        val trimmedEmail = email.trim()
        val trimmedCity = city.trim()
        val trimmedAddress = address.trim()
        val trimmedDate = lastDonationDate.trim()
        val trimmedNotes = notes.trim()

        return when {
            trimmedName.length !in 2..80 -> "Full name must be between 2 and 80 characters."
            trimmedPhone.length !in 6..25 -> "Primary phone must be between 6 and 25 characters."
            trimmedAltPhone.length > 25 -> "Alternate phone cannot exceed 25 characters."
            trimmedEmail.length > 100 -> "Email cannot exceed 100 characters."
            trimmedEmail.isNotEmpty() && !trimmedEmail.contains("@") -> "Enter a valid email address."
            trimmedCity.length !in 2..60 -> "City or locality must be between 2 and 60 characters."
            trimmedAddress.length > 160 -> "Street address cannot exceed 160 characters."
            age !in 18..65 -> "Donor age must be between 18 and 65."
            trimmedDate.length > 20 -> "Last donation date cannot exceed 20 characters."
            donationCount !in 0..500 -> "Donation count must be between 0 and 500."
            trimmedNotes.length > 300 -> "Notes cannot exceed 300 characters."
            else -> null
        }
    }
}
