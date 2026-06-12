package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.database.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

class DocumentRepository(context: Context) {

    private val sharedPrefs: SharedPreferences = context.getSharedPreferences(
        "arcmate_capture_prefs",
        Context.MODE_PRIVATE
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // MutableStateFlow buffers in memory
    private val _allUsers = MutableStateFlow<List<SecureUser>>(emptyList())
    val allUsers: Flow<List<SecureUser>> = _allUsers.asStateFlow()

    private val _allGroups = MutableStateFlow<List<DocGroup>>(emptyList())
    val allGroups: Flow<List<DocGroup>> = _allGroups.asStateFlow()

    private val _allDocuments = MutableStateFlow<List<SecureDocument>>(emptyList())
    val allDocuments: Flow<List<SecureDocument>> = _allDocuments.asStateFlow()

    private val _allLogs = MutableStateFlow<List<AccessLog>>(emptyList())
    val allLogs: Flow<List<AccessLog>> = _allLogs.asStateFlow()

    private val _systemGuide = MutableStateFlow<SystemGuide?>(null)
    val systemGuide: Flow<SystemGuide?> = _systemGuide.asStateFlow()

    private val _allNotifications = MutableStateFlow<List<TeamNotification>>(emptyList())
    val allNotifications: Flow<List<TeamNotification>> = _allNotifications.asStateFlow()

    init {
        // Upgrade check to force seed updates with the fresh set of documents
        if (!sharedPrefs.getBoolean("seeded_v8_arcmate", false)) {
            sharedPrefs.edit().clear().putBoolean("seeded_v8_arcmate", true).apply()
        }
        loadData()
    }

    private fun loadData() {
        // Load Users
        val usersJson = sharedPrefs.getString("users_list", null)
        _allUsers.value = if (usersJson != null) {
            try { json.decodeFromString(usersJson) } catch (e: Exception) { emptyList() }
        } else {
            emptyList()
        }

        // Load Groups
        val groupsJson = sharedPrefs.getString("groups_list", null)
        _allGroups.value = if (groupsJson != null) {
            try { json.decodeFromString(groupsJson) } catch (e: Exception) { emptyList() }
        } else {
            emptyList()
        }

        // Load Documents
        val docsJson = sharedPrefs.getString("docs_list", null)
        _allDocuments.value = if (docsJson != null) {
            try { json.decodeFromString(docsJson) } catch (e: Exception) { emptyList() }
        } else {
            emptyList()
        }

        // Load Logs
        val logsJson = sharedPrefs.getString("logs_list", null)
        _allLogs.value = if (logsJson != null) {
            try { json.decodeFromString(logsJson) } catch (e: Exception) { emptyList() }
        } else {
            emptyList()
        }

        // Load Guide
        val guideJson = sharedPrefs.getString("system_guide", null)
        _systemGuide.value = if (guideJson != null) {
            try { json.decodeFromString(guideJson) } catch (e: Exception) { null }
        } else {
            null
        }

        // Load Notifications
        val notificationsJson = sharedPrefs.getString("notifications_list", null)
        _allNotifications.value = if (notificationsJson != null) {
            try { json.decodeFromString(notificationsJson) } catch (e: Exception) { emptyList() }
        } else {
            emptyList()
        }
    }

    private fun saveUsers() {
        val encoded = json.encodeToString(_allUsers.value)
        sharedPrefs.edit().putString("users_list", encoded).apply()
    }

    private fun saveGroups() {
        val encoded = json.encodeToString(_allGroups.value)
        sharedPrefs.edit().putString("groups_list", encoded).apply()
    }

    private fun saveDocuments() {
        val encoded = json.encodeToString(_allDocuments.value)
        sharedPrefs.edit().putString("docs_list", encoded).apply()
    }

    private fun saveLogs() {
        val encoded = json.encodeToString(_allLogs.value)
        sharedPrefs.edit().putString("logs_list", encoded).apply()
    }

    private fun saveNotifications() {
        val encoded = json.encodeToString(_allNotifications.value)
        sharedPrefs.edit().putString("notifications_list", encoded).apply()
    }

    private fun saveGuide() {
        val guideVal = _systemGuide.value
        if (guideVal != null) {
            val encoded = json.encodeToString(guideVal)
            sharedPrefs.edit().putString("system_guide", encoded).apply()
        } else {
            sharedPrefs.edit().remove("system_guide").apply()
        }
    }

    // --- Users API ---
    suspend fun getUserByUsername(username: String): SecureUser? {
        return _allUsers.value.firstOrNull { it.username.equals(username, ignoreCase = true) }
    }

    suspend fun insertUser(user: SecureUser) {
        val current = _allUsers.value.toMutableList()
        current.removeAll { it.username.equals(user.username, ignoreCase = true) }
        current.add(user)
        _allUsers.value = current
        saveUsers()
    }

    suspend fun updateUser(user: SecureUser) {
        insertUser(user)
    }

    suspend fun deleteUser(user: SecureUser) {
        val current = _allUsers.value.toMutableList()
        current.removeAll { it.username.equals(user.username, ignoreCase = true) }
        _allUsers.value = current
        saveUsers()
    }

    // --- Groups API ---
    suspend fun insertGroup(group: DocGroup): Long {
        val current = _allGroups.value.toMutableList()
        val newId = if (group.id == 0) {
            (current.maxOfOrNull { it.id } ?: 0) + 1
        } else {
            group.id
        }
        val finalGroup = group.copy(id = newId)
        current.removeAll { it.id == newId }
        current.add(finalGroup)
        _allGroups.value = current
        saveGroups()
        return newId.toLong()
    }

    suspend fun deleteGroup(id: Int) {
        val current = _allGroups.value.toMutableList()
        current.removeAll { it.id == id }
        _allGroups.value = current
        saveGroups()
    }

    // --- Documents API ---
    fun getDocumentsByGroupId(groupId: Int): Flow<List<SecureDocument>> {
        return _allDocuments.map { docs -> docs.filter { it.groupId == groupId } }
    }

    suspend fun getDocumentById(id: Int): SecureDocument? {
        return _allDocuments.value.firstOrNull { it.id == id }
    }

    suspend fun insertDocument(document: SecureDocument): Long {
        val current = _allDocuments.value.toMutableList()
        val newId = if (document.id == 0) {
            (current.maxOfOrNull { it.id } ?: 0) + 1
        } else {
            document.id
        }
        val finalDoc = document.copy(id = newId)
        current.removeAll { it.id == newId }
        current.add(finalDoc)
        _allDocuments.value = current
        saveDocuments()
        return newId.toLong()
    }

    suspend fun updateDocument(document: SecureDocument) {
        insertDocument(document)
    }

    suspend fun deleteDocument(id: Int) {
        val current = _allDocuments.value.toMutableList()
        current.removeAll { it.id == id }
        _allDocuments.value = current
        saveDocuments()
    }

    // --- Logs API ---
    suspend fun insertLog(log: AccessLog) {
        val current = _allLogs.value.toMutableList()
        val newId = (current.maxOfOrNull { it.id } ?: 0) + 1
        current.add(0, log.copy(id = newId)) // Add to top (newest first)
        _allLogs.value = current
        saveLogs()
    }

    // --- Guide API ---
    suspend fun getGuide(): SystemGuide? {
        return _systemGuide.value
    }

    suspend fun saveGuide(guide: SystemGuide) {
        _systemGuide.value = guide
        saveGuide()
    }

    // --- Notifications API ---
    suspend fun insertNotification(notification: TeamNotification) {
        val current = _allNotifications.value.toMutableList()
        current.removeAll { it.id == notification.id }
        current.add(0, notification) // Newest first
        _allNotifications.value = current
        saveNotifications()
    }

    suspend fun deleteNotification(id: String) {
        val current = _allNotifications.value.toMutableList()
        current.removeAll { it.id == id }
        _allNotifications.value = current
        saveNotifications()
    }

    fun exportBackupJson(): String {
        return json.encodeToString(
            CloudBackupState(
                users = _allUsers.value,
                groups = _allGroups.value,
                documents = _allDocuments.value,
                logs = _allLogs.value,
                notifications = _allNotifications.value
            )
        )
    }

    fun importBackupJson(backupJson: String, onNewNotification: (String, String) -> Unit = { _, _ -> }): Boolean {
        return try {
            val state = json.decodeFromString<CloudBackupState>(backupJson)
            
            // Check for new notifications to trigger system alerts!
            val oldIds = _allNotifications.value.map { it.id }.toSet()
            val newNotifications = state.notifications.filter { !oldIds.contains(it.id) }
            
            _allUsers.value = state.users
            _allGroups.value = state.groups
            _allDocuments.value = state.documents
            _allLogs.value = state.logs
            _allNotifications.value = state.notifications
            
            saveUsers()
            saveGroups()
            saveDocuments()
            saveLogs()
            saveNotifications()

            // Trigger notification alerts for all newly discovered notifications!
            newNotifications.forEach { notif ->
                onNewNotification(notif.title, notif.content)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
