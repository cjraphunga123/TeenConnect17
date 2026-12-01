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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        setContent { TeenConnectApp() }
    }
}

private data class FriendRequest(
    val id: String,
    val fromUid: String,
    val displayName: String
)

@Composable
fun TeenConnectApp() {
    val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
    val db = remember { runCatching { FirebaseFirestore.getInstance() }.getOrNull() }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var friendEmail by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("A learning and friendship space for ages 13–17.") }
    var signedIn by remember { mutableStateOf(auth?.currentUser != null) }
    var incoming by remember { mutableStateOf(listOf<FriendRequest>()) }
    var busy by remember { mutableStateOf(false) }

    fun loadIncoming() {
        val uid = auth?.currentUser?.uid
        if (uid == null || db == null) {
            message = "Sign in to view friend requests."
            return
        }
        busy = true
        db.collection("friendRequests").whereEqualTo("toUid", uid).whereEqualTo("status", "pending").get()
            .addOnSuccessListener { snapshot ->
                incoming = snapshot.documents.map { doc ->
                    FriendRequest(doc.id, doc.getString("fromUid") ?: "", doc.getString("fromName") ?: "TeenConnect learner")
                }
                busy = false
                message = if (incoming.isEmpty()) "No new friend requests." else "You have ${incoming.size} pending request(s)."
            }
            .addOnFailureListener {
                busy = false
                message = it.localizedMessage ?: "Could not load friend requests."
            }
    }

    MaterialTheme {
        Scaffold { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("TeenConnect 17", style = MaterialTheme.typography.headlineMedium)
                    Text("Learn. Connect. Stay safe.", style = MaterialTheme.typography.titleMedium)
                    Text(message, color = MaterialTheme.colorScheme.primary)
                }
                if (!signedIn) {
                    item { OutlinedTextField(displayName, { displayName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        OutlinedTextField(password, { password = it }, label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Button(enabled = !busy, onClick = {
                            if (auth == null || db == null) {
                                message = "Firebase is not configured. Check app/google-services.json."
                            } else if (email.isBlank() || !email.contains("@") || password.length < 6 || displayName.isBlank()) {
                                message = "Enter a display name, valid email and password of at least 6 characters."
                            } else {
                                busy = true
                                auth.createUserWithEmailAndPassword(email.trim(), password)
                                    .addOnSuccessListener { result ->
                                        val uid = result.user?.uid
                                        if (uid == null) {
                                            busy = false
                                            message = "Account created, but the learner profile could not be identified."
                                        } else {
                                            db.collection("users").document(uid).set(
                                                mapOf("displayName" to displayName.trim(), "email" to email.trim(),
                                                    "ageBand" to "13-17", "createdAt" to System.currentTimeMillis())
                                            ).addOnSuccessListener {
                                                signedIn = true
                                                busy = false
                                                message = "Welcome. Protect your personal information."
                                            }.addOnFailureListener {
                                                busy = false
                                                message = it.localizedMessage ?: "Profile setup failed."
                                            }
                                        }
                                    }.addOnFailureListener {
                                        busy = false
                                        message = it.localizedMessage ?: "Registration failed."
                                    }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Create learner account") }
                    }
                    item {
                        OutlinedButton(enabled = !busy, onClick = {
                            if (auth == null) message = "Firebase is not configured."
                            else if (email.isBlank() || password.isBlank()) message = "Enter your email and password."
                            else {
                                busy = true
                                auth.signInWithEmailAndPassword(email.trim(), password)
                                    .addOnSuccessListener { result ->
                                        val user = result.user
                                        if (user == null) {
                                            busy = false
                                            message = "Signed in, but the learner account could not be identified."
                                        } else {
                                            val profileRef = db?.collection("users")?.document(user.uid)
                                            if (profileRef == null) {
                                                busy = false
                                                message = "Signed in, but learner profile storage is unavailable."
                                            } else {
                                                profileRef.get()
                                                    .addOnSuccessListener { profile ->
                                                        if (profile.exists()) {
                                                            signedIn = true
                                                            busy = false
                                                            message = "Welcome back."
                                                        } else {
                                                            val name = displayName.trim().ifBlank {
                                                                user.email?.substringBefore("@")?.take(40) ?: "TeenConnect learner"
                                                            }
                                                            val profileData = mapOf(
                                                                "displayName" to name,
                                                                "email" to (user.email ?: email.trim()),
                                                                "ageBand" to "13-17",
                                                                "createdAt" to System.currentTimeMillis()
                                                            )
                                                            profileRef.set(profileData)
                                                                .addOnSuccessListener {
                                                                    displayName = name
                                                                    signedIn = true
                                                                    busy = false
                                                                    message = "Welcome back. Your learner profile has been created."
                                                                }
                                                                .addOnFailureListener { profileError ->
                                                                    busy = false
                                                                    message = "Signed in, but profile creation failed: ${profileError.localizedMessage ?: profileError.javaClass.simpleName}"
                                                                }
                                                        }
                                                    }
                                                    .addOnFailureListener { profileError ->
                                                        busy = false
                                                        message = "Signed in, but profile check failed: ${profileError.localizedMessage ?: profileError.javaClass.simpleName}"
                                                    }
                                            }
                                        }
                                    }
                                    .addOnFailureListener { error ->
                                        busy = false
                                        val code = (error as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
                                            ?: error.javaClass.simpleName
                                        android.util.Log.e("TeenConnect17Auth", "Sign-in failed ($code)", error)
                                        message = when (code) {
                                            "ERROR_INVALID_EMAIL" -> "That email address is not valid. Check it and try again."
                                            "ERROR_USER_NOT_FOUND" -> "No account exists for this email. Create a learner account first."
                                            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "Email or password is incorrect. Check both, or use password reset."
                                            "ERROR_USER_DISABLED" -> "This account has been disabled. Contact support."
                                            "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Wait a few minutes and try again."
                                            "ERROR_NETWORK_REQUEST_FAILED" -> "Network error. Check your internet connection and try again."
                                            "ERROR_OPERATION_NOT_ALLOWED" -> "Email/password sign-in is disabled in Firebase Authentication."
                                            "ERROR_APP_NOT_AUTHORIZED" -> "This app is not authorised in Firebase. Check the Android package and SHA fingerprints in Firebase."
                                            else -> "Sign-in failed ($code). Check internet, Firebase Email/Password settings, and the account details."
                                        }
                                    }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Sign in") }
                    }
                    item {
                        Text("Before public launch: add verified age checks, parent/guardian consent, privacy controls and moderation.")
                    }
                } else {
                    item { WatchTogetherPanel(auth = auth, db = db) }
                    item { GameArenaPanel(auth = auth, db = db) }
                    item { Text("Friend requests", style = MaterialTheme.typography.titleLarge) }
                    item {
                        OutlinedButton(enabled = !busy, onClick = { loadIncoming() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Refresh incoming requests")
                        }
                    }
                    if (incoming.isEmpty()) {
                        item { Text("Your incoming requests will appear here.") }
                    } else {
                        items(incoming, key = { it.id }) { request ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(request.displayName, style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(enabled = !busy, onClick = {
                                            val user = auth?.currentUser
                                            if (user == null || db == null) return@Button
                                            busy = true
                                            val requestRef = db.collection("friendRequests").document(request.id)
                                            requestRef.update("status", "accepted").addOnSuccessListener {
                                                val friendship = mapOf(
                                                    "userA" to user.uid, "userB" to request.fromUid,
                                                    "status" to "accepted", "requestId" to request.id, "createdAt" to System.currentTimeMillis()
                                                )
                                                val batch = db.batch()
                                                batch.set(db.collection("friendships").document("${user.uid}_${request.fromUid}"), friendship)
                                                batch.set(db.collection("friendships").document("${request.fromUid}_${user.uid}"), friendship)
                                                batch.commit().addOnSuccessListener {
                                                    incoming = incoming.filterNot { it.id == request.id }
                                                    busy = false
                                                    message = "Friend request accepted."
                                                }.addOnFailureListener {
                                                    busy = false
                                                    message = it.localizedMessage ?: "Could not create friendship."
                                                }
                                            }.addOnFailureListener {
                                                busy = false
                                                message = it.localizedMessage ?: "Could not accept request."
                                            }
                                        }) { Text("Accept") }
                                        OutlinedButton(enabled = !busy, onClick = {
                                            db?.collection("friendRequests")?.document(request.id)
                                                ?.update("status", "declined")
                                                ?.addOnSuccessListener {
                                                    incoming = incoming.filterNot { it.id == request.id }
                                                    message = "Request declined."
                                                }?.addOnFailureListener {
                                                    message = it.localizedMessage ?: "Could not decline request."
                                                }
                                        }) { Text("Decline") }
                                    }
                                }
                            }
                        }
                    }
                    item { Text("Find a learner", style = MaterialTheme.typography.titleLarge) }
                    item {
                        OutlinedTextField(friendEmail, { friendEmail = it }, label = { Text("Friend's registered email") }, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Button(enabled = !busy, onClick = {
                            val user = auth?.currentUser
                            if (user == null || db == null || friendEmail.isBlank()) {
                                message = "Enter your friend's registered email."
                            } else {
                                busy = true
                                db.collection("users").whereEqualTo("email", friendEmail.trim()).limit(1).get()
                                    .addOnSuccessListener { result ->
                                        val friend = result.documents.firstOrNull()
                                        if (friend == null) {
                                            busy = false
                                            message = "No learner found with that email."
                                        } else if (friend.id == user.uid) {
                                            busy = false
                                            message = "You cannot send a request to yourself."
                                        } else {
                                            val requestId = UUID.randomUUID().toString()
                                            db.collection("friendRequests").document(requestId).set(
                                                mapOf("fromUid" to user.uid, "toUid" to friend.id,
                                                    "fromName" to (displayName.ifBlank { user.displayName ?: "TeenConnect learner" }),
                                                    "status" to "pending", "createdAt" to System.currentTimeMillis())
                                            ).addOnSuccessListener {
                                                busy = false
                                                message = "Friend request sent. Messaging stays locked until accepted."
                                            }.addOnFailureListener {
                                                busy = false
                                                message = it.localizedMessage ?: "Could not send request."
                                            }
                                        }
                                    }.addOnFailureListener {
                                        busy = false
                                        message = it.localizedMessage ?: "Learner search failed."
                                    }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Send friend request") }
                    }
                    item { Text("Safety centre", style = MaterialTheme.typography.titleLarge) }
                    item {
                        Text("• Only connect with people you know.\n• Never share passwords, home addresses or live location.\n• Block/report tools and active moderation are required before public launch.\n• Tell a trusted adult if anyone makes you uncomfortable.")
                    }
                    item {
                        OutlinedButton(onClick = {
                            auth?.signOut()
                            signedIn = false
                            incoming = emptyList()
                            message = "You have signed out."
                        }, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
                    }
                }
            }
        }
    }
}
