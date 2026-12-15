package com.example.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.ServiceCatalog
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerRegistrationScreen(
    existingProfile: UserProfile?,
    googleDisplayName: String,
    googleEmail: String,
    isBusy: Boolean,
    onSaveProfile: (
        fullName: String,
        phoneNumber: String,
        phoneVerified: Boolean,
        email: String,
        defaultAddress: String,
        role: UserRole
    ) -> Unit,
    onCancelEdit: (() -> Unit)? = null,
    onSignOut: () -> Unit
) {
    var fullName by remember(existingProfile) {
        mutableStateOf(existingProfile?.fullName?.ifBlank { googleDisplayName } ?: googleDisplayName)
    }
    var phoneNumber by remember(existingProfile) {
        mutableStateOf(existingProfile?.phoneNumber ?: "")
    }
    var defaultAddress by remember(existingProfile) {
        mutableStateOf(existingProfile?.defaultAddress ?: ServiceCatalog.yeshwanthpurPresets.first())
    }
    var selectedRole by remember(existingProfile) {
        mutableStateOf(existingProfile?.parsedRole ?: UserRole.CUSTOMER)
    }

    var otpSent by remember { mutableStateOf(false) }
    var generatedOtp by remember { mutableStateOf("482910") }
    var enteredOtp by remember { mutableStateOf("") }
    var isPhoneVerified by remember(existingProfile) {
        mutableStateOf(existingProfile?.phoneVerified == true)
    }
    var resendSeconds by remember { mutableIntStateOf(0) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(otpSent, resendSeconds) {
        if (otpSent && resendSeconds > 0) {
            delay(1000L)
            resendSeconds -= 1
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricBlue,
        unfocusedBorderColor = SlateBorder,
        focusedContainerColor = SlateSurfaceElevated,
        unfocusedContainerColor = SlateSurfaceElevated,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
    )

    Scaffold(
        containerColor = SlateBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (existingProfile == null) "Customer Registration & OTP" else "Account & Mobile Verification",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${AppConstants.COMPANY_NAME} • ${AppConstants.SERVICE_AREA}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkyCyan
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onCancelEdit != null) {
                            TextButton(onClick = onCancelEdit) {
                                Text("Back", color = ElectricBlueBright)
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("registration_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Role Selector Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Profile Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            UserRole.entries.forEach { role ->
                                val selected = selectedRole == role
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedRole = role },
                                    label = { Text(role.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepSapphire,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Registration + Mobile OTP Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; validationError = null },
                            label = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            singleLine = true,
                            colors = fieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reg_full_name_input")
                        )

                        // Mobile Number + Send OTP
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() || it == '+' }.take(15)
                                    phoneNumber = digits
                                    if (existingProfile?.phoneNumber != digits) {
                                        isPhoneVerified = false
                                        otpSent = false
                                        enteredOtp = ""
                                    }
                                    validationError = null
                                },
                                label = { Text("Mobile Number (+91)") },
                                placeholder = { Text("e.g. 9876543210") },
                                leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reg_phone_input")
                            )

                            Button(
                                onClick = {
                                    val cleanDigits = phoneNumber.filter { it.isDigit() }
                                    if (cleanDigits.length < 10) {
                                        validationError = "Enter a valid 10-digit mobile number first."
                                        return@Button
                                    }
                                    validationError = null
                                    generatedOtp = (100000..999999).random().toString()
                                    enteredOtp = ""
                                    otpSent = true
                                    isPhoneVerified = false
                                    resendSeconds = 30
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricBlue,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("send_otp_button")
                            ) {
                                Text(if (otpSent) "Resend" else "Send OTP")
                            }
                        }

                        // OTP Verification Section
                        AnimatedVisibility(visible = otpSent && !isPhoneVerified) {
                            Surface(
                                color = SlateSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Sms,
                                            contentDescription = null,
                                            tint = SkyCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "OTP Login Verification",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Surface(
                                        color = DeepSapphire.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Prototype Verification Code: $generatedOtp (SMS gateway simulated locally)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ElectricBlueBright,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = enteredOtp,
                                            onValueChange = { value ->
                                                enteredOtp = value.filter { it.isDigit() }.take(6)
                                                validationError = null
                                            },
                                            label = { Text("Enter 6-digit OTP") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("otp_code_input")
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                if (enteredOtp == generatedOtp) {
                                                    isPhoneVerified = true
                                                    validationError = null
                                                } else {
                                                    validationError = "Invalid OTP code. Enter $generatedOtp."
                                                }
                                            },
                                            border = BorderStroke(1.dp, StatusGreen),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .height(54.dp)
                                                .testTag("verify_otp_button")
                                        ) {
                                            Text("Verify", color = StatusGreen, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Text(
                                        text = if (resendSeconds > 0) "Resend available in ${resendSeconds}s" else "Tap Resend to generate a fresh OTP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (isPhoneVerified) {
                            Surface(
                                color = StatusGreenBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = StatusGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Mobile number verified via OTP",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Yeshwanthpur Service Address
                        OutlinedTextField(
                            value = defaultAddress,
                            onValueChange = { defaultAddress = it; validationError = null },
                            label = { Text("Yeshwanthpur Service Address") },
                            leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null) },
                            minLines = 2,
                            maxLines = 3,
                            colors = fieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reg_address_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = SkyCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Quick Yeshwanthpur Locations",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ServiceCatalog.yeshwanthpurPresets.take(3).forEach { preset ->
                                    FilterChip(
                                        selected = defaultAddress == preset,
                                        onClick = { defaultAddress = preset },
                                        label = {
                                            Text(
                                                text = preset.substringBefore(","),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (!validationError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = validationError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val cleanName = fullName.trim()
                                val cleanPhone = phoneNumber.trim()
                                val cleanAddress = defaultAddress.trim()
                                when {
                                    cleanName.length < 2 ->
                                        validationError = "Please enter your full name (at least 2 characters)."
                                    cleanPhone.filter { it.isDigit() }.length < 10 ->
                                        validationError = "Please enter a valid 10-digit mobile number."
                                    !isPhoneVerified ->
                                        validationError = "Please send and verify your 6-digit mobile OTP first."
                                    cleanAddress.length < 5 ->
                                        validationError = "Please enter your Yeshwanthpur address."
                                    else -> {
                                        validationError = null
                                        onSaveProfile(
                                            cleanName,
                                            cleanPhone,
                                            true,
                                            googleEmail,
                                            cleanAddress,
                                            selectedRole
                                        )
                                    }
                                }
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("save_registration_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = if (existingProfile == null) "Complete Registration" else "Save Profile Changes",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
