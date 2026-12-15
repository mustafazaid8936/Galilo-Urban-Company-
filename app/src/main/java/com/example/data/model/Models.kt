package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object AppConstants {
    const val COMPANY_NAME = "Galilo Urban Company"
    const val SERVICE_AREA = "Yeshwanthpur, Bangalore, India"
    const val CONTACT_NUMBER = "8936808823"
    const val CONTACT_NUMBER_DISPLAY = "+91 89368 08823"
    const val ADMIN_EMAIL = "mustafazaid8936@gmail.com"
}

enum class UserRole(val wireValue: String, val label: String) {
    CUSTOMER("customer", "Customer"),
    PARTNER("partner", "Cleaning Partner");

    companion object {
        fun fromWire(raw: String?): UserRole =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: CUSTOMER
    }
}

enum class BookingStatus(val wireValue: String, val label: String) {
    PENDING("pending", "Pending"),
    ACCEPTED("accepted", "Accepted"),
    IN_PROGRESS("in_progress", "In Progress"),
    COMPLETED("completed", "Completed"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromWire(raw: String?): BookingStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class PaymentStatus(val wireValue: String, val label: String) {
    UNPAID("unpaid", "Pay After Service"),
    PAID("paid", "Paid");

    companion object {
        fun fromWire(raw: String?): PaymentStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: UNPAID
    }
}

enum class PaymentMethod(val wireValue: String, val label: String) {
    UPI("upi", "UPI (GPay / PhonePe)"),
    CARD("card", "Credit / Debit Card"),
    CASH("cash", "Cash on Completion");

    companion object {
        fun fromWire(raw: String?): PaymentMethod? =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) }
    }
}

data class CleaningService(
    val id: String,
    val name: String,
    val subtitle: String,
    val priceInr: Long,
    val durationLabel: String,
    val rating: String,
    val highlights: List<String>,
    @DrawableRes val imageRes: Int
)

object ServiceCatalog {
    val services: List<CleaningService> = listOf(
        CleaningService(
            id = "home_cleaning",
            name = "Home Cleaning",
            subtitle = "Complete living room, bedrooms & balcony dusting, vacuuming and mopping",
            priceInr = 1499L,
            durationLabel = "120 mins",
            rating = "4.9",
            highlights = listOf(
                "Floor scrubbing & eco-safe mopping",
                "Ceiling fans, switches & window grills",
                "Wardrobe exterior & furniture wipe-down"
            ),
            imageRes = R.drawable.img_hero_cleaning
        ),
        CleaningService(
            id = "bathroom_cleaning",
            name = "Bathroom Cleaning",
            subtitle = "Hard-water stain removal, tile descaling & mirror sanitization",
            priceInr = 599L,
            durationLabel = "60 mins",
            rating = "4.8",
            highlights = listOf(
                "Descaling of taps, showerheads & tiles",
                "WC & washbasin germ-free disinfection",
                "Exhaust fan & glass partition polish"
            ),
            imageRes = R.drawable.img_deep_clean
        ),
        CleaningService(
            id = "kitchen_cleaning",
            name = "Kitchen Cleaning",
            subtitle = "Oil & grease removal for chimney, hob, sink, tiles & cabinets",
            priceInr = 899L,
            durationLabel = "90 mins",
            rating = "4.9",
            highlights = listOf(
                "Heavy grease cut on backsplash & stove",
                "Exhaust & chimney exterior degreasing",
                "Granite countertop & sink sanitization"
            ),
            imageRes = R.drawable.img_deep_clean
        ),
        CleaningService(
            id = "sofa_cleaning",
            name = "Sofa Cleaning",
            subtitle = "Dry vacuuming, foam shampooing & extraction for fabric/leather sofas",
            priceInr = 799L,
            durationLabel = "75 mins",
            rating = "4.8",
            highlights = listOf(
                "HEPA dust-mite & allergen extraction",
                "Fabric-safe stain spot treatment",
                "Fast-dry upholstery conditioning"
            ),
            imageRes = R.drawable.img_sofa_sanitization
        ),
        CleaningService(
            id = "deep_cleaning",
            name = "Deep Cleaning",
            subtitle = "Top-to-bottom intensive home restoration with scrubbers & steam",
            priceInr = 2999L,
            durationLabel = "240 mins",
            rating = "4.9",
            highlights = listOf(
                "Includes kitchen, bathrooms & all rooms",
                "Mechanized floor polishing & steam",
                "Cobweb removal, balconies & utility areas"
            ),
            imageRes = R.drawable.img_hero_cleaning
        ),
        CleaningService(
            id = "office_cleaning",
            name = "Office Cleaning",
            subtitle = "Workstations, conference rooms, glass partitions & pantry upkeep",
            priceInr = 2499L,
            durationLabel = "180 mins",
            rating = "4.9",
            highlights = listOf(
                "Desk, chair & electronics-safe dusting",
                "Glass cabin streak-free wipe & floors",
                "Restroom & pantry hygiene reset"
            ),
            imageRes = R.drawable.img_sofa_sanitization
        ),
        CleaningService(
            id = "sanitization",
            name = "Sanitization",
            subtitle = "Hospital-grade ULV misting & high-touch surface disinfection",
            priceInr = 1199L,
            durationLabel = "60 mins",
            rating = "4.9",
            highlights = listOf(
                "99.9% antimicrobial ULV cold fogging",
                "Doorknobs, switches & railings wipe",
                "Odor-neutralizing & pet-safe formula"
            ),
            imageRes = R.drawable.img_sofa_sanitization
        )
    )

    val timeSlots: List<String> = listOf(
        "08:00 AM - 10:00 AM",
        "10:00 AM - 12:00 PM",
        "12:30 PM - 02:30 PM",
        "03:00 PM - 05:00 PM",
        "05:30 PM - 07:30 PM"
    )

    val yeshwanthpurPresets: List<String> = listOf(
        "Brigade Courtyard, Yeshwanthpur, Bangalore 560022",
        "Mathikere Main Rd, Yeshwanthpur, Bangalore 560054",
        "Dr. Rajkumar Rd, Near Orion Mall, Yeshwanthpur 560055",
        "Golden Grand Apartments, Tumkur Rd, Yeshwanthpur 560022"
    )

    fun byId(id: String): CleaningService =
        services.firstOrNull { it.id == id } ?: services.first()
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val phoneVerified: Boolean = false,
    val email: String = "",
    val defaultAddress: String = "",
    val serviceArea: String = AppConstants.SERVICE_AREA,
    val role: String = UserRole.CUSTOMER.wireValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole
        get() = UserRole.fromWire(role)
}

@Keep
@IgnoreExtraProperties
data class CleaningBooking(
    @DocumentId val id: String = "",
    val bookingCode: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val serviceId: String = "",
    val serviceName: String = "",
    val priceInr: Long = 0L,
    val scheduledDate: String = "",
    val scheduledTime: String = "",
    val address: String = "",
    val serviceArea: String = AppConstants.SERVICE_AREA,
    val notes: String = "",
    val status: String = BookingStatus.PENDING.wireValue,
    val paymentStatus: String = PaymentStatus.UNPAID.wireValue,
    val paymentMethod: String? = null,
    val partnerId: String? = null,
    val partnerName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: BookingStatus
        get() = BookingStatus.fromWire(status)

    val parsedPaymentStatus: PaymentStatus
        get() = PaymentStatus.fromWire(paymentStatus)

    val parsedPaymentMethod: PaymentMethod?
        get() = PaymentMethod.fromWire(paymentMethod)
}
