package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.*
import com.example.data.repository.DocumentRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString

sealed class Screen {
    object Login : Screen()
    object Dashboard : Screen()
    object SystemGuideView : Screen()
    data class GroupDocuments(val groupId: Int) : Screen()
    data class DocumentDetails(val docId: Int) : Screen()
    object AdminPanel : Screen()
    object AccessLogs : Screen()
    object Notifications : Screen()
}

class DocumentViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DocumentRepository(application)

    // Current Navigation State
    private val _navigationStack = MutableStateFlow<List<Screen>>(listOf(Screen.Login))
    val currentScreen: StateFlow<Screen> = _navigationStack
        .map { it.lastOrNull() ?: Screen.Login }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Screen.Login)

    fun navigateTo(screen: Screen) {
        val currentStack = _navigationStack.value.toMutableList()
        currentStack.add(screen)
        _navigationStack.value = currentStack
    }

    fun navigateBack() {
        val currentStack = _navigationStack.value.toMutableList()
        if (currentStack.size > 1) {
            currentStack.removeAt(currentStack.size - 1)
            _navigationStack.value = currentStack
        }
    }

    // Auth State
    private val _currentUser = MutableStateFlow<SecureUser?>(null)
    val currentUser: StateFlow<SecureUser?> = _currentUser.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    // Data States from Repository
    val allGroups: StateFlow<List<DocGroup>> = repository.allGroups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDocuments: StateFlow<List<SecureDocument>> = repository.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allUsers: StateFlow<List<SecureUser>> = repository.allUsers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLogs: StateFlow<List<AccessLog>> = repository.allLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val systemGuide: StateFlow<SystemGuide?> = repository.systemGuide
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allNotifications: StateFlow<List<TeamNotification>> = repository.allNotifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin dialog states
    val selectedDocForEdit = MutableStateFlow<SecureDocument?>(null)
    val selectedGroupForEdit = MutableStateFlow<DocGroup?>(null)
    val selectedUserForEdit = MutableStateFlow<SecureUser?>(null)

    // Search Query state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Cloud Sync States
    private val syncPrefs = application.getSharedPreferences("arcmate_sync_prefs", android.content.Context.MODE_PRIVATE)
    
    private val _syncCode = MutableStateFlow(syncPrefs.getString("stored_sync_code", "") ?: "")
    val syncCode: StateFlow<String> = _syncCode.asStateFlow()

    private val _syncLoading = MutableStateFlow(false)
    val syncLoading: StateFlow<Boolean> = _syncLoading.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    fun updateSyncCode(code: String) {
        _syncCode.value = code
        syncPrefs.edit().putString("stored_sync_code", code).apply()
    }

    fun publishNotification(title: String, content: String, isCritical: Boolean) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val newNotif = TeamNotification(
                title = title,
                content = content,
                senderUsername = user.username,
                senderFullName = user.fullName,
                isCritical = isCritical
            )
            repository.insertNotification(newNotif)
            uploadToCloudSilent()
        }
    }

    fun removeNotification(id: String) {
        viewModelScope.launch {
            repository.deleteNotification(id)
            uploadToCloudSilent()
        }
    }

    fun clearSyncMessages() {
        _syncMessage.value = null
        _syncError.value = null
    }

    fun uploadToCloud() {
        val code = _syncCode.value.trim()
        if (code.isBlank()) {
            _syncError.value = "الرجاء إدخال كود المزامنة أولاً"
            return
        }
        viewModelScope.launch {
            _syncLoading.value = true
            _syncMessage.value = null
            _syncError.value = null
            
            val jsonPayload = repository.exportBackupJson()
            val success = com.example.data.repository.CloudSyncService.uploadState(code, jsonPayload)
            
            _syncLoading.value = false
            if (success) {
                _syncMessage.value = "تم رفع البيانات وتأمينها بنجاح! جاهز للتنزيل في أي جهاز آخر."
            } else {
                _syncError.value = "فشل الرفع. يرجى التحقق من اتصال الإنترنت والمحاولة مرة أخرى."
            }
        }
    }

    fun downloadFromCloud() {
        val code = _syncCode.value.trim()
        if (code.isBlank()) {
            _syncError.value = "الرجاء إدخال كود المزامنة أولاً"
            return
        }
        viewModelScope.launch {
            _syncLoading.value = true
            _syncMessage.value = null
            _syncError.value = null
            
            val payload = com.example.data.repository.CloudSyncService.downloadState(code)
            
            _syncLoading.value = false
            if (payload != null) {
                val success = repository.importBackupJson(payload) { title, content ->
                    NotificationHelper.showSystemNotification(getApplication(), title, content)
                }
                if (success) {
                    _syncMessage.value = "تم جلب ومزامنة البيانات وتحديث التطبيق في هذا الجوال بنجاح!"
                } else {
                    _syncError.value = "فشلت المزامنة. البيانات السحابية تالفة أو غير متوافقة."
                }
            } else {
                _syncError.value = "لا توجد بيانات محفوظة بهذا الكود أو حدث خطأ بالاتصال بالإنترنت."
            }
        }
    }

    private fun uploadToCloudSilent() {
        val code = _syncCode.value.trim()
        if (code.isBlank()) return
        viewModelScope.launch {
            try {
                // Generates a backup state with a fresh, newer timestamp
                val jsonPayload = repository.exportBackupJson()
                com.example.data.repository.CloudSyncService.uploadState(code, jsonPayload)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun startAutoCloudPeriodicSync() {
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(5000) // Check state on cloud every 5 seconds
                val code = _syncCode.value.trim()
                if (code.isNotBlank() && !_syncLoading.value) {
                    try {
                        val remotePayload = com.example.data.repository.CloudSyncService.downloadState(code)
                        if (remotePayload != null) {
                            val localPayload = repository.exportBackupJson()
                            
                            val isDifferent = try {
                                val remoteState = Json.decodeFromString<CloudBackupState>(remotePayload)
                                val localState = Json.decodeFromString<CloudBackupState>(localPayload)
                                remoteState.timestamp > localState.timestamp
                            } catch (e: Exception) {
                                remotePayload != localPayload
                            }

                            if (isDifferent) {
                                repository.importBackupJson(remotePayload) { title, content ->
                                    NotificationHelper.showSystemNotification(getApplication(), title, content)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    init {
        // Run database seeding on start
        viewModelScope.launch {
            seedDatabase()
        }
        // Start automatic continuous background sync
        startAutoCloudPeriodicSync()
    }

    private suspend fun seedDatabase() {
        // Ensure standard users exist
        val admin = repository.getUserByUsername("admin")
        if (admin == null) {
            repository.insertUser(
                SecureUser(
                    username = "admin",
                    fullName = "مدير المنظومة (أدمن)",
                    email = "admin@arcmate.com",
                    accountNumber = "EMP-0498",
                    passwordHash = "admin123",
                    role = "ADMIN",
                    isActive = true
                )
            )
            repository.insertUser(
                SecureUser(
                    username = "user",
                    fullName = "موظف الأرشفة والمسح",
                    email = "scanner.operator@arcmate.com",
                    accountNumber = "EMP-9221",
                    passwordHash = "user123",
                    role = "USER",
                    isActive = true
                )
            )
        }

        val groups = repository.allGroups.first()
        if (groups.isEmpty()) {
            // Seed the 7 requested groups with high fidelity Arabic names
            val g1 = repository.insertGroup(DocGroup(name = "المجموعة الأولى: وثائق الهوية والتمثيل القانوني", description = "بطاقات الهوية الشخصية، جوازات السفر، السجل التجاري والتوكيلات وتفويضات الجهات الرسمية", iconName = "badge")).toInt()
            val g2 = repository.insertGroup(DocGroup(name = "المجموعة الثانية: تراخيص وبيانات المركبة الفنية", description = "رخص المركبات، شهادات البيانات، الاستعلام الأمني وعمليات فحص الشاسيه أو الطفاية", iconName = "commute")).toInt()
            val g3 = repository.insertGroup(DocGroup(name = "المجموعة الثالثة: المعاملات المالية والفواتير والرسوم", description = "عقود البيع، الفواتير الجمركية للموتور، إيصالات السداد، براءة الذمة ومخالفات السير", iconName = "payments")).toInt()
            val g4 = repository.insertGroup(DocGroup(name = "المجموعة الرابعة: الإجراءات القانونية والمحاضر والقرارات", description = "قرارات النيابة العامة، محاضر سرقة أو فقد المركبة، سحب الرخص والمخالفات الجنائية", iconName = "gavel")).toInt()
            val g5 = repository.insertGroup(DocGroup(name = "المجموعة الخامسة: خطابات الحظر والجمارك والاستيراد", description = "مستندات الإفراج الجمركي للمركبات، بوليصة الشحن، خطابات حظر الملكية وتصاريح الجمارك", iconName = "local_shipping")).toInt()
            val g6 = repository.insertGroup(DocGroup(name = "المجموعة السادسة: تنبيه هام جداً (No Scan)", description = "المستندات المحظور سحبها ضوئياً لغرض الأمان: نموذج ٢٥١، استمارة مركبة، نموذج البيئة، بيان مركبة", iconName = "warning_amber")).toInt()
            val g7 = repository.insertGroup(DocGroup(name = "المجموعة السابعة: تعليمات إرشادية", description = "دليل تشغيل ArcMate Capture ونسب الرفض داخل الفرع ومعايير المسح المعتمدة", iconName = "info")).toInt()

            // Group 1
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "صورة بطاقة الرقم القومي",
                    description = "البطاقة الشخصية لمالك المصنع، صالحة حتى عام ٢٠٣٠.",
                    documentData = "الرقم القومي الحساس: ٢٩٤٠٨١٥٢٠١٩٦٨٤\nالعنوان: الرياض، حي المخطط الفرعي والصفوة رقم ٤٢\nفصيلة الدم: +O\nالوظيفة: مدير عام تنفيذي",
                    notes = "تأكد من مطابقة الخطوط المائية الخلفية ببطاقة الهوية.",
                    imagesJson = "id_card_front,id_card_back,id_card_address,id_card_security_features,id_card_magnified,id_card_microtext,id_card_barcode_scan",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "جواز سفر / بطاقة إقامة",
                    description = "جواز سفر دبلوماسي وسجل إقامة ساري للمالك السيد عبد الرحمن القحطاني للتأدية والبعثات المالية.",
                    documentData = "رقم الجواز: F90184422\nرقم الإقامة: ٢٤٠١٨٩٢٨٤١\nتاريخ الانتهاء: ٢٤-١٢-٢٠٢٨\nالجهة المصدرة: وزارة الخارجية بالرياض",
                    notes = "صورة ملونة عالية الوضوح مسحوبة بوضوح ٣٠٠ DPI.",
                    imagesJson = "passport_photo,passport_visa,passport_entry_stamp,passport_exit_stamp,passport_official_signature",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "شهادة ميلاد للقصر",
                    description = "شهادة ميلاد مميكنة رقمية للمكفولين القصر التابعين للمالك.",
                    documentData = "الرقم القومي للقاصر: ٣١٤٠٥١٩٢٧٤٨\nاسم الأب: رئيس مجلس الإدارة\nسجل القيد المدني: السليمانية ورقم تسجيل دفتر رقم ٨٤",
                    notes = "تم التأكد من صحة شهادة الميلاد الإلكترونية المدمجة.",
                    imagesJson = "birth_cert_p1,birth_cert_p2,birth_cert_p3,birth_cert_p4,birth_cert_p5,birth_cert_p6",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "سجل تجاري",
                    description = "شهادة السجل القيد التجاري العام الصادرة من وزارة التجارة والاستثمار.",
                    documentData = "رقم السجل: ١٠١٠٤٩٣٨٢٢\nرأس المال: ٢،٠٠٠،٠٠٠ ريال سعودي\nالشركاء: شركة التقنية العالمية المحدودة\nتاريخ الصلاحية: ساري للعام المالي الجاري",
                    notes = "تأكد من صحة ختم الوزارة الإلكتروني على السجل.",
                    imagesJson = "commercial_reg_page1,commercial_reg_page2,commercial_reg_page3,commercial_reg_page4,commercial_reg_page5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "استعلام أمني للمالك",
                    description = "صحيفة الاستعلام الجنائي والأمامي من مصلحة الأمن لمالك المؤسسة.",
                    documentData = "اسم المالك: عبد الرحمن القحطاني\nرقم السجل الأمني: SEC-83921-A\nحالة التوثيق: سليم وخال من الكوابح أو القيود المالية.",
                    notes = "يُصنف المستند لسرية بالغة.",
                    imagesJson = "sec_clearance_p1,sec_clearance_p2,sec_clearance_p3,sec_clearance_p4,sec_clearance_p5,sec_clearance_p6,sec_clearance_p7,sec_clearance_p8",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "توكيلات (بأنواعها)",
                    description = "توكيلات قضائية وتجارية عامة لإجراء معاملات البيع والشراء والشحن والتنازل.",
                    documentData = "رقم القيد: ٩٤٧٢\nصلاحيات الوكيل: الإيداع، الصرف، التعاقد، بيع الأصول الثابتة والمتنقلة والمستندات.",
                    notes = "الحظر الجاري ساري ولم يتم إلغاء التوكيل في النظام الحكومي لغاية الان.",
                    imagesJson = "power_of_attorney_p1,power_of_attorney_p2,power_of_attorney_p3,power_of_attorney_p4,power_of_attorney_p5,power_of_attorney_p6",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "إعلان وراثة / شهادة وفاة",
                    description = "إعلان وراثة صادر من محكمة الأحوال الشخصية مع إلحاق شهادة وفاة المورث.",
                    documentData = "اسم المتوفى: فهد عبد الله\nتاريخ الوفاة: ١٤-٠٣-٢٠٢٥\nالورثة المحددون: الزوجة والأبناء الأربعة بالتساوي المقبول.",
                    notes = "مستند قضائي هام جداً لتسجيل معاملات تحويل ملكية الأساطيل.",
                    imagesJson = "inheritance_cert_p1,inheritance_cert_p2,inheritance_cert_p3,inheritance_cert_p4,inheritance_cert_p5",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "شهادة وفاء",
                    description = "شهادة وفاء الالتزامات المالية والضريبية للمالك.",
                    documentData = "تم سداد كافة المستحقات الحكومية والبلدية لغاية مايو ٢٠٢٦.",
                    notes = "استعلام إلكتروني فوري.",
                    imagesJson = "clearance_payment_p1,clearance_payment_p2,clearance_payment_p3,clearance_payment_p4,clearance_payment_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "جهات",
                    description = "مخاطبات الجهات الرسمية والوزارات المختلفة المعنية بالنشاط.",
                    documentData = "الأمانة العامة للوزارات والبلديات - الصلاحية مستمرة.",
                    notes = "يحفظ للتوثيق المرجعي.",
                    imagesJson = "ministry_approvals_p1,ministry_approvals_p2,ministry_approvals_p3,ministry_approvals_p4,ministry_approvals_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "خطابات تفويض",
                    description = "تفويض من إدارة الشركة لمندوبينا للمراجعة بالسفارات والوزارات.",
                    documentData = "المفوض: أحمد السعدني\nالجهة الموجه إليها: مصلحة الجمارك وهيئة الطرق والكباري.",
                    notes = "صالح ومصدق عليه غرف تجارية.",
                    imagesJson = "delegation_letter_p1,delegation_letter_p2,delegation_letter_p3,delegation_letter_p4,delegation_letter_p5,delegation_letter_p6",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g1,
                    title = "لجنة الكشف الطبي",
                    description = "بيانات لجان الكشف الطبي وشهادات اللياقة البدنية والمهنية للسائقين والموظفين.",
                    documentData = "اسم المشغل: أحمد المليجي\nنتيجة الفحص: لائق طبياً لمزاولة المهنة وملاحة ناقلات البترول.",
                    notes = "الكشف سنوي ساري بالفرقة.",
                    imagesJson = "medical_exam_p1,medical_exam_p2,medical_exam_p3,medical_exam_p4,medical_exam_p5,medical_exam_p6",
                    status = "ACTIVE"
                )
            )

            // Group 2
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "رخصة مركبة",
                    description = "رخصة تسيير المركبة الخاصة بنقل الأجهزة والمستلزمات في فرع الدمام.",
                    documentData = "لوحة رقم: أ ب ج ١٢٣٤\nرقم الشاسية: WDB9430021A492813\nرقم الموتور: OM501LA-L839420\nاللون: أبيض ميتاليك",
                    notes = "تم التأكد من صحة السيريال ومطابقة أرقام الشارقة.",
                    imagesJson = "vehicle_license_p1,vehicle_license_p2,vehicle_license_p3,vehicle_license_p4,vehicle_license_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "شهادات بيانات مركبة",
                    description = "شهادة استخراج بيانات المركبة والمسجلة بمرور الرياض العام.",
                    documentData = "تاريخ الإصدار: ١٢-٠٢-٢٠٢٦\nالمرور: إدارة مرور الرياض الفرعية والمركزية.",
                    notes = "مطابق للباركود الوطني.",
                    imagesJson = "vehicle_data_sheet_p1,vehicle_data_sheet_p2,vehicle_data_sheet_p3,vehicle_data_sheet_p4,vehicle_data_sheet_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "استعلام أمني للمركبة",
                    description = "تقرير البحث والأملاك الجنائية الدال على نظافة وسجل تسيير المركبة.",
                    documentData = "رقم اللوحة: د هـ و ٩٨٧٦\nحالة الاستعلام: سليم وخالٍ من المحاضر، البلاغات، أو أوامر الحجز القضائية.",
                    notes = "محدث لشهر مايو ٢٠٢٦.",
                    imagesJson = "veh_sec_clear_p1,veh_sec_clear_p2,veh_sec_clear_p3,veh_sec_clear_p4,veh_sec_clear_p5,veh_sec_clear_p6",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "استمارة تحديث بيانات",
                    description = "استمارة تحديث بيانات الفئات الفنية والأوزان وصناديق الشاحنات.",
                    documentData = "تحديث فحص حمولات الجرار والمقطورات المدمجة.",
                    notes = "معتمد من المهندس المشرف كلياً.",
                    imagesJson = "update_form_p1,update_form_p2,update_form_p3,update_form_p4,update_form_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "أمر استلام وأمر صرف",
                    description = "أوامر الحيازة الفنية والتشغيل وصرف الوقود والصيانة.",
                    documentData = "صرف مستلزمات بقيمة ٢٢،٠٠٠ ريال لشاحنات مرسيدس دبل كابين.",
                    notes = "تأكد من إمضاء المسؤول.",
                    imagesJson = "order_p1,order_p2,order_p3,order_p4,order_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "نموذج فحص فني / مستندات فحص أخرى",
                    description = "نموذج الفحص الفني الشامل للمركبة والتلوث والفرامل والإنارة والاتزان.",
                    documentData = "نتيجة الفحص الفني: مقبول واجتاز جميع الشروط والأمان.",
                    notes = "يسري الكشف لمدة سنتين.",
                    imagesJson = "technical_inspect_p1,technical_inspect_p2,technical_inspect_p3,technical_inspect_p4,technical_inspect_p5,technical_inspect_p6,technical_inspect_p7",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "شهادة صلاحية طفاية",
                    description = "شهادة السلامة والوقاية من الحرائق لصلاحية طفايات مركبات النقل.",
                    documentData = "نوع الطفاية: بودرة جافة ٦ كجم\nتاريخ الصلاحية: فعال لغاية نهاية عام ٢٠٢٧.",
                    notes = "تم التدقيق على الختم وبات سليم.",
                    imagesJson = "fire_ext_cert_p1,fire_ext_cert_p2,fire_ext_cert_p3,fire_ext_cert_p4,fire_ext_cert_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "تغيير لون / شكل شاسية المركبة / جزء جوهري",
                    description = "تعديلات معتمدة ومسجلة رسمياً لهيكل الشاحنات أو تعديل الألوان.",
                    documentData = "تعديل لون الهيكل من الكروم الفضي إلى الأبيض الميتاليك المطابق للعلامة.",
                    notes = "ترخيص مروري مصاحب بالأرشيف.",
                    imagesJson = "modification_auth_p1,modification_auth_p2,modification_auth_p3,modification_auth_p4,modification_auth_p5",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "تغير سيلر شاسية",
                    description = "فحص ومعاينة لتغيير سيلر لوحة الشاسية وحماية الرقم التسلسلي.",
                    documentData = "تم فك وإعادة تطبيق السيلر بموافقة المرور والتوثيق المرجعي الفني.",
                    notes = "مستند شديد الأهمية الجنائية.",
                    imagesJson = "seal_mod_p1,seal_mod_p2,seal_mod_p3,seal_mod_p4,seal_mod_p5",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "لجنة فنية",
                    description = "تقارير اللجنة الفنية المتخصصة بفحص أعطال أو حوادث أساطيل النقل.",
                    documentData = "اللجنة الفنية برئاسة المهندس فيصل المقرن.\nالنتيجة: تلفيات بسيطة بالصدام الأمامي للجرار رقمه ٤٨٢.",
                    notes = "الحفظ كعطب صيانوي.",
                    imagesJson = "tech_committee_p1,tech_committee_p2,tech_committee_p3,tech_committee_p4,tech_committee_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g2,
                    title = "منشور دوري تصنيع محلي",
                    description = "المنشور الدوري والمواصفات المعتمدة للشاحنات المصنعة محلياً وهياكل الجر.",
                    documentData = "مطابقة فئات التصنيع المحلي لهيئة المواصفات كليا.",
                    notes = "مرجع دائم للأرشفة لعام ٢٠٢٦.",
                    imagesJson = "local_manufacture_p1,local_manufacture_p2,local_manufacture_p3,local_manufacture_p4,local_manufacture_p5",
                    status = "ACTIVE"
                )
            )

            // Group 3
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "عقد بيع / فاتورة بيع",
                    description = "عقد البيع الموثق للمركبة مع فاتورة الشراء المرفقة.",
                    documentData = "الحيازة: شركة أرك ميت للبرمجيات والمقاولات\nالقيمة: ٣٥٠،٠٠٠ ريال سعودي للمعدات",
                    notes = "تأكد من تواجد جميع توقيعات الأطراف والشهود.",
                    imagesJson = "sales_invoice_p1,sales_invoice_p2,sales_invoice_p3,sales_invoice_p4,sales_invoice_p5,sales_invoice_p6,sales_invoice_p7",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "فاتورة جمركية / إفراج جمركي للموتور",
                    description = "فاتورة الاستيراد الجمركية للمحركات قطع الغيار الأصلية القادمة من الخارج للمركبات.",
                    documentData = "رقم الموتور: MHU-93821-X9\nقيمة الرسوم المدفوعة: ٤٥،٠٠٠ ريال.",
                    notes = "تم حظر التحويل والمطابقة تماماً.",
                    imagesJson = "motor_customs_p1,motor_customs_p2,motor_customs_p3,motor_customs_p4,motor_customs_p5",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "إيصالات ضرائب / رسوم وضرائب",
                    description = "إيصالات سداد الضرائب العامة والضرائب العقارية على منشآت الفروع والمستودعات.",
                    documentData = "مصلحة الضرائب العامة - الرسوم المسددة بنجاح كامل.",
                    notes = "وثيقة رسمية مالية.",
                    imagesJson = "tax_receipt_p1,tax_receipt_p2,tax_receipt_p3,tax_receipt_p4,tax_receipt_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "إيصالات سداد طلبات إلكترونية",
                    description = "إيصالات سداد طلبات المعاملات الحكومية على نظام سداد أو وزارة الداخلية والبلديات.",
                    documentData = "وزارة النقل والسيارات - الاستعلام والدفع الإلكتروني مفعّل.",
                    notes = "التحقق المرجعي الفوري متواجد.",
                    imagesJson = "online_pay_p1,online_pay_p2,online_pay_p3,online_pay_p4,online_pay_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "حافظة توريد / ورق مزاد",
                    description = "حافظة توريد أوراق المزادات العلنية لشراء المعدات والسيارات المستهلكة أو المستبدلة.",
                    documentData = "المزاد العلني بالمنطقة الصناعية برقم لوط ٤٢٣.",
                    notes = "أرشيف تاريخ المعاملة كامل.",
                    imagesJson = "auction_p1,auction_p2,auction_p3,auction_p4,auction_p5,auction_p6",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "براءة ذمة مخالفات / الوفاء بالغرامات",
                    description = "شهادة براءة الذمة وخلو السجل من أي مخالفات وسداد الغرامات المرورية بالمنصة العامة.",
                    documentData = "رقم اللوحة: أ ب ج ١٢٣٤\nالمبلغ المسدد: ٠ ريال سعودي (لا توجد مخالفات مسجلة على المركبة).",
                    notes = "تمت المراجعة من موظف الفندقة سليم.",
                    imagesJson = "fines_settlement_p1,fines_settlement_p2,fines_settlement_p3,fines_settlement_p4,fines_settlement_p5,fines_settlement_p6",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "شهادة الهيئة القومية الاجتماعية",
                    description = "شهادات التأمينات الاجتماعية والمشتركين والاشتراكات السداد لسائقي النقل.",
                    documentData = "الهيئة القومية للتأمينات الاجتماعية - المنظومة نشطة.",
                    notes = "تحديث كلي فني مجرى سنوي.",
                    imagesJson = "social_security_p1,social_security_p2,social_security_p3,social_security_p4,social_security_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "نموذج 121 إخطار بالعلم نقل القيد",
                    description = "الإخطار الرسمي بربط ملفات نقل الملكية ونقل القيد للمرور الجديد للمركبة.",
                    documentData = "نقل القيد من مرور الدمام إلى مرور الرياض بالكامل.",
                    notes = "المنقول تم بنجاح وصياني رسمي.",
                    imagesJson = "form121_p1,form121_p2,form121_p3,form121_p4,form121_p5",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "إيصالات أخرى متنوعة",
                    description = "إيصالات الدفع والصيانة وحراسة المستودعات والتنظيف والمزادات الفرعية.",
                    documentData = "مبالغ متنوعة وحافظات مصرفية.",
                    notes = "أرشفة عامة مستندية.",
                    imagesJson = "misc_pay_p1,misc_pay_p2,misc_pay_p3,misc_pay_p4,misc_pay_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "برنت / قسط تأمين إجباري",
                    description = "سند سداد التأمين الإلزامي على أساطيل النقل والجر لتعويض الحوادث المرتبطة.",
                    documentData = "شركة ملاذ للتأمين التعاوني - مغطى تماماً للعام ٢٠٢٦.",
                    notes = "البوليصة تشمل الحوادث الشخصية والتلفيات.",
                    imagesJson = "insurance_p1,insurance_p2,insurance_p3,insurance_p4,insurance_p5,insurance_p6",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g3,
                    title = "فاتورة إلكترونية",
                    description = "الفاتورة الإلكترونية المعتمدة والصادرة من نظام هيئة الزكاة والضريبة والجمارك.",
                    documentData = "رقم الفاتورة الموحد: EFT-9281-38291\nمبلغ ضريبة القيمة المضافة: ٥٢،٥٠٠ ريال.",
                    notes = "تم تأكيد مطابقة الفاتورة الإلكترونية للرمز QR.",
                    imagesJson = "e_invoice_p1,e_invoice_p2,e_invoice_p3,e_invoice_p4,e_invoice_p5,e_invoice_p6,e_invoice_p7",
                    status = "ACTIVE"
                )
            )

            // Group 4
            repository.insertDocument(
                SecureDocument(
                    groupId = g4,
                    title = "قرارات نيابية",
                    description = "الأوامر والقرارات الرسمية الصادرة من النيابة العامة أو منصة القضاء حيال قضايا الأسطول.",
                    documentData = "قرار الإفراج القضائي المؤقت وإنهاء حجز الشاحنة الكبيرة بنجاح وصالح.",
                    notes = "مستند ذو درجة أمان مشددة للغاية.",
                    imagesJson = "prosecution_p1,prosecution_p2,prosecution_p3,prosecution_p4,prosecution_p5,prosecution_p6",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g4,
                    title = "محضر بشكل عام",
                    description = "المحاضر العامة كإثبات الواقعة وحصر الأثاث والمستودعات وتسجيل المشكلات التشغيلية.",
                    documentData = "محضر حصر المستودعات لشهر أبريل ٢٠٢٦ برئاسة ماجد الحكير.",
                    notes = "موقعة من أعضاء اللجنة بشكل كامل.",
                    imagesJson = "general_minutes_p1,general_minutes_p2,general_minutes_p3,general_minutes_p4,general_minutes_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g4,
                    title = "محضر (سرقة لوحة / تلف لوحة / سرقة مركبة)",
                    description = "بلاغ محضر في قسم شرطة الملز برقم قيد ٤٩٢/٢٠٢٦ لواقعة سرقة لوحتين معدنيتين أو الشاحنة.",
                    documentData = "رقم المحضر الرسمي: ٢٩٤٣/٢٠٢٦ شرطة الملز\nالشاكي: سائق عربة الشحن يوسف كمال\nاللوحة المسروقة: ط ي ر ٨٣٩٢",
                    notes = "تأكد من إرفاق شهادة الفقد الرسمية لكي لا تتعطل المعاملة بالجمارك.",
                    imagesJson = "theft_report_p1,theft_report_p2,theft_report_p3,theft_report_p4,theft_report_p5,theft_report_p6",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g4,
                    title = "محضر سحب رخصة",
                    description = "محضر حجز أو سحب رخصة مركبة من قبل الجهات الأمنية لمخالفة تشغيل حيازة عابرة.",
                    documentData = "تم سحب الرخصة لتجاوز الحمولات المصلحة بوزن ٤ طن مسموح.",
                    notes = "تمت مراجعته مع الفروع للتسوية المالية ودعم الرفع.",
                    imagesJson = "withdrawal_minutes_p1,withdrawal_minutes_p2,withdrawal_minutes_p3,withdrawal_minutes_p4,withdrawal_minutes_p5",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g4,
                    title = "جواب فك ضبط / مذكرة فقد",
                    description = "مذكرة الفقدان للمستندات الأصلية للمركبات مع خطاب فك التوقيف والضبط المروري المرتبط بها.",
                    documentData = "الأمر المروري لفك حيازة وحجز شاحنة نقل البترول وإعادتها للخدمة فورا.",
                    notes = "معالج تماماً لغير الحظر.",
                    imagesJson = "loss_memo_p1,loss_memo_p2,loss_memo_p3,loss_memo_p4,loss_memo_p5",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g4,
                    title = "محاضر قانونية أخرى متنوعة",
                    description = "محاضر قانونية ونزاعات عمالية وعقود الموردين المتنوعة للشركة بالمنطقة.",
                    documentData = "مجمل المحاضر والقضايا التابعة للإدارة بالمسوحات الموحدة.",
                    notes = "للاستعمال المكتبي الداخلي.",
                    imagesJson = "legal_minutes_p1,legal_minutes_p2,legal_minutes_p3,legal_minutes_p4,legal_minutes_p5",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g4,
                    title = "عقد إيجار سيارة",
                    description = "عقود إيجار قصيرة وطويلة الأجل للمركبات المؤجرة التابعة لأقسام المبيعات في الشركة.",
                    documentData = "المستأجر: شركة الأغذية الوطنية\nالمركبة: نيسان صني موديل ٢٠٢٥ بعدد ١٥ سيارة مجهزة.",
                    notes = "العقد سارٍ وينتهي في ٢٠٢٧.",
                    imagesJson = "lease_p1,lease_p2,lease_p3,lease_p4,lease_p5,lease_p6",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g4,
                    title = "أخرى",
                    description = "مستندات وتحقيقات فرعية وإرشادية غير مصنفة تندرج تحت القسم القانوني والمحاضر.",
                    documentData = "البيانات الإدارية العامة المأرشفة.",
                    notes = "للاستعراض العام فقط المعتمد والنشط.",
                    imagesJson = "others_p1,others_p2,others_p3,others_p4,others_p5",
                    status = "ACTIVE"
                )
            )

            // Group 5
            repository.insertDocument(
                SecureDocument(
                    groupId = g5,
                    title = "إفراج جمركي للمركبة / مستند إفراج",
                    description = "شهادة إفراج جمركي نهائي من ميناء الملك عبد العزيز الإسلامي بالدمام للشواحن المستوردة.",
                    documentData = "رقم البيان الجمركي: ٣٩٤٨٢١/٢٠٢٦\nمشمول الحاوية: ٢٤ سيارات ومعدات نقل رافعة ArcMate\nالرسوم الجمركية المسددة: ٢٨٠،٠٠٠ ريال سعودي",
                    notes = "موضح بالشهادة براءة ذمة الموانئ التامة والتخليص الضريبي.",
                    imagesJson = "customs_p1,customs_p2,customs_p3,customs_p4,customs_p5,customs_p6,customs_p7",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g5,
                    title = "شهادة بيانات جمركية",
                    description = "شهادة تفصيلية ببلد المنشأ والتعريفة الجمركية والوصف الدقيق للشاحنات عند التخليص.",
                    documentData = "المشمول بضاعة استيراد لوحدات أجهزة الملاحة وحركة الناقلات.",
                    notes = "فحصت كلياً من الجمارك.",
                    imagesJson = "customs_data_p1,customs_data_p2,customs_data_p3,customs_data_p4,customs_data_p5",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g5,
                    title = "خطابات الحظر الجمركي",
                    description = "خطابات الحظر الجمركي المفروضة على التصرف بالمركبات المستوردة قبل مضي المدة القانونية.",
                    documentData = "يمنع بيع أو التصرف بالناقلات لمدة ٣ سنوات وفق بنود الإعفاء الجمركي.",
                    notes = "تحذير هام لمدراء الأفرع من التصرف بالمعدات.",
                    imagesJson = "customs_ban_p1,customs_ban_p2,customs_ban_p3,customs_ban_p4,customs_ban_p5",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g5,
                    title = "خطابات حظر ملكية",
                    description = "خطابات البنوك وشركات التمويل لرهن وحظر نقل ملكية المركبات الممولة.",
                    documentData = "الحظر لمصلحة بنك الراجحي للتمويل والتأجير منتهي بسداد كامل الأقساط.",
                    notes = "يتطلب خطاب فك الرهن النهائي للمطالعة.",
                    imagesJson = "title_ban_p1,title_ban_p2,title_ban_p3,title_ban_p4,title_ban_p5,title_ban_p6",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g5,
                    title = "خطابات الحظر الأخرى",
                    description = "أوامر وخطابات الحظر القضائية أو الحكومية أو الأمانة العامة للوزارة.",
                    documentData = "بيانات حظر تشغيل ناقلات في الأحياء السكنية المغلقة بالرياض.",
                    notes = "مستند سياق تشغيلي هام جداً.",
                    imagesJson = "other_bans_p1,other_bans_p2,other_bans_p3,other_bans_p4,other_bans_p5",
                    status = "CONFIDENTIAL"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g5,
                    title = "بوليصة شحن / شهادة منشأ / فاتورة استيراد",
                    description = "مجموعة مستندات الشحن البحري والجوي وشهادة المنشأ الأوروبية للشاحنات المشتراة.",
                    documentData = "بوليصة الشحن رقم: COSCO-839201A\nميناء الشحن: هامبورغ، ألمانيا - ميناء الوصول: جده.",
                    notes = "جميع النسخ المترجمة والمصدقة متوفرة بالأرشيف.",
                    imagesJson = "shipping_bill_p1,shipping_bill_p2,shipping_bill_p3,shipping_bill_p4,shipping_bill_p5,shipping_bill_p6,shipping_bill_p7,shipping_bill_p8",
                    status = "ACTIVE"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g5,
                    title = "جهاز وزارة النقل الداخلي والبري الخاصة برحلات النقل",
                    description = "خطابات تصاريح تسيير رحلات النقل البري الداخلي الصادرة عن فرع الهيئة العامة للنقل.",
                    documentData = "التصريح برمز: TRN-2026-94821\nالمسار: الرياض - الدمام - جدة والأنحاء الداخلية.",
                    notes = "الترخيص سارٍ طوال العام المالي الجاري.",
                    imagesJson = "transport_auth_p1,transport_auth_p2,transport_auth_p3,transport_auth_p4,transport_auth_p5",
                    status = "ACTIVE"
                )
            )

            // Group 6: No Scan Documents (Blocked Scanning fully)
            repository.insertDocument(
                SecureDocument(
                    groupId = g6,
                    title = "نموذج 251",
                    description = "النموذج السيادي الموحد والخاص بتشغيل المعدات والأفراد. يُمنع إجراء أي عملية Scan له نهائياً.",
                    documentData = "تنبيه أمني: يُحظر نهائياً وبقرار وزاري أرشفة أو مسح أو تصوير هذا النموذج بالماسحات الضوئية أو كاميرات الجوال كإجراء أمان قومي.",
                    notes = "محظور سحب هذه الأوراق كلياً، تظهر البطاقة الحمراء مكانه بالأدلة والرفوف اليدوية.",
                    imagesJson = "", // Completely empty
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g6,
                    title = "استمارة بيانات مركبة",
                    description = "الاستمارات الفنية الأمنية للمركبات التابعة للمنشآت الحيوية في الدولة. يُمنع مسح هذا المستند نهائياً.",
                    documentData = "تنبيه أمني: يُحظر نهائياً أرشفة أو مسح أو تصوير استمارة بيانات مركبة بالماسحات الضوئية لحظر تسريب سعة استنفار الشواحن.",
                    notes = "محظور تماما الأرشفة الرقمية.",
                    imagesJson = "",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g6,
                    title = "نموذج البيئة",
                    description = "النماذج البيئية لتقرير الغازات الكيميائية للمصانع والآليات الحربية أو الاستفزازية. ممنوع من المسح تماما.",
                    documentData = "تنبيه أمني: يمنع تداول أو التقاط صور ممسوحة لنموذج البيئة والوقود تفادياً لتوليد بصمات انبعاث لغير المصرحين أمنياً.",
                    notes = "مستند سري أمني يمنع رفعه.",
                    imagesJson = "",
                    status = "TOP_SECRET"
                )
            )
            repository.insertDocument(
                SecureDocument(
                    groupId = g6,
                    title = "بيان المركبة",
                    description = "البيان الموحد لمالكي الآليات ومدرجات الطوارئ ومواقع الاستراتيجيات. يُمنع إجراء عملية Scan للبيان كلياً.",
                    documentData = "تنبيه أمني: يُحظر نهائياً أرشفة أو مسح أو تصوير بيان المركبة بالماسحات الضوئية لما تحمله من بيانات بالغة الخطورة على مصفوفات الأمان والمواقع الحيوية.",
                    notes = "لا يُسمح إطلاقاً بأرشفة هذا البيان!! يحفظ بالمزنات المانعة للحرائق لغير الرقمنة.",
                    imagesJson = "",
                    status = "TOP_SECRET"
                )
            )

            // Group 7 (Guidelines)
            repository.insertDocument(
                SecureDocument(
                    groupId = g7,
                    title = "دليل تشغيل ArcMate Capture نظام",
                    description = "دليل تحديد الأنواع وضوابط تنظيف الماسحات وحل تفادياً للتجعد المعياري للأوراق.",
                    documentData = "١. نوع الماسح المعتمد: Fujitsu fi-7160\n٢. ضبط الدقة: ٣٠٠ DPI ملون تفادياً للنقاط السوداء.\n٣. فحص الوثائق والتأكد من نقاء الأسطر.\n٤. معايير فرز وتصنيف الأوراق قبل البدء لمنع التعليق الفني بالماكينة.",
                    notes = "دليل معمم على جميع موظفي الفروع للأرشفة.",
                    imagesJson = "guideline1,guideline2,guideline3,guideline4,guideline5,guideline6,guideline7,guideline8,guideline9,guideline10",
                    status = "ACTIVE"
                )
            )
        }

        // Initialize built-in default guide for ArcMate Capture (20 pages)
        val guide = repository.getGuide()
        if (guide == null) {
            repository.saveGuide(
                SystemGuide(
                    id = "arcmate_guide_pdf",
                    pdfUri = null,
                    isUploaded = false,
                    simulatedPagesJson = "page_1,page_2,page_3,page_4,page_5,page_6,page_7,page_8,page_9,page_10," +
                            "page_11,page_12,page_13,page_14,page_15,page_16,page_17,page_18,page_19,page_20"
                )
            )
        }
    }

    // Login Action
    fun login(usernameInput: String, passwordInput: String) {
        viewModelScope.launch {
            _loginError.value = null
            val trimmedUsername = usernameInput.trim()
            val trimmedPassword = passwordInput.trim()
            val user = repository.getUserByUsername(trimmedUsername)
            if (user == null) {
                _loginError.value = "اسم المستخدم غير موجود بالنظام!"
            } else if (!user.isActive) {
                _loginError.value = "هذا الحساب معطل حالياً من قبل مدير النظام!"
            } else if (!user.passwordHash.equals(trimmedPassword, ignoreCase = true)) {
                _loginError.value = "كلمة المرور غير صحيحة، يرجى إعادة المحاولة."
            } else {
                _currentUser.value = user
                _loginError.value = null
                navigateTo(Screen.Dashboard)
            }
        }
    }

    fun logout() {
        _currentUser.value = null
        // Clear back-stack and navigate to Login
        _navigationStack.value = listOf(Screen.Login)
    }

    // Logs access to a Document
    fun logDocumentAccess(document: SecureDocument) {
        val u = _currentUser.value ?: return
        viewModelScope.launch {
            repository.insertLog(
                AccessLog(
                    documentId = document.id,
                    documentTitle = document.title,
                    username = u.username,
                    fullName = u.fullName,
                    email = u.email,
                    timestamp = System.currentTimeMillis()
                )
            )
            uploadToCloudSilent()
        }
    }

    // Filtered Documents helper
    fun getFilteredDocuments(groupId: Int? = null): StateFlow<List<SecureDocument>> {
        return combine(allDocuments, searchQuery) { docs, query ->
            val folderDocs = if (groupId != null) docs.filter { it.groupId == groupId } else docs
            if (query.isBlank()) {
                folderDocs
            } else {
                folderDocs.filter {
                    it.title.contains(query, ignoreCase = true) ||
                    it.description.contains(query, ignoreCase = true) ||
                    it.documentData.contains(query, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    // Admin Panel Document operations
    fun saveDocument(
        groupId: Int,
        title: String,
        description: String,
        documentData: String,
        notes: String,
        imagesJson: String,
        status: String
    ) {
        viewModelScope.launch {
            val existing = selectedDocForEdit.value
            if (existing != null) {
                repository.updateDocument(
                    existing.copy(
                        groupId = groupId,
                        title = title,
                        description = description,
                        documentData = documentData,
                        notes = notes,
                        imagesJson = imagesJson,
                        status = status
                    )
                )
            } else {
                repository.insertDocument(
                    SecureDocument(
                        groupId = groupId,
                        title = title,
                        description = description,
                        documentData = documentData,
                        notes = notes,
                        imagesJson = imagesJson,
                        status = status
                    )
                )
            }
            selectedDocForEdit.value = null
            uploadToCloudSilent()
        }
    }

    // Allows users to add multiple images to a specific document
    fun addImageToDocument(document: SecureDocument, simImageName: String) {
        viewModelScope.launch {
            val updatedImages = if (document.imagesJson.isBlank()) {
                simImageName
            } else {
                "${document.imagesJson},$simImageName"
            }
            repository.updateDocument(document.copy(imagesJson = updatedImages))
            uploadToCloudSilent()
        }
    }

    // Allows users to remove images
    fun removeImageFromDocument(document: SecureDocument, index: Int) {
        viewModelScope.launch {
            val list = document.imagesJson.split(",").filter { it.isNotBlank() }.toMutableList()
            if (index in list.indices) {
                list.removeAt(index)
                val updatedImages = list.joinToString(",")
                repository.updateDocument(document.copy(imagesJson = updatedImages))
                uploadToCloudSilent()
            }
        }
    }

    fun deleteDocument(id: Int) {
        viewModelScope.launch {
            repository.deleteDocument(id)
            uploadToCloudSilent()
        }
    }

    // Admin Group operations
    fun saveGroup(name: String, description: String) {
        viewModelScope.launch {
            val existing = selectedGroupForEdit.value
            if (existing != null) {
                // update
                repository.insertGroup(existing.copy(name = name, description = description))
            } else {
                // create
                repository.insertGroup(DocGroup(name = name, description = description, iconName = "folder_open"))
            }
            selectedGroupForEdit.value = null
            uploadToCloudSilent()
        }
    }

    fun deleteGroup(id: Int) {
        viewModelScope.launch {
            repository.deleteGroup(id)
            uploadToCloudSilent()
        }
    }

    // Admin User operations
    fun saveUser(
        username: String,
        fullName: String,
        email: String,
        accountNumber: String,
        passwordPlain: String,
        role: String,
        isActive: Boolean
    ) {
        viewModelScope.launch {
            val u = SecureUser(
                username = username,
                fullName = fullName,
                email = email,
                accountNumber = accountNumber,
                passwordHash = passwordPlain,
                role = role,
                isActive = isActive
            )
            repository.insertUser(u)
            selectedUserForEdit.value = null
            uploadToCloudSilent()
        }
    }

    fun deleteUser(user: SecureUser) {
        viewModelScope.launch {
            repository.deleteUser(user)
            uploadToCloudSilent()
        }
    }

    // PDF Manual operations
    fun uploadPDFManual(simulatedPdfName: String) {
        viewModelScope.launch {
            val current = repository.getGuide() ?: SystemGuide()
            repository.saveGuide(
                current.copy(
                    pdfUri = simulatedPdfName,
                    isUploaded = true,
                    simulatedPagesJson = "custom_page_1,custom_page_2,custom_page_3,custom_page_4,custom_page_5"
                )
            )
        }
    }

    fun uploadRealPDFManual(uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val file = java.io.File(context.filesDir, "arcmate_guide.pdf")
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    file.outputStream().use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
                val current = repository.getGuide() ?: SystemGuide()
                repository.saveGuide(
                    current.copy(
                        pdfUri = "arcmate_guide.pdf",
                        isUploaded = true,
                        simulatedPagesJson = null
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun resetPDFManual() {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val file = java.io.File(context.filesDir, "arcmate_guide.pdf")
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            repository.saveGuide(
                SystemGuide(
                    id = "arcmate_guide_pdf",
                    pdfUri = null,
                    isUploaded = false,
                    simulatedPagesJson = null
                )
            )
        }
    }

    fun addOrUpdateDocumentFieldRow(document: SecureDocument, row: DocumentFieldRow) {
        viewModelScope.launch {
            val list = getDocumentFieldRows(document).toMutableList()
            list.removeAll { it.id == row.id }
            list.add(row)
            val updatedJson = Json.encodeToString(list)
            repository.updateDocument(document.copy(fieldsJson = updatedJson))
            uploadToCloudSilent()
        }
    }

    fun removeDocumentFieldRow(document: SecureDocument, rowId: String) {
        viewModelScope.launch {
            val list = getDocumentFieldRows(document).toMutableList()
            list.removeAll { it.id == rowId }
            val updatedJson = Json.encodeToString(list)
            repository.updateDocument(document.copy(fieldsJson = updatedJson))
            uploadToCloudSilent()
        }
    }

    fun getDocumentFieldRows(document: SecureDocument): List<DocumentFieldRow> {
        val jsonStr = document.fieldsJson
        if (jsonStr.isNullOrBlank()) return emptyList()
        return try {
            Json.decodeFromString<List<DocumentFieldRow>>(jsonStr)
        } catch (e: Exception) {
            emptyList()
        }
    }
}
