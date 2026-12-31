package com.aitken.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aitken.field.FieldCatalogue
import com.aitken.field.FieldScan
import com.aitken.field.Geo
import com.aitken.field.ReferenceSpot
import com.aitken.field.SpotFileResult
import com.aitken.field.SpotNeed
import com.aitken.field.SpotPhotoFolder
import com.aitken.field.SpotsToChase
import com.aitken.map.MapLibreSpotMapRenderer
import com.aitken.map.MapMarkers
import com.aitken.map.MapStatus
import com.aitken.map.MapTap
import com.aitken.map.SpotMapRenderer
import com.aitken.recording.AitkenRecordingService
import com.aitken.storage.AndroidSafStorageAdapter
import com.aitken.storage.SharedPreferencesSafFolderGrant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The field map: every place tagged on any ride on this phone, the reference spots the PC
 * wants photographed or ridden again, and the rider. Tapping a spot opens its card, where a
 * photo can be taken with the camera or attached from the gallery; it is saved, named by spot,
 * place, time and session, into the field folder that Syncthing carries to the PC.
 *
 * Opening this screen never touches a recording in progress: it only reads finished files and
 * the live state the service already publishes.
 *
 * @param onBack closes the map; called by Android's back gesture once no card or panel is open.
 * @param focusSpotId spot to centre on when opened from the ride warning banner.
 */
@Composable
fun FieldMapScreen(onBack: () -> Unit, focusSpotId: String? = null, renderer: SpotMapRenderer = MapLibreSpotMapRenderer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val grant = remember { SharedPreferencesSafFolderGrant(context, SharedPreferencesSafFolderGrant.FIELD_FOLDER_KEY) }
    val folder = remember { SpotPhotoFolder(AndroidSafStorageAdapter(context, grant)) }
    var reload by remember { mutableIntStateOf(0) }
    var scan by remember { mutableStateOf<FieldScan?>(null) }
    var spotFile by remember { mutableStateOf<SpotFileResult?>(null) }
    var photoCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var tapped by remember { mutableStateOf<MapTap>(if (focusSpotId != null) MapTap.Spot(focusSpotId) else MapTap.Nothing) }
    var message by remember { mutableStateOf<String?>(null) }
    var infoOpen by remember { mutableStateOf(false) }
    var mapStatus by remember { mutableStateOf(MapStatus.LOADING) }
    // Survives the camera app pushing this process out of memory while the photo is taken.
    var cameraSpotId by rememberSaveable { mutableStateOf<String?>(null) }
    val rider by AitkenUiState.lastFix
    val isRecording by AitkenUiState.isRecording
    val alert by AitkenUiState.spotAlert

    LaunchedEffect(reload) {
        withContext(Dispatchers.IO) {
            val s = FieldCatalogue.scan(AitkenRecordingService.sessionsRoot(context))
            val f = folder.loadSpots()
            val c = folder.photoCounts()
            withContext(Dispatchers.Main) { scan = s; spotFile = f; photoCounts = c }
        }
    }

    val spots = spotFile?.spots.orEmpty()
    fun spotById(id: String?) = spots.firstOrNull { it.id == id }

    fun saveWith(block: () -> Result<String>) {
        scope.launch {
            val r = withContext(Dispatchers.IO) { block() }
            message = r.fold({ "Saved $it" }, { "Not saved: ${it.message}" })
            reload++
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            grant.persist(uri.toString()); reload++
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val spot = spotById(cameraSpotId)
        cameraSpotId = null
        if (ok && spot != null) saveWith { FieldPhotoIntake.saveFromCamera(context, folder, spot, scan?.spans.orEmpty()) }
    }
    var pickerSpotId by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val spot = spotById(pickerSpotId)
        pickerSpotId = null
        if (uri != null && spot != null) saveWith { FieldPhotoIntake.saveFromPicker(context, uri, folder, spot, scan?.spans.orEmpty()) }
    }

    // Android's back gesture peels off one layer at a time: the open card, then the expanded
    // bubble, then the map itself. Without this, back would close the whole Activity.
    BackHandler {
        when {
            tapped != MapTap.Nothing -> { tapped = MapTap.Nothing; message = null }
            infoOpen -> infoOpen = false
            else -> onBack()
        }
    }
    LaunchedEffect(message) {
        // A save result is worth a glance, not a permanent strip over the map.
        if (message != null) { delay(5_000); message = null }
    }

    // The map fills the whole screen, under the status and navigation bars; everything else
    // floats on it. The dark background shows only for the moment before the first tiles draw.
    Box(modifier = Modifier.fillMaxSize().background(MAP_BACKGROUND)) {
        renderer.Render(
            markers = MapMarkers(scan?.clusters.orEmpty(), spots, photoCounts, if (isRecording) rider else null, focusSpotId),
            onTap = { tapped = it; message = null; infoOpen = false },
            onStatus = { mapStatus = it },
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            alert?.let { SpotAlertBanner(it) { tapped = MapTap.Spot(it.spot.id); infoOpen = false } }
            if (mapStatus == MapStatus.OFFLINE) {
                // Seen on the owner's phone: Android itself blocked the app's network, so the
                // roads never loaded. Say so, and say where to fix it.
                Text(
                    "Map offline: no roads, markers only. Check signal, or allow network for Aitken in Android's app settings, then reopen the map.",
                    color = Color(0xFFFFA726), fontSize = 13.sp,
                    modifier = Modifier.background(PANEL, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            message?.let {
                Text(
                    it, color = Color(0xFFFFD600), fontSize = 13.sp,
                    modifier = Modifier.background(PANEL, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (val t = tapped) {
                is MapTap.Spot -> spotById(t.id)?.let { spot ->
                    SpotCard(
                        spot = spot,
                        photos = photoCounts[spot.id] ?: 0,
                        distanceM = rider?.takeIf { isRecording }?.let { Geo.distanceM(it.latitude, it.longitude, spot.latitude, spot.longitude) },
                        canSave = grant.grantedUri() != null,
                        onCamera = { cameraSpotId = spot.id; camera.launch(FieldPhotoIntake.cameraUri(context)) },
                        onAttach = { pickerSpotId = spot.id; picker.launch(arrayOf("image/*")) },
                        onClose = { tapped = MapTap.Nothing }
                    )
                }
                is MapTap.Cluster -> scan?.clusters?.getOrNull(t.index)?.let { c ->
                    Column(modifier = Modifier.fillMaxWidth().background(PANEL, RoundedCornerShape(16.dp)).clickable { tapped = MapTap.Nothing }.padding(14.dp)) {
                        Text(c.counts.entries.joinToString("  ") { "${it.key} ×${it.value}" }, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        val approx = c.members.count { !it.snappedToSegment }
                        Text(
                            "${c.rides} ride${if (c.rides == 1) "" else "s"}" +
                                if (approx > 0) " · $approx tag${if (approx == 1) "" else "s"} placed at the tap, up to ~40 m late" else "",
                            color = Color(0xFF90A4AE), fontSize = 13.sp
                        )
                    }
                }
                MapTap.Nothing -> {
                    if (infoOpen) {
                        InfoPanel(
                            spotLine = spotSummary(spotFile, photoCounts),
                            tagLine = tagSummary(scan),
                            hasFolder = grant.grantedUri() != null,
                            onPickFolder = { folderPicker.launch(null) }
                        )
                    }
                    InfoBubble(
                        left = SpotsToChase.remaining(spots, photoCounts).size,
                        needsAttention = grant.grantedUri() == null || spotFile?.fileError != null,
                        loading = spotFile == null || scan == null,
                        open = infoOpen,
                        onClick = { infoOpen = !infoOpen }
                    )
                }
            }
        }
    }
}

private val MAP_BACKGROUND = Color(0xFF0E1116)
private val PANEL = Color(0xF21A1F26) // 95 % opaque: the map stays faintly visible behind cards

/**
 * The status that used to be a strip across the top, folded into one thumb-sized circle in the
 * lower right: how many spots still want something. Orange "!" means the field folder isn't
 * chosen or the spot file can't be read; open it to see which.
 */
@Composable
private fun InfoBubble(left: Int, needsAttention: Boolean, loading: Boolean, open: Boolean, onClick: () -> Unit) {
    val ring = when {
        needsAttention -> Color(0xFFFFA726)
        left > 0 -> Color(0xFFFFD600)
        else -> Color(0xFF78909C)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(64.dp)
            .background(PANEL, CircleShape)
            .border(3.dp, ring, CircleShape)
            .clickable(onClick = onClick)
    ) {
        when {
            open -> Text("×", color = Color.White, fontSize = 28.sp)
            needsAttention -> Text("!", color = ring, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            loading -> Text("…", color = Color.White, fontSize = 22.sp)
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$left", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
                Text("left", color = Color(0xFF90A4AE), fontSize = 10.sp, lineHeight = 10.sp)
            }
        }
    }
}

/** The bubble opened: what was read, the marker key, and the field folder choice. */
@Composable
private fun InfoPanel(spotLine: String, tagLine: String, hasFolder: Boolean, onPickFolder: () -> Unit) {
    Column(
        modifier = Modifier.widthIn(max = 340.dp).background(PANEL, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(spotLine, color = Color(0xFFCFD8DC), fontSize = 14.sp)
        Text(tagLine, color = Color(0xFF90A4AE), fontSize = 13.sp)
        Legend()
        if (!hasFolder) Text("Choose the Field folder inside Shared so spots load and photos can be saved.", color = Color(0xFFFFA726), fontSize = 13.sp)
        OutlinedButton(onClick = onPickFolder, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (hasFolder) "CHANGE FIELD FOLDER" else "CHOOSE FIELD FOLDER", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SpotCard(
    spot: ReferenceSpot,
    photos: Int,
    distanceM: Double?,
    canSave: Boolean,
    onCamera: () -> Unit,
    onAttach: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().background(PANEL, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val wants = when (spot.needs) {
            SpotNeed.PHOTO -> "photograph it"
            SpotNeed.PASSES -> "ride over it ${spot.passesWanted} more time${if (spot.passesWanted == 1) "" else "s"}"
            SpotNeed.BOTH -> "photograph it and ride over it ${spot.passesWanted} more time${if (spot.passesWanted == 1) "" else "s"}"
        }
        Text("${spot.id} · ${spot.currentGuess}?", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Wanted: $wants" + (spot.headingDeg?.let { " · passes heading %.0f°".format(it) } ?: ""), color = Color(0xFFCFD8DC), fontSize = 14.sp)
        if (spot.note.isNotEmpty()) Text(spot.note, color = Color(0xFFCFD8DC), fontSize = 14.sp)
        Text(
            "Photos so far: $photos" + (distanceM?.let { " · %.0f m from you".format(it) } ?: ""),
            color = Color(0xFF90A4AE), fontSize = 13.sp
        )
        if (!canSave) Text("Choose the field folder (the round button, lower right) before saving photos.", color = Color(0xFFFFA726), fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onCamera, enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
                modifier = Modifier.weight(1f).height(64.dp)
            ) { Text("TAKE\nPHOTO", fontSize = 15.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton(onClick = onAttach, enabled = canSave, modifier = Modifier.weight(1f).height(64.dp)) {
                Text("ATTACH\nFILE", fontSize = 15.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onClose, modifier = Modifier.height(64.dp)) { Text("CLOSE") }
        }
    }
}

@Composable
private fun Legend() {
    @Composable
    fun Dot(color: Color, ring: Boolean, label: String) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                Modifier.size(if (ring) 12.dp else 9.dp)
                    .background(if (ring) color.copy(alpha = 0.35f) else color, CircleShape)
            )
            Text(label, color = Color(0xFF90A4AE), fontSize = 11.sp)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Dot(Color(0xFFFFD600), true, "photo")
            Dot(Color(0xFF00E5FF), true, "ride again")
            Dot(Color(0xFF78909C), true, "done")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Dot(Color(0xFFEF5350), false, "pothole")
            Dot(Color(0xFF66BB6A), false, "bump")
            Dot(Color(0xFFFFA726), false, "breaker")
        }
    }
}

private fun spotSummary(f: SpotFileResult?, photos: Map<String, Int>): String = when {
    f == null -> "Reading spots…"
    f.fileError != null -> f.fileError
    else -> {
        val photo = f.spots.count { it.needs.wantsPhoto }
        val done = f.spots.count { (photos[it.id] ?: 0) > 0 }
        "${f.spots.size} reference spots · $photo want a photo · $done photographed" +
            if (f.skipped.isNotEmpty()) " · ${f.skipped.size} rows skipped (line ${f.skipped.first().lineNumber}: ${f.skipped.first().reason})" else ""
    }
}

private fun tagSummary(s: FieldScan?): String = when {
    s == null -> "Reading rides…"
    else -> "${s.clusters.sumOf { it.total }} tags at ${s.clusters.size} places from ${s.sessionsRead} rides" +
        if (s.unlocated > 0) " · ${s.unlocated} without GPS" else ""
}
