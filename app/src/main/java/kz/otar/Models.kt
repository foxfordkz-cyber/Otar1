package kz.otar

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Farm(
    val id: String,
    val name: String,
    @SerialName("owner_id") val ownerId: String? = null,
)

@Serializable
data class FarmMember(
    val id: String? = null,
    @SerialName("farm_id") val farmId: String,
    @SerialName("user_id") val userId: String,
    val role: String = "family",
)

@Serializable
data class Animal(
    val id: String? = null,
    @SerialName("farm_id") val farmId: String,
    val species: String,
    val name: String,
    val sex: String? = null,
    val breed: String? = null,
    @SerialName("health_status") val healthStatus: String = "healthy",
    @SerialName("photo_url") val photoUrl: String? = null,
    @SerialName("birth_date") val birthDate: String? = null,
    @SerialName("tag_number") val tagNumber: String? = null,
)
@Serializable
data class VetRecord(
    val id: String? = null,
    @SerialName("animal_id") val animalId: String,
    val type: String,                 // vaccine / illness / medicine / checkup
    val title: String,
    val description: String? = null,
    @SerialName("medicine_name") val medicineName: String? = null,
    @SerialName("record_date") val recordDate: String,  // "2026-06-21"
)
@Serializable
data class Listing(
    val id: String? = null,
    @SerialName("animal_id") val animalId: String? = null,
    val price: Double,
    val description: String? = null,
    val status: String = "active",
    @SerialName("contact_phone") val contactPhone: String? = null,
    val title: String? = null,
    val species: String? = null,
    val breed: String? = null,
    @SerialName("photo_url") val photoUrl: String? = null,
    @SerialName("photos_json") val photosJson: List<String>? = null,
    val region: String? = null,
    @SerialName("age_months") val ageMonths: Int? = null,
    @SerialName("weight_kg") val weightKg: Double? = null,
    @SerialName("head_count") val headCount: Int? = null,
    val animals: AnimalBrief? = null,
    @SerialName("seller_id") val sellerId: String? = null,
    @SerialName("has_tag") val hasTag: Boolean = false,
    @SerialName("has_vaccine") val hasVaccine: Boolean = false,
    @SerialName("has_passport") val hasPassport: Boolean = false,
)

@Serializable
data class AnimalBrief(
    val name: String,
    val species: String,
    val breed: String? = null,
    val sex: String? = null,
    @SerialName("photo_url") val photoUrl: String? = null,
)
@Serializable
data class WeightRecord(
    val id: String? = null,
    @SerialName("animal_id") val animalId: String,
    @SerialName("weight_kg") val weightKg: Double,
    val note: String? = null,
    @SerialName("recorded_at") val recordedAt: String,
)

@Serializable
data class FinanceRecord(
    val id: String? = null,
    @SerialName("farm_id") val farmId: String,
    val type: String,                  // income / expense
    val category: String,
    val amount: Double,
    val note: String? = null,
    @SerialName("record_date") val recordDate: String,
)
@Serializable
data class BreedingRecord(
    val id: String? = null,
    @SerialName("animal_id") val animalId: String,
    @SerialName("mating_date") val matingDate: String,
    @SerialName("expected_birth") val expectedBirth: String? = null,
    @SerialName("actual_birth") val actualBirth: String? = null,
    val notes: String? = null,
)
@Serializable
data class Reminder(
    val id: String? = null,
    @SerialName("farm_id") val farmId: String,
    val title: String,
    @SerialName("remind_date") val remindDate: String,
    val done: Boolean = false,
)
@Serializable
data class Profile(
    val id: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val phone: String? = null,
)
@Serializable
data class Favorite(
    val id: String? = null,
    @SerialName("listing_id") val listingId: String,
)
@Serializable
data class Chat(
    val id: String? = null,
    @SerialName("listing_id") val listingId: String? = null,
    @SerialName("buyer_id") val buyerId: String,
    @SerialName("seller_id") val sellerId: String,
    @SerialName("last_message") val lastMessage: String? = null,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
)

@Serializable
data class Message(
    val id: String? = null,
    @SerialName("chat_id") val chatId: String,
    @SerialName("sender_id") val senderId: String? = null,
    val text: String,
    @SerialName("created_at") val createdAt: String? = null,
)