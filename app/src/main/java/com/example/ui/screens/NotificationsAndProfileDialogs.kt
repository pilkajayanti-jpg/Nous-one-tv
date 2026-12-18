package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.NewsNotification
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.VerifiedEmerald
import com.example.util.GoogleSignInButton
import com.example.util.NotificationHelper
import com.example.util.ShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsBottomSheet(
    notificationsState: UiState<List<NewsNotification>>,
    isSignedIn: Boolean,
    isAdminLoggedIn: Boolean = false,
    onRequireSignIn: () -> Unit,
    onDismiss: () -> Unit,
    onSendBreakingNotification: (String, String, String, () -> Unit) -> Unit,
    onOpenArticleById: (String) -> Unit
) {
    val context = LocalContext.current
    var showComposeAlert by remember { mutableStateOf(false) }
    var hasPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = BroadcastLiveRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Notifikasi Real-Time", style = MaterialTheme.typography.titleLarge)
                }
                if (isSignedIn || isAdminLoggedIn) {
                    Button(
                        onClick = { showComposeAlert = !showComposeAlert },
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastLiveRed, contentColor = Color.White),
                        modifier = Modifier.testTag("open_send_push_button")
                    ) {
                        Text("Kirim Alert")
                    }
                }
            }

            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Aktifkan izin notifikasi sistem untuk menerima Breaking News.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }) {
                            Text("Izinkan")
                        }
                    }
                }
            }

            if (showComposeAlert) {
                var alertTitle by remember { mutableStateOf("") }
                var alertBody by remember { mutableStateOf("") }
                var alertCategory by remember { mutableStateOf("Nasional") }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Siarkan Notifikasi Breaking News", style = MaterialTheme.typography.titleSmall)
                        if (!isSignedIn) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Hubungkan Akun Google untuk menyiarkan notifikasi ke Cloud.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onRequireSignIn) {
                                        Text("Hubungkan")
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = alertTitle,
                            onValueChange = { alertTitle = it },
                            label = { Text("Judul Alert") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = alertBody,
                            onValueChange = { alertBody = it },
                            label = { Text("Ringkasan Berita") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                        OutlinedTextField(
                            value = alertCategory,
                            onValueChange = { alertCategory = it },
                            label = { Text("Kategori") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                onSendBreakingNotification(alertTitle, alertBody, alertCategory) {
                                    alertTitle = ""
                                    alertBody = ""
                                    showComposeAlert = false
                                }
                            },
                            enabled = alertTitle.trim().length >= 2 && alertBody.trim().length >= 5,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kirim Push Notification")
                        }
                    }
                }
            }

            val alerts = (notificationsState as? UiState.Success)?.data ?: emptyList()
            if (alerts.isEmpty()) {
                Text(
                    text = "Belum ada notifikasi breaking news.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(alerts, key = { it.id }) { notif ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !notif.articleId.isNullOrBlank()) {
                                    notif.articleId?.let {
                                        onOpenArticleById(it)
                                        onDismiss()
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = notif.categoryName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BroadcastLiveRed
                                    )
                                    Text(
                                        text = ShareHelper.formatTimestamp(notif.createdAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileSettingsDialog(
    displayName: String,
    email: String,
    userProfileState: UiState<UserProfile?>,
    themeMode: ThemeMode,
    pushAlertsEnabled: Boolean,
    bookmarksCount: Int,
    isGoogleSignedIn: Boolean = true,
    isAdminLoggedIn: Boolean = false,
    adminUsername: String? = null,
    isAdminAuthenticating: Boolean = false,
    onOpenAdminLogin: () -> Unit = {},
    onLogoutAdmin: () -> Unit = {},
    onChangeAdminPassword: (String, String, () -> Unit, (String) -> Unit) -> Unit = { _, _, _, _ -> },
    onGoogleConnectClick: () -> Unit = {},
    onThemeModeChange: (ThemeMode) -> Unit,
    onPushAlertsChange: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val profile = (userProfileState as? UiState.Success)?.data
    var showChangePassword by remember { mutableStateOf(false) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isAdminLoggedIn) Icons.Default.AdminPanelSettings else Icons.Default.Person,
                    contentDescription = null,
                    tint = BroadcastElectricCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Akun & Pengaturan")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BroadcastNavy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isAdminLoggedIn) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BroadcastElectricCyan
                            ) {
                                Text(
                                    text = "ADMIN REDAKSI • ${adminUsername ?: "Nous1"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BroadcastNavy,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (isGoogleSignedIn) {
                            Text(displayName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(email, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                            Text(
                                text = "Artikel dibaca: ${profile?.articlesReadCount ?: 0} • Bookmark: $bookmarksCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = BroadcastElectricCyan
                            )
                        } else {
                            Text(
                                text = "Mode Pengelola Redaksi Aktif",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = "Akun Google belum terhubung. Hubungkan Google untuk menyimpan dan menyinkronkan data ke Cloud.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Button(
                                onClick = onGoogleConnectClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BroadcastElectricCyan,
                                    contentColor = BroadcastNavy
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("connect_google_from_profile_button")
                            ) {
                                Text("Hubungkan Akun Google")
                            }
                        }
                    }
                }

                if (!isAdminLoggedIn) {
                    OutlinedButton(
                        onClick = onOpenAdminLogin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_admin_login_button")
                    ) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Masuk sebagai Admin Redaksi")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            showChangePassword = !showChangePassword
                            passwordError = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_change_admin_password_button")
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (showChangePassword) "Tutup Ubah Kata Sandi" else "Ubah Kata Sandi Admin")
                    }

                    if (showChangePassword) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val visualTransform = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                }
                                OutlinedTextField(
                                    value = currentPassword,
                                    onValueChange = {
                                        currentPassword = it
                                        passwordError = null
                                    },
                                    label = { Text("Kata Sandi Saat Ini") },
                                    visualTransformation = visualTransform,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Next
                                    ),
                                    trailingIcon = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (passwordVisible) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = newPassword,
                                    onValueChange = {
                                        newPassword = it
                                        passwordError = null
                                    },
                                    label = { Text("Kata Sandi Baru (min. 6 karakter)") },
                                    visualTransformation = visualTransform,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Next
                                    ),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = {
                                        confirmPassword = it
                                        passwordError = null
                                    },
                                    label = { Text("Ulangi Kata Sandi Baru") },
                                    visualTransformation = visualTransform,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (!passwordError.isNullOrBlank()) {
                                    Text(
                                        text = passwordError ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (newPassword != confirmPassword) {
                                            passwordError = "Konfirmasi kata sandi baru tidak cocok."
                                        } else {
                                            onChangeAdminPassword(
                                                currentPassword,
                                                newPassword,
                                                {
                                                    currentPassword = ""
                                                    newPassword = ""
                                                    confirmPassword = ""
                                                    passwordError = null
                                                    showChangePassword = false
                                                },
                                                { err -> passwordError = err }
                                            )
                                        }
                                    },
                                    enabled = !isAdminAuthenticating &&
                                        currentPassword.isNotBlank() &&
                                        newPassword.length >= 6 &&
                                        confirmPassword.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_admin_password_button")
                                ) {
                                    if (isAdminAuthenticating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text("Simpan Kata Sandi Baru")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tampilan Mode Gelap", style = MaterialTheme.typography.titleSmall)
                }

                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onThemeModeChange(mode) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = themeMode == mode,
                            onClick = { onThemeModeChange(mode) }
                        )
                        Text(mode.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notifikasi Push Real-Time", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = pushAlertsEnabled, onCheckedChange = onPushAlertsChange)
                }

                if (isAdminLoggedIn) {
                    OutlinedButton(
                        onClick = onLogoutAdmin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_logout_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.admin_logout_button))
                    }
                }

                if (isGoogleSignedIn) {
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Keluar dari Akun Google")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
fun GoogleSignInDialog(
    themeMode: ThemeMode,
    isAdminAuthenticating: Boolean = false,
    initialAdminTab: Boolean = true,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAdminLogin: (username: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, _ -> },
    onAuthSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember(initialAdminTab) { mutableIntStateOf(if (initialAdminTab) 0 else 1) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var adminError by remember { mutableStateOf<String?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (selectedTab == 0) Icons.Default.AdminPanelSettings else Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = BroadcastElectricCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedTab == 0) {
                        stringResource(R.string.admin_login_title)
                    } else {
                        "Masuk ke Nous One TV"
                    }
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            authError = null
                        },
                        text = { Text("Admin Redaksi", maxLines = 1) },
                        modifier = Modifier.testTag("tab_login_admin")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            adminError = null
                        },
                        text = { Text("Akun Google", maxLines = 1) },
                        modifier = Modifier.testTag("tab_login_google")
                    )
                }

                if (selectedTab == 0) {
                    Text(
                        text = "Masuk dengan akun pengelola Nous One TV untuk membuka ruang Redaksi, Statistik, manajemen kategori, dan kontrol studio multi-kamera.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            adminError = null
                        },
                        label = { Text(stringResource(R.string.admin_username_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_username_input")
                    )

                    val submitAdmin = {
                        onAdminLogin(
                            username,
                            password,
                            {
                                adminError = null
                                password = ""
                                onAuthSuccess()
                            },
                            { msg -> adminError = msg }
                        )
                    }

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            adminError = null
                        },
                        label = { Text(stringResource(R.string.admin_password_label)) },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!isAdminAuthenticating && username.isNotBlank() && password.isNotBlank()) {
                                    submitAdmin()
                                }
                            }
                        ),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (passwordVisible) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_password_input")
                    )

                    if (!adminError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = adminError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Button(
                        onClick = submitAdmin,
                        enabled = !isAdminAuthenticating && username.isNotBlank() && password.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BroadcastElectricCyan,
                            contentColor = BroadcastNavy
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_login_submit_button")
                    ) {
                        if (isAdminAuthenticating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = BroadcastNavy,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = stringResource(R.string.admin_login_button),
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = "Semua berita dan siaran langsung dapat dibaca serta ditonton gratis oleh siapa saja. Masuk dengan Akun Google untuk menulis komentar, menyimpan berita, atau menyinkronkan data ke Cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    GoogleSignInButton(
                        onAuthSuccess = {
                            authError = null
                            onAuthSuccess()
                        },
                        onAuthError = { msg -> authError = msg }
                    )

                    if (!authError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = authError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tampilan Mode Gelap", style = MaterialTheme.typography.titleSmall)
                }

                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onThemeModeChange(mode) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = themeMode == mode,
                            onClick = { onThemeModeChange(mode) }
                        )
                        Text(mode.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Nanti Saja")
            }
        }
    )
}


