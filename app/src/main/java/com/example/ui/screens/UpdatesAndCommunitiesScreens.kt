package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SkeletonChatRow
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel

@Composable
fun CommunitiesTabContent(
    viewModel: ChatNovaViewModel,
    onOpenCommunityDetail: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val communitiesState by viewModel.communitiesState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_community_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Add, null, tint = colors.accent)
                Spacer(Modifier.width(8.dp))
                Text("New Community", color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        }

        when (val st = communitiesState) {
            is UiState.Loading -> items(3) { SkeletonChatRow() }
            is UiState.Error -> item {
                EmptyStateCard(Icons.Filled.Groups, "Unable to load communities", st.message)
            }
            is UiState.Success -> {
                if (st.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Groups,
                            title = "Discover & Build Communities",
                            subtitle = "Bring related topic groups and announcements together in one organized hub.",
                            actionLabel = "Create Community",
                            onAction = { showCreateDialog = true }
                        )
                    }
                } else {
                    items(st.data, key = { it.id }) { comm ->
                        val joined = viewModel.currentUserId in comm.memberUids
                        Surface(
                            color = colors.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenCommunityDetail(comm.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatNovaAvatar(comm.name, size = 50.dp, isGroup = true, groupIcon = Icons.Filled.Groups)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(comm.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                    Text(comm.description, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1)
                                    Text("${comm.memberUids.size} members", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                                }
                                TextButton(onClick = { viewModel.joinOrLeaveCommunity(comm) }) {
                                    Text(if (joined) "Joined" else "Join", color = colors.accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var announcement by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Create Community", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Community Name") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Welcome Announcement") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            viewModel.createCommunity(name, desc, announcement)
                            showCreateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityDetailScreen(
    communityId: String,
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val communitiesState by viewModel.communitiesState.collectAsStateWithLifecycle()
    val comm = (communitiesState as? UiState.Success)?.data?.firstOrNull { it.id == communityId }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(comm?.name ?: "Community", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        if (comm == null) return@Scaffold
        val joined = viewModel.currentUserId in comm.memberUids
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChatNovaAvatar(comm.name, size = 64.dp, isGroup = true, groupIcon = Icons.Filled.Groups)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(comm.name, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Text("${comm.memberUids.size} members", color = colors.accent, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { viewModel.joinOrLeaveCommunity(comm) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text(if (joined) "Leave" else "Join")
                }
            }
            Text(comm.description, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider(color = colors.divider)
            Surface(color = colors.surfaceElevated, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Campaign, "Announcement", tint = colors.accent)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Announcements Channel", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                        Text(comm.announcementText.ifBlank { "No announcements posted yet." }, color = colors.textPrimary)
                    }
                }
            }
        }
    }
}
