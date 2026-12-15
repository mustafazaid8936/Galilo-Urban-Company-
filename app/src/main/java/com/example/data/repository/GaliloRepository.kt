package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppConstants
import com.example.data.model.BookingStatus
import com.example.data.model.CleaningBooking
import com.example.data.model.CleaningService
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class GaliloRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun isVerifiedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(AppConstants.ADMIN_EMAIL, ignoreCase = true)
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        fullName: String,
        phoneNumber: String,
        phoneVerified: Boolean,
        email: String,
        defaultAddress: String,
        role: UserRole,
        isExistingProfile: Boolean
    ): Result<Unit> {
        val trimmedName = fullName.trim()
        val trimmedPhone = phoneNumber.trim()
        val trimmedAddress = defaultAddress.trim()
        val trimmedEmail = email.trim()

        if (trimmedName.length !in 2..60) {
            return Result.failure(IllegalArgumentException("Full name must be between 2 and 60 characters."))
        }
        if (trimmedPhone.length !in 10..15) {
            return Result.failure(IllegalArgumentException("Mobile number must be 10 to 15 digits."))
        }
        if (trimmedAddress.length !in 5..200) {
            return Result.failure(IllegalArgumentException("Service address must be between 5 and 200 characters."))
        }

        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path

            if (!isExistingProfile) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to trimmedName,
                    "phoneNumber" to trimmedPhone,
                    "phoneVerified" to phoneVerified,
                    "email" to trimmedEmail.takeIf { it.isNotEmpty() }?.take(100),
                    "defaultAddress" to trimmedAddress,
                    "serviceArea" to AppConstants.SERVICE_AREA,
                    "role" to role.wireValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "fullName" to trimmedName,
                    "phoneNumber" to trimmedPhone,
                    "phoneVerified" to phoneVerified,
                    "email" to trimmedEmail.takeIf { it.isNotEmpty() }?.take(100),
                    "defaultAddress" to trimmedAddress,
                    "serviceArea" to AppConstants.SERVICE_AREA,
                    "role" to role.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isExistingProfile) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeCustomerBookings(userId: String): Flow<List<CleaningBooking>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "bookings"
        emitAll(
            db.collection(path)
                .whereEqualTo("customerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CleaningBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePartnerBookings(userId: String, includeAllForAdmin: Boolean): Flow<List<CleaningBooking>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "bookings"
        if (includeAllForAdmin) {
            emitAll(
                db.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            CleaningBooking::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
                    .catch { error ->
                        logStreamError(error, OperationType.LIST, path, userId)
                        throw error
                    }
            )
        } else {
            val assignedFlow = db.collection(path)
                .whereEqualTo("partnerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CleaningBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            val ownPrototypeFlow = db.collection(path)
                .whereEqualTo("customerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CleaningBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }

            emitAll(
                combine(assignedFlow, ownPrototypeFlow) { assigned, own ->
                    (assigned + own)
                        .distinctBy { it.id }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }.catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
            )
        }
    }

    fun observeAllBookingsAdmin(userId: String, isAdmin: Boolean): Flow<List<CleaningBooking>> {
        return if (isAdmin) {
            flow {
                val path = "bookings"
                emitAll(
                    db.collection(path)
                        .snapshots()
                        .map { snapshot ->
                            snapshot.toObjects(
                                CleaningBooking::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        }
                        .catch { error ->
                            logStreamError(error, OperationType.LIST, path, userId)
                            throw error
                        }
                )
            }
        } else {
            observeCustomerBookings(userId)
        }
    }

    fun observeAllUsersAdmin(userId: String, isAdmin: Boolean): Flow<List<UserProfile>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createBooking(
        service: CleaningService,
        customerName: String,
        customerPhone: String,
        scheduledDate: String,
        scheduledTime: String,
        address: String,
        notes: String
    ): Result<CleaningBooking> {
        val trimmedName = customerName.trim()
        val trimmedPhone = customerPhone.trim()
        val trimmedAddress = address.trim()
        val trimmedDate = scheduledDate.trim()
        val trimmedTime = scheduledTime.trim()
        val trimmedNotes = notes.trim()

        if (trimmedName.length !in 2..60) {
            return Result.failure(IllegalArgumentException("Customer name must be 2 to 60 characters."))
        }
        if (trimmedPhone.length !in 10..15) {
            return Result.failure(IllegalArgumentException("Customer phone must be 10 to 15 digits."))
        }
        if (trimmedAddress.length !in 5..250) {
            return Result.failure(IllegalArgumentException("Please enter a complete Yeshwanthpur address."))
        }
        if (trimmedDate.length !in 4..40 || trimmedTime.length !in 4..30) {
            return Result.failure(IllegalArgumentException("Please select a valid date and time slot."))
        }

        var path = "bookings"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("bookings").document()
            path = docRef.path
            val bookingCode = "GL-${Random.nextInt(1000, 9999)}"
            val payload = mapOf(
                "bookingCode" to bookingCode,
                "customerId" to uid,
                "customerName" to trimmedName,
                "customerPhone" to trimmedPhone,
                "serviceId" to service.id,
                "serviceName" to service.name,
                "priceInr" to service.priceInr,
                "scheduledDate" to trimmedDate,
                "scheduledTime" to trimmedTime,
                "address" to trimmedAddress,
                "serviceArea" to AppConstants.SERVICE_AREA,
                "notes" to trimmedNotes.takeIf { it.isNotEmpty() }?.take(300),
                "status" to BookingStatus.PENDING.wireValue,
                "paymentStatus" to PaymentStatus.UNPAID.wireValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(
                CleaningBooking(
                    id = docRef.id,
                    bookingCode = bookingCode,
                    customerId = uid,
                    customerName = trimmedName,
                    customerPhone = trimmedPhone,
                    serviceId = service.id,
                    serviceName = service.name,
                    priceInr = service.priceInr,
                    scheduledDate = trimmedDate,
                    scheduledTime = trimmedTime,
                    address = trimmedAddress,
                    serviceArea = AppConstants.SERVICE_AREA,
                    notes = trimmedNotes,
                    status = BookingStatus.PENDING.wireValue,
                    paymentStatus = PaymentStatus.UNPAID.wireValue,
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelBooking(bookingId: String): Result<Unit> =
        updateBookingFields(
            bookingId = bookingId,
            fields = mapOf(
                "status" to BookingStatus.CANCELLED.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun acceptBookingAsPartner(bookingId: String, partnerName: String): Result<Unit> {
        val cleanName = partnerName.trim().ifEmpty { "Galilo Yeshwanthpur Pro" }.take(60)
        return try {
            val uid = requireUserId()
            require(bookingId.isNotBlank()) { "Booking ID required" }
            val docRef = db.collection("bookings").document(bookingId)
            docRef.update(
                mapOf(
                    "status" to BookingStatus.ACCEPTED.wireValue,
                    "partnerId" to uid,
                    "partnerName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "bookings/$bookingId")
            Result.failure(e)
        }
    }

    suspend fun startBookingAsPartner(bookingId: String): Result<Unit> =
        updateBookingFields(
            bookingId = bookingId,
            fields = mapOf(
                "status" to BookingStatus.IN_PROGRESS.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun completeBookingAsPartner(bookingId: String): Result<Unit> =
        updateBookingFields(
            bookingId = bookingId,
            fields = mapOf(
                "status" to BookingStatus.COMPLETED.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun payForCompletedBooking(bookingId: String, method: PaymentMethod): Result<Unit> =
        updateBookingFields(
            bookingId = bookingId,
            fields = mapOf(
                "paymentStatus" to PaymentStatus.PAID.wireValue,
                "paymentMethod" to method.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun adminUpdateBooking(
        bookingId: String,
        status: BookingStatus,
        partnerName: String?,
        paymentStatus: PaymentStatus?
    ): Result<Unit> {
        val fields = mutableMapOf<String, Any>(
            "status" to status.wireValue,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!partnerName.isNullOrBlank()) {
            fields["partnerName"] = partnerName.trim().take(60)
        }
        if (paymentStatus != null) {
            fields["paymentStatus"] = paymentStatus.wireValue
            if (paymentStatus == PaymentStatus.PAID) {
                fields["paymentMethod"] = PaymentMethod.UPI.wireValue
            }
        }
        return updateBookingFields(bookingId, fields)
    }

    suspend fun adminUpdateUser(
        targetUserId: String,
        role: UserRole,
        defaultAddress: String
    ): Result<Unit> {
        val trimmedAddress = defaultAddress.trim()
        if (trimmedAddress.length !in 5..200) {
            return Result.failure(IllegalArgumentException("Address must be 5 to 200 characters."))
        }
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            require(targetUserId.isNotBlank()) { "Target user ID required" }
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "role" to role.wireValue,
                    "defaultAddress" to trimmedAddress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun updateBookingFields(
        bookingId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        val path = "bookings/$bookingId"
        return try {
            requireUserId()
            require(bookingId.isNotBlank()) { "Booking ID must not be blank" }
            db.collection("bookings").document(bookingId).update(fields).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }
}
