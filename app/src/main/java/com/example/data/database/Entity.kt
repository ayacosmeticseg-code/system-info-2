package com.example.data.database

import kotlinx.serialization.Serializable

@Serializable
data class SecureUser(
    val username: String,
    val fullName: String,
    val email: String,
    val accountNumber: String,
    val passwordHash: String,
    val role: String, // ADMIN or USER
    val isActive: Boolean = true
)

@Serializable
data class DocGroup(
    val id: Int = 0,
    val name: String,
    val description: String,
    val iconName: String
)

@Serializable
data class DocumentFieldRow(
    val id: String = java.util.UUID.randomUUID().toString(),
    val year: String = "",
    val docType: String = "",
    val sequence: String = "",
    val date: String = "",
    val banAuthorities: String = "",
    val country: String = "",
    val ownerType: String = "Person", // Person or Entity
    val nationalId: String = "",
    val name: String = "",
    val associatedImages: String = "all" // "all" or comma-separated image IDs/filenames
)

@Serializable
data class SecureDocument(
    val id: Int = 0,
    val groupId: Int,
    val title: String,
    val description: String,
    val documentData: String,
    val notes: String,
    val imagesJson: String, // comma separated simulated file names/paths or URIs
    val status: String, // ACTIVE, CONFIDENTIAL, TOP_SECRET
    val fieldsJson: String? = null // Serialized List<DocumentFieldRow>
)

@Serializable
data class AccessLog(
    val id: Int = 0,
    val documentId: Int,
    val documentTitle: String,
    val username: String, // username of log
    val fullName: String,
    val email: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class SystemGuide(
    val id: String = "arcmate_guide_pdf",
    val pdfUri: String? = null,
    val isUploaded: Boolean = false,
    val simulatedPagesJson: String? = null
)

@Serializable
data class TeamNotification(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val senderUsername: String,
    val senderFullName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isCritical: Boolean = false
)

@Serializable
data class CloudBackupState(
    val users: List<SecureUser>,
    val groups: List<DocGroup>,
    val documents: List<SecureDocument>,
    val logs: List<AccessLog>,
    val notifications: List<TeamNotification> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)
