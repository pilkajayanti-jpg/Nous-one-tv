package com.example.ui.screens

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.data.model.AdCampaign
import com.example.data.model.LiveChannel
import com.example.data.model.UiState
import com.example.ui.components.BreakingNewsTickerBar
import com.example.ui.components.ResponsiveNativeAdCard
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.util.ShareHelper
import com.example.util.VideoStreamHelper

@OptIn(UnstableApi::class)
@Composable
fun LiveStreamScreen(
    channelsState: UiState<List<LiveChannel>>,
    selectedChannelId: String?,
    activeAds: List<AdCampaign>,
    currentUserId: String,
    onSelectChannel: (String) -> Unit,
    onUpdateChannel: (String, String, String, String) -> Unit,
    onAdImpression: (String) -> Unit,
    onAdClick: (AdCampaign) -> Unit,
    onCopyLiveLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    when (channelsState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
            }
        }
        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = channelsState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val channels = channelsState.data
            val activeChannel = channels.firstOrNull { it.id == selectedChannelId } ?: channels.firstOrNull()

            if (activeChannel == null) {
                Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Belum ada kanal live streaming aktif.")
                }
                return
            }

            val initialUrl = remember(activeChannel.streamUrl) {
                VideoStreamHelper.resolvePlayableUrl(activeChannel.streamUrl)
                    .ifBlank { VideoStreamHelper.FALLBACK_STREAM_URL }
            }
            var currentStreamUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
            var attemptedFallback by remember(initialUrl) { mutableStateOf(false) }
            var playbackError by remember(initialUrl) { mutableStateOf<String?>(null) }

            val exoPlayer = remember(context) {
                VideoStreamHelper.buildResilientExoPlayer(
                    context = context,
                    repeatMode = Player.REPEAT_MODE_ALL,
                    playWhenReady = true
                )
            }

            DisposableEffect(exoPlayer, initialUrl) {
                val listener = object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        if (!attemptedFallback && currentStreamUrl != VideoStreamHelper.FALLBACK_STREAM_URL) {
                            attemptedFallback = true
                            currentStreamUrl = VideoStreamHelper.FALLBACK_STREAM_URL
                        } else {
                            playbackError = "Siaran tidak dapat dimuat saat ini."
                            isPlaying = false
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            playbackError = null
                        }
                    }

                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                    }
                }
                exoPlayer.addListener(listener)
                onDispose {
                    exoPlayer.removeListener(listener)
                }
            }

            LaunchedEffect(currentStreamUrl) {
                playbackError = null
                exoPlayer.setMediaItem(MediaItem.fromUri(currentStreamUrl))
                exoPlayer.prepare()
                exoPlayer.play()
                isPlaying = true
            }

            LaunchedEffect(isMuted) {
                exoPlayer.volume = if (isMuted) 0f else 1f
            }

            DisposableEffect(exoPlayer) {
                onDispose {
                    exoPlayer.release()
                }
            }

            val playerAd = activeAds.firstOrNull { it.placement == "player" } ?: activeAds.firstOrNull()

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = true
                                }
                            },
                            update = { view ->
                                view.player = exoPlayer
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (playbackError != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.78f))
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = playbackError ?: "",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        playbackError = null
                                        exoPlayer.setMediaItem(MediaItem.fromUri(currentStreamUrl))
                                        exoPlayer.prepare()
                                        exoPlayer.play()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BroadcastElectricCyan,
                                        contentColor = BroadcastNavy
                                    )
                                ) {
                                    Text("Putar Ulang")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BroadcastLiveRed
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("LIVE", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.65f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.People, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${ShareHelper.formatCompactNumber(activeChannel.viewerCount)} penonton",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.6f)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (exoPlayer.isPlaying) {
                                            exoPlayer.pause()
                                            isPlaying = false
                                        } else {
                                            exoPlayer.play()
                                            isPlaying = true
                                        }
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Jeda" else "Putar",
                                        tint = Color.White
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.6f)
                            ) {
                                IconButton(
                                    onClick = { isMuted = !isMuted },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (isMuted) "Nyalakan Suara" else "Bisukan",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    BreakingNewsTickerBar(
                        tickerText = activeChannel.tickerText,
                        onClick = {}
                    )
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeChannel.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = activeChannel.programTitle,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Pembawa Acara: ${activeChannel.programHost}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (activeChannel.ownerId == currentUserId) {
                                IconButton(
                                    onClick = { showEditDialog = true },
                                    modifier = Modifier.testTag("edit_live_channel_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Ubah Info Siaran")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    ShareHelper.shareLiveStream(
                                        context = context,
                                        channelId = activeChannel.id,
                                        channelName = activeChannel.name,
                                        programTitle = activeChannel.programTitle,
                                        streamUrl = activeChannel.streamUrl
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BroadcastElectricCyan,
                                    contentColor = BroadcastNavy
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bagikan Link")
                            }
                            OutlinedButton(
                                onClick = {
                                    val link = ShareHelper.buildLiveChannelLink(activeChannel.id)
                                    ShareHelper.copyLinkToClipboard(context, activeChannel.name, link)
                                    onCopyLiveLink(link)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salin Link")
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedButton(
                            onClick = {
                                exoPlayer.setMediaItem(MediaItem.fromUri(activeChannel.streamUrl))
                                exoPlayer.prepare()
                                exoPlayer.play()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sinkron Ulang Siaran Langsung")
                        }
                    }
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = "PILIH KANAL SIARAN",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(channels, key = { it.id }) { ch ->
                                val selected = ch.id == activeChannel.id
                                Card(
                                    modifier = Modifier
                                        .width(210.dp)
                                        .clickable { onSelectChannel(ch.id) }
                                        .testTag("channel_card_${ch.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) BroadcastNavy else MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = ch.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (selected) BroadcastElectricCyan else MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = BroadcastLiveRed
                                            ) {
                                                Text(
                                                    text = "LIVE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = ch.programTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Jadwal Program Hari Ini", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            activeChannel.scheduleSummary.split("|").forEach { slot ->
                                Text(
                                    text = "• ${slot.trim()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                if (playerAd != null) {
                    item {
                        LaunchedEffect(playerAd.id) { onAdImpression(playerAd.id) }
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            ResponsiveNativeAdCard(
                                ad = playerAd,
                                onAdClick = {
                                    onAdClick(playerAd)
                                    ShareHelper.openExternalUrl(context, playerAd.targetUrl)
                                }
                            )
                        }
                    }
                }
            }

            if (showEditDialog) {
                var progTitle by remember(activeChannel.id) { mutableStateOf(activeChannel.programTitle) }
                var ticker by remember(activeChannel.id) { mutableStateOf(activeChannel.tickerText) }
                var url by remember(activeChannel.id) { mutableStateOf(activeChannel.streamUrl) }

                AlertDialog(
                    onDismissRequest = { showEditDialog = false },
                    title = { Text("Perbarui Info Live Streaming") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = progTitle,
                                onValueChange = { progTitle = it },
                                label = { Text("Judul Program") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = ticker,
                                onValueChange = { ticker = it },
                                label = { Text("Breaking News Ticker") },
                                maxLines = 3
                            )
                            OutlinedTextField(
                                value = url,
                                onValueChange = { url = it },
                                label = { Text("URL Stream (HLS .m3u8 / MP4)") },
                                singleLine = true
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            onUpdateChannel(activeChannel.id, progTitle, ticker, url)
                            showEditDialog = false
                        }) {
                            Text("Simpan")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showEditDialog = false }) {
                            Text("Batal")
                        }
                    }
                )
            }
        }
    }
}
