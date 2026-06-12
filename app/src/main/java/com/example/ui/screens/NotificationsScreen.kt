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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.TeamNotification
import com.example.ui.DocumentViewModel
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(viewModel: DocumentViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    val notifications by viewModel.allNotifications.collectAsState()
    
    var showAddDialog by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var contentInput by remember { mutableStateOf("") }
    var isCriticalInput by remember { mutableStateOf(false) }
    
    val isAdmin = currentUser?.role == "ADMIN"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "مركز الإشعارات وتنبيهات الفريق",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold, color = White, fontSize = 16.sp
                        )
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier.testTag("notif_back_button")
                    ) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "رجوع", tint = White)
                    }
                },
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_notification_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Campaign, contentDescription = "إرسال إشعار جديد", tint = White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkNavy)
            )
        },
        floatingActionButton = {
            if (isAdmin) {
                ExtendedFloatingActionButton(
                    text = { Text("إرسال تحديث", fontWeight = FontWeight.Bold, color = White) },
                    icon = { Icon(Icons.Default.AddAlert, contentDescription = null, tint = White) },
                    onClick = { showAddDialog = true },
                    containerColor = ActiveBlue,
                    modifier = Modifier.testTag("fab_add_notification")
                )
            }
        },
        containerColor = CleanGreyBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Informational Overview Banner Card
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkNavy),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ActiveBlue.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CastConnected,
                            contentDescription = null,
                            tint = ActiveBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تواصل وتنزيل فوري متزامن",
                            fontWeight = FontWeight.Bold,
                            color = White,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "تصل هذه التنبيهات للأجهزة مباشرة وتعمل خارج حدود التطبيق عبر إشعارات النظام فور النشر لمد تعاميز الفريق بآخر التفاصيل المستجدة.",
                            color = LightGrey.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            // Notifications List or Illustration Empty state
            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsNone,
                            contentDescription = null,
                            tint = Color.Gray.copy(alpha = 0.5f),
                            modifier = Modifier.size(80.dp)
                        )
                        Text(
                            text = "لا توجد إشعارات أو تحديثات حالياً",
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "لو قام الأدمن بكتابة أو تحديث أي إعلان جديد سيتم تعميمه فوراً على جميع الأجهزة للفريق كله بكل تأمين وسلاسة.",
                            color = Color.Gray.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(notifications) { item ->
                        NotificationItemRow(
                            notification = item,
                            isAdmin = isAdmin,
                            onDelete = { viewModel.removeNotification(item.id) }
                        )
                    }
                }
            }
        }
    }

    // Interactive Admin Dialog to Add/Publish Notifications
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Campaign, contentDescription = null, tint = ActiveBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "نشر تحديث جديد لجميع التيم",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("العنوان الرئيسي للإشعار", fontSize = 12.sp) },
                        placeholder = { Text("مثال: توجيهات المسح لنموذج ٢٥١", fontSize = 11.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notif_title_input"),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = contentInput,
                        onValueChange = { contentInput = it },
                        label = { Text("تفاصيل ومحتوى الرسالة بالكامل", fontSize = 12.sp) },
                        placeholder = { Text("توضيح الشروط والتعليمات لتسهيل العمل بالفرع...", fontSize = 11.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .testTag("notif_content_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isCriticalInput = !isCriticalInput }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = isCriticalInput,
                            onCheckedChange = { isCriticalInput = it },
                            modifier = Modifier.testTag("notif_critical_checkbox")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "تحديد كإشعار هام عاجل جداً (ثقيل)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isCriticalInput) AlertRed else Color.Unspecified
                            )
                            Text(
                                text = "سيظهر بلون تنبيهي بارز مع اهتزاز لتنبيه الجميع فوراً.",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (titleInput.isNotBlank() && contentInput.isNotBlank()) {
                            viewModel.publishNotification(
                                title = titleInput,
                                content = contentInput,
                                isCritical = isCriticalInput
                            )
                            // Reset inputs and close
                            titleInput = ""
                            contentInput = ""
                            isCriticalInput = false
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ActiveBlue),
                    modifier = Modifier.testTag("publish_notif_confirm")
                ) {
                    Text("نشر وتعميم الآن", color = White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("إلغاء", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
fun NotificationItemRow(
    notification: TeamNotification,
    isAdmin: Boolean,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("yyyy/MM/dd - hh:mm a", Locale("ar")) }
    val formattedDate = remember(notification.timestamp) { dateFormat.format(Date(notification.timestamp)) }
    
    val bgCol = if (notification.isCritical) AlertRed.copy(alpha = 0.05f) else White
    val borderCol = if (notification.isCritical) AlertRed.copy(alpha = 0.4f) else Color.LightGray.copy(alpha = 0.5f)
    
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgCol),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderCol, RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Circular status icon indicator
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (notification.isCritical) AlertRed.copy(alpha = 0.15f)
                            else ActiveBlue.copy(alpha = 0.12f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (notification.isCritical) Icons.Default.WarningAmber else Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = if (notification.isCritical) AlertRed else ActiveBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = notification.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (notification.isCritical) AlertRed else DarkNavy
                    )
                    Text(
                        text = "بواسطة الأستاذ: ${notification.senderFullName} (${notification.senderUsername})",
                        fontSize = 10.sp,
                        color = Color.Gray
                    )
                }
                
                if (isAdmin) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "حذف الإشعار",
                            tint = Color.Gray.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            
            Text(
                text = notification.content,
                fontSize = 12.sp,
                color = DarkNavy,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            
            Divider(color = Color.LightGray.copy(alpha = 0.3f), thickness = 1.dp)
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedDate,
                    fontSize = 9.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Bold
                )
                
                if (notification.isCritical) {
                    Box(
                        modifier = Modifier
                            .background(AlertRed.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                            .padding(vertical = 2.dp, horizontal = 6.dp)
                    ) {
                        Text(
                            text = "هام ومستعجل",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = AlertRed
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .background(Color.Gray.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                            .padding(vertical = 2.dp, horizontal = 6.dp)
                    ) {
                        Text(
                            text = "تحديث عادي",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    }
}
