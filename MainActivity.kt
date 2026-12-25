package com.zetta.clipper

import android.content.ContentValues
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private val Bg = Color(0xFF090B10)
private val Panel = Color(0xFF151923)
private val Accent = Color(0xFF8B5CF6)
private val Muted = Color(0xFF9AA4B5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ZettaApp(this) }
    }
}

data class ClipItem(val file: File, val startMs: Long, val endMs: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZettaApp(context: Context) {
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf("No video selected") }
    var durationMs by remember { mutableLongStateOf(0L) }
    var mode by remember { mutableStateOf("All-in-one") }
    var clipLength by remember { mutableFloatStateOf(45f) }
    var clipCount by remember { mutableIntStateOf(5) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Choose a video to start creating clips.") }
    var clips by remember { mutableStateOf(listOf<ClipItem>()) }
    var onlineAi by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            videoUri = uri
            videoName = DocumentFile.fromSingleUri(context, uri)?.name ?: "Selected video"
            durationMs = readDuration(context, uri)
            clips = emptyList()
            status = "Video ready • ${formatTime(durationMs)}"
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent, background = Bg, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ZETTA CLIPPER", fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                        Text("AI video studio", color = Muted, fontSize = 11.sp)
                    }
                },
                actions = { IconButton(onClick = { status = "Offline-first mode. AI model integration is a separate setup step." }) { Icon(Icons.Default.Settings, "Settings") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
            )
        }) { pad ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Turn long videos into shorts", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                    Text("One video. Multiple shareable moments.", color = Muted, fontSize = 13.sp)
                                }
                                Icon(Icons.Default.AutoAwesome, null, tint = Accent, modifier = Modifier.size(34.dp))
                            }
                            Button(onClick = { picker.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                                Icon(Icons.Default.VideoLibrary, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (videoUri == null) "Choose video" else "Change video")
                            }
                            Text(videoName, color = Color.White, fontWeight = FontWeight.SemiBold)
                            if (durationMs > 0) Text("Duration  ${formatTime(durationMs)}", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
                item {
                    Text("CLIPPING MODE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    val modes = listOf("All-in-one", "Podcast", "Gaming", "Interview", "Reaction", "General")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        modes.chunked(3).forEach { rowModes ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowModes.forEach { m ->
                                    FilterChip(
                                        selected = mode == m, onClick = { mode = m },
                                        label = { Text(m) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Clip settings", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("Target clip length: ${clipLength.toInt()} seconds", color = Muted, fontSize = 13.sp)
                            Slider(value = clipLength, onValueChange = { clipLength = it }, valueRange = 15f..120f)
                            Text("Number of clips: $clipCount", color = Muted, fontSize = 13.sp)
                            Slider(value = clipCount.toFloat(), onValueChange = { clipCount = it.toInt() }, valueRange = 1f..10f, steps = 8)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Optional online AI", fontWeight = FontWeight.SemiBold)
                                    Text("Reserved for connected AI services", color = Muted, fontSize = 11.sp)
                                }
                                Switch(checked = onlineAi, onCheckedChange = { onlineAi = it })
                            }
                            Button(
                                enabled = videoUri != null && durationMs > 0 && !busy,
                                onClick = {
                                    val source = videoUri ?: return@Button
                                    busy = true
                                    status = "Preparing clips…"
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            ClipRenderer.createSegments(context, source, durationMs, clipLength.toLong() * 1000, clipCount)
                                        }
                                        clips = result
                                        busy = false
                                        status = if (result.isNotEmpty()) "Created ${result.size} draft clips. These are evenly sampled draft segments, not AI-ranked highlights yet." else "Could not create clips. Try another video."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                            ) {
                                if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                else Icon(Icons.Default.AutoAwesome, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (busy) "Creating…" else "Generate clips")
                            }
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF201A32)), shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, null, tint = Color(0xFFC4B5FD))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("AI engine status", fontWeight = FontWeight.Bold)
                                Text("Local clip rendering is implemented. Whisper/Parakeet model runtime and true highlight ranking still need to be added.", color = Color(0xFFD6D0E8), fontSize = 12.sp)
                            }
                        }
                    }
                }
                item { Text(status, color = Muted, fontSize = 12.sp) }
                if (clips.isNotEmpty()) {
                    item { Text("YOUR CLIPS", color = Muted, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp) }
                    items(clips) { clip ->
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Movie, null, tint = Accent, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(clip.file.name, fontWeight = FontWeight.SemiBold)
                                    Text("${formatTime(clip.startMs)} – ${formatTime(clip.endMs)}", color = Muted, fontSize = 12.sp)
                                }
                                IconButton(onClick = { shareClip(context, clip.file) }) { Icon(Icons.Default.Share, "Share") }
                            }
                        }
                    }
                }
                item {
                    Text("Designed for podcasts • gaming • interviews • reactions • everyday videos", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

private object ClipRenderer {
    fun createSegments(context: Context, uri: Uri, durationMs: Long, clipMs: Long, count: Int): List<ClipItem> {
        val results = mutableListOf<ClipItem>()
        val safeClip = min(clipMs, durationMs)
        if (safeClip <= 0) return results
        val available = max(0L, durationMs - safeClip)
        val step = if (count <= 1) 0L else available / (count - 1)
        repeat(count) { index ->
            val start = min(available, step * index)
            val end = min(durationMs, start + safeClip)
            val out = File(context.getExternalFilesDir("clips"), "Zetta_${System.currentTimeMillis()}_$index.mp4")
            out.parentFile?.mkdirs()
            try {
                trim(context, uri, start * 1000, end * 1000, out)
                if (out.exists() && out.length() > 0) results.add(ClipItem(out, start, end))
            } catch (_: Exception) { out.delete() }
        }
        return results
    }

    private fun trim(context: Context, uri: Uri, startUs: Long, endUs: Long, output: File) {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val trackMap = HashMap<Int, Int>()
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                extractor.selectTrack(i)
                trackMap[i] = muxer.addTrack(format)
            }
        }
        if (trackMap.isEmpty()) throw IllegalStateException("No audio/video tracks")
        muxer.start()
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val buffer = java.nio.ByteBuffer.allocate(2 * 1024 * 1024)
        val info = android.media.MediaCodec.BufferInfo()
        while (true) {
            info.offset = 0
            info.size = extractor.readSampleData(buffer, 0)
            if (info.size < 0) break
            val time = extractor.sampleTime
            if (time < 0 || time >= endUs) break
            val sourceTrack = extractor.sampleTrackIndex
            val targetTrack = trackMap[sourceTrack]
            if (targetTrack != null) {
                info.presentationTimeUs = max(0L, time - startUs)
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(targetTrack, buffer, info)
            }
            buffer.clear()
            if (!extractor.advance()) break
        }
        muxer.stop()
        muxer.release()
        extractor.release()
    }
}

private fun readDuration(context: Context, uri: Uri): Long {
    return try {
        val retriever = android.media.MediaMetadataRetriever()
        retriever.setDataSource(context, uri)
        val d = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        retriever.release()
        d
    } catch (_: Exception) { 0L }
}

private fun formatTime(ms: Long): String {
    val seconds = ms / 1000
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}

private fun shareClip(context: Context, file: File) {
    val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".provider", file)
    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(android.content.Intent.EXTRA_STREAM, uri)
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(android.content.Intent.createChooser(intent, "Share clip"))
}
