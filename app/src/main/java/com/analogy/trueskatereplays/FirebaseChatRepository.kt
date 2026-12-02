package com.analogy.trueskatereplays

import android.content.Context
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ChatMessage(
    val id: String = "",
    val uid: String = "",
    val username: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null,
)

class FirebaseChatRepository(context: Context) {
    private val firestore = FirebaseFirestore.getInstance()
    private val messagesCollection = firestore.collection("chat_messages")
    private val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _handle = MutableStateFlow(loadHandle())
    val handle: StateFlow<String> = _handle.asStateFlow()

    private val _mutedUsers = MutableStateFlow(loadMutedUsers())
    val mutedUsers: StateFlow<Set<String>> = _mutedUsers.asStateFlow()

    private var listener: ListenerRegistration? = null
    private var remoteMessages: List<ChatMessage> = emptyList()
    private val pendingMessages = LinkedHashMap<String, ChatMessage>()

    fun startListening(onError: (String) -> Unit) {
        listener?.remove()
        listener = messagesCollection
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "chat_messages listener failed", error)
                    onError(error.localizedMessage ?: "Live chat is unavailable.")
                    return@addSnapshotListener
                }
                val next = snapshot?.documents
                    ?.map { document ->
                        ChatMessage(
                            id = document.id,
                            uid = document.getString("uid").orEmpty(),
                            username = document.getString("username").orEmpty(),
                            text = document.getString("text").orEmpty(),
                            createdAt = document.getTimestamp("createdAt"),
                        )
                    }
                    ?.asReversed()
                    .orEmpty()
                synchronized(pendingMessages) {
                    remoteMessages = next
                    val remoteIds = next.map { it.id }.toSet()
                    val iterator = pendingMessages.iterator()
                    while (iterator.hasNext()) {
                        if (iterator.next().key in remoteIds) iterator.remove()
                    }
                    publishMessages()
                }
                Log.i(TAG, "chat_messages snapshot loaded ${next.size} messages")
            }
    }

    fun stopListening() {
        listener?.remove()
        listener = null
    }

    fun sendMessage(
        uid: String,
        username: String,
        text: String,
        onResult: (Boolean, String?) -> Unit,
    ) {
        val body = text.trim()
        if (body.length !in 1..280) {
            onResult(false, "Messages must be 1-280 characters.")
            return
        }
        val payload = hashMapOf<String, Any>(
            "uid" to uid,
            "username" to username.trim().take(24).ifBlank { DEFAULT_HANDLE_PREFIX },
            "text" to body,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        messagesCollection.add(payload)
            .addOnSuccessListener { document ->
                val optimistic = ChatMessage(
                    id = document.id,
                    uid = uid,
                    username = username.trim().take(24).ifBlank { DEFAULT_HANDLE_PREFIX },
                    text = body,
                    createdAt = Timestamp.now(),
                )
                synchronized(pendingMessages) {
                    pendingMessages[document.id] = optimistic
                    publishMessages()
                }
                Log.i(TAG, "chat_messages write succeeded: ${document.id}")
                onResult(true, null)
            }
            .addOnFailureListener { error ->
                Log.e(TAG, "chat_messages write failed", error)
                onResult(false, error.localizedMessage ?: "Message failed to send.")
            }
    }

    fun setHandle(value: String) {
        val cleaned = value.trim().replace(Regex("\\s+"), "_").take(24).ifBlank { generateHandle() }
        preferences.edit().putString(KEY_HANDLE, cleaned).apply()
        _handle.value = cleaned
    }

    fun toggleMute(uid: String) {
        if (uid.isBlank()) return
        val next = _mutedUsers.value.toMutableSet()
        if (!next.add(uid)) next.remove(uid)
        preferences.edit().putStringSet(KEY_MUTED, next).apply()
        _mutedUsers.value = next
    }

    private fun publishMessages() {
        val remoteIds = remoteMessages.map { it.id }.toSet()
        _messages.value = (remoteMessages + pendingMessages.values.filterNot { it.id in remoteIds })
            .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
    }

    private fun loadHandle(): String {
        val stored = preferences.getString(KEY_HANDLE, null)
        if (!stored.isNullOrBlank()) return stored
        val generated = generateHandle()
        preferences.edit().putString(KEY_HANDLE, generated).apply()
        return generated
    }

    private fun loadMutedUsers(): Set<String> =
        preferences.getStringSet(KEY_MUTED, emptySet())?.toSet() ?: emptySet()

    private fun generateHandle(): String =
        DEFAULT_HANDLE_PREFIX + (1..4).map { HANDLE_CHARS.random() }.joinToString("")

    private companion object {
        const val TAG = "TrueSkateReplaysChat"
        const val PREFS_NAME = "trueskatereplays_chat"
        const val KEY_HANDLE = "skater_handle"
        const val KEY_MUTED = "muted_users"
        const val DEFAULT_HANDLE_PREFIX = "Skater_"
        const val HANDLE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }
}
