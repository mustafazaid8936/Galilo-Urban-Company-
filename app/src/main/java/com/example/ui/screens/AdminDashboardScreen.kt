package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.BookingStatus
import com.example.data.model.CleaningBooking
import com.example.data.model.PaymentStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.dialSupportNumber
import com.example.ui.components.formatInr
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.viewmodel.UiState

private enum class AdminTab(val label: String) {
    BOOKINGS("Manage Bookings"),
    CUSTOMERS("Customers")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    isVerifiedAdmin: Boolean,
    bookingsState: UiState<List<CleaningBooking>>,
    usersState: UiState<List<UserProfile>>,
    isBusy: Boolean,
    onAdminUpdateBooking: (
        bookingId: String,
        status: BookingStatus,
        partnerName: String?,
        paymentStatus: PaymentStatus?
    ) -> Unit,
    onAdminUpdateUser: (
        targetUserId: String,
        role: UserRole,
        defaultAddress: String
    ) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(AdminTab.BOOKINGS) }
    var statusFilter by remember { mutableStateOf<BookingStatus?>(null) }
    var customerSearch by remember { mutableStateOf("") }
    var editingBooking by remember { mutableStateOf<CleaningBooking?>(null) }
    var editingCustomer by remember { mutableStateOf<UserProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Admin Dashboard",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (isVerifiedAdmin) "Full Operations Console • Yeshwanthpur"
                    else "Scoped Account Console • ${AppConstants.SERVICE_AREA}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkyCyan
                )
            }
            Surface(
                color = DeepSapphire,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = "Admin console",
                    tint = ElectricBlueBright,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (!isVerifiedAdmin) {
            Surface(
                color = SlateSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = SkyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Showing your own customer & booking records. Sign in with verified admin (${AppConstants.ADMIN_EMAIL}) for multi-customer directory access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        val bookingsList = (bookingsState as? UiState.Success)?.data ?: emptyList()
        val usersList = (usersState as? UiState.Success)?.data ?: emptyList()
        val paidRevenue = bookingsList
            .filter { it.parsedPaymentStatus == PaymentStatus.PAID }
            .sumOf { it.priceInr }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminStatCard("Bookings", "${bookingsList.size}", ElectricBlueBright, Modifier.weight(1f))
            AdminStatCard("Customers", "${usersList.size}", SkyCyan, Modifier.weight(1f))
            AdminStatCard("Collected", formatInr(paidRevenue), StatusGreen, Modifier.weight(1.2f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AdminTab.entries.forEach { tab ->
                val icon = if (tab == AdminTab.BOOKINGS) Icons.Filled.ReceiptLong else Icons.Filled.People
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (selectedTab) {
            AdminTab.BOOKINGS -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("All") }
                        )
                    }
                    items(BookingStatus.entries) { status ->
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = { statusFilter = status },
                            label = { Text(status.label) }
                        )
                    }
                }

                when (bookingsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricBlue)
                    }
                    is UiState.Error -> Text(bookingsState.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        val filteredBookings = if (statusFilter == null) bookingsState.data
                        else bookingsState.data.filter { it.parsedStatus == statusFilter }

                        if (filteredBookings.isEmpty()) {
                            EmptyAdminCard("No bookings match the selected filter.")
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                items(filteredBookings, key = { it.id }) { booking ->
                                    AdminBookingRow(
                                        booking = booking,
                                        onEdit = { editingBooking = booking }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            AdminTab.CUSTOMERS -> {
                OutlinedTextField(
                    value = customerSearch,
                    onValueChange = { customerSearch = it },
                    placeholder = { Text("Search customers by name or mobile...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search customers",
                            tint = ElectricBlueBright
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = SlateBorder,
                        focusedContainerColor = SlateSurface,
                        unfocusedContainerColor = SlateSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                when (usersState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricBlue)
                    }
                    is UiState.Error -> Text(usersState.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        val q = customerSearch.trim()
                        val filteredCustomers = if (q.isEmpty()) usersState.data
                        else usersState.data.filter {
                            it.fullName.contains(q, ignoreCase = true) ||
                                it.phoneNumber.contains(q, ignoreCase = true) ||
                                it.defaultAddress.contains(q, ignoreCase = true)
                        }

                        if (filteredCustomers.isEmpty()) {
                            EmptyAdminCard("No registered customers found.")
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                items(filteredCustomers, key = { it.userId }) { customer ->
                                    AdminCustomerRow(
                                        customer = customer,
                                        onCall = { dialSupportNumber(context, customer.phoneNumber) },
                                        onManage = { editingCustomer = customer }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingBooking != null) {
        val target = editingBooking!!
        var status by remember(target) { mutableStateOf(target.parsedStatus) }
        var paymentStatus by remember(target) { mutableStateOf(target.parsedPaymentStatus) }
        var partnerName by remember(target) {
            mutableStateOf(target.partnerName ?: "Yeshwanthpur Cleaning Pro")
        }

        AlertDialog(
            onDismissRequest = { editingBooking = null },
            containerColor = SlateSurface,
            title = { Text("Manage ${target.bookingCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${target.serviceName} • ${target.customerName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SkyCyan
                    )

                    if (isVerifiedAdmin) {
                        OutlinedTextField(
                            value = partnerName,
                            onValueChange = { partnerName = it },
                            label = { Text("Assign Partner Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Order Status", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BookingStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = status == st,
                                    onClick = { status = st },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                        Text("Payment Status", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentStatus.entries.forEach { ps ->
                                FilterChip(
                                    selected = paymentStatus == ps,
                                    onClick = { paymentStatus = ps },
                                    label = { Text(ps.label) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Booking updates across customer accounts require verified Admin sign-in (${AppConstants.ADMIN_EMAIL}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmber
                        )
                    }
                }
            },
            confirmButton = {
                if (isVerifiedAdmin) {
                    Button(
                        onClick = {
                            onAdminUpdateBooking(target.id, status, partnerName, paymentStatus)
                            editingBooking = null
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Text("Save Changes")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBooking = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (editingCustomer != null) {
        val target = editingCustomer!!
        var role by remember(target) { mutableStateOf(target.parsedRole) }
        var address by remember(target) { mutableStateOf(target.defaultAddress) }

        AlertDialog(
            onDismissRequest = { editingCustomer = null },
            containerColor = SlateSurface,
            title = { Text("Manage ${target.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Mobile: ${target.phoneNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkyCyan
                    )
                    Text("Role", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserRole.entries.forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Service Address") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminUpdateUser(target.userId, role, address)
                        editingCustomer = null
                    },
                    enabled = !isBusy && address.trim().length >= 5,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Save Customer")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCustomer = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AdminBookingRow(
    booking: CleaningBooking,
    onEdit: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_booking_card_${booking.bookingCode}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${booking.bookingCode} • ${booking.serviceName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${booking.customerName} (${booking.customerPhone})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BookingStatusBadge(booking.parsedStatus)
            }
            Text(
                text = "${booking.scheduledDate} • ${booking.scheduledTime}",
                style = MaterialTheme.typography.labelSmall,
                color = SkyCyan
            )
            Text(
                text = booking.address,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(color = SlateBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatInr(booking.priceInr),
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricBlueBright,
                        fontWeight = FontWeight.Bold
                    )
                    PaymentStatusBadge(booking.parsedPaymentStatus)
                }
                OutlinedButton(
                    onClick = onEdit,
                    border = BorderStroke(1.dp, ElectricBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Manage", color = ElectricBlueBright)
                }
            }
        }
    }
}

@Composable
private fun AdminCustomerRow(
    customer: UserProfile,
    onCall: () -> Unit,
    onManage: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = customer.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (customer.phoneVerified) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "OTP Verified",
                            tint = StatusGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    color = DeepSapphire,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = customer.parsedRole.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlueBright,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = customer.defaultAddress,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mobile: ${customer.phoneNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SkyCyan
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCall,
                        border = BorderStroke(1.dp, SlateBorder),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Call")
                    }
                    OutlinedButton(
                        onClick = onManage,
                        border = BorderStroke(1.dp, ElectricBlue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", color = ElectricBlueBright)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyAdminCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}
