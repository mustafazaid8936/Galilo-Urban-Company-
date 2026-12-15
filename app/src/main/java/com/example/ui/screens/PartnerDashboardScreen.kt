package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.BookingStatus
import com.example.data.model.CleaningBooking
import com.example.data.model.UserProfile
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.dialSupportNumber
import com.example.ui.components.formatInr
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.viewmodel.UiState

private enum class PartnerFilter(val label: String) {
    REQUESTS("New Requests"),
    ACTIVE("Active Jobs"),
    COMPLETED("Completed")
}

@Composable
fun PartnerDashboardScreen(
    partnerProfile: UserProfile,
    bookingsState: UiState<List<CleaningBooking>>,
    isBusy: Boolean,
    onAcceptOrder: (bookingId: String, partnerName: String) -> Unit,
    onStartOrder: (bookingId: String) -> Unit,
    onCompleteOrder: (bookingId: String) -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(PartnerFilter.REQUESTS) }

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
                    text = "Partner Dashboard",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Pro: ${partnerProfile.fullName} • Yeshwanthpur Zone",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkyCyan
                )
            }
            Surface(
                color = SlateSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Icon(
                    imageVector = Icons.Filled.Engineering,
                    contentDescription = "Partner mode",
                    tint = ElectricBlueBright,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        when (bookingsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricBlue)
                }
            }
            is UiState.Error -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bookingsState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                val allOrders = bookingsState.data.filter { it.parsedStatus != BookingStatus.CANCELLED }
                val pendingCount = allOrders.count { it.parsedStatus == BookingStatus.PENDING }
                val activeCount = allOrders.count {
                    it.parsedStatus == BookingStatus.ACCEPTED || it.parsedStatus == BookingStatus.IN_PROGRESS
                }
                val completedOrders = allOrders.filter { it.parsedStatus == BookingStatus.COMPLETED }
                val completedTotal = completedOrders.sumOf { it.priceInr }

                // KPI Summary Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PartnerMetricTile("Pending", "$pendingCount", StatusAmber, Modifier.weight(1f))
                    PartnerMetricTile("Active", "$activeCount", ElectricBlueBright, Modifier.weight(1f))
                    PartnerMetricTile("Earned", formatInr(completedTotal), StatusGreen, Modifier.weight(1.2f))
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PartnerFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) }
                        )
                    }
                }

                val filtered = allOrders.filter { order ->
                    when (selectedFilter) {
                        PartnerFilter.REQUESTS -> order.parsedStatus == BookingStatus.PENDING
                        PartnerFilter.ACTIVE -> order.parsedStatus in setOf(
                            BookingStatus.ACCEPTED,
                            BookingStatus.IN_PROGRESS
                        )
                        PartnerFilter.COMPLETED -> order.parsedStatus == BookingStatus.COMPLETED
                    }
                }

                if (filtered.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurface),
                        border = BorderStroke(1.dp, SlateBorder),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No ${selectedFilter.label.lowercase()} right now",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Book a service in the Services tab or switch filters to accept and complete orders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filtered, key = { it.id }) { order ->
                            PartnerOrderCard(
                                order = order,
                                isBusy = isBusy,
                                onCallCustomer = { dialSupportNumber(context, order.customerPhone) },
                                onAccept = { onAcceptOrder(order.id, partnerProfile.fullName) },
                                onStart = { onStartOrder(order.id) },
                                onComplete = { onCompleteOrder(order.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerMetricTile(
    label: String,
    value: String,
    accent: Color,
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
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PartnerOrderCard(
    order: CleaningBooking,
    isBusy: Boolean,
    onCallCustomer: () -> Unit,
    onAccept: () -> Unit,
    onStart: () -> Unit,
    onComplete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("partner_order_card_${order.bookingCode}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.serviceName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${order.bookingCode} • ${order.scheduledDate}, ${order.scheduledTime}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyCyan
                    )
                }
                BookingStatusBadge(order.parsedStatus)
            }

            Text(
                text = "Customer: ${order.customerName} (${order.customerPhone})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = SkyCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = order.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (order.notes.isNotBlank()) {
                Text(
                    text = "Note: ${order.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusAmber
                )
            }

            HorizontalDivider(color = SlateBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatInr(order.priceInr),
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricBlueBright,
                    fontWeight = FontWeight.Bold
                )
                PaymentStatusBadge(order.parsedPaymentStatus)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCallCustomer,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Call customer",
                        tint = ElectricBlueBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call", color = ElectricBlueBright)
                }

                when (order.parsedStatus) {
                    BookingStatus.PENDING -> {
                        Button(
                            onClick = onAccept,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("partner_accept_button_${order.bookingCode}")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Accept Order")
                        }
                    }
                    BookingStatus.ACCEPTED -> {
                        Button(
                            onClick = onStart,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkyCyan,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("partner_start_button_${order.bookingCode}")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Service", fontWeight = FontWeight.Bold)
                        }
                    }
                    BookingStatus.IN_PROGRESS -> {
                        Button(
                            onClick = onComplete,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusGreen,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("partner_complete_button_${order.bookingCode}")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Complete Order", fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
}
