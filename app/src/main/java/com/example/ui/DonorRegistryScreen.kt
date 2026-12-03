package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.BloodGroup
import com.example.data.Donor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DonorRegistryScreen(
    viewModel: DonorViewModel,
    userDisplayName: String?,
    userEmail: String?,
    isAdmin: Boolean = false,
    onSignOutClick: () -> Unit
) {
    val donorsState by viewModel.filteredDonorsState.collectAsStateWithLifecycle()
    val summary by viewModel.summaryState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val actionState by viewModel.actionState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var selectedDonorId by remember { mutableStateOf<String?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingDonor by remember { mutableStateOf<Donor?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }

    val donorsList = (donorsState as? UiState.Success)?.data.orEmpty()
    val selectedDonor = remember(donorsList, selectedDonorId) {
        donorsList.firstOrNull { it.id == selectedDonorId }
    }

    LaunchedEffect(actionState.message) {
        val msg = actionState.message
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    fun showFeedback(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    fun dialPhone(phone: String) {
        launchExternalIntent(
            context = context,
            intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")),
            onUnavailable = { showFeedback("No phone dialer app available on this device.") }
        )
    }

    fun sendSms(phone: String) {
        launchExternalIntent(
            context = context,
            intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")),
            onUnavailable = { showFeedback("No messaging app available on this device.") }
        )
    }

    fun sendEmail(email: String) {
        launchExternalIntent(
            context = context,
            intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(email)}")),
            onUnavailable = { showFeedback("No email app available on this device.") }
        )
    }

    fun copyPhone(phone: String) {
        clipboard.setText(AnnotatedString(phone))
        showFeedback("Copied $phone to clipboard.")
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Bloodtype,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                if (isAdmin) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.tertiaryContainer
                                    ) {
                                        Text(
                                            text = "Admin",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${summary.availableDonors} available of ${summary.totalDonors} donors",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAccountDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("account_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Coordinator account"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingDonor = null
                    showFormDialog = true
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.register_donor)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("register_donor_fab")
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isExpandedLayout = maxWidth >= 840.dp

            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // Search + Filter Strip
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryMetricsRow(summary = summary)

                        OutlinedTextField(
                            value = filterState.searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            placeholder = { Text(stringResource(R.string.search_donors_hint)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (filterState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("donor_search_input")
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                FilterChip(
                                    selected = filterState.availableOnly,
                                    onClick = viewModel::toggleAvailableOnly,
                                    label = { Text("Available Only") },
                                    leadingIcon = if (filterState.availableOnly) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    modifier = Modifier.testTag("filter_available_only")
                                )
                            }
                            items(BloodGroup.entries) { group ->
                                FilterChip(
                                    selected = filterState.selectedBloodGroup == group,
                                    onClick = { viewModel.selectBloodGroupFilter(group) },
                                    label = { Text(group.label) },
                                    modifier = Modifier.testTag("filter_blood_group_${group.label}")
                                )
                            }
                        }
                    }

                    // Donor Records List
                    when (val state = donorsState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            val hasActiveFilters = filterState.searchQuery.isNotBlank() ||
                                filterState.selectedBloodGroup != null ||
                                filterState.availableOnly

                            if (state.data.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyDonorsState(
                                        hasActiveFilters = hasActiveFilters,
                                        onRegisterClick = {
                                            editingDonor = null
                                            showFormDialog = true
                                        },
                                        onClearFiltersClick = viewModel::clearFilters
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = 96.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(
                                        items = state.data,
                                        key = { it.id }
                                    ) { donor ->
                                        DonorCard(
                                            donor = donor,
                                            isSelected = isExpandedLayout && donor.id == selectedDonorId,
                                            onClick = { selectedDonorId = donor.id },
                                            onCallClick = { dialPhone(donor.phone) },
                                            onSmsClick = { sendSms(donor.phone) },
                                            onCopyPhoneClick = { copyPhone(donor.phone) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Expanded tablet/foldable detail side pane
                if (isExpandedLayout) {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (selectedDonor != null) {
                            DonorDetailContent(
                                donor = selectedDonor,
                                isMutating = actionState.isSaving,
                                onCallClick = ::dialPhone,
                                onSmsClick = ::sendSms,
                                onEmailClick = ::sendEmail,
                                onCopyPhoneClick = ::copyPhone,
                                onToggleAvailability = { viewModel.toggleAvailability(selectedDonor) },
                                onLogDonationToday = { viewModel.logDonationToday(selectedDonor) },
                                onEditClick = {
                                    editingDonor = selectedDonor
                                    showFormDialog = true
                                },
                                onDeleteConfirm = {
                                    viewModel.deleteDonor(selectedDonor) {
                                        selectedDonorId = null
                                    }
                                }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Select a donor card to inspect full contact details and donation history.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Compact / Medium modal detail sheet
            if (!isExpandedLayout && selectedDonor != null) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { selectedDonorId = null },
                    sheetState = sheetState
                ) {
                    DonorDetailContent(
                        donor = selectedDonor,
                        isMutating = actionState.isSaving,
                        onCallClick = ::dialPhone,
                        onSmsClick = ::sendSms,
                        onEmailClick = ::sendEmail,
                        onCopyPhoneClick = ::copyPhone,
                        onToggleAvailability = { viewModel.toggleAvailability(selectedDonor) },
                        onLogDonationToday = { viewModel.logDonationToday(selectedDonor) },
                        onEditClick = {
                            editingDonor = selectedDonor
                            showFormDialog = true
                        },
                        onDeleteConfirm = {
                            viewModel.deleteDonor(selectedDonor) {
                                selectedDonorId = null
                            }
                        }
                    )
                }
            }
        }
    }

    if (showFormDialog) {
        DonorFormDialog(
            initialDonor = editingDonor,
            isSaving = actionState.isSaving,
            serverError = if (actionState.isError) actionState.message else null,
            onDismiss = { showFormDialog = false },
            onSave = { input ->
                viewModel.saveDonor(
                    editingDonor = editingDonor,
                    input = input,
                    onSuccess = { showFormDialog = false }
                )
            }
        )
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = {
                Text(if (isAdmin) "Admin Authority" else "Coordinator Account")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Signed-in Coordinator",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isAdmin) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Full Global Registry Authority",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = if (isAdmin) {
                            "Signed in with full administrative authority to view and manage all donor records across Firebase."
                        } else {
                            "Your donor records are synced privately under your Google account in Firebase."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccountDialog = false
                        onSignOutClick()
                    },
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

private fun launchExternalIntent(
    context: Context,
    intent: Intent,
    onUnavailable: () -> Unit
) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onUnavailable()
    }
}
