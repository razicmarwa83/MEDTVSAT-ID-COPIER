package com.medtvsat.idcopier

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import java.io.ByteArrayOutputStream

class MainActivity : ComponentActivity() {
    private val startOffset = 0x7FFE0
    private val byteCount = 32
    private var sourceUri: Uri? = null
    private var targetUri: Uri? = null
    private var sourceName = "لم يتم اختيار الملف"
    private var targetName = "لم يتم اختيار الملف"
    private var outputBytes: ByteArray? = null
    private lateinit var sourceLabel: TextView
    private lateinit var targetLabel: TextView
    private lateinit var statusLabel: TextView
    private lateinit var compareLabel: TextView

    private val pickSource = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            sourceUri = uri
            sourceName = displayName(uri)
            sourceLabel.text = "الملف الأصلي: $sourceName"
            setStatus("تم اختيار الملف الأصلي")
        }
    }
    private val pickTarget = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            targetUri = uri
            targetName = displayName(uri)
            targetLabel.text = "الملف الهدف: $targetName"
            setStatus("تم اختيار الملف الهدف")
        }
    }
    private val saveOutput = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            val bytes = outputBytes
            if (bytes == null) {
                setStatus("لا توجد بيانات جاهزة للحفظ")
                return@registerForActivityResult
            }
            try {
                contentResolver.openOutputStream(uri, "w")!!.use { it.write(bytes) }
                setStatus("تم حفظ الملف المعدّل بنجاح")
                Toast.makeText(this, "تم حفظ الملف", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                setStatus("فشل الحفظ: ${e.message}")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        val navy = Color.rgb(5, 12, 35)
        val blue = Color.rgb(20, 100, 220)
        val cyan = Color.rgb(105, 210, 255)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 26, 20, 24)
            setBackgroundColor(navy)
            layoutDirection = LinearLayout.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val title = TextView(this).apply {
            text = "◉ MEDTVSAT"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "ID COPIER"
            textSize = 22f
            setTextColor(cyan)
            gravity = Gravity.CENTER
        }
        val description = TextView(this).apply {
            text = "نقل 32 بايت من الملف الأصلي إلى الملف الهدف"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 22)
        }
        sourceLabel = makeLabel("الملف الأصلي: $sourceName")
        targetLabel = makeLabel("الملف الهدف: $targetName")
        val sourceButton = makeButton("اختيار الملف الأصلي", blue) { pickSource.launch(arrayOf("*/*")) }
        val targetButton = makeButton("اختيار الملف الهدف", blue) { pickTarget.launch(arrayOf("*/*")) }
        compareLabel = makeLabel("START (HEX): 0007FFE0     END (HEX): 0007FFFF     SIZE: 32 BYTES")
        val copyButton = makeButton("نسخ HEX ID + تعديل", Color.rgb(20, 165, 85)) { prepareCopy() }
        val saveButton = makeButton("حفظ الملف المعدّل", blue) {
            if (outputBytes == null) setStatus("اختر الملفين ثم اضغط نسخ HEX ID أولاً")
            else saveOutput.launch("MEDTVSAT_ID_MODIFIED.bin")
        }
        statusLabel = makeLabel("جاهز - اختر الملف الأصلي والملف الهدف")
        statusLabel.setTextColor(Color.rgb(130, 255, 190))

        listOf(title, subtitle, description, sourceLabel, sourceButton, targetLabel,
            targetButton, compareLabel, copyButton, saveButton, statusLabel).forEach {
            content.addView(it, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 })
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun makeLabel(textValue: String) = TextView(this).apply {
        text = textValue
        textSize = 14f
        setTextColor(Color.WHITE)
        setPadding(14, 14, 14, 14)
        setBackgroundColor(Color.rgb(13, 35, 75))
        gravity = Gravity.CENTER
    }

    private fun makeButton(textValue: String, color: Int, action: () -> Unit) = Button(this).apply {
        text = textValue
        textSize = 16f
        setTextColor(Color.WHITE)
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(color))
        setOnClickListener { action() }
    }

    private fun prepareCopy() {
        val s = sourceUri
        val t = targetUri
        if (s == null || t == null) {
            setStatus("يرجى اختيار الملف الأصلي والملف الهدف أولاً")
            return
        }
        try {
            val source = readAll(s)
            val target = readAll(t)
            if (source.size < startOffset + byteCount) {
                setStatus("الملف الأصلي أصغر من العنوان المطلوب")
                return
            }
            if (target.size < startOffset + byteCount) {
                setStatus("الملف الهدف أصغر من العنوان المطلوب")
                return
            }
            val modified = target.copyOf()
            System.arraycopy(source, startOffset, modified, startOffset, byteCount)
            outputBytes = modified
            val hex = modified.copyOfRange(startOffset, startOffset + byteCount)
                .joinToString(" ") { "%02X".format(it) }
            setStatus("تم نقل 32 بايت بنجاح. البيانات: $hex")
        } catch (e: Exception) {
            setStatus("تعذر قراءة الملفات: ${e.message}")
        }
    }

    private fun readAll(uri: Uri): ByteArray {
        contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "تعذر فتح الملف" }
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
            }
            return out.toByteArray()
        }
    }

    private fun displayName(uri: Uri): String = uri.lastPathSegment ?: "ملف BIN"

    private fun setStatus(message: String) {
        statusLabel.text = message
    }
}
