package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.BloodGroup
import com.example.data.Donor
import com.example.data.DonorFormInput
import com.example.data.DonorGender
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DonorFormDialog(
    initialDonor: Donor?,
    isSaving: Boolean,
    serverError: String?,
    onDismiss: () -> Unit,
    onSave: (DonorFormInput) -> Unit
) {
    BackHandler(enabled = !isSaving) {
        onDismiss()
    }

    var fullName by remember(initialDonor) { mutableStateOf(initialDonor?.fullName ?: "") }
    var bloodGroup by remember(initialDonor) {
        mutableStateOf(initialDonor?.bloodGroupEnum() ?: BloodGroup.O_POS)
    }
    var phone by remember(initialDonor) { mutableStateOf(initialDonor?.phone ?: "") }
    var alternatePhone by remember(initialDonor) { mutableStateOf(initialDonor?.alternatePhone ?: "") }
    var email by remember(initialDonor) { mutableStateOf(initialDonor?.email ?: "") }
    var city by remember(initialDonor) { mutableStateOf(initialDonor?.city ?: "") }
    var address by remember(initialDonor) { mutableStateOf(initialDonor?.address ?: "") }
    var ageText by remember(initialDonor) { mutableStateOf((initialDonor?.age ?: 26L).toString()) }
    var gender by remember(initialDonor) {
        mutableStateOf(initialDonor?.genderEnum() ?: DonorGender.PREFER_NOT_TO_SAY)
    }
    var available by remember(initialDonor) { mutableStateOf(initialDonor?.available ?: true) }
    var lastDonationDate by remember(initialDonor) {
        mutableStateOf(initialDonor?.lastDonationDate ?: "")
    }
    var donationCountText by remember(initialDonor) {
        mutableStateOf((initialDonor?.donationCount ?: 0L).toString())
    }
    var notes by remember(initialDonor) { mutableStateOf(initialDonor?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(
                                if (initialDonor == null) R.string.register_donor else R.string.edit_donor
                            ),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { if (!isSaving) onDismiss() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_donor_form_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val activeError = validationError ?: serverError
                    if (!activeError.isNullOrBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = activeError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }

                    Text(
                        text = "BLOOD GROUP & IDENTITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BloodGroup.entries.forEach { group ->
                            FilterChip(
                                selected = bloodGroup == group,
                                onClick = { bloodGroup = group },
                                label = { Text(group.label) },
                                modifier = Modifier.testTag("form_blood_group_${group.label}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it; validationError = null },
                        label = { Text("Full Name *") },
                        placeholder = { Text("e.g. Jordan Alvarez") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donor_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { value ->
                                ageText = value.filter { it.isDigit() }.take(2)
                                validationError = null
                            },
                            label = { Text("Age (18-65) *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("donor_age_input")
                        )

                        OutlinedTextField(
                            value = donationCountText,
                            onValueChange = { value ->
                                donationCountText = value.filter { it.isDigit() }.take(3)
                                validationError = null
                            },
                            label = { Text("Donations") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("donor_donations_input")
                        )
                    }

                    Text(
                        text = "Gender",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DonorGender.entries.forEach { option ->
                            FilterChip(
                                selected = gender == option,
                                onClick = { gender = option },
                                label = { Text(option.label) }
                            )
                        }
                    }

                    Text(
                        text = "CONTACT DETAILS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; validationError = null },
                        label = { Text("Primary Phone *") },
                        placeholder = { Text("+1 555 234 5678") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donor_phone_input")
                    )

                    OutlinedTextField(
                        value = alternatePhone,
                        onValueChange = { alternatePhone = it; validationError = null },
                        label = { Text("Alternate / Emergency Phone") },
                        placeholder = { Text("Optional secondary contact") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donor_alt_phone_input")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; validationError = null },
                        label = { Text("Email Address") },
                        placeholder = { Text("donor@example.org") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donor_email_input")
                    )

                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it; validationError = null },
                        label = { Text("City / Locality *") },
                        placeholder = { Text("e.g. Austin, Downtown") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donor_city_input")
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it; validationError = null },
                        label = { Text("Street Address") },
                        placeholder = { Text("Optional full mailing address") },
                        maxLines = 2,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donor_address_input")
                    )

                    Text(
                        text = "ELIGIBILITY & NOTES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Currently Available",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Ready to be contacted for blood donation",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = available,
                                onCheckedChange = { available = it },
                                modifier = Modifier.testTag("donor_available_switch")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = lastDonationDate,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Last Donation Date") },
                            placeholder = { Text("Not recorded") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = "Pick last donation date",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick")
                        }
                        if (lastDonationDate.isNotEmpty()) {
                            TextButton(
                                onClick = { lastDonationDate = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Clear")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it; validationError = null },
                        label = { Text("Coordinator Notes") },
                        placeholder = { Text("Preferred call hours, platelet eligibility, etc.") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donor_notes_input")
                    )

                    Button(
                        onClick = {
                            val input = DonorFormInput(
                                fullName = fullName,
                                bloodGroup = bloodGroup,
                                phone = phone,
                                alternatePhone = alternatePhone,
                                email = email,
                                city = city,
                                address = address,
                                age = ageText.toIntOrNull() ?: 0,
                                gender = gender,
                                available = available,
                                lastDonationDate = lastDonationDate,
                                donationCount = donationCountText.toIntOrNull() ?: 0,
                                notes = notes
                            )
                            val err = input.validate()
                            if (err != null) {
                                validationError = err
                            } else {
                                onSave(input)
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 8.dp)
                            .testTag("save_donor_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(stringResource(R.string.save_record))
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            lastDonationDate = fmt.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
