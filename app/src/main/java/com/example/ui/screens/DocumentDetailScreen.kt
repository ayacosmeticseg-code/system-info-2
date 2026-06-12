package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.SecureDocument
import com.example.data.database.DocumentFieldRow
import com.example.ui.DocumentViewModel
import com.example.ui.components.SecurityWatermark
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(viewModel: DocumentViewModel, docId: Int) {
    val documents by viewModel.allDocuments.collectAsState()
    val doc = remember(documents, docId) { documents.firstOrNull { it.id == docId } }
    val currentUser by viewModel.currentUser.collectAsState()

    var showSensitiveData by remember { mutableStateOf(false) }
    var current_page_index by remember { mutableStateOf(0) }
    var showAddPageDialog by remember { mutableStateOf(false) }

    // Log the access to this document exactly once when the user opens it
    LaunchedEffect(doc) {
        if (doc != null) {
            viewModel.logDocumentAccess(doc)
        }
    }

    if (doc == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("خطأ في التحميل", color = White) },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.navigateBack() }) {
                            Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "رجوع", tint = White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkNavy)
                )
            }
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(it), contentAlignment = Alignment.Center) {
                Text("المستند المطلق غير موجود بنظام الحفظ.", color = AlertRed, fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    // Split pages from comma-separated string
    val pagesList = remember(doc.imagesJson) {
        doc.imagesJson.split(",").filter { it.isNotBlank() }
    }

    // Reset page index if pages list reduces
    LaunchedEffect(pagesList.size) {
        if (current_page_index >= pagesList.size && pagesList.isNotEmpty()) {
            current_page_index = pagesList.size - 1
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold, color = White, fontSize = 15.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier.testTag("doc_detail_back_button")
                    ) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "رجوع", tint = White)
                    }
                },
                actions = {
                    val statusColor = when (doc.status) {
                        "TOP_SECRET" -> AlertRed
                        "CONFIDENTIAL" -> AccentOrange
                        else -> SuccessTeal
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusColor.copy(alpha = 0.2f),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = getStatusText(doc.status),
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkNavy)
            )
        },
        containerColor = CleanGreyBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Document details scrollable container
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                // 1. CAROUSEL / SLIDE-BY-SLIDE VIEW FOR IMAGES / SCANNED PAPERS
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(380.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (pagesList.isEmpty()) {
                            // Empty Scanned Pages State
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = Color.Gray,
                                    modifier = Modifier.size(54.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "لا توجد أوراق مصورة مرفقة",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = DarkNavy
                                )
                                Text(
                                    text = "يمكنك النقر على الزر بالأسفل للبدء برفع 5 إلى 10 صور لهذا المستند.",
                                    color = Color.Gray,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            // Active scanned file page preview canvas
                            val pageId = pagesList[current_page_index]
                            val isUrl = pageId.startsWith("http://") || pageId.startsWith("https://") || pageId.contains("drive.google.com")
                            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

                            if (isUrl) {
                                // Beautiful Google Drive Integration View
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp)
                                        .border(1.dp, ActiveBlue.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF0F4F9))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Header
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Cloud,
                                                    contentDescription = null,
                                                    tint = ActiveBlue,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "مرتبط بـ Google Drive",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ActiveBlue
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = SuccessTeal.copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = "سحابي نشط",
                                                    color = SuccessTeal,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        // Central Content & Drive Icon
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        ) {
                                            // Simulated iconic display of Google Drive
                                            Box(
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .background(Color.White, RoundedCornerShape(20.dp))
                                                    .border(1.dp, Color.LightGray.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AddToDrive,
                                                    contentDescription = "Google Drive",
                                                    tint = ActiveBlue,
                                                    modifier = Modifier.size(38.dp)
                                                )
                                            }

                                            Text(
                                                text = "مستند Google Drive خارجي",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = DarkNavy
                                            )

                                            Text(
                                                text = "رابط الملف الموثق:\n$pageId",
                                                fontSize = 10.sp,
                                                color = Color.Gray,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 14.sp,
                                                modifier = Modifier
                                                    .background(Color.White, RoundedCornerShape(6.dp))
                                                    .border(1.dp, Color.LightGray.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                                    .padding(6.dp)
                                            )
                                        }

                                        // Actions & Security advice
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Button(
                                                onClick = {
                                                    try {
                                                        uriHandler.openUri(pageId.trim())
                                                    } catch (e: Exception) {
                                                        // Fallback standard URL opener
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = SuccessTeal),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.OpenInNew,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = White
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "عرض وتصفح المستند سحابياً ↗",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = White
                                                )
                                            }

                                            Text(
                                                text = "ملاحظة: تأكد من تفعيل صلاحية 'أي شخص لديه الرابط يمكنه العرض' في جوجل درايف حتى يتمكن جميع الموظفين الـ 100 من الاطلاع على الصور والملفات فوراً بدون مشاكل.",
                                                fontSize = 8.sp,
                                                lineHeight = 11.sp,
                                                color = Color.DarkGray,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Draw a highly realistic paper scan look with official stamps that adapts dynamically
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp)
                                        .border(1.dp, Color.LightGray.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0-0x1000000 or 0xFAFAF9))
                                ) {
                                    // Background formal paper graphics
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val w = size.width
                                        val h = size.height

                                        // Draw thin ledger margins
                                        drawLine(
                                            color = Color.Red.copy(alpha = 0.15f),
                                            start = Offset(40.dp.toPx(), 0f),
                                            end = Offset(40.dp.toPx(), h),
                                            strokeWidth = 1.dp.toPx()
                                        )

                                        // Draw background lines representing Arabic typed paragraphs
                                        var y = 30.dp.toPx()
                                        val stepY = maxOf(18.dp.toPx(), 10f)
                                        while (y < h - 40.dp.toPx()) {
                                            drawLine(
                                                color = Color.Blue.copy(alpha = 0.04f),
                                                start = Offset(48.dp.toPx(), y),
                                                end = Offset(w - 20.dp.toPx(), y),
                                                strokeWidth = 1.dp.toPx()
                                            )
                                            y += stepY
                                        }
                                    }

                                    // Interactive Arabic Paper contents description overlay depending on title / ID
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Top Header of formal document
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "منظومة أرك ميت للتشغيل\nالأرشيف الرقمي للمركبات",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkNavyLight,
                                                lineHeight = 12.sp,
                                                fontFamily = FontFamily.Monospace
                                            )

                                            // Sealed Official Badge Sticker
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = AccentOrange.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    text = "مراجعة الجودة",
                                                    color = AccentOrange,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(20.dp))

                                        // Centered content description
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "الصفحة ${current_page_index + 1} - معاينة مصورة",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = DarkNavy
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "معرف الورقة الرقمية: [ $pageId ]\nالمستند الحاضن: ${doc.title}\nدرجة السرية: ${getStatusText(doc.status)}",
                                                fontSize = 11.sp,
                                                color = Color.Gray,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 16.sp
                                            )
                                        }

                                        Spacer(modifier = Modifier.weight(1f))

                                        // Stylized Official stamp design
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            // Pager Navigation inside the paper
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                IconButton(
                                                    onClick = { if (current_page_index > 0) current_page_index-- },
                                                    enabled = current_page_index > 0,
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "السابق", tint = if (current_page_index > 0) ActiveBlue else Color.Gray)
                                                }
                                                Text(
                                                    text = "${current_page_index + 1} / ${pagesList.size}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = DarkNavy
                                                )
                                                IconButton(
                                                    onClick = { if (current_page_index < pagesList.size - 1) current_page_index++ },
                                                    enabled = current_page_index < pagesList.size - 1,
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(imageVector = Icons.Default.ChevronLeft, contentDescription = "التالي", tint = if (current_page_index < pagesList.size - 1) ActiveBlue else Color.Gray)
                                                }
                                            }

                                            // Circle Red/Blue official stamp vector
                                            Box(
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .border(2.dp, ActiveBlue.copy(alpha = 0.7f), RoundedCornerShape(27.dp))
                                                    .padding(3.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "مؤرشف\nمقبول",
                                                    color = ActiveBlue.copy(alpha = 0.7f),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 8.sp,
                                                    textAlign = TextAlign.Center,
                                                    lineHeight = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Page indicator tray of clickable miniature thumbnails
                if (pagesList.isNotEmpty()) {
                    val allDocFields = remember(doc.fieldsJson) {
                        viewModel.getDocumentFieldRows(doc)
                    }

                    Text(
                        text = "فهرس الأوراق المصورة للتفحص (${pagesList.size} ورقات):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = DarkNavy,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pagesList.size) { idx ->
                            val isSelected = idx == current_page_index
                            val borderCol = if (isSelected) ActiveBlue else Color.LightGray.copy(alpha = 0.5f)
                            val bgCol = if (isSelected) ActiveBlue.copy(alpha = 0.08f) else White
                            val textCol = if (isSelected) ActiveBlue else DarkNavy
                            val pageId = pagesList[idx]

                            val linkedCount = remember(allDocFields, pageId) {
                                allDocFields.count { row ->
                                    row.associatedImages == "all" ||
                                    row.associatedImages.isBlank() ||
                                    row.associatedImages.split(",").map { it.trim() }.contains(pageId)
                                }
                            }

                            Box(
                                modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(height = 54.dp, width = 46.dp)
                                        .background(bgCol, RoundedCornerShape(8.dp))
                                        .border(2.dp, borderCol, RoundedCornerShape(8.dp))
                                        .clickable { current_page_index = idx }
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Default.Description,
                                            contentDescription = null,
                                            tint = if (isSelected) ActiveBlue else Color.Gray,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "ص ${idx + 1}",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textCol
                                        )
                                    }
                                }

                                if (linkedCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .offset(x = (-3).dp, y = (-3).dp)
                                            .size(15.dp)
                                            .background(AccentOrange, RoundedCornerShape(7.5.dp))
                                            .border(1.dp, White, RoundedCornerShape(7.5.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$linkedCount",
                                            color = White,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Check if document belongs to Group 6 (No Scan)
                val isNoScanGroup = doc.groupId == 6
                if (isNoScanGroup) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlertRed.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .border(1.5.dp, AlertRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = AlertRed,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "توجيه إرشادي: وثيقة سيادية للمجموعة السادسة",
                                fontWeight = FontWeight.Bold,
                                color = AlertRed,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "وفقاً للتعليمات والتدقيق الفني بالفرع، تعتبر هذه المجموعه مستندات محظورة المسح القياسي (No Scan). ومع ذلك، لتسهيل العمل وتطبيق المرونة، تم تفعيل إمكانية رفع وتعديل الصور يدوياً بعدد لا نهائي.",
                                color = Color.DarkGray,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Page management action layout (Add new, delete current, delete all) - ALWAYS SHOWN FOR ALL GROUPS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showAddPageDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ActiveBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("add_photo_button")
                    ) {
                        Icon(imageVector = Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة صفحة مصورة", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = White)
                    }

                    if (pagesList.isNotEmpty()) {
                        Button(
                            onClick = {
                                viewModel.removeImageFromDocument(doc, current_page_index)
                                if (current_page_index > 0) current_page_index--
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AlertRed.copy(alpha = 0.1f)),
                            border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(0.9f)
                        ) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = AlertRed, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حذف الحالية", color = AlertRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 2. DOCUMENT DESCRIPTION CARD
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = White)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "الوصف العام والتعريف للوثيقة:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = doc.description,
                            fontSize = 14.sp,
                            color = DarkNavy,
                            lineHeight = 22.sp,
                            textAlign = TextAlign.Start
                        )
                    }
                }

                // 3. CONFIDENTIAL DATA SECTION (Lock / Unlock mechanism)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (showSensitiveData) White else Color(0-0x1000000 or 0xFAF2F2).copy(alpha = 0.6f)
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (showSensitiveData) ActiveBlue.copy(alpha = 0.3f) else AlertRed.copy(alpha = 0.1f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (showSensitiveData) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (showSensitiveData) SuccessTeal else AlertRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "البيانات السرية المشفرة (المدخلات الفنية)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = DarkNavy
                                )
                            }

                            Button(
                                onClick = { showSensitiveData = !showSensitiveData },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (showSensitiveData) Color.Gray.copy(alpha = 0.1f) else AlertRed.copy(alpha = 0.1f)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (showSensitiveData) "إخفاء" else "فك التشفير",
                                    color = if (showSensitiveData) Color.DarkGray else AlertRed,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        AnimatedVisibility(visible = showSensitiveData) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                Divider(color = LightGrey.copy(alpha = 0.4f))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = doc.documentData,
                                    fontSize = 13.sp,
                                    color = DarkNavy,
                                    lineHeight = 20.sp,
                                    fontFamily = FontFamily.Monospace,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                        if (!showSensitiveData) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "حظر الأرشفة للعامة: من فضلك انقر فوق فك التشفير لمعاينة أرقام الشاسيهات، بطاقات كبار الشركاء ومعرفات السحب.",
                                color = Color.Gray,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                textAlign = TextAlign.Start
                            )
                        }
                    }
                }

                // 4. ADMINISTRATIVE SPECIAL NOTES (Visible to ADMIN ONLY)
                if (currentUser?.role == "ADMIN") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MutedPurple.copy(alpha = 0.08f)),
                        border = BorderStroke(1.dp, MutedPurple.copy(alpha = 0.2f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MutedPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ملاحظات سرية للإدارة والمراجعين فقط:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MutedPurple
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (doc.notes.isNotBlank()) doc.notes else "لا توجد ملاحظات أمان مكتوبة للمراجعين لهذا المستند.",
                                fontSize = 12.sp,
                                color = DarkNavy,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Start
                            )
                        }
                    }
                }

                // Document Fields Section (بيانات حقول المستندات)
                DocumentFieldsSection(
                    viewModel = viewModel,
                    doc = doc,
                    currentPageIndex = current_page_index,
                    pagesList = pagesList
                )

                // 5. SECURITY ATTRIBUTE AUDITS (MOCK TECHNICAL MATRIX TABLE)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 32.dp)
                ) {
                    Text(
                        text = "جدول التدقيق الجنائي والأمني للوثيقة:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = DarkNavy,
                        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp)
                    )

                    TableLayoutDetails(doc = doc)
                }
            }

            // FLOATING ACCESSIBILITY FLOATING WATERMARK COVERS ALL SCREEN COOPERATIVE PRESETS
            SecurityWatermark(
                userName = currentUser?.fullName ?: "معاينة",
                userEmail = currentUser?.email ?: "guest@arcmate.com",
                userAccountNumber = currentUser?.accountNumber ?: "EMP-----",
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // --- Dialog to simulate adding custom images / batch of images ---
        if (showAddPageDialog) {
            var isBatch by remember { mutableStateOf(false) }
            var singleImageName by remember { mutableStateOf("doc_scanned_sheet_${(10..99).random()}") }
            var batchImagesName by remember { mutableStateOf("scan_group_p1, scan_group_p2, scan_group_p3") }

            AlertDialog(
                onDismissRequest = { showAddPageDialog = false },
                title = { Text("إرفاق أوراق ومعاينات مصورة", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DarkNavy) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "اختر طريقة إرفاق الصور/الأوراق إلى هذا المستند للتفحص والأرشفة:",
                            color = Color.Gray,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Start
                        )

                        // Mode Selector (single vs batch)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { isBatch = false }
                            ) {
                                RadioButton(
                                    selected = !isBatch,
                                    onClick = { isBatch = false },
                                    colors = RadioButtonDefaults.colors(selectedColor = ActiveBlue)
                                )
                                Text("ورقة واحدة", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DarkNavy)
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { isBatch = true }
                            ) {
                                RadioButton(
                                    selected = isBatch,
                                    onClick = { isBatch = true },
                                    colors = RadioButtonDefaults.colors(selectedColor = ActiveBlue)
                                )
                                Text("مجموعة أوراق (دفعة)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DarkNavy)
                            }
                        }

                        if (!isBatch) {
                            OutlinedTextField(
                                value = singleImageName,
                                onValueChange = { singleImageName = it },
                                label = { Text("اسم الصورة / معرف الورقة") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            OutlinedTextField(
                                value = batchImagesName,
                                onValueChange = { batchImagesName = it },
                                label = { Text("أسماء الصور مفصولة بفاصلة (,)") },
                                placeholder = { Text("مثال: p1, p2, p3") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "يمكنك كتابة أسماء متعددة مفصولة بفاصلة ليقوم الماسح برفعها معاً كدفعة واحدة، مما يتيح لك ربطها ببيانات حقول مشتركة بسهولة.",
                                color = Color.Gray,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val finalImages = if (isBatch) batchImagesName else singleImageName
                            if (finalImages.isNotBlank()) {
                                // Split by comma and trim to add all of them
                                finalImages.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { img ->
                                    viewModel.addImageToDocument(doc, img)
                                }
                                showAddPageDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ActiveBlue)
                    ) {
                        Text(if (isBatch) "رفع الدفعة" else "إرسال السحب", color = White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddPageDialog = false }) {
                        Text("إلغاء", color = Color.Gray)
                    }
                }
            )
        }
    }
}

@Composable
fun TableLayoutDetails(doc: SecureDocument) {
    val dateStr = remember { SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault()).format(Date()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LightGrey, RoundedCornerShape(10.dp))
            .background(White, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
    ) {
        // Table Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LightGrey.copy(alpha = 0.3f))
                .padding(8.dp)
        ) {
            Text("مؤشر الفحص", modifier = Modifier.weight(1.2f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DarkNavy)
            Text("قيمة المرجعية", modifier = Modifier.weight(1.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DarkNavy)
            Text("الوضع", modifier = Modifier.weight(0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DarkNavy, textAlign = TextAlign.End)
        }

        Divider(color = LightGrey)

        // Row 1
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Text("تثقيب الأمان", modifier = Modifier.weight(1.2f), fontSize = 10.sp, color = Color.DarkGray)
            Text("ساري المفعول للفروع", modifier = Modifier.weight(1.8f), fontSize = 10.sp, color = Color.Gray)
            Text("مكتمل", modifier = Modifier.weight(0.8f), fontSize = 10.sp, color = SuccessTeal, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        }

        Divider(color = LightGrey.copy(alpha = 0.5f))

        // Row 2
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Text("مستوى الأرشفة", modifier = Modifier.weight(1.2f), fontSize = 10.sp, color = Color.DarkGray)
            Text(
                text = if (doc.status == "TOP_SECRET") "الفئة السيادية أ" else "شعبة المراجعة ب",
                modifier = Modifier.weight(1.8f),
                fontSize = 10.sp,
                color = Color.Gray
            )
            Text("سليم", modifier = Modifier.weight(0.8f), fontSize = 10.sp, color = SuccessTeal, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        }

        Divider(color = LightGrey.copy(alpha = 0.5f))

        // Row 3
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Text("آخر تدقيق فني", modifier = Modifier.weight(1.2f), fontSize = 10.sp, color = Color.DarkGray)
            Text(text = "تم التوثيق $dateStr", modifier = Modifier.weight(1.8f), fontSize = 10.sp, color = Color.Gray)
            Text("معتمد", modifier = Modifier.weight(0.8f), fontSize = 10.sp, color = ActiveBlue, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        }
    }
}

// Translations helper for status code
fun getStatusText(status: String): String {
    return when (status) {
        "TOP_SECRET" -> "سري للغاية"
        "CONFIDENTIAL" -> "سري"
        else -> "نشط عام"
    }
}

@Composable
fun CustomFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) ActiveBlue else Color(0xFFF0F4F8))
            .clickable(onClick = onClick)
            .border(
                1.dp,
                if (selected) ActiveBlue else Color(0xFFCBD6E2),
                RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) White else Color(0xFF5A738E)
        )
    }
}

@Composable
fun DocumentFieldsSection(
    viewModel: DocumentViewModel,
    doc: SecureDocument,
    currentPageIndex: Int = 0,
    pagesList: List<String> = emptyList()
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val isAdmin = currentUser?.role?.uppercase() == "ADMIN"

    val fieldRows = remember(doc.fieldsJson) {
        viewModel.getDocumentFieldRows(doc)
    }

    var isAddingOrEditing by remember { mutableStateOf(false) }
    var editingRowId by remember { mutableStateOf("") }

    // Form states
    var year by remember { mutableStateOf("2026") }
    var docType by remember { mutableStateOf(doc.title) }
    var sequence by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var banAuthorities by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("مصر") }
    var ownerType by remember { mutableStateOf("Person") }
    var nationalId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var applyToAll by remember { mutableStateOf(true) }
    val chosenImages = remember { mutableStateListOf<String>() }

    var filterMode by remember { mutableStateOf("all") } // "all", "current", or specific image ID

    var expandedDocType by remember { mutableStateOf(false) }

    // Predefined types list matching user groups / typical system documents
    val docTypeOptions = listOf(
        "صورة بطاقة الرقم القومي",
        "جواز سفر / بطاقة إقامة",
        "شهادة ميلاد للقصر",
        "سجل تجاري",
        "استعلام أمني للمالك",
        "توكيلات بأنواعها",
        "إعلان وراثة / شهادة وفاة",
        "خطابات تفويض",
        "رخصة مركبة",
        "شهادات بيانات مركبة",
        "استطلاع أمني للمركبة",
        "نموذج فحص فني",
        "صلاحية طفاية حريق",
        "فاتورة بيع للمركبة",
        "عقد بيع مسجل",
        "براءة ذمة مخالفات",
        "إيصال سداد رسوم",
        "قرارات نيابية / قضائية",
        "محاضر قانونية متنوعة",
        "إفراج جمركي للمركبة",
        "خطاب حظر ملكية",
        "بوليصة شحن أو فاتورة استيراد",
        "نموذج ٢٥١",
        "استمارة بيانات مركبة",
        "بيان مركبة",
        "نموذج البيئة"
    )

    // Helper to clear form
    fun resetForm() {
        year = "2026"
        docType = doc.title
        sequence = ""
        date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        banAuthorities = ""
        country = "مصر"
        ownerType = "Person"
        nationalId = ""
        name = ""
        applyToAll = true
        chosenImages.clear()
    }

    // Reset adding/editing if admin privileges are not present
    LaunchedEffect(isAdmin) {
        if (!isAdmin) {
            isAddingOrEditing = false
        }
    }

    // Filter computation
    val currentPhotoId = if (pagesList.isNotEmpty() && currentPageIndex < pagesList.size) pagesList[currentPageIndex] else ""
    val filteredFieldRows = remember(fieldRows, filterMode, currentPhotoId) {
        when (filterMode) {
            "all" -> fieldRows
            "current" -> {
                fieldRows.filter { row ->
                    row.associatedImages == "all" || 
                    row.associatedImages.isBlank() || 
                    row.associatedImages.split(",").map { it.trim() }.contains(currentPhotoId)
                }
            }
            else -> {
                fieldRows.filter { row ->
                    row.associatedImages == "all" || 
                    row.associatedImages.isBlank() || 
                    row.associatedImages.split(",").map { it.trim() }.contains(filterMode)
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        border = BorderStroke(1.dp, LightGrey)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Title and Permission Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "بيانات حقول المستندات",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = DarkNavy
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                if (isAdmin) Color(0xFFE8F5E9) else Color(0xFFECEFF1),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isAdmin) "صلاحية إدارة الحقول" else "عرض فقط",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAdmin) Color(0xFF2E7D32) else Color(0xFF546E7A)
                        )
                    }
                }

                if (isAdmin && !isAddingOrEditing) {
                    Button(
                        onClick = {
                            editingRowId = ""
                            resetForm()
                            isAddingOrEditing = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ActiveBlue),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إضافة صف جديد", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isAdmin && isAddingOrEditing) {
                // Form UI matching the user's uploaded layout beautifully in RTL
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEBF3F9)),
                    border = BorderStroke(1.dp, Color(0xFFB0CDDF))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (editingRowId.isEmpty()) "إدخال حقل مستند جديد" else "تعديل صف حقل المستند",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF1D5D9B)
                        )

                        Divider(color = Color(0xFFCBD6E2))

                        // --- Row 1: سنة ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = year,
                                onValueChange = { year = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = White,
                                    unfocusedContainerColor = White,
                                    focusedBorderColor = Color(0xFF1D5D9B),
                                    unfocusedBorderColor = Color(0xFF90A4AE)
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Row(
                                modifier = Modifier.width(100.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "سنة",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = DarkNavy
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "*",
                                    color = AlertRed,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }

                        // --- Row 2: نوع الوثيقة ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = docType,
                                    onValueChange = { docType = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = White,
                                        unfocusedContainerColor = White,
                                        focusedBorderColor = Color(0xFF1D5D9B),
                                        unfocusedBorderColor = Color(0xFF90A4AE)
                                    ),
                                    singleLine = true,
                                    shape = RoundedCornerShape(6.dp),
                                    trailingIcon = {
                                        IconButton(onClick = { expandedDocType = true }) {
                                            Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.Gray)
                                        }
                                    }
                                )

                                DropdownMenu(
                                    expanded = expandedDocType,
                                    onDismissRequest = { expandedDocType = false },
                                    modifier = Modifier.fillMaxWidth(0.6f)
                                ) {
                                    docTypeOptions.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option, fontSize = 12.sp, textAlign = TextAlign.End) },
                                            onClick = {
                                                docType = option
                                                expandedDocType = false
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Row(
                                modifier = Modifier.width(100.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "نوع الوثيقة",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = DarkNavy
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "*",
                                    color = AlertRed,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }

                        // --- Row 3: تسلسل ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = sequence,
                                onValueChange = { sequence = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = White,
                                    unfocusedContainerColor = White,
                                    focusedBorderColor = Color(0xFF1D5D9B),
                                    unfocusedBorderColor = Color(0xFF90A4AE)
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "تسلسل",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DarkNavy,
                                modifier = Modifier.width(100.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        // --- Row 4: تاريخ ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(52.dp)
                                        .background(Color(0xFF2C5E8A), RoundedCornerShape(6.dp))
                                        .clickable {
                                            date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                                        }
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("...", color = White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }

                                OutlinedTextField(
                                    value = date,
                                    onValueChange = { date = it },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp),
                                    placeholder = { Text("__-__-____", fontSize = 12.sp, color = Color.Gray, textAlign = TextAlign.Center) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = White,
                                        unfocusedContainerColor = White,
                                        focusedBorderColor = Color(0xFF1D5D9B),
                                        unfocusedBorderColor = Color(0xFF90A4AE)
                                    ),
                                    singleLine = true,
                                    shape = RoundedCornerShape(6.dp),
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = null,
                                            tint = Color.Gray,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "تاريخ",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DarkNavy,
                                modifier = Modifier.width(100.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        // --- Row 5: جهات الحظر ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = banAuthorities,
                                onValueChange = { banAuthorities = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = White,
                                    unfocusedContainerColor = White,
                                    focusedBorderColor = Color(0xFF1D5D9B),
                                    unfocusedBorderColor = Color(0xFF90A4AE)
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "جهات الحظر",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DarkNavy,
                                modifier = Modifier.width(100.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        // --- Row 6: الدولة ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = country,
                                onValueChange = { country = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = White,
                                    unfocusedContainerColor = White,
                                    focusedBorderColor = Color(0xFF1D5D9B),
                                    unfocusedBorderColor = Color(0xFF90A4AE)
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "الدولة",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DarkNavy,
                                modifier = Modifier.width(100.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        // --- Row 7: نوع المالك ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { ownerType = "Entity" }
                                ) {
                                    RadioButton(
                                        selected = ownerType == "Entity",
                                        onClick = { ownerType = "Entity" },
                                        colors = RadioButtonDefaults.colors(selectedColor = AccentOrange)
                                    )
                                    Text("Entity", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = DarkNavy)
                                }

                                Spacer(modifier = Modifier.width(16.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { ownerType = "Person" }
                                ) {
                                    RadioButton(
                                        selected = ownerType == "Person",
                                        onClick = { ownerType = "Person" },
                                        colors = RadioButtonDefaults.colors(selectedColor = AccentOrange)
                                    )
                                    Text("Person", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = DarkNavy)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "نوع المالك",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DarkNavy,
                                modifier = Modifier.width(100.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        // --- Row 8: الرقم القومي ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = nationalId,
                                onValueChange = { nationalId = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = White,
                                    unfocusedContainerColor = White,
                                    focusedBorderColor = Color(0xFF1D5D9B),
                                    unfocusedBorderColor = Color(0xFF90A4AE)
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "الرقم القومي",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DarkNavy,
                                modifier = Modifier.width(100.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        // --- Row 9: الاسم ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = White,
                                    unfocusedContainerColor = White,
                                    focusedBorderColor = Color(0xFF1D5D9B),
                                    unfocusedBorderColor = Color(0xFF90A4AE)
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "الاسم",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DarkNavy,
                                modifier = Modifier.width(100.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        // --- Row 10: ربط الأوراق المصورة ---
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White, RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFFB0CDDF), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "تخصيص الأوراق المصورة لهذا الحقل / Scanned Images Association:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFF1D5D9B),
                                textAlign = TextAlign.Right,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { applyToAll = false }
                                ) {
                                    RadioButton(
                                        selected = !applyToAll,
                                        onClick = { applyToAll = false },
                                        colors = RadioButtonDefaults.colors(selectedColor = ActiveBlue)
                                    )
                                    Text("أوراق مصورة محددة (مجموعة)", fontSize = 11.sp, color = DarkNavy)
                                }

                                Spacer(modifier = Modifier.width(16.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { applyToAll = true }
                                ) {
                                    RadioButton(
                                        selected = applyToAll,
                                        onClick = { applyToAll = true },
                                        colors = RadioButtonDefaults.colors(selectedColor = ActiveBlue)
                                    )
                                    Text("كل الأوراق المصورة (عام)", fontSize = 11.sp, color = DarkNavy)
                                }
                            }

                            if (!applyToAll && pagesList.isNotEmpty()) {
                                Text(
                                    text = "اختر الصور/الأوراق التي ينطبق عليها هذا الحقل (يمكنك تحديد صورة واحدة أو أكثر):",
                                    fontSize = 10.sp,
                                    color = Color.Gray,
                                    textAlign = TextAlign.Right,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                androidx.compose.foundation.lazy.LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    reverseLayout = true // Arabic RTL scroll direction
                                ) {
                                    items(pagesList.size) { idx ->
                                        val pageId = pagesList[idx]
                                        val isChecked = chosenImages.contains(pageId)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .background(
                                                    if (isChecked) Color(0xFFE3F2FD) else Color(0xFFF5F5F5),
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isChecked) ActiveBlue else Color.LightGray,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .clickable {
                                                    if (isChecked) chosenImages.remove(pageId) else chosenImages.add(pageId)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { checked ->
                                                    if (checked == true) chosenImages.add(pageId) else chosenImages.remove(pageId)
                                                },
                                                colors = CheckboxDefaults.colors(checkedColor = ActiveBlue),
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "ورقة ${idx + 1} (${pageId.take(12)}...)",
                                                fontSize = 11.sp,
                                                color = if (isChecked) ActiveBlue else DarkNavy,
                                                fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // --- BOTTOM BUTTONS: Save, Revert, Reject ---
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    isAddingOrEditing = false
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Text("Reject / رفض", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    if (editingRowId.isNotEmpty()) {
                                        val found = fieldRows.firstOrNull { it.id == editingRowId }
                                        if (found != null) {
                                            year = found.year
                                            docType = found.docType
                                            sequence = found.sequence
                                            date = found.date
                                            banAuthorities = found.banAuthorities
                                            country = found.country
                                            ownerType = found.ownerType
                                            nationalId = found.nationalId
                                            name = found.name
                                            applyToAll = found.associatedImages == "all" || found.associatedImages.isBlank()
                                            chosenImages.clear()
                                            if (!applyToAll) {
                                                chosenImages.addAll(found.associatedImages.split(",").filter { it.isNotBlank() })
                                            }
                                        }
                                    } else {
                                        resetForm()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5A738E)),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Text("Revert / ترجيع", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    if (year.isNotBlank() && docType.isNotBlank()) {
                                        val finalId = if (editingRowId.isEmpty()) java.util.UUID.randomUUID().toString() else editingRowId
                                        val finalAssociated = if (applyToAll || chosenImages.isEmpty()) "all" else chosenImages.joinToString(",")
                                        val newRow = DocumentFieldRow(
                                            id = finalId,
                                            year = year,
                                            docType = docType,
                                            sequence = sequence,
                                            date = date,
                                            banAuthorities = banAuthorities,
                                            country = country,
                                            ownerType = ownerType,
                                            nationalId = nationalId,
                                            name = name,
                                            associatedImages = finalAssociated
                                        )
                                        viewModel.addOrUpdateDocumentFieldRow(doc, newRow)
                                        isAddingOrEditing = false
                                    }
                                },
                                modifier = Modifier.weight(1.1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D5D9B)),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Text("Save / حفظ", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // List of rows, RTL format
                if (fieldRows.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .border(1.dp, Color.LightGray.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .background(Color.Gray.copy(alpha = 0.03f))
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "لا توجد سجلات لبيانات الحقول في هذا المستند حالياً. يرجى التنسيق مع مدير النظام لإضافة سجل جديد.",
                            fontSize = 11.sp,
                            color = Color.DarkGray,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                } else {
                    // Filter Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = "أدوات تصفية وعرض حقول الورقة ومطابقتها للجودة:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        androidx.compose.foundation.lazy.LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                            reverseLayout = true
                        ) {
                            item {
                                CustomFilterChip(
                                    selected = filterMode == "all",
                                    onClick = { filterMode = "all" },
                                    label = "كل الحقول (${fieldRows.size})"
                                )
                            }

                            if (pagesList.isNotEmpty()) {
                                item {
                                    CustomFilterChip(
                                        selected = filterMode == "current",
                                        onClick = { filterMode = "current" },
                                        label = "الورقة المحققة حالياً (ورقة ${currentPageIndex + 1})"
                                    )
                                }
                            }

                            if (pagesList.size > 1) {
                                items(pagesList.size) { idx ->
                                    val pid = pagesList[idx]
                                    CustomFilterChip(
                                        selected = filterMode == pid,
                                        onClick = { filterMode = pid },
                                        label = "ورقة مصورة ${idx + 1}"
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (filteredFieldRows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.LightGray.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "لا توجد حقول مستند مخصصة لهذه الورقة المحددة.",
                                fontSize = 11.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filteredFieldRows.forEach { row ->
                                val assocText = if (row.associatedImages == "all" || row.associatedImages.isBlank()) {
                                    "تنطبق على: كل أوراق المستند"
                                } else {
                                    val listIds = row.associatedImages.split(",").filter { it.isNotBlank() }
                                    val indices = listIds.map { id ->
                                        val foundIdx = pagesList.indexOf(id)
                                        if (foundIdx != -1) "ورقة ${foundIdx + 1}" else id.take(8)
                                    }
                                    "ربط مخصص: ${indices.joinToString("، ")}"
                                }

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    border = BorderStroke(1.dp, Color(0xFFCBD6E2)),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF6F9FD))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isAdmin) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    IconButton(
                                                        onClick = {
                                                            viewModel.removeDocumentFieldRow(doc, row.id)
                                                        },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed, modifier = Modifier.size(16.dp))
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            editingRowId = row.id
                                                            year = row.year
                                                            docType = row.docType
                                                            sequence = row.sequence
                                                            date = row.date
                                                            banAuthorities = row.banAuthorities
                                                            country = row.country
                                                            ownerType = row.ownerType
                                                            nationalId = row.nationalId
                                                            name = row.name
                                                            applyToAll = row.associatedImages == "all" || row.associatedImages.isBlank()
                                                            chosenImages.clear()
                                                            if (!applyToAll) {
                                                                chosenImages.addAll(row.associatedImages.split(",").filter { it.isNotBlank() })
                                                            }
                                                            isAddingOrEditing = true
                                                        },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(imageVector = Icons.Default.Edit, contentDescription = "تعديل", tint = ActiveBlue, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.size(10.dp))
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "سنة: ${row.year} - ${row.docType}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = DarkNavy,
                                                    textAlign = TextAlign.End
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = assocText,
                                                    fontSize = 9.sp,
                                                    color = if (row.associatedImages == "all" || row.associatedImages.isBlank()) Color.Gray else AccentOrange,
                                                    fontWeight = FontWeight.Medium,
                                                    textAlign = TextAlign.End
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))
                                        Divider(color = Color.LightGray.copy(alpha = 0.3f))
                                        Spacer(modifier = Modifier.height(6.dp))

                                        // Attribute layout in grid
                                        val attributes = listOf(
                                            "تسلسل" to row.sequence,
                                            "تاريخ" to row.date,
                                            "جهات الحظر" to row.banAuthorities,
                                            "الدولة" to row.country,
                                            "نوع المالك" to row.ownerType,
                                            "الرقم القومي" to row.nationalId,
                                            "الاسم" to row.name
                                        ).filter { it.second.isNotBlank() }

                                        if (attributes.isNotEmpty()) {
                                            attributes.chunked(2).forEach { pairs ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    pairs.forEach { attr ->
                                                        Row(
                                                            modifier = Modifier.weight(1f),
                                                            horizontalArrangement = Arrangement.End,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = attr.second,
                                                                fontSize = 11.sp,
                                                                color = Color.DarkGray,
                                                                fontWeight = FontWeight.Bold,
                                                                textAlign = TextAlign.End,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = "${attr.first}:",
                                                                fontSize = 10.sp,
                                                                color = Color.Gray,
                                                                fontWeight = FontWeight.Medium
                                                            )
                                                        }
                                                    }
                                                    if (pairs.size == 1) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "لم يتم تحديد تفاصيل حقول فرعية لهذه الصفحة.",
                                                fontSize = 10.sp,
                                                color = Color.LightGray,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
