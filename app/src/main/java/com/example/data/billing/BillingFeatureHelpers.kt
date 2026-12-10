package com.example.data.billing

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.BillingCategory
import com.example.data.model.BillingInvoice
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentMethod
import com.example.data.model.BillingPaymentStatus
import com.example.data.model.BillingStatus
import com.example.data.model.BillingSummary
import com.example.data.model.BillingTariffPreset
import com.example.data.model.SchoolBillingConfig
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object BillingFeatureHelpers {

    val DEFAULT_TARIFF_PRESETS = listOf(
        BillingTariffPreset(
            id = "preset_spp",
            category = BillingCategory.SPP.name,
            title = "SPP Bulanan",
            amount = 150000L,
            allowInstallment = false
        ),
        BillingTariffPreset(
            id = "preset_gedung",
            category = BillingCategory.UANG_GEDUNG.name,
            title = "Uang Gedung / DPP Tahunan",
            amount = 750000L,
            allowInstallment = true
        ),
        BillingTariffPreset(
            id = "preset_lks",
            category = BillingCategory.BUKU_SERAGAM.name,
            title = "Paket LKS & Buku Semester",
            amount = 185000L,
            allowInstallment = false
        ),
        BillingTariffPreset(
            id = "preset_seragam",
            category = BillingCategory.BUKU_SERAGAM.name,
            title = "Seragam Olahraga & Atribut",
            amount = 220000L,
            allowInstallment = true
        ),
        BillingTariffPreset(
            id = "preset_kegiatan",
            category = BillingCategory.IURAN.name,
            title = "Iuran Study Tour & Kegiatan P5",
            amount = 125000L,
            allowInstallment = true
        ),
        BillingTariffPreset(
            id = "preset_ujian",
            category = BillingCategory.UJIAN.name,
            title = "Administrasi Ujian / Asesmen",
            amount = 75000L,
            allowInstallment = false
        )
    )

    fun currentMonthPeriodKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun defaultDueDateForPeriod(periodKey: String, dayOfMonth: Int = 10): String {
        val clean = periodKey.trim()
        if (Regex("^\\d{4}-\\d{2}$").matches(clean)) {
            return "$clean-${dayOfMonth.coerceIn(1, 28).toString().padStart(2, '0')}"
        }
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, 14)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun formatPeriodLabel(periodKey: String): String {
        val clean = periodKey.trim()
        if (clean.isBlank()) return "-"
        val parts = clean.split("-")
        if (parts.size == 2) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            if (y != null && m != null) {
                val cal = Calendar.getInstance().apply {
                    clear()
                    set(y, (m - 1).coerceIn(0, 11), 1)
                }
                return SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID")).format(cal.time)
            }
        }
        return clean
    }

    fun formatDateIdShort(dateKey: String): String {
        val clean = dateKey.trim()
        if (clean.isBlank()) return "-"
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = parser.parse(clean.take(10)) ?: return clean
            SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(parsed)
        }.getOrDefault(clean)
    }

    fun formatRupiahId(amount: Long): String {
        val fmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
        return "Rp ${fmt.format(amount)}"
    }

    fun generateReceiptNumber(sequenceHint: Int = 0): String {
        val yyyymm = SimpleDateFormat("yyyyMM", Locale.US).format(Date())
        val suffix = if (sequenceHint > 0) {
            sequenceHint.toString().padStart(4, '0')
        } else {
            ((System.currentTimeMillis() % 9000) + 1000).toString()
        }
        return "KWT/$yyyymm/$suffix"
    }

    fun encodeTariffsJson(tariffs: List<BillingTariffPreset>): String {
        val arr = JSONArray()
        tariffs.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("category", t.category)
                    .put("title", t.title)
                    .put("amount", t.amount)
                    .put("allowInstallment", t.allowInstallment)
            )
        }
        return arr.toString()
    }

    fun decodeTariffsJson(raw: String?): List<BillingTariffPreset> {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return DEFAULT_TARIFF_PRESETS
        return runCatching {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim()
                    if (title.isBlank()) continue
                    add(
                        BillingTariffPreset(
                            id = o.optString("id", "preset_$i"),
                            category = o.optString("category", BillingCategory.IURAN.name),
                            title = title,
                            amount = o.optLong("amount", 0L).coerceAtLeast(0L),
                            allowInstallment = o.optBoolean("allowInstallment", false)
                        )
                    )
                }
            }.ifEmpty { DEFAULT_TARIFF_PRESETS }
        }.getOrDefault(DEFAULT_TARIFF_PRESETS)
    }

    fun effectiveInvoiceStatus(
        invoice: BillingInvoice,
        paymentsForInvoice: List<BillingPayment>
    ): BillingStatus {
        if (invoice.status == BillingStatus.EXEMPT.name) return BillingStatus.EXEMPT
        if (invoice.remainingAmount <= 0L) return BillingStatus.PAID
        val hasPendingPayment = paymentsForInvoice.any { it.status == BillingPaymentStatus.PENDING.name }
        if (hasPendingPayment) return BillingStatus.PENDING_VERIFY
        if (invoice.paidAmount > 0L) return BillingStatus.PARTIAL
        return BillingStatus.UNPAID
    }

    fun computeBillingSummary(
        invoices: List<BillingInvoice>,
        payments: List<BillingPayment>
    ): BillingSummary {
        val paymentsByInvoice = payments.groupBy { it.invoiceId }
        var totalCollected = 0L
        var totalRemaining = 0L
        var paidCount = 0
        var unpaidCount = 0

        invoices.forEach { inv ->
            val st = effectiveInvoiceStatus(inv, paymentsByInvoice[inv.id].orEmpty())
            totalCollected += inv.paidAmount.coerceAtLeast(0L)
            if (st == BillingStatus.PAID || st == BillingStatus.EXEMPT) {
                paidCount++
            } else {
                unpaidCount++
                totalRemaining += inv.remainingAmount
            }
        }
        val pendingVerify = payments.count { it.status == BillingPaymentStatus.PENDING.name }
        return BillingSummary(
            totalCollected = totalCollected,
            totalUnpaidRemaining = totalRemaining,
            pendingVerifyCount = pendingVerify,
            paidInvoicesCount = paidCount,
            unpaidInvoicesCount = unpaidCount
        )
    }

    fun buildBillingWhatsAppReminder(
        schoolName: String,
        studentName: String,
        className: String,
        unpaidInvoices: List<BillingInvoice>,
        config: SchoolBillingConfig?
    ): String {
        val total = unpaidInvoices.sumOf { it.remainingAmount }
        val customIntro = config?.reminderTemplate?.trim().orEmpty()
        return buildString {
            append("Assalamu'alaikum Wr. Wb. / Salam Sejahtera,\n")
            if (customIntro.isNotBlank()) {
                append(customIntro).append("\n\n")
            } else {
                append("Menginformasikan rincian administrasi sekolah ananda *$studentName* ($className) di *$schoolName*:\n\n")
            }
            unpaidInvoices.take(8).forEachIndexed { idx, inv ->
                val dueInfo = inv.dueDateKey.takeIf { it.isNotBlank() }?.let { " (Jatuh tempo ${formatDateIdShort(it)})" }.orEmpty()
                append("${idx + 1}. ${inv.title}: *${formatRupiahId(inv.remainingAmount)}*$dueInfo\n")
            }
            if (unpaidInvoices.size > 8) {
                append("...dan ${unpaidInvoices.size - 8} tagihan lainnya.\n")
            }
            append("\n*Total Kekurangan: ${formatRupiahId(total)}*\n")
            if (config != null && config.bankName.isNotBlank() && config.accountNumber.isNotBlank()) {
                append("\nPembayaran dapat melalui Transfer:\n")
                append("${config.bankName} • ${config.accountNumber}\n")
                if (config.accountHolder.isNotBlank()) {
                    append("a.n. ${config.accountHolder}\n")
                }
            }
            append("\nMohon unggah bukti transfer melalui aplikasi *Portal Sekolah* pada menu Keuangan -> Tagihan & SPP. Terima kasih.")
        }
    }

    fun openWhatsAppShare(context: Context, phoneRaw: String, message: String): Result<Unit> = runCatching {
        val digits = phoneRaw.filter { it.isDigit() }.let {
            when {
                it.startsWith("0") -> "62${it.drop(1)}"
                it.startsWith("62") -> it
                it.isNotBlank() -> "62$it"
                else -> ""
            }
        }
        val encoded = Uri.encode(message)
        val url = if (digits.isNotBlank()) "https://wa.me/$digits?text=$encoded" else "https://wa.me/?text=$encoded"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }

    fun buildLiaisonReminderContent(
        invoice: BillingInvoice,
        config: SchoolBillingConfig?
    ): Pair<String, String> {
        val title = "Pengingat Pembayaran: ${invoice.title}"
        val content = buildString {
            append("Yth. Bapak/Ibu Wali dari ${invoice.studentName},\n\n")
            append("Mengingatkan tagihan *${invoice.title}* (${BillingCategory.fromRaw(invoice.category).label}) sebesar *${formatRupiahId(invoice.remainingAmount)}*")
            if (invoice.dueDateKey.isNotBlank()) {
                append(" dengan batas waktu ${formatDateIdShort(invoice.dueDateKey)}")
            }
            append(".\n")
            if (config != null && config.bankName.isNotBlank() && config.accountNumber.isNotBlank()) {
                append("Rekening sekolah: ${config.bankName} ${config.accountNumber} a.n. ${config.accountHolder}.\n")
            }
            append("Pembayaran & unggah bukti transfer dapat dilakukan langsung di tab Keuangan pada aplikasi Portal Sekolah.")
        }
        return title to content
    }
}

/**
 * Local offline & 404 fallback store for Billing Config, Invoices, and Payments
 * keyed per schoolId so teachers & parents have seamless UX even before server migration.
 */
object BillingLocalStore {
    private const val PREFS_NAME = "portal_billing_local_store"

    private fun keySuffix(schoolId: String): String =
        schoolId.trim().ifBlank { "local_default" }

    fun saveConfig(context: Context, schoolId: String, config: SchoolBillingConfig) {
        val json = JSONObject()
            .put("id", config.id)
            .put("userId", config.userId)
            .put("schoolId", config.schoolId)
            .put("schoolCode", config.schoolCode)
            .put("bankName", config.bankName)
            .put("accountNumber", config.accountNumber)
            .put("accountHolder", config.accountHolder)
            .put("qrisImageUrl", config.qrisImageUrl.orEmpty())
            .put("defaultSppAmount", config.defaultSppAmount)
            .put("tariffsJson", BillingFeatureHelpers.encodeTariffsJson(config.tariffs))
            .put("reminderTemplate", config.reminderTemplate)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("cfg_${keySuffix(schoolId)}", json.toString())
            .apply()
    }

    fun loadConfig(context: Context, schoolId: String): SchoolBillingConfig? {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("cfg_${keySuffix(schoolId)}", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            SchoolBillingConfig(
                id = o.optString("id"),
                userId = o.optString("userId"),
                schoolId = o.optString("schoolId", schoolId),
                schoolCode = o.optString("schoolCode"),
                bankName = o.optString("bankName"),
                accountNumber = o.optString("accountNumber"),
                accountHolder = o.optString("accountHolder"),
                qrisImageUrl = o.optString("qrisImageUrl").takeIf { it.isNotBlank() },
                defaultSppAmount = o.optLong("defaultSppAmount", 150000L),
                tariffs = BillingFeatureHelpers.decodeTariffsJson(o.optString("tariffsJson")),
                reminderTemplate = o.optString("reminderTemplate")
            )
        }.getOrNull()
    }

    fun saveInvoices(context: Context, schoolId: String, invoices: List<BillingInvoice>) {
        val arr = JSONArray()
        invoices.forEach { inv ->
            arr.put(
                JSONObject()
                    .put("id", inv.id)
                    .put("userId", inv.userId)
                    .put("schoolId", inv.schoolId)
                    .put("schoolCode", inv.schoolCode)
                    .put("studentId", inv.studentId)
                    .put("studentName", inv.studentName)
                    .put("category", inv.category)
                    .put("title", inv.title)
                    .put("periodKey", inv.periodKey)
                    .put("dueDateKey", inv.dueDateKey)
                    .put("amount", inv.amount)
                    .put("discountAmount", inv.discountAmount)
                    .put("discountReason", inv.discountReason)
                    .put("paidAmount", inv.paidAmount)
                    .put("allowInstallment", inv.allowInstallment)
                    .put("status", inv.status)
                    .put("notes", inv.notes)
                    .put("createdAt", inv.createdAt ?: 0L)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("inv_${keySuffix(schoolId)}", arr.toString())
            .apply()
    }

    fun loadInvoices(context: Context, schoolId: String): List<BillingInvoice> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("inv_${keySuffix(schoolId)}", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        BillingInvoice(
                            id = o.optString("id"),
                            userId = o.optString("userId"),
                            schoolId = o.optString("schoolId"),
                            schoolCode = o.optString("schoolCode"),
                            studentId = o.optString("studentId"),
                            studentName = o.optString("studentName"),
                            category = o.optString("category", BillingCategory.SPP.name),
                            title = o.optString("title"),
                            periodKey = o.optString("periodKey"),
                            dueDateKey = o.optString("dueDateKey"),
                            amount = o.optLong("amount", 0L),
                            discountAmount = o.optLong("discountAmount", 0L),
                            discountReason = o.optString("discountReason"),
                            paidAmount = o.optLong("paidAmount", 0L),
                            allowInstallment = o.optBoolean("allowInstallment", false),
                            status = o.optString("status", BillingStatus.UNPAID.name),
                            notes = o.optString("notes"),
                            createdAt = o.optLong("createdAt", 0L).takeIf { it > 0L }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePayments(context: Context, schoolId: String, payments: List<BillingPayment>) {
        val arr = JSONArray()
        payments.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("userId", p.userId)
                    .put("teacherUserId", p.teacherUserId)
                    .put("schoolId", p.schoolId)
                    .put("schoolCode", p.schoolCode)
                    .put("invoiceId", p.invoiceId)
                    .put("studentId", p.studentId)
                    .put("studentName", p.studentName)
                    .put("amount", p.amount)
                    .put("method", p.method)
                    .put("status", p.status)
                    .put("receiptNumber", p.receiptNumber)
                    .put("payerName", p.payerName)
                    .put("proofImageUrl", p.proofImageUrl.orEmpty())
                    .put("notes", p.notes)
                    .put("rejectionReason", p.rejectionReason)
                    .put("verifiedBy", p.verifiedBy)
                    .put("paidAtKey", p.paidAtKey)
                    .put("createdAt", p.createdAt ?: 0L)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("pay_${keySuffix(schoolId)}", arr.toString())
            .apply()
    }

    fun loadPayments(context: Context, schoolId: String): List<BillingPayment> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("pay_${keySuffix(schoolId)}", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        BillingPayment(
                            id = o.optString("id"),
                            userId = o.optString("userId"),
                            teacherUserId = o.optString("teacherUserId"),
                            schoolId = o.optString("schoolId"),
                            schoolCode = o.optString("schoolCode"),
                            invoiceId = o.optString("invoiceId"),
                            studentId = o.optString("studentId"),
                            studentName = o.optString("studentName"),
                            amount = o.optLong("amount", 0L),
                            method = o.optString("method", BillingPaymentMethod.TUNAI.name),
                            status = o.optString("status", BillingPaymentStatus.VERIFIED.name),
                            receiptNumber = o.optString("receiptNumber"),
                            payerName = o.optString("payerName"),
                            proofImageUrl = o.optString("proofImageUrl").takeIf { it.isNotBlank() },
                            notes = o.optString("notes"),
                            rejectionReason = o.optString("rejectionReason"),
                            verifiedBy = o.optString("verifiedBy"),
                            paidAtKey = o.optString("paidAtKey"),
                            createdAt = o.optLong("createdAt", 0L).takeIf { it > 0L }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
