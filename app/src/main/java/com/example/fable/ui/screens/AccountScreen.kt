package com.example.fable.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.fable.domain.model.AvatarGlyph
import com.example.fable.domain.model.FableDeepLink
import com.example.fable.domain.model.Story
import com.example.fable.domain.model.UserProfile
import com.example.fable.ui.components.StoryCover
import com.example.fable.ui.viewmodel.AccountUiState

@Composable
fun AccountScreen(
    state: AccountUiState,
    onBack: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onRegister: (String, String, String, String) -> Unit,
    onSaveProfile: (String, String, String) -> Unit,
    onRequestPasswordReset: (String) -> Unit,
    onConfirmPasswordReset: (String, String) -> Unit,
    onSignOut: () -> Unit,
    onStorySelected: (Story) -> Unit,
    modifier: Modifier = Modifier,
    activeApiBaseUrl: String = FableDeepLink.PUBLIC_WEB_ORIGIN,
    avatarGlyph: AvatarGlyph = AvatarGlyph.BOOK,
    onSelectAvatarGlyph: (AvatarGlyph) -> Unit = {},
    onEditStory: (storyId: String, title: String, genre: String, chapter: String, synopsis: String, content: String, onDone: () -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteStory: (storyId: String, onDone: () -> Unit) -> Unit = { _, _ -> },
    onDeleteAccount: () -> Unit = {}
) {
    val context = LocalContext.current
    var isRegistration by rememberSaveable { mutableStateOf(false) }
    var isRecoveringPassword by rememberSaveable { mutableStateOf(false) }
    var isEditingProfile by rememberSaveable(state.user?.id) { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable(state.user?.id) { mutableStateOf(state.user?.name.orEmpty()) }
    var handle by rememberSaveable(state.user?.id) { mutableStateOf(state.user?.handle.orEmpty()) }
    var bio by rememberSaveable(state.user?.id) { mutableStateOf(state.user?.bio.orEmpty()) }
    var resetToken by rememberSaveable { mutableStateOf("") }

    var showAvatarPicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountConfirm by rememberSaveable { mutableStateOf(false) }
    var editingStory by remember { mutableStateOf<Story?>(null) }
    var deletingStory by remember { mutableStateOf<Story?>(null) }
    var isStoryMutationBusy by remember { mutableStateOf(false) }

    LaunchedEffect(state.noticeMessage) {
        if (state.noticeMessage == "Profile saved.") {
            isEditingProfile = false
        }
    }

    LaunchedEffect(state.devRecoveryToken) {
        val devToken = state.devRecoveryToken
        if (!devToken.isNullOrBlank() && resetToken.isBlank()) {
            resetToken = devToken
        }
    }

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text("Account", style = MaterialTheme.typography.titleLarge)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                when {
                    state.user != null -> SignedInAccount(
                        user = state.user,
                        avatarGlyph = avatarGlyph,
                        isEditing = isEditingProfile,
                        isBusy = state.isBusy,
                        name = name,
                        onNameChange = { name = it.take(80) },
                        handle = handle,
                        onHandleChange = { handle = it.take(40) },
                        bio = bio,
                        onBioChange = { bio = it.take(500) },
                        onOpenAvatarPicker = { showAvatarPicker = true },
                        onShareProfile = {
                            val displayName = state.user.name.ifBlank { "Fable Reader" }
                            val handleLine = state.user.handle.takeIf(String::isNotBlank)?.let { " (@$it)" }.orEmpty()
                            val profileUrl = state.user.handle.takeIf(String::isNotBlank)?.let {
                                FableDeepLink.buildProfileShareUrl(activeApiBaseUrl, it)
                            }
                            val summary = buildString {
                                append("$displayName$handleLine on Fable")
                                if (state.user.bio.isNotBlank()) {
                                    append("\n")
                                    append(state.user.bio)
                                }
                                if (profileUrl != null) {
                                    append("\n")
                                    append(profileUrl)
                                }
                            }
                            runCatching {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, summary)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share profile"))
                            }
                        },
                        onEdit = { isEditingProfile = true },
                        onSave = { onSaveProfile(name, handle, bio) },
                        onCancel = {
                            name = state.user?.name.orEmpty()
                            handle = state.user?.handle.orEmpty()
                            bio = state.user?.bio.orEmpty()
                            isEditingProfile = false
                        },
                        onSignOut = onSignOut,
                        onDeleteAccount = { showDeleteAccountConfirm = true }
                    )
                    isRecoveringPassword -> PasswordRecoveryForm(
                        email = email,
                        onEmailChange = { email = it },
                        token = resetToken,
                        onTokenChange = { resetToken = it },
                        password = password,
                        onPasswordChange = { password = it },
                        isBusy = state.isBusy,
                        onRequest = { onRequestPasswordReset(email) },
                        onConfirm = { onConfirmPasswordReset(resetToken, password) },
                        onBackToSignIn = { isRecoveringPassword = false }
                    )
                    else -> AuthForm(
                        isRegistration = isRegistration,
                        email = email,
                        onEmailChange = { email = it },
                        password = password,
                        onPasswordChange = { password = it },
                        name = name,
                        onNameChange = { name = it.take(80) },
                        handle = handle,
                        onHandleChange = { handle = it.take(40) },
                        isBusy = state.isBusy,
                        onModeChange = { isRegistration = it },
                        onSignIn = { onSignIn(email, password) },
                        onRegister = { onRegister(email, password, name, handle) },
                        onForgotPassword = { isRecoveringPassword = true }
                    )
                }
            }
            if (state.user != null) {
                item {
                    Text("Your published stories", style = MaterialTheme.typography.titleLarge)
                }
                when {
                    state.isLoadingPublishedStories -> item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Loading stories", modifier = Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    state.publishedStoriesErrorMessage != null -> item {
                        Text(
                            state.publishedStoriesErrorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    state.publishedStories.isEmpty() -> item {
                        Text("No published stories yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> items(state.publishedStories, key = Story::id) { story ->
                        PublishedStoryRow(
                            story = story,
                            onClick = { onStorySelected(story) },
                            onEdit = { editingStory = story },
                            onDelete = { deletingStory = story }
                        )
                    }
                }
            }
            if (state.errorMessage != null) {
                item {
                    Text(state.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (state.noticeMessage != null) {
                item {
                    Text(state.noticeMessage, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    if (showAvatarPicker) {
        AvatarPickerDialog(
            selectedGlyph = avatarGlyph,
            onSelect = onSelectAvatarGlyph,
            onDismiss = { showAvatarPicker = false }
        )
    }

    editingStory?.let { target ->
        EditPublishedStoryDialog(
            story = target,
            isBusy = isStoryMutationBusy,
            onSave = { updatedTitle, updatedGenre, updatedChapter, updatedSynopsis, updatedContent ->
                isStoryMutationBusy = true
                onEditStory(
                    target.id,
                    updatedTitle,
                    updatedGenre,
                    updatedChapter,
                    updatedSynopsis,
                    updatedContent
                ) {
                    isStoryMutationBusy = false
                    editingStory = null
                }
            },
            onDismiss = { editingStory = null }
        )
    }

    deletingStory?.let { target ->
        ConfirmDeleteStoryDialog(
            story = target,
            isBusy = isStoryMutationBusy,
            onConfirm = {
                isStoryMutationBusy = true
                onDeleteStory(target.id) {
                    isStoryMutationBusy = false
                    deletingStory = null
                }
            },
            onDismiss = { deletingStory = null }
        )
    }

    if (showDeleteAccountConfirm) {
        ConfirmDeleteAccountDialog(
            isBusy = state.isBusy,
            onConfirm = {
                showDeleteAccountConfirm = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteAccountConfirm = false }
        )
    }
}

@Composable
private fun PublishedStoryRow(
    story: Story,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            StoryCover(story, Modifier.size(width = 54.dp, height = 74.dp))
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(story.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(story.genre, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(story.synopsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit ${story.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${story.title}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthForm(
    isRegistration: Boolean,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    handle: String,
    onHandleChange: (String) -> Unit,
    isBusy: Boolean,
    onModeChange: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (isRegistration) "Create account" else "Sign in",
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(false to "Sign in", true to "Register").forEach { (reg, label) ->
                        val active = isRegistration == reg
                        Surface(
                            onClick = { onModeChange(reg) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                            shadowElevation = if (active) 2.dp else 0.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                label,
                                modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (isRegistration) {
                OutlinedTextField(name, onNameChange, modifier = Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(12.dp))
                OutlinedTextField(handle, onHandleChange, modifier = Modifier.fillMaxWidth(), label = { Text("Handle") }, singleLine = true, shape = RoundedCornerShape(12.dp))
            }
            OutlinedTextField(email, onEmailChange, modifier = Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            var showPassword by rememberSaveable { mutableStateOf(false) }
            OutlinedTextField(
                password,
                onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Password") },
                supportingText = if (isRegistration) ({ Text("At least 12 characters") }) else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password"
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
            Button(
                onClick = if (isRegistration) onRegister else onSignIn,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (isRegistration) "Create account" else "Sign in", modifier = Modifier.padding(vertical = 4.dp)) }
            if (!isRegistration) {
                TextButton(onClick = onForgotPassword, enabled = !isBusy) { Text("Forgot password?") }
            }
        }
    }
}

@Composable
private fun PasswordRecoveryForm(
    email: String,
    onEmailChange: (String) -> Unit,
    token: String,
    onTokenChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    isBusy: Boolean,
    onRequest: () -> Unit,
    onConfirm: () -> Unit,
    onBackToSignIn: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Password recovery", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(email, onEmailChange, modifier = Modifier.fillMaxWidth(), label = { Text("Account email") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        Button(onClick = onRequest, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) { Text("Send recovery email") }
        OutlinedTextField(token, onTokenChange, modifier = Modifier.fillMaxWidth(), label = { Text("Reset token") }, singleLine = true)
        var showNewPassword by rememberSaveable { mutableStateOf(false) }
        OutlinedTextField(
            password,
            onPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("New password") },
            singleLine = true,
            visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showNewPassword = !showNewPassword }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (showNewPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showNewPassword) "Hide password" else "Show password"
                    )
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        OutlinedButton(onClick = onConfirm, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) { Text("Update password") }
        TextButton(onClick = onBackToSignIn) { Text("Back to sign in") }
    }
}

@Composable
private fun SignedInAccount(
    user: UserProfile,
    avatarGlyph: AvatarGlyph,
    isEditing: Boolean,
    isBusy: Boolean,
    name: String,
    onNameChange: (String) -> Unit,
    handle: String,
    onHandleChange: (String) -> Unit,
    bio: String,
    onBioChange: (String) -> Unit,
    onOpenAvatarPicker: () -> Unit,
    onShareProfile: () -> Unit,
    onEdit: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                onClick = onOpenAvatarPicker,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = avatarGlyph.iconVector(),
                    contentDescription = "Change profile icon (${avatarGlyph.label})",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Your account", style = MaterialTheme.typography.headlineSmall)
                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Tap icon to customize",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (isEditing) {
            OutlinedTextField(name, onNameChange, modifier = Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
            OutlinedTextField(handle, onHandleChange, modifier = Modifier.fillMaxWidth(), label = { Text("Handle") }, singleLine = true)
            OutlinedTextField(bio, onBioChange, modifier = Modifier.fillMaxWidth(), label = { Text("Biography") }, minLines = 3, supportingText = { Text("${bio.length} / 500") })
            Button(onClick = onSave, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) { Text("Save profile") }
            TextButton(onClick = onCancel, enabled = !isBusy) { Text("Cancel") }
        } else {
            Text(name.ifBlank { user.name }, style = MaterialTheme.typography.titleLarge)
            if (handle.isNotBlank()) Text("@$handle", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (bio.isNotBlank()) Text(bio, style = MaterialTheme.typography.bodyLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Edit profile")
                }
                OutlinedButton(
                    onClick = onShareProfile,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Share", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
        OutlinedButton(onClick = onSignOut, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
            Text("Sign out", modifier = Modifier.padding(start = 8.dp))
        }
        OutlinedButton(
            onClick = onDeleteAccount,
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null)
            Text("Delete account", modifier = Modifier.padding(start = 8.dp))
        }
    }
}
