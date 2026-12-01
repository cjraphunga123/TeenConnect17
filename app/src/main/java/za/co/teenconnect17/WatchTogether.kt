package za.co.teenconnect17

import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import java.util.UUID

@Composable
fun WatchTogetherPanel(auth: FirebaseAuth?, db: FirebaseFirestore?) {
    val context = LocalContext.current
    val user = auth?.currentUser
    var roomCode by remember { mutableStateOf("") }
    var streamUrl by remember { mutableStateOf("") }
    var movieTitle by remember { mutableStateOf("") }
    var activeRoom by remember { mutableStateOf("") }
    var roomUrl by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Watch the same licensed movie with a friend on separate phones.") }
    var memberCount by remember { mutableIntStateOf(0) }
    var isHost by remember { mutableStateOf(false) }
    var applyingRemote by remember { mutableStateOf(false) }
    var roomPlaying by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(1f) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply { volume = 1f }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }

    fun publishPlayback() {
        if (activeRoom.isBlank() || db == null || applyingRemote) return
        val current = player.currentPosition.coerceAtLeast(0L)
        db.collection("watchRooms").document(activeRoom).update(
            mapOf("positionMs" to current, "isPlaying" to player.isPlaying, "updatedAt" to System.currentTimeMillis())
        )
    }

    DisposableEffect(activeRoom, db, user?.uid) {
        if (activeRoom.isBlank() || db == null || user == null) {
            onDispose { }
        } else {
            val registration = db.collection("watchRooms").document(activeRoom)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        status = error.localizedMessage ?: "Room sync error."
                    } else if (snapshot != null && snapshot.exists()) {
                        val members = snapshot.get("memberUids") as? List<*> ?: emptyList<Any>()
                        memberCount = members.size
                        val url = snapshot.getString("streamUrl").orEmpty()
                        val title = snapshot.getString("movieTitle").orEmpty()
                        roomUrl = url
                        movieTitle = title
                        val remotePosition = snapshot.getLong("positionMs") ?: 0L
                        val remotePlaying = snapshot.getBoolean("isPlaying") ?: false
                        if (url.isNotBlank() && player.currentMediaItem?.localConfiguration?.uri?.toString() != url) {
                            applyingRemote = true
                            player.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
                            player.prepare()
                            player.seekTo(remotePosition)
                            player.playWhenReady = remotePlaying
                            applyingRemote = false
                        } else {
                            applyingRemote = true
                            if (kotlin.math.abs(player.currentPosition - remotePosition) > 2500L) {
                                player.seekTo(remotePosition)
                            }
                            player.playWhenReady = remotePlaying
                            applyingRemote = false
                        }
                        roomPlaying = remotePlaying
                        status = "Connected. Playback is synchronized for $memberCount viewer(s)."
                    } else {
                        status = "This watch room no longer exists."
                    }
                }
            onDispose { registration.remove() }
        }
    }

    DisposableEffect(player, activeRoom) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!applyingRemote && activeRoom.isNotBlank() && db != null) {
                    db.collection("watchRooms").document(activeRoom).update(
                        mapOf("isPlaying" to isPlaying, "positionMs" to player.currentPosition.coerceAtLeast(0L),
                            "updatedAt" to System.currentTimeMillis())
                    )
                }
            }
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (!applyingRemote) publishPlayback()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(activeRoom) {
        while (activeRoom.isNotBlank()) {
            delay(4000)
            publishPlayback()
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Global Movie Hub · Watch Together", style = MaterialTheme.typography.titleLarge)
            Text("Create a private room or join a friend's room. Both phones follow the same play, pause and seek position.")
            if (activeRoom.isBlank()) {
                OutlinedTextField(movieTitle, { movieTitle = it }, label = { Text("Movie title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(streamUrl, { streamUrl = it }, label = { Text("Authorised HTTPS movie stream URL") }, modifier = Modifier.fillMaxWidth())
                Button(
                    enabled = user != null && db != null && movieTitle.isNotBlank() && streamUrl.startsWith("https://"),
                    onClick = {
                        val uid = user?.uid ?: return@Button
                        val firestore = db ?: return@Button
                        val code = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
                        val room = mapOf(
                            "roomCode" to code, "hostUid" to uid, "memberUids" to listOf(uid),
                            "movieTitle" to movieTitle.trim(), "streamUrl" to streamUrl.trim(),
                            "positionMs" to 0L, "isPlaying" to false,
                            "createdAt" to System.currentTimeMillis(), "updatedAt" to System.currentTimeMillis()
                        )
                        firestore.collection("watchRooms").document(code).set(room)
                            .addOnSuccessListener {
                                isHost = true
                                activeRoom = code
                                roomCode = code
                                status = "Room created. Share code $code with an accepted friend."
                            }
                            .addOnFailureListener { status = it.localizedMessage ?: "Could not create room." }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Create watch room") }
                Divider()
                OutlinedTextField(roomCode, { roomCode = it.uppercase().take(6) }, label = { Text("Friend's 6-character room code") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    enabled = user != null && db != null && roomCode.length == 6,
                    onClick = {
                        val uid = user?.uid ?: return@OutlinedButton
                        val firestore = db ?: return@OutlinedButton
                        val code = roomCode.trim().uppercase()
                        val ref = firestore.collection("watchRooms").document(code)
                        ref.get().addOnSuccessListener { doc ->
                            if (!doc.exists()) {
                                status = "Room not found. Check the code."
                            } else {
                                val hostUid = doc.getString("hostUid").orEmpty()
                                val members = doc.get("memberUids") as? List<*> ?: emptyList<Any>()
                                if (uid == hostUid || uid in members) {
                                    activeRoom = code
                                    isHost = uid == hostUid
                                } else if (members.size >= 2) {
                                    status = "This room already has two viewers."
                                } else {
                                    ref.update("memberUids", FieldValue.arrayUnion(uid))
                                        .addOnSuccessListener { activeRoom = code; isHost = false }
                                        .addOnFailureListener { status = it.localizedMessage ?: "Could not join room. You may need to be friends with the host." }
                                }
                            }
                        }.addOnFailureListener { status = it.localizedMessage ?: "Could not find room." }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Join friend's room") }
            } else {
                Text("Room code: $activeRoom", style = MaterialTheme.typography.titleMedium)
                Text("Movie: $movieTitle · Viewers: $memberCount/2")
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = this@WatchTogetherPanel.let { player }
                            useController = true
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { it.player = player }
                )
                Text("Your volume")
                Slider(value = volume, onValueChange = {
                    volume = it
                    player.volume = it
                }, valueRange = 0f..1f)
                Text("Volume and screen settings are independent on each phone. Playback controls synchronize.")
                OutlinedButton(onClick = {
                    player.pause()
                    db?.collection("watchRooms")?.document(activeRoom)?.update("memberUids", FieldValue.arrayRemove(user?.uid))
                    player.stop()
                    activeRoom = ""
                    roomUrl = ""
                    status = "You left the watch room."
                }, modifier = Modifier.fillMaxWidth()) { Text("Leave room") }
            }
            Text(status, color = MaterialTheme.colorScheme.primary)
            Text(
                "Content notice: use only films and streams you are authorised to access. This first version accepts a licensed HTTPS stream supplied by the room host; it does not include a global licensed movie catalogue or subscriptions.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
