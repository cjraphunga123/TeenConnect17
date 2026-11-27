package za.co.teenconnect17

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        setContent { TeenConnectApp() }
    }
}

@Composable
fun TeenConnectApp() {
    val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
    val db = remember { runCatching { FirebaseFirestore.getInstance() }.getOrNull() }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Connect Firebase to enable accounts and live chat.") }
    var signedIn by remember { mutableStateOf(auth?.currentUser != null) }
    var friendEmail by remember { mutableStateOf("") }
    var chatText by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf<String>()) }

    MaterialTheme {
        Scaffold { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("TeenConnect 17", style = MaterialTheme.typography.headlineMedium)
                    Text("A safer learning and friendship space for ages 13–17.")
                    Text(message, color = MaterialTheme.colorScheme.primary)
                }
                if (!signedIn) {
                    item { OutlinedTextField(displayName, { displayName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Button(onClick = {
                            if (auth == null || db == null) {
                                message = "Firebase is not configured yet. Add app/google-services.json."
                            } else if (email.isBlank() || password.length < 6 || displayName.isBlank()) {
                                message = "Enter a display name, valid email and password (at least 6 characters)."
                            } else {
                                auth.createUserWithEmailAndPassword(email.trim(), password)
                                    .addOnSuccessListener { result ->
                                        val uid = result.user?.uid ?: return@addOnSuccessListener
                                        db.collection("users").document(uid).set(
                                            mapOf("displayName" to displayName.trim(), "email" to email.trim(),
                                                "ageBand" to "13-17", "createdAt" to System.currentTimeMillis())
                                        ).addOnSuccessListener {
                                            signedIn = true
                                            message = "Account created. Keep personal details private."
                                        }.addOnFailureListener { message = it.localizedMessage ?: "Profile setup failed." }
                                    }.addOnFailureListener { message = it.localizedMessage ?: "Registration failed." }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Create learner account") }
                    }
                    item {
                        OutlinedButton(onClick = {
                            if (auth == null) message = "Add Firebase configuration first."
                            else auth.signInWithEmailAndPassword(email.trim(), password)
                                .addOnSuccessListener { signedIn = true; message = "Welcome back." }
                                .addOnFailureListener { message = it.localizedMessage ?: "Sign-in failed." }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Sign in") }
                    }
                } else {
                    item { Text("Friends", style = MaterialTheme.typography.titleLarge) }
                    item { OutlinedTextField(friendEmail, { friendEmail = it }, label = { Text("Friend's registered email") }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Button(onClick = {
                            val user = auth?.currentUser
                            if (user == null || db == null || friendEmail.isBlank()) {
                                message = "Sign in and enter your friend's registered email."
                            } else {
                                db.collection("users").whereEqualTo("email", friendEmail.trim()).limit(1).get()
                                    .addOnSuccessListener { result ->
                                        val friend = result.documents.firstOrNull()
                                        if (friend == null) message = "No learner found with that email."
                                        else if (friend.id == user.uid) message = "You cannot send a request to yourself."
                                        else {
                                            val requestId = UUID.randomUUID().toString()
                                            db.collection("friendRequests").document(requestId).set(
                                                mapOf("fromUid" to user.uid, "toUid" to friend.id,
                                                    "status" to "pending", "createdAt" to System.currentTimeMillis())
                                            ).addOnSuccessListener { message = "Friend request sent. Chat unlocks only after acceptance." }
                                                .addOnFailureListener { message = it.localizedMessage ?: "Could not send request." }
                                        }
                                    }.addOnFailureListener { message = it.localizedMessage ?: "Search failed." }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Send friend request") }
                    }
                    item { Text("Safety", style = MaterialTheme.typography.titleLarge) }
                    item { Text("• Private messages require an accepted friend request.\n• Block or report anyone who makes you uncomfortable.\n• Never share your home address, school timetable or passwords.\n• Tell a trusted adult if you feel unsafe.") }
                    item {
                        OutlinedButton(onClick = {
                            auth?.signOut()
                            signedIn = false
                            message = "You have signed out."
                        }, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
                    }
                    item { Text("Private chat will activate after friend-request acceptance and Firebase security rules are deployed.") }
                }
            }
        }
    }
}
