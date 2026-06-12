package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.DocGroup
import com.example.data.database.SecureDocument
import com.example.data.database.SecureUser
import com.example.ui.DocumentViewModel
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(viewModel: DocumentViewModel) {
    val groups by viewModel.allGroups.collectAsState()
    val allDocs by viewModel.allDocuments.collectAsState()
    val allUsers by viewModel.allUsers.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0: Documents, 1: Groups, 2: Users

    // Dialog triggering states
    var showDocEditDialog by remember { mutableStateOf(false) }
    var showGroupEditDialog by remember { mutableStateOf(false) }
    var showUserEditDialog by remember { mutableStateOf(false) }

    val editingDoc by viewModel.selectedDocForEdit.collectAsState()
    val editingGroup by viewModel.selectedGroupForEdit.collectAsState()
    val editingUser by viewModel.selectedUserForEdit.collectAsState()

    // Trigger dialog showing when VM state changes
    LaunchedEffect(editingDoc) {
        if (editingDoc != null) showDocEditDialog = true
    }
    LaunchedEffect(editingGroup) {
        if (editingGroup != null) showGroupEditDialog = true
    }
    LaunchedEffect(editingUser) {
        if (editingUser != null) showUserEditDialog = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("لوحة التحكم وإدارة البيانات", fontWeight = FontWeight.Bold, color = White, fontSize = 16.sp) },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "رجوع", tint = White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkNavy)
            )
        },
        floatingActionButton = {
            if (activeTab != 3) {
                FloatingActionButton(
                    onClick = {
                        when (activeTab) {
                            0 -> {
                                viewModel.selectedDocForEdit.value = null
                                showDocEditDialog = true
                            }
                            1 -> {
                                viewModel.selectedGroupForEdit.value = null
                                showGroupEditDialog = true
                            }
                            2 -> {
                                viewModel.selectedUserForEdit.value = null
                                showUserEditDialog = true
                            }
                        }
                    },
                    containerColor = ActiveBlue,
                    contentColor = White,
                    modifier = Modifier.testTag("admin_fab")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "إضافة")
                }
            }
        },
        containerColor = CleanGreyBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Horizontal Tabs representation
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = White,
                contentColor = ActiveBlue
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("المستندات", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("المجموعات", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("المستخدمين", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                )
                Tab(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    text = { Text("الربط السحابي", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tab Content Box
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                when (activeTab) {
                    0 -> DocumentsTabContent(
                        docs = allDocs,
                        groups = groups,
                        onEdit = { doc ->
                            viewModel.selectedDocForEdit.value = doc
                            showDocEditDialog = true
                        },
                        onDelete = { id -> viewModel.deleteDocument(id) }
                    )
                    1 -> GroupsTabContent(
                        groups = groups,
                        onEdit = { gp ->
                            viewModel.selectedGroupForEdit.value = gp
                            showGroupEditDialog = true
                        },
                        onDelete = { id -> viewModel.deleteGroup(id) }
                    )
                    2 -> UsersTabContent(
                        users = allUsers,
                        onEdit = { us ->
                            viewModel.selectedUserForEdit.value = us
                            showUserEditDialog = true
                        },
                        onDelete = { us -> viewModel.deleteUser(us) }
                    )
                    3 -> CloudSyncTabContent(viewModel)
                }
            }
        }

        // --- EDIT DIALOGS ---

        // 1. Document Edit Dialog
        if (showDocEditDialog) {
            var selectedGroupIdx by remember { mutableStateOf(groups.indexOfFirst { it.id == editingDoc?.groupId }.coerceAtLeast(0)) }
            var titleInput by remember { mutableStateOf(editingDoc?.title ?: "") }
            var sDescriptionInput by remember { mutableStateOf(editingDoc?.description ?: "") }
            var sDataInput by remember { mutableStateOf(editingDoc?.documentData ?: "") }
            var sNotesInput by remember { mutableStateOf(editingDoc?.notes ?: "") }
            var sImagesInput by remember { mutableStateOf(editingDoc?.imagesJson ?: "") }
            var selectedStatus by remember { mutableStateOf(editingDoc?.status ?: "ACTIVE") }

            AlertDialog(
                onDismissRequest = {
                    showDocEditDialog = false
                    viewModel.selectedDocForEdit.value = null
                },
                title = { Text(if (editingDoc != null) "تعديل بيانات المستند" else "إضافة مستند جديد للفرع", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Dropdown helper for group choosing (using radio or simplifed select)
                        Text("اختر المجموعة التصنيفية الأساسية:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            groups.forEachIndexed { idx, gp ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedGroupIdx = idx }
                                        .padding(4.dp)
                                ) {
                                    RadioButton(selected = selectedGroupIdx == idx, onClick = { selectedGroupIdx = idx })
                                    Text(gp.name, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text("عنوان الوثيقة") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = sDescriptionInput,
                            onValueChange = { sDescriptionInput = it },
                            label = { Text("الوصف العام للوثيقة") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = sDataInput,
                            onValueChange = { sDataInput = it },
                            label = { Text("البيانات السرية المشفرة") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = sNotesInput,
                            onValueChange = { sNotesInput = it },
                            label = { Text("ملاحظات المراجعين (أدمن فقط)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = sImagesInput,
                            onValueChange = { sImagesInput = it },
                            label = { Text("الملفات المرفقة (مفصولة بفاصلة)") },
                            placeholder = { Text("مثال: doc_img_1,doc_img_2") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Status Selector
                        Text("درجة الخصوصية والأمان الفني:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("ACTIVE" to "نشط", "CONFIDENTIAL" to "سري", "TOP_SECRET" to "سري للغاية").forEach { item ->
                                FilterChip(
                                    selected = selectedStatus == item.first,
                                    onClick = { selectedStatus = item.first },
                                    label = { Text(item.second, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (titleInput.isNotBlank() && groups.isNotEmpty()) {
                                viewModel.saveDocument(
                                    groupId = groups[selectedGroupIdx].id,
                                    title = titleInput,
                                    description = sDescriptionInput,
                                    documentData = sDataInput,
                                    notes = sNotesInput,
                                    imagesJson = sImagesInput,
                                    status = selectedStatus
                                )
                                showDocEditDialog = false
                                viewModel.selectedDocForEdit.value = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessTeal)
                    ) {
                        Text("حفظ المستند", color = White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showDocEditDialog = false
                        viewModel.selectedDocForEdit.value = null
                    }) {
                        Text("إلغاء المراجعة", color = Color.Gray)
                    }
                }
            )
        }

        // 2. Group Edit Dialog
        if (showGroupEditDialog) {
            var groupNameInput by remember { mutableStateOf(editingGroup?.name ?: "") }
            var groupDescInput by remember { mutableStateOf(editingGroup?.description ?: "") }

            AlertDialog(
                onDismissRequest = {
                    showGroupEditDialog = false
                    viewModel.selectedGroupForEdit.value = null
                },
                title = { Text(if (editingGroup != null) "تعديل المجموعة" else "إضافة مجموعة جديدة") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = groupNameInput,
                            onValueChange = { groupNameInput = it },
                            label = { Text("اسم مجموعة التصنيف") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = groupDescInput,
                            onValueChange = { groupDescInput = it },
                            label = { Text("الوصف التعريفي للخانة") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (groupNameInput.isNotBlank()) {
                                viewModel.saveGroup(groupNameInput, groupDescInput)
                                showGroupEditDialog = false
                                viewModel.selectedGroupForEdit.value = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessTeal)
                    ) {
                        Text("حفظ المجموعة", color = White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showGroupEditDialog = false
                        viewModel.selectedGroupForEdit.value = null
                    }) {
                        Text("إلغاء", color = Color.Gray)
                    }
                }
            )
        }

        // 3. User Edit Dialog
        if (showUserEditDialog) {
            var inputUsername by remember { mutableStateOf(editingUser?.username ?: "") }
            var inputFullName by remember { mutableStateOf(editingUser?.fullName ?: "") }
            var inputEmail by remember { mutableStateOf(editingUser?.email ?: "") }
            var inputAccountNum by remember { mutableStateOf(editingUser?.accountNumber ?: "EMP-${(1000..9999).random()}") }
            var inputPassword by remember { mutableStateOf(editingUser?.passwordHash ?: "") }
            var selectedRole by remember { mutableStateOf(editingUser?.role ?: "USER") }
            var isAccountActive by remember { mutableStateOf(editingUser?.isActive ?: true) }

            AlertDialog(
                onDismissRequest = {
                    showUserEditDialog = false
                    viewModel.selectedUserForEdit.value = null
                },
                title = { Text(if (editingUser != null) "تعديل تفاصيل المشغل" else "إضافة حساب موظف جديد") },
                text = {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputUsername,
                            onValueChange = { inputUsername = it },
                            label = { Text("اسم المستخدم (Username)") },
                            enabled = editingUser == null,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = inputFullName,
                            onValueChange = { inputFullName = it },
                            label = { Text("الاسم الرباعي الكامل") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = inputEmail,
                            onValueChange = { inputEmail = it },
                            label = { Text("البريد الإلكتروني للعمل") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = inputAccountNum,
                            onValueChange = { inputAccountNum = it },
                            label = { Text("الرقم أو الكود الوظيفي") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = inputPassword,
                            onValueChange = { inputPassword = it },
                            label = { Text("كلمة المرور السرية") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Role Select
                        Text("الرتبة والصلاحيات بالنظام:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedRole == "ADMIN",
                                onClick = { selectedRole = "ADMIN" },
                                label = { Text("مدير نظام (Admin)") }
                            )
                            FilterChip(
                                selected = selectedRole == "USER",
                                onClick = { selectedRole = "USER" },
                                label = { Text("مشغل إدخال (User)") }
                            )
                        }

                        // Active State
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Checkbox(checked = isAccountActive, onCheckedChange = { isAccountActive = it })
                            Text("الحساب نشط (يسمح له بالدخول)", fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (inputUsername.isNotBlank() && inputFullName.isNotBlank() && inputPassword.isNotBlank()) {
                                viewModel.saveUser(
                                    username = inputUsername,
                                    fullName = inputFullName,
                                    email = inputEmail,
                                    accountNumber = inputAccountNum,
                                    passwordPlain = inputPassword,
                                    role = selectedRole,
                                    isActive = isAccountActive
                                )
                                showUserEditDialog = false
                                viewModel.selectedUserForEdit.value = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessTeal)
                    ) {
                        Text("حفظ تفاصيل الحساب", color = White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showUserEditDialog = false
                        viewModel.selectedUserForEdit.value = null
                    }) {
                        Text("إلغاء", color = Color.Gray)
                    }
                }
            )
        }
    }
}

// Sub Tab Content 1: Documents Management
@Composable
fun DocumentsTabContent(
    docs: List<SecureDocument>,
    groups: List<DocGroup>,
    onEdit: (SecureDocument) -> Unit,
    onDelete: (Int) -> Unit
) {
    if (docs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("لا توجد مستندات بعد. اضغط الزر البديل بالأسفل لبدء التثبيت.", color = Color.Gray, fontSize = 13.sp)
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            items(docs) { doc ->
                val associatedGroup = groups.firstOrNull { it.id == doc.groupId }

                Card(colors = CardDefaults.cardColors(containerColor = White)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = doc.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DarkNavy)
                            Text(text = "المجموعة: ${associatedGroup?.name ?: "غير محددة"}", fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { onEdit(doc) }) {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = "تعديل", tint = ActiveBlue)
                            }
                            IconButton(onClick = { onDelete(doc.id) }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Sub Tab Content 2: Groups Management
@Composable
fun GroupsTabContent(
    groups: List<DocGroup>,
    onEdit: (DocGroup) -> Unit,
    onDelete: (Int) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        items(groups) { gp ->
            Card(colors = CardDefaults.cardColors(containerColor = White)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = gp.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DarkNavy, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(text = gp.description, fontSize = 10.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { onEdit(gp) }) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "تعديل", tint = ActiveBlue)
                        }
                        // Support deleting only if custom
                        if (gp.id > 7) {
                            IconButton(onClick = { onDelete(gp.id) }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Sub Tab Content 3: Users Management
@Composable
fun UsersTabContent(
    users: List<SecureUser>,
    onEdit: (SecureUser) -> Unit,
    onDelete: (SecureUser) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        items(users) { user ->
            Card(colors = CardDefaults.cardColors(containerColor = White)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = user.fullName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DarkNavy)
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (user.role == "ADMIN") SuccessTeal.copy(alpha = 0.12f) else ActiveBlue.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = if (user.role == "ADMIN") "أدمن" else "مشغل سحب",
                                    color = if (user.role == "ADMIN") SuccessTeal else ActiveBlue,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            if (!user.isActive) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(shape = RoundedCornerShape(4.dp), color = AlertRed.copy(alpha = 0.12f)) {
                                    Text("معطل", color = AlertRed, fontSize = 8.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                }
                            }
                        }
                        Text(text = "اسم الحساب: ${user.username} | الرمز: ${user.accountNumber}", fontSize = 10.sp, color = Color.Gray)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { onEdit(user) }) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "تعديل", tint = ActiveBlue)
                        }
                        if (user.username != "admin") {
                            IconButton(onClick = { onDelete(user) }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Sub Tab Content 4: Cloud Sync & Guides (Google Drive & Firebase Integration)
@Composable
fun CloudSyncTabContent(viewModel: DocumentViewModel) {
    val syncCode by viewModel.syncCode.collectAsState()
    val syncLoading by viewModel.syncLoading.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val syncError by viewModel.syncError.collectAsState()

    var driveFolderUrl by remember { mutableStateOf("https://drive.google.com/drive/folders/1_xYZ_sample_folder_id") }
    var inputDriveUrl by remember { mutableStateOf("") }
    var parsedFileId by remember { mutableStateOf("") }
    var cleanDirectUrl by remember { mutableStateOf("") }
    var saveStatusMsg by remember { mutableStateOf("") }

    val verticalScrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(verticalScrollState)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section header
        Text(
            text = "إعدادات الربط والاتصال السحابي (الإنتاج الفعلي)",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = DarkNavy
        )

        // CARD 0: LIVE REPLICATION / DIRECT WIRELESS SYNC
        Card(
            modifier = Modifier.fillMaxWidth().testTag("live_sync_card"),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.5.dp, SuccessTeal.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        tint = SuccessTeal,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "المزامنة والربط اللاسلكي السريع (بين الجوالات) 📱🔗",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = DarkNavy
                    )
                }

                Divider(color = SuccessTeal.copy(alpha = 0.2f))

                Text(
                    text = "بما أنك قمت بتنزيل التطبيق على جوالين مختلفين، يمكنك مزامنة ونقل جميع البيانات والمجموعات وملفات الأرشيف التي قمت بتعديلها بين الجوالات فوراً وبشكل مجاني بالكامل بلمسة واحدة!",
                    fontSize = 11.sp,
                    color = Color.DarkGray,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = syncCode,
                    onValueChange = { viewModel.updateSyncCode(it) },
                    label = { Text("رمز المزامنة والربط المشترك (مثال: arcmate_sync)", fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Right) },
                    placeholder = { Text("أدخل رمزاً أو كوداً سرياً مشتركاً") },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SuccessTeal,
                        unfocusedBorderColor = Color.Gray
                    )
                )

                if (syncLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SuccessTeal, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جاري الاتصال بالسحابة ونقل البيانات وتحديث القواعد...", fontSize = 11.sp, color = DarkNavy, fontWeight = FontWeight.Bold)
                    }
                }

                syncMessage?.let { msg ->
                    Text(
                        text = "🟢 $msg",
                        color = Color(0xFF2E7D32),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFE8F5E9), RoundedCornerShape(4.dp))
                            .padding(6.dp)
                    )
                }

                syncError?.let { err ->
                    Text(
                        text = "🔴 $err",
                        color = AlertRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFFEBEE), RoundedCornerShape(4.dp))
                            .padding(6.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.downloadFromCloud() },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentOrange),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                        enabled = !syncLoading
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("جلب وتحديث ⇩", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = White)
                        }
                    }

                    Button(
                        onClick = { viewModel.uploadToCloud() },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessTeal),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                        enabled = !syncLoading
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp), tint = White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("رفع وتحديث ⇧", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = White)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFFF9C4), RoundedCornerShape(6.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = "💡 كيفية الاستعمال السريعة:\n1. من جوال الأدمن (المشرف): قم بإجراء كل التعديلات (إضافة لجان، أرشفة، مستندات، أو مجموعات)، ثم أدخل رمزاً (مثال: arcmate26) واضغط على [رفع وتحديث ⇧].\n2. من جوال الموظفين (المستخدم): اكتب نفس الرمز (arcmate26) واضغط على [جلب وتحديث ⇩]، وسيقوم على الفور بتحميل التحديثات ومزامنتها بنجاح!",
                        fontSize = 10.sp,
                        color = Color(0xFF5D4037),
                        lineHeight = 14.sp,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // CARD 1: GOOGLE DRIVE PROTOCOL
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AddToDrive,
                        contentDescription = null,
                        tint = ActiveBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ملفات وصور Google Drive السحابية",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = DarkNavy
                    )
                }

                Divider(color = Color.LightGray.copy(alpha = 0.5f))

                Text(
                    text = "مفهوم التحكم الفردي: بما أنك تريد أن تكون أنت فقط المتحكم بالملفات والصور وليس الموظفين (فريق العمل الـ 100 شخص)، فإن الطريقة المثالية هي:",
                    fontSize = 11.sp,
                    color = Color.DarkGray,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                // Bullet points
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text("• ", fontWeight = FontWeight.Bold, color = ActiveBlue)
                        Text(
                            text = "تقوم أنت كـ Admin برفع جميع صور وفيديوهات ومستندات الأرشيف على حساب Google Drive الخاص بك.",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Text("• ", fontWeight = FontWeight.Bold, color = ActiveBlue)
                        Text(
                            text = "تغيير إعدادات مشاركة المجلد في Google Drive لتصبح 'أي شخص لديه الرابط يمكنه العرض' (Anyone with Link can View)، وبذلك يستطيع الـ 100 موظف رؤية الملفات في التطبيق فوراً وبدون الحاجة لطلب إذن أو تسجيل دخول لحسابك الشخصي.",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Text("• ", fontWeight = FontWeight.Bold, color = ActiveBlue)
                        Text(
                            text = "تسمح هذه الطريقة للموظفين بمشاهدة وتحميل وتكبير المستندات مباشرة عبر محرك جوجل درايف المدمج بأقصى سرعة ممكنة وبدون استهلاك مساحة سيرفراتك.",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Field to save global shared folder URL
                OutlinedTextField(
                    value = driveFolderUrl,
                    onValueChange = { driveFolderUrl = it },
                    label = { Text("مجلد Google Drive الرئيسي المشترك", fontSize = 11.sp) },
                    placeholder = { Text("أدخل رابط المجلد المشترك هنا") },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Button(
                    onClick = {
                        saveStatusMsg = "تم حفظ رابط مجلد جوجل درايف المركزي بنجاح!"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ActiveBlue),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("حفظ رابط المجلد", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = White)
                }

                if (saveStatusMsg.isNotBlank()) {
                    Text(
                        text = saveStatusMsg,
                        color = SuccessTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
            }
        }

        // TOOL: GOOGLE DRIVE LINK PARSER / CONVERTER
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF4F7FB)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ActiveBlue.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Transform,
                        contentDescription = null,
                        tint = SuccessTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "مُستخرِج ومُطوِّر روابط Google Drive",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = DarkNavy
                    )
                }

                Text(
                    text = "عند إضافة مستند جديد، يمكنك وضع رابط مشاركة الملف العادي مباشرة في حقل الصور في لوحة التحكم، وسيقوم التطبيق فورياً وبشكل تلقائي بتحويله وتوجيه المستخدم لفتحه سحابياً بلمسة واحدة.",
                    fontSize = 11.sp,
                    color = Color.DarkGray,
                    lineHeight = 15.sp
                )

                OutlinedTextField(
                    value = inputDriveUrl,
                    onValueChange = {
                        inputDriveUrl = it
                        // Parse File ID logic dynamically
                        val regex = "file/d/([^/]+)".toRegex()
                        val matchResult = regex.find(it)
                        parsedFileId = matchResult?.groupValues?.get(1) ?: ""
                        if (parsedFileId.isNotBlank()) {
                            cleanDirectUrl = "https://lh3.googleusercontent.com/d/$parsedFileId"
                        } else {
                            cleanDirectUrl = ""
                        }
                    },
                    label = { Text("أدخل رابط لمشاركت ملف من درايف للتجربة (لوحة الفحص)", fontSize = 10.sp) },
                    placeholder = { Text("مثال: https://drive.google.com/file/d/YOUR_ID/view") },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                if (parsedFileId.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(White, RoundedCornerShape(8.dp))
                            .border(1.dp, Color.LightGray.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "تم التعرف على معرّف الملف: $parsedFileId",
                            color = SuccessTeal,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "رابط المعاينة المباشر للصور السريعة:\n$cleanDirectUrl",
                            fontSize = 10.sp,
                            color = Color.DarkGray,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }

        // CARD 2: FREE FIREBASE SETUP GUIDE
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CloudQueue,
                        contentDescription = null,
                        tint = AccentOrange,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ربط وتفعيل قاعدة بيانات Firebase (المجانية بالكامل)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = DarkNavy
                    )
                }

                Divider(color = Color.LightGray.copy(alpha = 0.5f))

                // App Package/Application ID Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFFF7EE), RoundedCornerShape(8.dp))
                        .border(1.dp, AccentOrange.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "مُعرف التطبيق الفريد اللازم للتسجيل في Firebase:",
                        fontSize = 10.sp,
                        color = Color.DarkGray,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "com.aistudio.arcmate.dfkyzm",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkNavy,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "(انسخ هذا المعرف عند إنشاء تطبيق Android بداخل Firebase Console)",
                        fontSize = 9.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Text(
                    text = "خطوات الربط بدون أي تكاليف (باقة Spark Plan المجانية):",
                    fontSize = 11.sp,
                    color = Color.DarkGray,
                    fontWeight = FontWeight.Bold
                )

                // Detailed Steps List
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(AccentOrange, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("1", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("افتح وحدة تحكم Firebase", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DarkNavy)
                            Text("ادخل على console.firebase.google.com وأنشئ مشروعاً جديداً مجانياً.", fontSize = 10.sp, color = Color.Gray)
                        }
                    }

                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(AccentOrange, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("2", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("أضف تطبيق Android", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DarkNavy)
                            Text("اختر إضافة تطبيق أندرويد واستخدم المعرف الفريد com.aistudio.arcmate.dfkyzm الموضح بالأعلى.", fontSize = 10.sp, color = Color.Gray)
                        }
                    }

                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(AccentOrange, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("3", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("قم بتحميل ملفات الإعداد للمشروع", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DarkNavy)
                            Text("قم بتحميل ملف google-services.json وضعه بداخل مجلد /app/ في المشروع.", fontSize = 10.sp, color = Color.Gray)
                        }
                    }

                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(AccentOrange, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("4", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("تحديد قواعد الحماية السحابية (Security Rules)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DarkNavy)
                            Text("اضبط قواعد Firebase Firestore بحيث تسمح لجميع فريقك (100 شخص) بالقراءة، بينما تقتصر الكتابة والتعديل والتسجيل عليك كمسؤول (ADMIN) فقط لضمان سلامة وأمان المستندات.", fontSize = 10.sp, color = Color.Gray)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF1F2F4),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "تنبيه هام ومريح:",
                            color = ActiveBlue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "باقة Firebase المجانية تغطي حتى 50,000 عملية قراءة يومياً. هذا يعني أنه لو قام فريقك الـ 100 بالاستعلام عن 500 مستند يومياً فلن تدفع قرشاً واحداً. كما أن استخدام Google Drive للصور والفيديوهات يحميك من استهلاك سقف تخزين Firebase المجاني للأبد!",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = Color.DarkGray
                        )
                    }
                }
            }
        }
    }
}
