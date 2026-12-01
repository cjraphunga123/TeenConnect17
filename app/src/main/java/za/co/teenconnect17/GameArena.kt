package za.co.teenconnect17

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID

@Composable
fun GameArenaPanel(auth: FirebaseAuth?, db: FirebaseFirestore?) {
    val user = auth?.currentUser
    var code by remember { mutableStateOf("") }
    var activeCode by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var correctAnswer by remember { mutableIntStateOf(0) }
    var opponent by remember { mutableStateOf("Waiting for opponent") }
    var status by remember { mutableStateOf("Challenge a friend in a quick maths duel.") }
    var myPoints by remember { mutableIntStateOf(0) }
    var opponentPoints by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(activeCode, db, user?.uid) {
        if (activeCode.isBlank() || db == null || user == null) onDispose { }
        else {
            val roomRef = db.collection("gameRooms").document(activeCode)
            val roomListener = roomRef.addSnapshotListener { snap, error ->
                if (error != null) status = error.localizedMessage ?: "Game sync failed."
                else if (snap != null && snap.exists()) {
                    val members = snap.get("memberUids") as? List<*> ?: emptyList<Any>()
                    opponent = if (members.size > 1) "Opponent connected" else "Waiting for opponent"
                    question = snap.getString("question").orEmpty()
                    correctAnswer = (snap.getLong("correctAnswer") ?: 0L).toInt()
                    val scores = snap.get("scores") as? Map<*, *> ?: emptyMap<Any, Any>()
                    myPoints = (scores[user.uid] as? Long ?: 0L).toInt()
                    val otherScore = scores.entries.firstOrNull { it.key != user.uid }?.value as? Long ?: 0L
                    opponentPoints = otherScore.toInt()
                }
            }
            onDispose { roomListener.remove() }
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Game Arena · Online Challenges", style = MaterialTheme.typography.titleLarge)
            Text("Practice a maths duel with an accepted friend. Competitive scoring and rewards are temporarily disabled until trusted server-side anti-cheat validation is installed.")
            Text("Your points: $myPoints  •  Opponent: $opponentPoints", style = MaterialTheme.typography.titleMedium)
            if (activeCode.isBlank()) {
                Button(enabled = user != null && db != null && !busy, onClick = {
                    val uid = user?.uid ?: return@Button
                    val firestore = db ?: return@Button
                    busy = true
                    val a = (2..12).random()
                    val b = (2..12).random()
                    val op = if ((0..1).random() == 0) "+" else "×"
                    correctAnswer = if (op == "+") a + b else a * b
                    val q = "$a $op $b = ?"
                    val roomCode = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
                    firestore.collection("gameRooms").document(roomCode).set(
                        mapOf("roomCode" to roomCode, "hostUid" to uid, "memberUids" to listOf(uid),
                            "question" to q, "correctAnswer" to correctAnswer, "scores" to mapOf(uid to 0),
                            "status" to "waiting", "createdAt" to System.currentTimeMillis())
                    ).addOnSuccessListener {
                        activeCode = roomCode
                        code = roomCode
                        busy = false
                        status = "Game created. Share code $roomCode with an accepted friend."
                    }.addOnFailureListener { busy = false; status = it.localizedMessage ?: "Could not create game." }
                }, modifier = Modifier.fillMaxWidth()) { Text("Create online duel") }
                OutlinedTextField(code, { code = it.uppercase().take(6) }, label = { Text("Friend's game code") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(enabled = user != null && db != null && code.length == 6 && !busy, onClick = {
                    val uid = user?.uid ?: return@OutlinedButton
                    val ref = db?.collection("gameRooms")?.document(code) ?: return@OutlinedButton
                    busy = true
                    ref.get().addOnSuccessListener { snap ->
                        val members = snap.get("memberUids") as? List<*> ?: emptyList<Any>()
                        if (!snap.exists()) { status = "Game code not found."; busy = false }
                        else if (uid in members) { activeCode = code; busy = false }
                        else if (members.size >= 2) { status = "This duel is full."; busy = false }
                        else {
                            ref.update("memberUids", FieldValue.arrayUnion(uid), "status", "ready")
                                .addOnSuccessListener { activeCode = code; busy = false; status = "Joined the duel. Good luck!" }
                                .addOnFailureListener { busy = false; status = it.localizedMessage ?: "Could not join. You may need to be friends." }
                        }
                    }.addOnFailureListener { busy = false; status = it.localizedMessage ?: "Could not load game." }
                }, modifier = Modifier.fillMaxWidth()) { Text("Join friend's duel") }
            } else {
                Text("Game code: $activeCode  •  $opponent")
                Text(question, style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(answer, { answer = it }, label = { Text("Your answer") })
                Button(enabled = false, onClick = {
                    val uid = user?.uid ?: return@Button
                    val value = answer.toIntOrNull() ?: return@Button
                    val ref = db?.collection("gameRooms")?.document(activeCode) ?: return@Button
                    busy = true
                    val earned = if (value == correctAnswer) 10 else 0
                    ref.update("scores.$uid", FieldValue.increment(earned.toLong()))
                        .addOnSuccessListener {
                            status = if (earned > 0) "Correct! You earned 10 points." else "Not quite. Try the next duel."
                            answer = ""
                            busy = false
                        }.addOnFailureListener { busy = false; status = it.localizedMessage ?: "Could not submit answer." }
                }, modifier = Modifier.fillMaxWidth()) { Text("Scoring coming after anti-cheat setup") }
                OutlinedButton(onClick = { activeCode = ""; answer = ""; status = "You left the game." }, modifier = Modifier.fillMaxWidth()) { Text("Leave duel") }
            }
            Text(status, color = MaterialTheme.colorScheme.primary)
            Text("No points can currently be earned, transferred or redeemed. A rewards shop will only be enabled after secure server-side scoring, guardian controls and an approved age-appropriate catalogue are implemented.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
