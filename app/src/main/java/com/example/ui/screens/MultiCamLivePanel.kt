package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LiveCameraNode
import com.example.data.model.LiveChannel
import com.example.data.model.SimulcastPlatform
import com.example.data.model.SimulcastTarget
import com.example.data.model.UiState
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.VerifiedEmerald
import com.example.util.RtmpConnectionState
import com.example.util.RtmpLivePublisher
import com.example.util.RtmpTargetInput
import com.example.util.ShareHelper
import com.example.util.VideoStreamHelper
import java.util.Locale
import java.util.concurrent.Executors

@Composable
fun MultiCamDirectorPanel(
    activeChannel: LiveChannel,
    camerasState: UiState<List<LiveCameraNode>>,
    currentUserId: String,
    isDirectorAdmin: Boolean = false,
    isSignedIn: Boolean,
    onRequireSignIn: () -> Unit,
    onOpenPhoneCameraMode: () -> Unit,
    onSwitchCameraOnAir: (LiveCameraNode, List<LiveCameraNode>) -> Unit,
    onRegisterCamera: (
        existingCameraId: String?,
        channelId: String,
        cameraName: String,
        cameraRole: String,
        deviceModel: String,
        rtmpServerUrl: String,
        streamKey: String,
        playbackUrl: String?,
        lensFacing: String,
        resolution: String,
        bitrateKbps: Long,
        status: String,
        audioMuted: Boolean
    ) -> Unit,
    onRemoveCamera: (String) -> Unit,
    onCreateStudioChannel: (name: String, programTitle: String, programHost: String, streamUrl: String, tickerText: String) -> Unit,
    onUpdateChannelSimulcastLinks: (
        channelId: String,
        youtubeUrl: String?,
        tiktokUrl: String?,
        facebookUrl: String?,
        instagramUrl: String?,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, onSaved -> onSaved() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddRemoteCameraDialog by remember { mutableStateOf(false) }
    var showCreateStudioDialog by remember { mutableStateOf(false) }
    var showSocialLinksDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = BroadcastNavy),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Sensors,
                            contentDescription = null,
                            tint = BroadcastElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "STUDIO MULTI-KAMERA RTMP",
                                style = MaterialTheme.typography.labelLarge,
                                color = BroadcastElectricCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = activeChannel.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!activeChannel.activeCameraName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BroadcastLiveRed
                        ) {
                            Text(
                                text = "ON AIR: ${activeChannel.activeCameraName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Hubungkan beberapa perangkat HP di kanal yang sama sebagai CAM 1, CAM 2, dst., lalu pilih kamera mana yang ditayangkan ke pemirsa secara real-time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenPhoneCameraMode,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BroadcastLiveRed,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_phone_camera_button")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Jadikan HP Ini Kamera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            if (!isSignedIn) {
                                onRequireSignIn()
                            } else {
                                showAddRemoteCameraDialog = true
                            }
                        },
                        border = BorderStroke(1.dp, BroadcastElectricCyan),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BroadcastElectricCyan),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_remote_camera_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Kamera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val info = "Ruang Studio Nous One TV\nKanal: ${activeChannel.name} (${activeChannel.id})\nRTMP Ingest: rtmp://live.nousonetv.id/live\nStream Key: nous-${activeChannel.id.takeLast(6)}-cam2"
                            ShareHelper.copyLinkToClipboard(context, "Kredensial Studio RTMP", info)
                        },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin Info Ruang", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            if (!isSignedIn) onRequireSignIn() else showCreateStudioDialog = true
                        },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("create_studio_room_button")
                    ) {
                        Icon(Icons.Default.CastConnected, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buat Studio Baru", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (activeChannel.ownerId == currentUserId || isDirectorAdmin) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            if (!isSignedIn) onRequireSignIn() else showSocialLinksDialog = true
                        },
                        border = BorderStroke(1.dp, BroadcastElectricCyan.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BroadcastElectricCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("director_social_links_button")
                    ) {
                        Icon(Icons.Default.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Atur Tautan Siaran Gabungan (YouTube, TikTok, FB, IG)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (!isSignedIn) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Masuk Google untuk Sinkronisasi Multi-HP",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Demi keamanan stream key RTMP, daftar kamera yang terhubung dan kontrol switcher studio hanya aktif setelah masuk dengan akun Google.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onRequireSignIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BroadcastElectricCyan,
                            contentColor = BroadcastNavy
                        ),
                        modifier = Modifier.testTag("multicam_signin_button")
                    ) {
                        Text("Masuk dengan Google")
                    }
                }
            }
        } else {
            when (camerasState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                    }
                }
                is UiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = camerasState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val cameras = camerasState.data
                    val isDirector = activeChannel.ownerId == currentUserId || isDirectorAdmin

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "KAMERA TERHUBUNG (${cameras.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isDirector) "Peran: Sutradara Kanal" else "Peran: Kru Kamera",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (!isDirector) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Anda melihat kanal sutradara lain. Ingin mengatur switcher multi-kamera sendiri?",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { showCreateStudioDialog = true },
                                    modifier = Modifier.testTag("crew_create_own_studio_button")
                                ) {
                                    Text("Buat Studio Milik Saya", maxLines = 1)
                                }
                            }
                        }
                    }

                    if (cameras.isEmpty()) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Belum Ada Kamera HP Terhubung",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tekan \"Jadikan HP Ini Kamera\" di setiap ponsel kru untuk menghubungkan CAM 1, CAM 2, dan seterusnya ke ${activeChannel.name}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        cameras.forEach { cam ->
                            val isOnAir = cam.status == "on_air"
                            val canSwitch = isDirector || cam.ownerId == currentUserId
                            val canRemove = isDirector || cam.ownerId == currentUserId

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = if (isOnAir) {
                                    BorderStroke(2.dp, BroadcastLiveRed)
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("camera_node_card_${cam.id}")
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
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = when (cam.status) {
                                                    "on_air" -> BroadcastLiveRed
                                                    "standby" -> VerifiedEmerald
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                }
                                            ) {
                                                Text(
                                                    text = when (cam.status) {
                                                        "on_air" -> "ON AIR"
                                                        "standby" -> "STANDBY"
                                                        else -> "OFFLINE"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (cam.status == "offline") {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    } else {
                                                        Color.White
                                                    },
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = cam.cameraName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${cam.cameraRole} • ${cam.deviceModel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (canRemove) {
                                            IconButton(
                                                onClick = { onRemoveCamera(cam.id) },
                                                modifier = Modifier.testTag("remove_camera_${cam.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Lepas Kamera",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "Operator: ${cam.ownerName} • ${cam.resolution} @ ${cam.bitrateKbps} kbps • Lensa ${if (cam.lensFacing == "front") "Depan" else "Belakang"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "RTMP: ${cam.rtmpServerUrl}/${cam.streamKey}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { onSwitchCameraOnAir(cam, cameras) },
                                            enabled = canSwitch && !isOnAir,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isOnAir) BroadcastLiveRed else BroadcastElectricCyan,
                                                contentColor = if (isOnAir) Color.White else BroadcastNavy
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("switch_on_air_${cam.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isOnAir) Icons.Default.CheckCircle else Icons.Default.FiberManualRecord,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    isOnAir -> "Sedang Tayang (ON AIR)"
                                                    canSwitch -> "Tayangkan Kamera Ini"
                                                    else -> "Menunggu Sutradara"
                                                }
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                ShareHelper.copyLinkToClipboard(
                                                    context,
                                                    "RTMP ${cam.cameraName}",
                                                    "${cam.rtmpServerUrl.trimEnd('/')}/${cam.streamKey}"
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Salin RTMP", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRemoteCameraDialog) {
        var camName by remember { mutableStateOf("CAM 2 - Lapangan") }
        var camRole by remember { mutableStateOf("Kamera Lapangan") }
        var rtmpUrl by remember { mutableStateOf("rtmp://live.nousonetv.id/live") }
        var streamKey by remember { mutableStateOf("nous-cam-${(1000..9999).random()}") }
        var playbackUrl by remember { mutableStateOf(VideoStreamHelper.STREAM_BISNIS_HLS) }

        AlertDialog(
            onDismissRequest = { showAddRemoteCameraDialog = false },
            title = { Text("Daftarkan Kamera HP / RTMP Lain") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = camName,
                        onValueChange = { camName = it },
                        label = { Text("Label Kamera (mis. CAM 2)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = camRole,
                        onValueChange = { camRole = it },
                        label = { Text("Peran / Lokasi") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = rtmpUrl,
                        onValueChange = { rtmpUrl = it },
                        label = { Text("URL Server RTMP") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = streamKey,
                        onValueChange = { streamKey = it },
                        label = { Text("Stream Key") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = playbackUrl,
                        onValueChange = { playbackUrl = it },
                        label = { Text("URL Output HLS/MP4 (Opsional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRegisterCamera(
                            null,
                            activeChannel.id,
                            camName,
                            camRole,
                            "Perangkat Eksternal",
                            rtmpUrl,
                            streamKey,
                            playbackUrl.ifBlank { null },
                            "back",
                            "720p",
                            2500L,
                            "standby",
                            false
                        )
                        showAddRemoteCameraDialog = false
                    },
                    enabled = camName.trim().length >= 2 && rtmpUrl.trim().length >= 5 && streamKey.trim().length >= 2
                ) {
                    Text("Hubungkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddRemoteCameraDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showCreateStudioDialog) {
        var studioName by remember { mutableStateOf("Studio Lapangan Nous One") }
        var programTitle by remember { mutableStateOf("Liputan Langsung Multi-Kamera") }
        var hostName by remember { mutableStateOf("Tim Redaksi Lapangan") }
        var fallbackStream by remember { mutableStateOf(VideoStreamHelper.STREAM_STUDIO_UTAMA_HLS) }

        AlertDialog(
            onDismissRequest = { showCreateStudioDialog = false },
            title = { Text("Buat Ruang Studio Multi-Kamera") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Anda akan menjadi Sutradara ruang ini dan dapat menghubungkan serta mengganti tayang beberapa HP kamera sekaligus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = studioName,
                        onValueChange = { studioName = it },
                        label = { Text("Nama Kanal Studio") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = programTitle,
                        onValueChange = { programTitle = it },
                        label = { Text("Judul Program") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = hostName,
                        onValueChange = { hostName = it },
                        label = { Text("Sutradara / Reporter") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = fallbackStream,
                        onValueChange = { fallbackStream = it },
                        label = { Text("URL HLS/MP4 Utama") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateStudioChannel(
                            studioName,
                            programTitle,
                            hostName,
                            fallbackStream,
                            "LIVE: $programTitle bersama $hostName menggunakan Studio Multi-Kamera Nous One TV."
                        )
                        showCreateStudioDialog = false
                    },
                    enabled = studioName.trim().length >= 2 && programTitle.trim().length >= 2
                ) {
                    Text("Buat Ruang")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateStudioDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
    if (showSocialLinksDialog) {
        var ytUrl by remember(activeChannel.id) { mutableStateOf(activeChannel.youtubeLiveUrl ?: "") }
        var ttUrl by remember(activeChannel.id) { mutableStateOf(activeChannel.tiktokLiveUrl ?: "") }
        var fbUrl by remember(activeChannel.id) { mutableStateOf(activeChannel.facebookLiveUrl ?: "") }
        var igUrl by remember(activeChannel.id) { mutableStateOf(activeChannel.instagramLiveUrl ?: "") }

        AlertDialog(
            onDismissRequest = { showSocialLinksDialog = false },
            title = { Text("Tautan Siaran Gabungan Sosial") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tempel tautan tonton siaran langsung YouTube, TikTok, Facebook, atau Instagram agar pemirsa di tab Tonton Siaran bisa langsung bergabung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = ytUrl,
                        onValueChange = { ytUrl = it },
                        label = { Text("YouTube Live URL") },
                        placeholder = { Text(SimulcastPlatform.YOUTUBE.watchUrlHint) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = ttUrl,
                        onValueChange = { ttUrl = it },
                        label = { Text("TikTok Live URL") },
                        placeholder = { Text(SimulcastPlatform.TIKTOK.watchUrlHint) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = fbUrl,
                        onValueChange = { fbUrl = it },
                        label = { Text("Facebook Live URL") },
                        placeholder = { Text(SimulcastPlatform.FACEBOOK.watchUrlHint) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = igUrl,
                        onValueChange = { igUrl = it },
                        label = { Text("Instagram Live URL") },
                        placeholder = { Text(SimulcastPlatform.INSTAGRAM.watchUrlHint) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateChannelSimulcastLinks(
                            activeChannel.id,
                            ytUrl.ifBlank { null },
                            ttUrl.ifBlank { null },
                            fbUrl.ifBlank { null },
                            igUrl.ifBlank { null }
                        ) {
                            showSocialLinksDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_director_social_links_button")
                ) {
                    Text("Simpan Tautan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSocialLinksDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneRtmpCameraPanel(
    activeChannel: LiveChannel,
    camerasState: UiState<List<LiveCameraNode>>,
    simulcastTargetsState: UiState<List<SimulcastTarget>> = UiState.Success(emptyList()),
    currentUserId: String,
    isSignedIn: Boolean,
    isAdminLoggedIn: Boolean = false,
    onRequireSignIn: () -> Unit,
    onRegisterCamera: (
        existingCameraId: String?,
        channelId: String,
        cameraName: String,
        cameraRole: String,
        deviceModel: String,
        rtmpServerUrl: String,
        streamKey: String,
        playbackUrl: String?,
        lensFacing: String,
        resolution: String,
        bitrateKbps: Long,
        status: String,
        audioMuted: Boolean,
        onSaved: (String) -> Unit
    ) -> Unit,
    onUpdateCameraStatus: (cameraId: String, status: String) -> Unit,
    onUpsertSimulcastTarget: (
        targetId: String?,
        channelId: String,
        platform: String,
        label: String,
        rtmpServerUrl: String,
        streamKey: String,
        watchUrl: String?,
        enabled: Boolean,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, onSaved -> onSaved() },
    onToggleSimulcastTarget: (targetId: String, enabled: Boolean) -> Unit = { _, _ -> },
    onDeleteSimulcastTarget: (targetId: String) -> Unit = {},
    onUpdateChannelSimulcastLinks: (
        channelId: String,
        youtubeUrl: String?,
        tiktokUrl: String?,
        facebookUrl: String?,
        instagramUrl: String?,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, onSaved -> onSaved() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    val rtmpPublisher = remember { RtmpLivePublisher() }
    val publishStats by rtmpPublisher.stats.collectAsStateWithLifecycle()

    val deviceLabel = remember {
        val raw = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        raw.ifBlank { "Android Camera" }.take(40)
    }

    var registeredCameraId by rememberSaveable(activeChannel.id) { mutableStateOf<String?>(null) }
    var cameraName by rememberSaveable(activeChannel.id) { mutableStateOf("CAM - ${Build.MODEL.take(18)}") }
    var cameraRole by rememberSaveable(activeChannel.id) { mutableStateOf("Kamera Lapangan") }
    var rtmpServerUrl by rememberSaveable { mutableStateOf("rtmp://live.nousonetv.id/live") }
    var streamKey by rememberSaveable(activeChannel.id) {
        mutableStateOf("nous-${activeChannel.id.takeLast(5)}-${(100..999).random()}")
    }
    var playbackUrl by rememberSaveable(activeChannel.id) { mutableStateOf("") }
    var lensFacing by rememberSaveable { mutableStateOf("back") }
    var resolution by rememberSaveable { mutableStateOf("720p") }
    var bitrateKbps by rememberSaveable { mutableLongStateOf(2000L) }
    var audioMuted by rememberSaveable { mutableStateOf(false) }

    val camerasList = (camerasState as? UiState.Success)?.data.orEmpty()
    val simulcastTargets = (simulcastTargetsState as? UiState.Success)?.data.orEmpty()
    val enabledSimulcastTargets = remember(simulcastTargets) {
        simulcastTargets.filter { it.enabled && it.streamKey.isNotBlank() && it.rtmpServerUrl.isNotBlank() }
    }
    var showSimulcastDialog by remember { mutableStateOf(false) }
    var editingSimulcastTarget by remember { mutableStateOf<SimulcastTarget?>(null) }
    var dialogPresetPlatform by remember { mutableStateOf("youtube") }

    val linkedCamera = camerasList.firstOrNull { it.id == registeredCameraId }
        ?: camerasList.firstOrNull { it.ownerId == currentUserId && it.deviceModel == deviceLabel }
    val isTallyOnAir = linkedCamera?.status == "on_air"
    val isStreaming = publishStats.connectionState == RtmpConnectionState.STREAMING ||
        publishStats.connectionState == RtmpConnectionState.CONNECTING

    LaunchedEffect(audioMuted) {
        rtmpPublisher.setAudioMuted(audioMuted)
    }

    DisposableEffect(Unit) {
        onDispose {
            rtmpPublisher.release()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasCameraPermission) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = BroadcastNavy)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = BroadcastElectricCyan,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Aktifkan Kamera & Mikrofon HP",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Untuk menjadikan ponsel ini sebagai salah satu kamera RTMP yang terhubung ke studio ${activeChannel.name}, izinkan akses kamera dan mikrofon.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BroadcastElectricCyan,
                            contentColor = BroadcastNavy
                        ),
                        modifier = Modifier.testTag("grant_camera_permission_button")
                    ) {
                        Text("Izinkan Kamera & Audio")
                    }
                }
            }
        } else {
            val previewView = remember(context) {
                PreviewView(context).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }
            val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

            DisposableEffect(analysisExecutor) {
                onDispose {
                    analysisExecutor.shutdown()
                }
            }

            var cameraInitError by remember { mutableStateOf<String?>(null) }

            DisposableEffect(lensFacing, resolution, lifecycleOwner) {
                var disposed = false
                var boundProvider: ProcessCameraProvider? = null
                cameraInitError = null
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                val listener = Runnable {
                    if (disposed) return@Runnable
                    val provider = runCatching { cameraProviderFuture.get() }.onFailure { err ->
                        cameraInitError = err.localizedMessage ?: "Kamera tidak dapat diakses."
                    }.getOrNull() ?: return@Runnable
                    boundProvider = provider

                    val selector = if (lensFacing == "front") {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val targetSize = when (resolution) {
                        "480p" -> Size(854, 480)
                        "1080p" -> Size(1920, 1080)
                        else -> Size(1280, 720)
                    }
                    val resSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                targetSize,
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    val preview = Preview.Builder()
                        .build()
                        .also { it.surfaceProvider = previewView.surfaceProvider }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build()
                        .also { it.setAnalyzer(analysisExecutor, rtmpPublisher.videoAnalyzer) }

                    val primaryBind = runCatching {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
                    }
                    if (primaryBind.isFailure) {
                        val fallbackAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                            .build()
                            .also { it.setAnalyzer(analysisExecutor, rtmpPublisher.videoAnalyzer) }
                        val fallbackBind = runCatching {
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, fallbackAnalysis)
                        }
                        if (fallbackBind.isFailure) {
                            cameraInitError = fallbackBind.exceptionOrNull()?.localizedMessage
                                ?: primaryBind.exceptionOrNull()?.localizedMessage
                                ?: "Gagal menginisialisasi kamera perangkat."
                        }
                    }
                }
                cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                onDispose {
                    disposed = true
                    runCatching { boundProvider?.unbindAll() }
                }
            }

            if (!cameraInitError.isNullOrBlank()) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        text = "Kamera Error: $cameraInitError",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val tallyColor = when {
                isTallyOnAir || publishStats.connectionState == RtmpConnectionState.STREAMING -> BroadcastLiveRed
                linkedCamera != null -> BroadcastElectricCyan
                else -> MaterialTheme.colorScheme.outline
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(if (isTallyOnAir) 4.dp else 2.dp, tallyColor),
                colors = CardDefaults.cardColors(containerColor = Color.Black),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isTallyOnAir || publishStats.connectionState == RtmpConnectionState.STREAMING) {
                                BroadcastLiveRed
                            } else {
                                Color.Black.copy(alpha = 0.7f)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isTallyOnAir) Color.White else BroadcastElectricCyan)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = when {
                                        isTallyOnAir -> "ON AIR • TAYANG"
                                        publishStats.connectionState == RtmpConnectionState.STREAMING -> "LIVE RTMP"
                                        publishStats.connectionState == RtmpConnectionState.CONNECTING -> "CONNECTING..."
                                        linkedCamera != null -> "STANDBY • SIAP"
                                        else -> "PREVIEW LOKAL"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (publishStats.connectionState == RtmpConnectionState.STREAMING) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "${publishStats.fps} fps • ${publishStats.currentBitrateKbps} kbps • ${formatDuration(publishStats.durationSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BroadcastElectricCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.6f)) {
                            IconButton(
                                onClick = { lensFacing = if (lensFacing == "back") "front" else "back" },
                                modifier = Modifier.testTag("flip_camera_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cameraswitch,
                                    contentDescription = "Ganti Lensa Kamera",
                                    tint = Color.White
                                )
                            }
                        }
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.6f)) {
                            IconButton(
                                onClick = { audioMuted = !audioMuted },
                                modifier = Modifier.testTag("toggle_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (audioMuted || !hasAudioPermission) Icons.Default.MicOff else Icons.Default.Mic,
                                    contentDescription = if (audioMuted) "Nyalakan Mikrofon" else "Bisukan Mikrofon",
                                    tint = if (audioMuted || !hasAudioPermission) BroadcastLiveRed else Color.White
                                )
                            }
                        }
                    }
                }
            }

            if (publishStats.connectionState == RtmpConnectionState.ERROR && !publishStats.errorMessage.isNullOrBlank()) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        text = "RTMP Error: ${publishStats.errorMessage}",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pengaturan Node Kamera & RTMP",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = cameraName,
                    onValueChange = { cameraName = it },
                    label = { Text("Nama Kamera di Studio (mis. CAM 1 / CAM 2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Peran Kamera", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Kamera Utama", "Kamera Lapangan", "Kamera Tamu", "Kamera Wide").forEach { role ->
                        FilterChip(
                            selected = cameraRole == role,
                            onClick = { cameraRole = role },
                            label = { Text(role) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BroadcastElectricCyan,
                                selectedLabelColor = BroadcastNavy
                            )
                        )
                    }
                }

                Text("Resolusi & Bitrate RTMP", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("480p", "720p", "1080p").forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { if (!isStreaming) resolution = res },
                            label = { Text(res) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1500L, 2500L, 4000L).forEach { br ->
                        FilterChip(
                            selected = bitrateKbps == br,
                            onClick = { if (!isStreaming) bitrateKbps = br },
                            label = { Text("$br kbps") }
                        )
                    }
                }

                OutlinedTextField(
                    value = rtmpServerUrl,
                    onValueChange = { rtmpServerUrl = it },
                    label = { Text("Server Ingest RTMP (rtmp:// / rtmps://)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = streamKey,
                    onValueChange = { streamKey = it },
                    label = { Text("Stream Key Kamera") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = playbackUrl,
                    onValueChange = { playbackUrl = it },
                    label = { Text("URL Playback HLS/MP4 Relay (Opsional)") },
                    placeholder = { Text("https://.../hls/cam.m3u8") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (!isSignedIn) {
                                onRequireSignIn()
                            } else {
                                onRegisterCamera(
                                    linkedCamera?.id,
                                    activeChannel.id,
                                    cameraName,
                                    cameraRole,
                                    deviceLabel,
                                    rtmpServerUrl,
                                    streamKey,
                                    playbackUrl.ifBlank { null },
                                    lensFacing,
                                    resolution,
                                    bitrateKbps,
                                    if (isTallyOnAir) "on_air" else "standby",
                                    audioMuted
                                ) { savedId ->
                                    registeredCameraId = savedId
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("register_phone_camera_button")
                    ) {
                        Icon(Icons.Default.CastConnected, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (linkedCamera != null) "Perbarui Info" else "Hubungkan ke Studio")
                    }

                    Button(
                        onClick = {
                            if (isStreaming) {
                                rtmpPublisher.stopStreaming()
                                linkedCamera?.let { onUpdateCameraStatus(it.id, "standby") }
                            } else if (!hasCameraPermission) {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            } else {
                                if (isSignedIn && linkedCamera == null) {
                                    onRegisterCamera(
                                        null,
                                        activeChannel.id,
                                        cameraName,
                                        cameraRole,
                                        deviceLabel,
                                        rtmpServerUrl,
                                        streamKey,
                                        playbackUrl.ifBlank { null },
                                        lensFacing,
                                        resolution,
                                        bitrateKbps,
                                        "standby",
                                        audioMuted
                                    ) { savedId ->
                                        registeredCameraId = savedId
                                    }
                                }
                                rtmpPublisher.startStreaming(
                                    rtmpServerUrl = rtmpServerUrl,
                                    streamKey = streamKey,
                                    resolution = resolution,
                                    bitrateKbps = bitrateKbps.toInt(),
                                    hasAudioPermission = hasAudioPermission,
                                    isInitiallyMuted = audioMuted,
                                    extraTargets = enabledSimulcastTargets.map { target ->
                                        RtmpTargetInput(
                                            id = target.id,
                                            platform = target.platform,
                                            label = target.label,
                                            rtmpServerUrl = target.rtmpServerUrl,
                                            streamKey = target.streamKey
                                        )
                                    }
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isStreaming) BroadcastLiveRed else BroadcastElectricCyan,
                            contentColor = if (isStreaming) Color.White else BroadcastNavy
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_stop_rtmp_button")
                    ) {
                        Icon(
                            imageVector = if (isStreaming) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val idleLabel = if (enabledSimulcastTargets.isNotEmpty()) {
                            "Live Gabungan (${1 + enabledSimulcastTargets.size})"
                        } else {
                            "Mulai RTMP"
                        }
                        Text(if (isStreaming) "Hentikan RTMP" else idleLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Multi-Platform Combined Streaming Card (YouTube Live, TikTok Live, Facebook Live, Instagram Live)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = null,
                            tint = BroadcastElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Gabungkan Siaran Multi-Platform",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Siarkan 1 kamera sekaligus ke Nous One TV + YouTube, TikTok, Facebook, & Instagram Live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SimulcastPlatform.entries.forEach { platform ->
                        val configured = simulcastTargets.firstOrNull { it.platform == platform.key }
                        FilterChip(
                            selected = configured?.enabled == true,
                            onClick = {
                                if (!isSignedIn && !isAdminLoggedIn) {
                                    onRequireSignIn()
                                } else {
                                    editingSimulcastTarget = configured
                                    dialogPresetPlatform = platform.key
                                    showSimulcastDialog = true
                                }
                            },
                            label = {
                                Text(
                                    text = if (configured != null) "${platform.displayName} ✓" else "+ ${platform.displayName}"
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BroadcastNavy,
                                selectedLabelColor = BroadcastElectricCyan
                            ),
                            modifier = Modifier.testTag("simulcast_chip_${platform.key}")
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            if (!isSignedIn && !isAdminLoggedIn) {
                                onRequireSignIn()
                            } else {
                                editingSimulcastTarget = null
                                dialogPresetPlatform = "custom"
                                showSimulcastDialog = true
                            }
                        },
                        label = { Text("+ RTMP Lain") },
                        modifier = Modifier.testTag("simulcast_chip_custom")
                    )
                }

                if (publishStats.targetStatuses.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "STATUS TRANSMISI SIMULTAN",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    publishStats.targetStatuses.forEach { status ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = status.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = status.errorMessage ?: status.endpoint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (status.connectionState == RtmpConnectionState.ERROR) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = when (status.connectionState) {
                                        RtmpConnectionState.STREAMING -> VerifiedEmerald
                                        RtmpConnectionState.CONNECTING -> BroadcastNavy
                                        RtmpConnectionState.ERROR -> BroadcastLiveRed
                                        RtmpConnectionState.IDLE -> MaterialTheme.colorScheme.outline
                                    }
                                ) {
                                    Text(
                                        text = when (status.connectionState) {
                                            RtmpConnectionState.STREAMING -> "LIVE"
                                            RtmpConnectionState.CONNECTING -> "CONNECT"
                                            RtmpConnectionState.ERROR -> "GAGAL"
                                            RtmpConnectionState.IDLE -> "SIAP"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (simulcastTargets.isNotEmpty()) {
                    HorizontalDivider()
                    simulcastTargets.forEach { target ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (target.enabled) BroadcastElectricCyan else MaterialTheme.colorScheme.outlineVariant
                            ),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("simulcast_target_card_${target.platform}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = target.rtmpServerUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!target.watchUrl.isNullOrBlank()) {
                                        Text(
                                            text = "Link Tonton: ${target.watchUrl}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = target.enabled,
                                        onCheckedChange = { checked ->
                                            if (!isStreaming) {
                                                onToggleSimulcastTarget(target.id, checked)
                                            }
                                        },
                                        enabled = !isStreaming
                                    )
                                    IconButton(
                                        onClick = {
                                            editingSimulcastTarget = target
                                            dialogPresetPlatform = target.platform
                                            showSimulcastDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Sunting Platform")
                                    }
                                    IconButton(
                                        onClick = { if (!isStreaming) onDeleteSimulcastTarget(target.id) },
                                        enabled = !isStreaming
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Hapus Platform",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isSignedIn && simulcastTargets.any { !it.watchUrl.isNullOrBlank() }) {
                        OutlinedButton(
                            onClick = {
                                val yt = simulcastTargets.firstOrNull { it.platform == "youtube" }?.watchUrl
                                    ?: activeChannel.youtubeLiveUrl
                                val tt = simulcastTargets.firstOrNull { it.platform == "tiktok" }?.watchUrl
                                    ?: activeChannel.tiktokLiveUrl
                                val fb = simulcastTargets.firstOrNull { it.platform == "facebook" }?.watchUrl
                                    ?: activeChannel.facebookLiveUrl
                                val ig = simulcastTargets.firstOrNull { it.platform == "instagram" }?.watchUrl
                                    ?: activeChannel.instagramLiveUrl
                                onUpdateChannelSimulcastLinks(activeChannel.id, yt, tt, fb, ig) {}
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_watch_links_to_channel_button")
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Publikasikan Tautan Live ke Penonton")
                        }
                    }
                }
            }
        }
    }

    if (showSimulcastDialog) {
        val current = editingSimulcastTarget
        val preset = SimulcastPlatform.fromKey(current?.platform ?: dialogPresetPlatform)
        var platformKey by remember(current, dialogPresetPlatform) {
            mutableStateOf(current?.platform ?: dialogPresetPlatform)
        }
        var label by remember(current, dialogPresetPlatform) {
            mutableStateOf(current?.label ?: preset?.displayName ?: "Server RTMP Tambahan")
        }
        var serverUrl by remember(current, dialogPresetPlatform) {
            mutableStateOf(current?.rtmpServerUrl ?: preset?.defaultRtmpUrl ?: "rtmps://")
        }
        var targetKey by remember(current) { mutableStateOf(current?.streamKey ?: "") }
        var watchUrl by remember(current) { mutableStateOf(current?.watchUrl ?: "") }
        var enabled by remember(current) { mutableStateOf(current?.enabled ?: true) }
        var revealKey by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showSimulcastDialog = false
                editingSimulcastTarget = null
            },
            title = {
                Text(if (current == null) "Hubungkan ${preset?.displayName ?: "RTMP Tambahan"}" else "Sunting ${current.label}")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan Server RTMP/RTMPS dan Stream Key dari dashboard creator platform terkait untuk digabungkan saat Anda menekan Live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Nama Tampilan Platform") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("Server URL (rtmp:// atau rtmps://)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetKey,
                        onValueChange = { targetKey = it },
                        label = { Text("Stream Key Platform") },
                        singleLine = true,
                        visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { revealKey = !revealKey }) {
                                Text(if (revealKey) "Tutup" else "Lihat")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = watchUrl,
                        onValueChange = { watchUrl = it },
                        label = { Text("URL Tonton Publik (Opsional)") },
                        placeholder = { Text(preset?.watchUrlHint ?: "https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Aktif saat Live Gabungan", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertSimulcastTarget(
                            current?.id,
                            activeChannel.id,
                            platformKey,
                            label,
                            serverUrl,
                            targetKey,
                            watchUrl.ifBlank { null },
                            enabled
                        ) {
                            showSimulcastDialog = false
                            editingSimulcastTarget = null
                        }
                    },
                    enabled = label.trim().length >= 2 && serverUrl.trim().length >= 5 && targetKey.trim().isNotEmpty(),
                    modifier = Modifier.testTag("save_simulcast_target_button")
                ) {
                    Text("Simpan Platform")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSimulcastDialog = false
                        editingSimulcastTarget = null
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
