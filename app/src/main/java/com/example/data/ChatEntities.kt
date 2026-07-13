package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_sessions")
data class ChatSession(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sessionId: String,
    val sender: String, // "user" or "bot"
    val text: String,
    val imageBytes: ByteArray? = null, // Stores generated images locally
    val timestamp: Long = System.currentTimeMillis(),
    val isAudio: Boolean = false // Whether this message was read out loud or spoken
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as ChatMessage

        if (id != other.id) return false
        if (sessionId != other.sessionId) return false
        if (sender != other.sender) return false
        if (text != other.text) return false
        if (imageBytes != null) {
            if (other.imageBytes == null) return false
            if (!imageBytes.contentEquals(other.imageBytes)) return false
        } else if (other.imageBytes != null) return false
        if (timestamp != other.timestamp) return false
        if (isAudio != other.isAudio) return false

        return true
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + sessionId.hashCode()
        result = 31 * result + sender.hashCode()
        result = 31 * result + text.hashCode()
        result = 31 * result + (imageBytes?.contentHashCode() ?: 0)
        result = 31 * result + timestamp.hashCode()
        result = 31 * result + isAudio.hashCode()
        return result
    }
}
