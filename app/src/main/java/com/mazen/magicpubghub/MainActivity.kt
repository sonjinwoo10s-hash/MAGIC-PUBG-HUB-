package com.mazen.magicpubghub

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.documentfile.provider.DocumentFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val requestUsbTree = 4101
    private var usbRoot: DocumentFile? = null
    private lateinit var status: TextView
    private lateinit var details: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        val saved = getPreferences(MODE_PRIVATE).getString("usb_tree_uri", null)
        if (saved != null) {
            runCatching {
                val uri = Uri.parse(saved)
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                usbRoot = DocumentFile.fromTreeUri(this, uri)
                updateStatus("تم العثور على مسار USB محفوظ. اضغط اختبار USB.")
            }.onFailure { updateStatus("أعد اختيار مجلد USB لمنح الإذن من جديد.") }
        }
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 44, 36, 36)
            setBackgroundColor(Color.rgb(12, 15, 23))
        }
        fun heading(text: String, size: Float): TextView = TextView(this).apply {
            this.text = text; textSize = size; setTextColor(Color.WHITE)
            setPadding(0, 12, 0, 12)
        }
        layout.addView(heading("MAGIC PUBG HUB", 27f))
        layout.addView(heading("EXTREME USB • V1", 15f))
        status = heading("USB غير متصل. اختر مجلد الفلاشة للبدء.", 16f)
        layout.addView(status)
        val choose = button("اختيار مجلد USB") { chooseUsbFolder() }
        layout.addView(choose)
        layout.addView(button("اختبار القراءة والكتابة وإنشاء المجلدات") { runUsbTest() })
        layout.addView(button("عرض معلومات النظام") { showDeviceInfo() })
        layout.addView(button("حول حدود النظام") {
            details.text = "الفلاشة تخزين خارجي سلبي؛ التابلت هو الذي يشغّل التطبيق. لا يقرأ التطبيق ذاكرة PUBG ولا يعدّل ملفات اللعبة أو يتحكم فيها. Shizuku ليس Root، وأي تكامل مستقبلي يحتاج إذنًا واضحًا."
        })
        details = heading("لم يتم إجراء اختبار USB بعد.", 14f)
        layout.addView(details)
        layout.addView(heading("الوحدات المخطط لها", 18f))
        layout.addView(heading("• ملفات حساسية يحررها المستخدم\n• تدريبات لمس وجيروسكوب مستقلة\n• ملاحظات مراجعة Replay يضيفها المستخدم\n• نسخ احتياطي وتصدير\n• أدوات فحص معلومات الجهاز المتاحة عبر Android", 14f))
        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun chooseUsbFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, requestUsbTree)
    }

    @Deprecated("Deprecated by Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestUsbTree && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val flags = (data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
            runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
            getPreferences(MODE_PRIVATE).edit().putString("usb_tree_uri", uri.toString()).apply()
            usbRoot = DocumentFile.fromTreeUri(this, uri)
            updateStatus("تم اختيار مجلد USB. اضغط اختبار USB للتحقق الفعلي.")
        }
    }

    private fun runUsbTest() {
        val root = usbRoot
        if (root == null || !root.canWrite()) {
            updateStatus("لا يوجد إذن كتابة. اختر مجلد الفلاشة مرة أخرى.")
            return
        }
        try {
            val hub = root.findFile("MAGIC-PUBG-HUB") ?: root.createDirectory("MAGIC-PUBG-HUB")
                ?: error("تعذر إنشاء مجلد المشروع")
            val folders = listOf("CORE", "PROFILES", "BACKUPS", "REPLAYS", "EXPORTS", "LOGS")
            folders.forEach { if (hub.findFile(it) == null) hub.createDirectory(it) }
            val test = hub.findFile("usb-self-test.txt") ?: hub.createFile("text/plain", "usb-self-test.txt")
                ?: error("تعذر إنشاء ملف الاختبار")
            contentResolver.openOutputStream(test.uri, "wt")!!.bufferedWriter().use {
                it.write("MAGIC PUBG HUB USB test\n")
                it.write("Timestamp: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}\n")
                it.write("Write/read check passed if this file can be read back.\n")
            }
            val readBack = contentResolver.openInputStream(test.uri)!!.bufferedReader().use { it.readText() }
            val profileDir = hub.findFile("PROFILES")!!
            val profile = profileDir.findFile("sample-profile.json")
                ?: profileDir.createFile("application/json", "sample-profile.json")
            profile?.let {
                contentResolver.openOutputStream(it.uri, "wt")!!.bufferedWriter().use { writer ->
                    writer.write("{\n  \"name\": \"Default\",\n  \"mode\": \"touch-and-gyro\",\n  \"note\": \"User-editable practice profile; not injected into PUBG.\"\n}\n")
                }
            }
            updateStatus("اختبار USB ناجح: تم إنشاء المجلدات وكتابة الملف وقراءته.")
            details.text = "المجلد: ${hub.name}\nالمجلدات: ${folders.joinToString()}\nنتيجة القراءة: ${if (readBack.contains("USB test")) "ناجحة" else "غير مؤكدة"}\nالسعة المتاحة لا يمكن قياسها بدقة عبر كل مزودي USB."
        } catch (e: Exception) {
            updateStatus("فشل اختبار USB: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }

    private fun showDeviceInfo() {
        details.text = "Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})\\nالجهاز: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\\nالتطبيق لا يستنتج أداء PUBG أو FPS من هذه المعلومات."
    }

    private fun updateStatus(message: String) { status.text = message }
}
