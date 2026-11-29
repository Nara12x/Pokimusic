package com.pokimusic.player

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay

data class LocalTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val uri: Uri,
    val isVideo: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PokimusicApp()
        }
    }
}

@Composable
fun PokimusicApp() {
    val context = LocalContext.current
    var tracks by remember { mutableStateOf<List<LocalTrack>>(emptyList()) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentTitle by remember { mutableStateOf("Tap a track to dream...") }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var selectedPreset by remember { mutableStateOf("Flat") }
    var includeMp4 by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }

    val themes = listOf(
        "Jigglypuff" to Color(0xFFF48FB1),
        "Snorlax" to Color(0xFF4DB6AC),
        "Gengar" to Color(0xFFB39DDB)
    )
    var activeTheme by remember { mutableStateOf(themes.first()) }

    val midnightBg = Color(0xFF141829)
    val cardBg = Color(0xFF1E243B)
    val softLavender = Color(0xFFE2D9F3)

    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        tracks = scanLocalMedia(context, includeMp4)
    }

    LaunchedEffect(Unit) {
        launcher.launch(permissions)
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener({
            val mc = controllerFuture.get()
            controller = mc
            mc.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    currentTitle = mediaItem?.mediaMetadata?.title?.toString() ?: "Unknown Track"
                    currentIndex = mc.currentMediaItemIndex
                }
            })
        }, MoreExecutors.directExecutor())
    }

    LaunchedEffect(includeMp4) {
        tracks = scanLocalMedia(context, includeMp4)
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            controller?.let {
                positionMs = it.currentPosition.coerceAtLeast(0L)
                durationMs = it.duration.coerceAtLeast(1L)
            }
            delay(400)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A1F36), midnightBg)))
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "POKIMUSIC",
                    color = softLavender,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
                Text(
                    text = "${tracks.size} local tracks • Zero ads",
                    color = softLavender.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                themes.forEach { theme ->
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(theme.second)
                            .border(
                                width = if (activeTheme == theme) 2.dp else 0.dp,
                                color = Color.White,
                                shape = CircleShape
                            )
                            .clickable { activeTheme = theme }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val presets = listOf("Flat", "Bass", "Hip-Hop", "Rap", "Jazz", "Voice")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                FilterChip(
                    selected = includeMp4,
                    onClick = { includeMp4 = !includeMp4 },
                    label = { Text("MP4 Audio", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = activeTheme.second.copy(alpha = 0.3f),
                        selectedLabelColor = Color.White,
                        labelColor = softLavender
                    )
                )
            }
            items(presets.size) { idx ->
                val preset = presets[idx]
                FilterChip(
                    selected = selectedPreset == preset,
                    onClick = {
                        selectedPreset = preset
                        PlaybackService.applySoundPreset(preset)
                    },
                    label = { Text(preset, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = activeTheme.second,
                        selectedLabelColor = midnightBg,
                        labelColor = softLavender
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(tracks) { index, track ->
                val active = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) activeTheme.second.copy(alpha = 0.22f) else cardBg)
                        .border(
                            width = if (active) 1.dp else 0.dp,
                            color = if (active) activeTheme.second else Color.Transparent,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            controller?.let { mc ->
                                val mediaItems = tracks.map {
                                    MediaItem.Builder()
                                        .setUri(it.uri)
                                        .setMediaMetadata(
                                            MediaMetadata.Builder().setTitle(it.title).build()
                                        ).build()
                                }
                                mc.setMediaItems(mediaItems, index, 0L)
                                mc.prepare()
                                mc.play()
                            }
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
) {
PixelPokeballIcon(
size = 24.dp,
topColor = if (active) activeTheme.second else softLavender.copy(alpha = 0.4f),
isSpinning = active && isPlaying
)
Spacer(modifier = Modifier.width(12.dp))
Column(modifier = Modifier.weight(1f)) {
Text(
text = track.title,
color = Color.White,
fontWeight = FontWeight.Medium,
fontSize = 14.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
Text(
text = if (track.isVideo) "MP4 • Audio Mode" else track.artist,
color = softLavender.copy(alpha = 0.6f),
fontSize = 11.sp,
maxLines = 1
)
}
}
}
}
Spacer(modifier = Modifier.height(12.dp))
Column(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(24.dp))
.background(cardBg)
.border(1.dp, softLavender.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
.padding(16.dp),
horizontalAlignment = Alignment.CenterHorizontally
) {
Text(
text = currentTitle,
color = Color.White,
fontWeight = FontWeight.SemiBold,
fontSize = 15.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
Slider(
value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
onValueChange = { ratio ->
controller?.seekTo((ratio * durationMs).toLong())
},
colors = SliderDefaults.colors(
thumbColor = activeTheme.second,
activeTrackColor = activeTheme.second,
inactiveTrackColor = softLavender.copy(alpha = 0.2f)
)
)
Row(
horizontalArrangement = Arrangement.spacedBy(24.dp),
verticalAlignment = Alignment.CenterVertically
) {
PixelButton(
label = "<<",
accent = softLavender,
bg = midnightBg,
size = 48.dp,
onClick = { controller?.seekToPrevious() }
)
PixelButton(
label = if (isPlaying) "II" else "▶",
accent = midnightBg,
bg = activeTheme.second,
size = 64.dp,
isPrimary = true,
isPlaying = isPlaying,
onClick = {
controller?.let { if (it.isPlaying) it.pause() else it.play() }
}
)
PixelButton(
label = ">>",
accent = softLavender,
bg = midnightBg,
size = 48.dp,
onClick = { controller?.seekToNext() }
)
}
}
}
}
@Composable
fun PixelButton(
label: String,
accent: Color,
bg: Color,
size: Dp,
isPrimary: Boolean = false,
isPlaying: Boolean = false,
onClick: () -> Unit
) {
val interactionSource = remember { MutableInteractionSource() }
val pressed by interactionSource.collectIsPressedAsState()
val scale by animateFloatAsState(
targetValue = if (pressed) 0.86f else 1f,
animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
label = "pixelBounce"
)
Box(
modifier = Modifier
.size(size)
.scale(scale)
.clip(RoundedCornerShape(14.dp))
.background(bg)
.border(
2.dp,
if (isPrimary) Color.White.copy(alpha = 0.6f) else accent.copy(alpha = 0.4f),
RoundedCornerShape(14.dp)
)
.clickable(interactionSource = interactionSource, indication = null) { onClick() },
contentAlignment = Alignment.Center
) {
if (isPrimary) {
Column(horizontalAlignment = Alignment.CenterHorizontally) {
PixelPokeballIcon(size = 22.dp, topColor = Color(0xFFFF6B8B), isSpinning = isPlaying)
Text(
text = label,
color = accent,
fontFamily = FontFamily.Monospace,
fontWeight = FontWeight.Bold,
fontSize = 11.sp
)
}
} else {
Text(
text = label,
color = accent,
fontFamily = FontFamily.Monospace,
fontWeight = FontWeight.Bold,
fontSize = 16.sp
)
}
}
}
@Composable
fun PixelPokeballIcon(size: Dp, topColor: Color, isSpinning: Boolean) {
val infiniteTransition = rememberInfiniteTransition(label = "pulse")
val pulse by infiniteTransition.animateFloat(
initialValue = 1f,
targetValue = if (isSpinning) 1.18f else 1f,
animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
label = "pixelPulse"
)
Canvas(modifier = Modifier.size(size).scale(pulse)) {
val grid = 8
val px = this.size.width / grid
for (y in 0 until grid) {
for (x in 0 until grid) {
val isCorner = (x == 0 || x == grid - 1) && (y == 0 || y == grid - 1)
if (isCorner) continue
val color = when {
y == 3 || y == 4 -> if (x in 3..4) Color.White else Color(0xFF141829)
y < 3 -> topColor
else -> Color(0xFFF5F3FF)
}
drawRect(
color = color,
topLeft = Offset(x * px, y * px),
size = Size(px + 0.5f, px + 0.5f)
)
}
}
}
}
fun scanLocalMedia(context: Context, includeMp4: Boolean): List {
val list = mutableListOf()
val audioCols = arrayOf(
MediaStore.Audio.Media._ID,
MediaStore.Audio.Media.TITLE,
MediaStore.Audio.Media.ARTIST
)
context.contentResolver.query(
MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
audioCols,
"${MediaStore.Audio.Media.IS_MUSIC} != 0",
null,
"${MediaStore.Audio.Media.TITLE} ASC"
)?.use { cursor ->
val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
while (cursor.moveToNext()) {
val id = cursor.getLong(idCol)
list.add(
LocalTrack(
id = id,
title = cursor.getString(titleCol) ?: "Audio Track",
artist = cursor.getString(artistCol) ?: "Local Audio",
uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
isVideo = false
)
)
}
}
if (includeMp4) {
val videoCols = arrayOf(
MediaStore.Video.Media._ID,
MediaStore.Video.Media.TITLE
)
context.contentResolver.query(
MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
videoCols,
"${MediaStore.Video.Media.MIME_TYPE} = ?",
arrayOf("video/mp4"),
"${MediaStore.Video.Media.TITLE} ASC"
)?.use { cursor ->
val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
while (cursor.moveToNext()) {
val id = cursor.getLong(idCol)
list.add(
LocalTrack(
id = id,
title = cursor.getString(titleCol) ?: "MP4 Track",
artist = "MP4 Video",
uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
isVideo = true
)
)
}
}
}
return list
}
