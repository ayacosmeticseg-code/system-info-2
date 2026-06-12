package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.DocumentViewModel
import com.example.ui.theme.*
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemGuideScreen(viewModel: DocumentViewModel) {
    val guideState by viewModel.systemGuide.collectAsState()
    val context = LocalContext.current

    // Real PDF file reference
    val pdfFile = remember(guideState) {
        File(context.filesDir, "arcmate_guide.pdf")
    }
    val hasRealPdf = pdfFile.exists() && pdfFile.length() > 0

    var pdfPageCount by remember(guideState) { mutableStateOf(1) }
    var activePageIndex by remember { mutableStateOf(0) }

    // Read page count dynamically if real PDF exists
    LaunchedEffect(guideState, pdfFile) {
        if (pdfFile.exists() && pdfFile.length() > 0) {
            try {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pdfPageCount = renderer.pageCount
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // High fidelity fallback matching user's screens exact structure
    val static7Pages = listOf(
        Pair(
            "دليل جودة العمليات الفنية - الدليل الشامل لجميع مراحل Index & QC & QCTIT",
            "• إعداد: آية علي\n• فرع طنطا القديمة\n• عام ٢٠٢٦ م\n\nجميع الحقوق محفوظة © ٢٠٢٦ - نظام إدارة المحتوى والأرشفة الإلكترونية."
        ),
        Pair(
            "المجموعة الأولى: وثائق الهوية والتمثيل القانوني",
            "وتشمل صور الهوية الفردية ومحاضر والتوكيلات وتفويضات الجهات والمؤسسات المعينة:\n\n• ١. صورة بطاقة الرقم القومي\n• ٢. جواز سفر / بطاقة إقامة\n• ٣. شهادة ميلاد للقصر\n• ٤. سجل تجاري\n• ٥. استعلام أمني للمالك\n• ٦. توكيلات (بأنواعها)\n• ٧. إعلان وراثة / شهادة وفاة\n• ٨. شهادة وفاة / وفاء\n• ٩. جهات\n• ١٠. خطابات تفويض\n• ١١. لجنة الكشف الطبي"
        ),
        Pair(
            "المجموعة الثانية: تراخيص وبيانات المركبة الفنية",
            "وتشمل بيانات رخص المركبات والملفات الفنية المدمجة دورياً:\n\n• ١٢. رخصة مركبة\n• ١٣. شهادات بيانات مركبة\n• ١٤. استعلام أمني للمركبة\n• ١٥. استمارة تحديث بيانات\n• ١٦. أمر استلام وأمر صرف\n• ١٧. نموذج فحص فني / مستندات فحص أخرى\n• ١٨. شهادة صلاحية طفاية\n• ١٩. تغيير لون / شكل شاسية المركبة / جزء جوهري\n• ٢٠. تغيير سيلر شاسية\n• ٢١. لجنة فنية\n• ٢٢. منشور دوري تصنيع محلي"
        ),
        Pair(
            "المجموعة الثالثة: المعاملات المالية والفواتير والرسوم",
            "وتشمل السندات المالية براءة الذمة والغرامات والضرائب:\n\n• ٢٣. عقد بيع / فاتورة بيع\n• ٢٤. فاتورة جمركية / إفراج جمركي للموتور\n• ٢٥. إيصالات ضرائب / رسوم وضرائب\n• ٢٦. إيصالات سداد طلبات إلكترونية\n• ٢٧. حافظة توريد / ورق مزاد\n• ٢٨. براءة ذمة مخالفات / الوفاء بالغرامات\n• ٢٩. شهادة الهيئة القومية الاجتماعية\n• ٣٠. نموذج ١٢١ إخطار بالعلم نقل القيد\n• ٣١. إيصالات أخرى متنوعة\n• ٣٢. برنت / قسط تأمين إجباري\n• ٣٣. فاتورة إلكترونية"
        ),
        Pair(
            "المجموعة الرابعة: الإجراءات القانونية والمحاضر والقرارات",
            "وتشمل الأوراق القضائية النيابية وعقود الإيجار المنظمة:\n\n• ٣٤. قرارات نيابية\n• ٣٥. محضر بشكل عام\n• ٣٦. محضر (سرقة لوحة / تلف لوحة / سرقة مركبة)\n• ٣٧. محضر سحب رخصة\n• ٣٨. جواب فك ضبط / مذكرة فقد\n• ٣٩. محاضر قانونية أخرى متنوعة\n• ٤٠. عقد إيجار سيارة\n• ٤١. أخرى"
        ),
        Pair(
            "المجموعة الخامسة: خطابات الحظر والجمارك والاستيراد",
            "وتشمل مستندات الموانئ والجمارك وتخليص حظر الملكية الشديد:\n\n• ٤٢. إفراج جمركي للمركبة / مستند إفراج\n• ٤٣. شهادة بيانات جمركية / خطابات الحظر الجمركي\n• ٤٤. خطابات حظر ملكية / خطابات الحظر الأخرى\n• ٤٥. بوليصة شحن / شهادة منشأ / فاتورة استيراد\n• ٤٦. جهاز وزارة النقل الداخلي والبري الخاصة برحلات النقل"
        ),
        Pair(
            "تنبيه هام جداً (No Scan) لجميع مدخلي الأرشفة",
            "⚠️ الوثائق التالية لا تأخذ Scan أو أرصفة نهائياً بحسب تعليمات المنظومة الأمنية للأمان الداخلي بالفرع:\n\n• نموذج ٢٥١\n• استمارة بيانات مركبة\n• نموذج البيئة\n• بيان المركبة"
        )
    )

    val totalPages = if (hasRealPdf) pdfPageCount else 7
    val safePageIndex = activePageIndex.coerceIn(0, totalPages - 1)

    // System File Picker for true PDF upload
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            viewModel.uploadRealPDFManual(uri)
            activePageIndex = 0
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "دليل تشغيل ArcMate Capture",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold, color = White, fontSize = 16.sp
                        )
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier.testTag("guide_back_button")
                    ) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "رجوع", tint = White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkNavy)
            )
        },
        containerColor = CleanGreyBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // General Info Card
            Card(
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.CloudUpload, contentDescription = null, tint = ActiveBlue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasRealPdf) "تم رفع الدليل المخصص (PDF)" else "الدليل القياسي للمنظومة",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = DarkNavy
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (hasRealPdf) SuccessTeal.copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.1f)
                        ) {
                            Text(
                                text = if (hasRealPdf) "ملف PDF مفعّل" else "المرجع الإحصائي",
                                color = if (hasRealPdf) SuccessTeal else Color.DarkGray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = if (hasRealPdf)
                            "تم تحميل وقراءة مستند الـ PDF المخصص بنجاح بداخل التطبيق. يمكنك تصفحه ورقة بورقة بالأسفل أو إعادة تعيينه للنسخة القياسية في أي وقت."
                        else "هذا هو الدليل الإرشادي والتشغيلي المتكامل لنظام الأرشفة والماسحات الضوئية (Index & QC & QCTIT) والمجموعات السبع المعتمدة بالفرع.",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Start
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { pdfPickerLauncher.launch("application/pdf") },
                            colors = ButtonDefaults.buttonColors(containerColor = ActiveBlue),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("upload_guide_pdf_button")
                        ) {
                            Icon(imageVector = Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("رفع دليل PDF المحدث", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = White)
                        }

                        if (hasRealPdf) {
                            Button(
                                onClick = {
                                    viewModel.resetPDFManual()
                                    activePageIndex = 0
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AlertRed.copy(alpha = 0.1f)),
                                border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Text("إعادة تعيين", color = AlertRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Interactive help page / Pdf viewer container
            Text(
                text = "استعراض ورقات الدليل والتشغيل:",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = DarkNavy
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MutedPurple.copy(alpha = 0.1f)
                            ) {
                                Text(
                                    text = "الصفحة ${safePageIndex + 1} من $totalPages",
                                    color = MutedPurple,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = Color.LightGray
                            )
                        }

                        if (hasRealPdf) {
                            // Render true local PDF page dynamically
                            PdfPageRenderView(
                                pdfFile = pdfFile,
                                pageIndex = safePageIndex,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            // Text-based fallback representing their screens in high fidelity
                            val currentSlide = static7Pages[safePageIndex]
                            Text(
                                text = currentSlide.first,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = DarkNavy,
                                textAlign = TextAlign.Start
                            )

                            Divider(color = LightGrey.copy(alpha = 0.6f))

                            Text(
                                text = currentSlide.second,
                                fontSize = 13.sp,
                                color = Color.DarkGray,
                                lineHeight = 22.sp,
                                textAlign = TextAlign.Start
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Bottom Navigation Bar inside slide card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { if (activePageIndex > 0) activePageIndex-- },
                            enabled = activePageIndex > 0,
                            colors = ButtonDefaults.buttonColors(containerColor = DarkNavy),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.NavigateNext, contentDescription = "السابق")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("السابق", color = White, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { if (activePageIndex < totalPages - 1) activePageIndex++ },
                            enabled = activePageIndex < totalPages - 1,
                            colors = ButtonDefaults.buttonColors(containerColor = DarkNavy),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("التالي", color = White, fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(imageVector = Icons.Default.NavigateBefore, contentDescription = "التالي")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PdfPageRenderView(
    pdfFile: File,
    pageIndex: Int,
    modifier: Modifier = Modifier
) {
    val bitmapState = produceState<Bitmap?>(initialValue = null, pdfFile, pageIndex) {
        value = null
        try {
            if (pdfFile.exists() && pdfFile.length() > 0) {
                // Read descriptor
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex in 0 until renderer.pageCount) {
                            renderer.openPage(pageIndex).use { page ->
                                // Render page at a high enough scale (e.g. 1080 width) to keep it crisp
                                val dstWidth = 1080
                                val dstHeight = ((dstWidth.toFloat() / page.width) * page.height).toInt()
                                val bitmap = Bitmap.createBitmap(dstWidth, dstHeight, Bitmap.Config.ARGB_8888)
                                
                                val canvas = android.graphics.Canvas(bitmap)
                                canvas.drawColor(android.graphics.Color.WHITE)
                                
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                value = bitmap
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    val bitmap = bitmapState.value
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "PDF Page ${pageIndex + 1}",
            modifier = modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .clip(RoundedCornerShape(8.dp))
                .border(BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.6f)), RoundedCornerShape(8.dp))
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(250.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = ActiveBlue)
        }
    }
}
