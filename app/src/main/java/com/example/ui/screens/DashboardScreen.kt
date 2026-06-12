package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.DocGroup
import com.example.data.database.SecureUser
import com.example.ui.DocumentViewModel
import com.example.ui.Screen
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: DocumentViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    val groups by viewModel.allGroups.collectAsState()
    val allDocs by viewModel.allDocuments.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    // Filtered documents by global search query
    val documentsFiltered = remember(allDocs, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else allDocs.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                    it.description.contains(searchQuery, ignoreCase = true) ||
                    it.documentData.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "نظام ArcMate Capture والأرشفة",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = White,
                                fontSize = 16.sp
                            )
                        )
                        Text(
                            text = "بوابة المستندات والوثائق الرسمية للمؤسسة",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = LightGrey.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                        )
                    }
                },
                actions = {
                    val notifs by viewModel.allNotifications.collectAsState()
                    IconButton(
                        onClick = { viewModel.navigateTo(Screen.Notifications) },
                        modifier = Modifier.testTag("notifications_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "الإشعارات والتحديثات",
                                tint = White
                            )
                            if (notifs.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(10.dp)
                                        .background(AccentOrange, RoundedCornerShape(5.dp))
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { viewModel.logout() },
                        modifier = Modifier.testTag("logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Logout,
                            contentDescription = "تسجيل الخروج",
                            tint = White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkNavy)
            )
        },
        containerColor = CleanGreyBg
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            // User Greeting Header Page Card
            item {
                UserGreetingCard(user = currentUser, viewModel = viewModel)
            }

            // PDF Guide Icon/Button Labeled "دليل تشغيل نظام ArcMate Capture"
            item {
                GuidePortalButton(viewModel = viewModel)
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    placeholder = { Text("بحث ذكي سريع في كافة الملفات والمستندات...", fontSize = 13.sp) },
                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "مسح")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = White,
                        unfocusedContainerColor = White,
                        focusedIndicatorColor = ActiveBlue,
                        unfocusedIndicatorColor = LightGrey
                    ),
                    singleLine = true
                )
            }

            // Global search result list
            if (searchQuery.isNotBlank()) {
                item {
                    Text(
                        text = "نتائج البحث (${documentsFiltered.size}):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = DarkNavy,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (documentsFiltered.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "لم نجد أي مستند يطابق عبارة البحث.",
                                    color = Color.Gray,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(documentsFiltered) { doc ->
                        val group = groups.firstOrNull { it.id == doc.groupId }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.navigateTo(Screen.DocumentDetails(doc.id)) },
                            colors = CardDefaults.cardColors(containerColor = White),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ActiveBlue.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = ActiveBlue
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = DarkNavy
                                    )
                                    Text(
                                        text = "المجموعة: ${group?.name ?: "بحث عام"}",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = Color.Gray
                                )
                            }
                        }
                    }
                }
            } else {
                // Section Title: Document Groups
                item {
                    Text(
                        text = "مجموعات العمل وتصنيف الأرشفة:",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = DarkNavy,
                            fontSize = 15.sp
                        ),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Document classification folders (7 Groups)
                items(groups) { g ->
                    val docsInGroup = allDocs.filter { it.groupId == g.id }
                    GroupFolderItem(
                        group = g,
                        documentCount = docsInGroup.size,
                        onClick = { viewModel.navigateTo(Screen.GroupDocuments(g.id)) }
                    )
                }
            }
        }
    }
}

@Composable
fun UserGreetingCard(user: SecureUser?, viewModel: DocumentViewModel) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkNavy),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // User Initial Circle
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ActiveBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = (user?.fullName?.take(1) ?: "ع"),
                        color = White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "أهلاً بك، ${user?.fullName ?: "المستخدم المجهول"}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = White
                    )
                    Text(
                        text = "الرقم الوظيفي: ${user?.accountNumber ?: "EMP-----"} | بريد المعاينة: ${user?.email ?: ""}",
                        fontSize = 11.sp,
                        color = LightGrey.copy(alpha = 0.7f)
                    )
                }
            }

            Divider(color = White.copy(alpha = 0.1f), thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (user?.role == "ADMIN") {
                    Button(
                        onClick = { viewModel.navigateTo(Screen.AdminPanel) },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessTeal),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_panel_button")
                    ) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = null, tint = White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إدارة النظام", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { viewModel.navigateTo(Screen.AccessLogs) },
                        colors = ButtonDefaults.buttonColors(containerColor = MutedPurple),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("access_logs_button")
                    ) {
                        Icon(imageVector = Icons.Default.History, contentDescription = null, tint = White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("سجل الأمان", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Surface(
                        color = ActiveBlue.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "🛡️ وضع العرض المؤمن مفعل بالكامل. أي محاولة تصوير شاشة تظهر بمعلوماتك كمستخدم.",
                            color = ActiveBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp),
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GuidePortalButton(viewModel: DocumentViewModel) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.navigateTo(Screen.SystemGuideView) }
            .testTag("guide_manual_portal_button"),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0-0x1000000 or 0xFFECEF).copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Book,
                    contentDescription = null,
                    tint = MutedPurple,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "دليل تشغيل نظام ArcMate Capture",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = DarkNavy
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = MutedPurple.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "PDF مفصل",
                            color = MutedPurple,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "دليل الاستخدام والتشغيل الكامل للجهاز والماسح الضوئي الذكي (٢٠ ورقة)",
                    color = Color.Gray,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color.Gray
            )
        }
    }
}

@Composable
fun GroupFolderItem(
    group: DocGroup,
    documentCount: Int,
    onClick: () -> Unit
) {
    val isNoScanGroup = group.id == 6
    val borderModifier = if (isNoScanGroup) {
        Modifier.border(1.5.dp, AlertRed, RoundedCornerShape(14.dp))
    } else {
        Modifier
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .then(borderModifier),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val icon = when (group.iconName) {
                    "badge" -> Icons.Default.Badge
                    "commute" -> Icons.Default.Commute
                    "payments" -> Icons.Default.Payments
                    "gavel" -> Icons.Default.Gavel
                    "local_shipping" -> Icons.Default.LocalShipping
                    "warning_amber" -> Icons.Default.WarningAmber
                    "info" -> Icons.Default.Info
                    else -> Icons.Default.Folder
                }

                val iconBg = if (isNoScanGroup) AlertRed.copy(alpha = 0.1f) else when (group.id) {
                    1 -> ActiveBlue.copy(alpha = 0.1f)
                    2 -> AccentOrange.copy(alpha = 0.1f)
                    3 -> SuccessTeal.copy(alpha = 0.1f)
                    4 -> MutedPurple.copy(alpha = 0.1f)
                    5 -> Color.Cyan.copy(alpha = 0.1f)
                    else -> LightGrey
                }

                val iconTint = if (isNoScanGroup) AlertRed else when (group.id) {
                    1 -> ActiveBlue
                    2 -> AccentOrange
                    3 -> SuccessTeal
                    4 -> MutedPurple
                    5 -> ActiveBlue
                    else -> DarkNavy
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isNoScanGroup) AlertRed else DarkNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = group.description,
                        fontSize = 11.sp,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Document Count Pill badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LightGrey.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "$documentCount مستند",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkNavy,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (isNoScanGroup) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AlertRed.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = AlertRed, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تنبيه غاية في الأهمية: الوثائق داخل هذه المجموعة لا تسحب ضوئياً نهائياً!",
                        color = AlertRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
