package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSenderRole
import com.example.data.model.ChatThread
import com.example.data.model.GradeRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.Student
import com.example.data.model.TeacherProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PortalRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Guru harus masuk dengan akun Google terlebih dahulu.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logSnapshotErrors(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- Real-time Observation Flows ---

    fun observeTeacherProfile(uid: String): Flow<TeacherProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(TeacherProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logSnapshotErrors(OperationType.GET, path, uid)
        )
    }

    fun observeStudents(uid: String): Flow<List<Student>> = flow {
        val path = "users/$uid/students"
        emitAll(
            userDoc(uid).collection("students")
                .orderBy("name", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeGrades(uid: String): Flow<List<GradeRecord>> = flow {
        val path = "users/$uid/grades"
        emitAll(
            userDoc(uid).collection("grades")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(GradeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAttendance(uid: String, dateKey: String): Flow<List<AttendanceRecord>> = flow {
        val path = "users/$uid/attendance"
        emitAll(
            userDoc(uid).collection("attendance")
                .whereEqualTo("dateKey", dateKey)
                .snapshots()
                .map { it.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeSavingsTransactions(uid: String): Flow<List<SavingsTransaction>> = flow {
        val path = "users/$uid/savings"
        emitAll(
            userDoc(uid).collection("savings")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(SavingsTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeLiaisonNotes(uid: String): Flow<List<LiaisonNote>> = flow {
        val path = "users/$uid/liaisonNotes"
        emitAll(
            userDoc(uid).collection("liaisonNotes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(LiaisonNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeCalendarNotes(uid: String): Flow<List<CalendarNote>> = flow {
        val path = "users/$uid/calendarNotes"
        emitAll(
            userDoc(uid).collection("calendarNotes")
                .orderBy("dateKey", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(CalendarNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeChatThreads(uid: String): Flow<List<ChatThread>> = flow {
        val path = "users/$uid/chatThreads"
        emitAll(
            userDoc(uid).collection("chatThreads")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeChatMessages(uid: String, threadId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$uid/chatThreads/$threadId/messages"
        emitAll(
            userDoc(uid).collection("chatThreads").document(threadId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logSnapshotErrors(OperationType.LIST, path, uid)
        )
    }

    // --- Profile Management ---

    suspend fun ensureTeacherProfile(
        displayName: String,
        email: String?,
        schoolName: String = "SDN Nusantara 01",
        className: String = "Kelas 5A"
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Guru Pengajar" }.take(80)
                val safeEmail = email?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "schoolName" to schoolName.trim().ifBlank { "SDN Nusantara 01" }.take(100),
                    "className" to className.trim().ifBlank { "Kelas 5A" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) {
                    payload["email"] = safeEmail
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateClassInfo(displayName: String, schoolName: String, className: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            val cleanSchool = schoolName.trim().take(100)
            val cleanClass = className.trim().take(40)
            require(cleanName.isNotEmpty() && cleanSchool.isNotEmpty() && cleanClass.isNotEmpty()) {
                "Nama guru, sekolah, dan kelas wajib diisi."
            }
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "displayName" to cleanName,
                    "schoolName" to cleanSchool,
                    "className" to cleanClass,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Student CRUD ---

    suspend fun addStudent(
        name: String,
        nis: String,
        className: String,
        parentName: String,
        initialSavings: Long = 0L
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanNis = nis.trim().take(30)
            val cleanClass = className.trim().take(40)
            val cleanParent = parentName.trim().take(80)
            require(cleanName.isNotEmpty() && cleanNis.isNotEmpty() && cleanClass.isNotEmpty() && cleanParent.isNotEmpty()) {
                "Semua data siswa dan orang tua wajib diisi."
            }
            require(initialSavings in 0L..1_000_000_000L) {
                "Saldo awal tidak valid."
            }

            val studentRef = userDoc(uid).collection("students").document()
            docPath = studentRef.path
            val threadRef = userDoc(uid).collection("chatThreads").document("thread_${studentRef.id}")

            val batch = db.batch()
            batch.set(
                studentRef,
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "nis" to cleanNis,
                    "className" to cleanClass,
                    "parentName" to cleanParent,
                    "attendanceToday" to AttendanceStatus.BELUM.name,
                    "savingsBalance" to initialSavings,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                threadRef,
                mapOf(
                    "userId" to uid,
                    "studentId" to studentRef.id,
                    "studentName" to cleanName,
                    "parentName" to cleanParent,
                    "lastMessage" to "Ruang komunikasi akademik dibuka.",
                    "unreadCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Attendance ---

    suspend fun markAttendance(
        student: Student,
        dateKey: String,
        status: AttendanceStatus,
        note: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance"
        return try {
            val uid = requireUserId()
            require(status != AttendanceStatus.BELUM) { "Pilih status kehadiran yang valid." }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) { "Format tanggal tidak valid." }

            val attendanceId = "${dateKey}_${student.id}"
            val attRef = userDoc(uid).collection("attendance").document(attendanceId)
            val studentRef = userDoc(uid).collection("students").document(student.id)
            docPath = attRef.path

            val exists = attRef.get().await().exists()
            val cleanNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            val batch = db.batch()
            if (exists) {
                val updateMap = mutableMapOf<String, Any>(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote != null) updateMap["note"] = cleanNote
                batch.update(attRef, updateMap)
            } else {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "studentId" to student.id,
                    "studentName" to student.name.take(80),
                    "dateKey" to dateKey,
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote != null) createMap["note"] = cleanNote
                batch.set(attRef, createMap)
            }
            batch.update(
                studentRef,
                mapOf(
                    "attendanceToday" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllStudentsPresent(students: List<Student>, dateKey: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance"
        return try {
            val uid = requireUserId()
            if (students.isEmpty()) return Result.success(Unit)
            val existingDocs = userDoc(uid).collection("attendance")
                .whereEqualTo("dateKey", dateKey)
                .get()
                .await()
                .documents
                .map { it.id }
                .toSet()

            val batch = db.batch()
            for (student in students) {
                val attId = "${dateKey}_${student.id}"
                val attRef = userDoc(uid).collection("attendance").document(attId)
                val studentRef = userDoc(uid).collection("students").document(student.id)
                if (existingDocs.contains(attId)) {
                    batch.update(
                        attRef,
                        mapOf(
                            "status" to AttendanceStatus.HADIR.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        attRef,
                        mapOf(
                            "userId" to uid,
                            "studentId" to student.id,
                            "studentName" to student.name.take(80),
                            "dateKey" to dateKey,
                            "status" to AttendanceStatus.HADIR.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.update(
                    studentRef,
                    mapOf(
                        "attendanceToday" to AttendanceStatus.HADIR.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Grades ---

    suspend fun addGrade(
        student: Student,
        subject: String,
        assessmentTitle: String,
        score: Long,
        maxScore: Long = 100L,
        notes: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/grades"
        return try {
            val uid = requireUserId()
            val cleanSubject = subject.trim().take(60)
            val cleanTitle = assessmentTitle.trim().take(80)
            require(cleanSubject.isNotEmpty() && cleanTitle.isNotEmpty()) {
                "Mata pelajaran dan judul penilaian wajib diisi."
            }
            require(score in 0L..100L && maxScore in 1L..100L) {
                "Nilai harus berada pada rentang 0 sampai 100."
            }
            val ref = userDoc(uid).collection("grades").document()
            docPath = ref.path
            val cleanNotes = notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "studentId" to student.id,
                "studentName" to student.name.take(80),
                "subject" to cleanSubject,
                "assessmentTitle" to cleanTitle,
                "score" to score,
                "maxScore" to maxScore,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes != null) payload["notes"] = cleanNotes
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGrade(gradeId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/grades/$gradeId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("grades").document(gradeId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Savings ---

    suspend fun recordSavingsTransaction(
        student: Student,
        txType: SavingsTxType,
        amount: Long,
        note: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/savings"
        return try {
            val uid = requireUserId()
            require(amount in 100L..100_000_000L) {
                "Nominal minimal Rp 100."
            }
            val delta = if (txType == SavingsTxType.DEPOSIT) amount else -amount
            val projected = student.savingsBalance + delta
            require(projected >= 0L) {
                "Saldo tabungan tidak mencukupi untuk penarikan ini."
            }

            val txRef = userDoc(uid).collection("savings").document()
            val studentRef = userDoc(uid).collection("students").document(student.id)
            docPath = txRef.path

            val cleanNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "studentId" to student.id,
                "studentName" to student.name.take(80),
                "txType" to txType.name,
                "amount" to amount,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNote != null) payload["note"] = cleanNote

            val batch = db.batch()
            batch.set(txRef, payload)
            batch.update(
                studentRef,
                mapOf(
                    "savingsBalance" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsTransaction(
        tx: SavingsTransaction,
        currentStudentBalance: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/savings/${tx.id}"
        return try {
            val uid = requireUserId()
            val txRef = userDoc(uid).collection("savings").document(tx.id)
            val studentRef = userDoc(uid).collection("students").document(tx.studentId)
            docPath = txRef.path

            val revertDelta = if (tx.txType == SavingsTxType.DEPOSIT.name) -tx.amount else tx.amount
            val studentSnap = studentRef.get().await()
            val batch = db.batch()
            batch.delete(txRef)
            if (studentSnap.exists()) {
                val actualBalance = (studentSnap.getLong("savingsBalance") ?: currentStudentBalance)
                require(actualBalance + revertDelta >= 0L) {
                    "Saldo tabungan tidak mencukupi untuk membatalkan transaksi ini."
                }
                batch.update(
                    studentRef,
                    mapOf(
                        "savingsBalance" to FieldValue.increment(revertDelta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Liaison Book (Buku Penghubung) ---

    suspend fun addLiaisonNote(
        studentId: String,
        studentName: String,
        category: LiaisonCategory,
        title: String,
        content: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/liaisonNotes"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanContent = content.trim().take(600)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
                "Judul dan isi buku penghubung wajib diisi."
            }
            val ref = userDoc(uid).collection("liaisonNotes").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "studentId" to studentId,
                    "studentName" to studentName.take(80),
                    "category" to category.name,
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "parentAck" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLiaisonAck(noteId: String, currentAck: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/liaisonNotes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("liaisonNotes").document(noteId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "parentAck" to !currentAck,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLiaisonNote(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/liaisonNotes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("liaisonNotes").document(noteId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- School Calendar Notes ---

    suspend fun addCalendarNote(
        dateKey: String,
        category: CalendarNoteCategory,
        title: String,
        description: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/calendarNotes"
        return try {
            val uid = requireUserId()
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) {
                "Format tanggal tidak valid."
            }
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) {
                "Judul catatan kalender wajib diisi."
            }
            val cleanDesc = description?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
            val ref = userDoc(uid).collection("calendarNotes").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "dateKey" to dateKey,
                "category" to category.name,
                "title" to cleanTitle,
                "done" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanDesc != null) payload["description"] = cleanDesc
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCalendarNoteDone(noteId: String, currentDone: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/calendarNotes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("calendarNotes").document(noteId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "done" to !currentDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCalendarNote(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/calendarNotes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("calendarNotes").document(noteId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Real-Time Academic Chat ---

    suspend fun ensureChatThreadForStudent(student: Student): Result<String> {
        val threadId = "thread_${student.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chatThreads/$threadId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("chatThreads").document(threadId)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "studentId" to student.id,
                        "studentName" to student.name.take(80),
                        "parentName" to student.parentName.take(80),
                        "lastMessage" to "Mulai percakapan akademik.",
                        "unreadCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(threadId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markThreadRead(threadId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chatThreads/$threadId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("chatThreads").document(threadId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "unreadCount" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendChatMessage(
        threadId: String,
        senderRole: ChatSenderRole,
        senderName: String,
        text: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chatThreads/$threadId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Pesan tidak boleh kosong." }

            val threadRef = userDoc(uid).collection("chatThreads").document(threadId)
            val msgRef = threadRef.collection("messages").document()
            docPath = msgRef.path

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "userId" to uid,
                    "threadId" to threadId,
                    "senderRole" to senderRole.name,
                    "senderName" to senderName.trim().ifBlank { "Guru" }.take(80),
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                threadRef,
                mapOf(
                    "lastMessage" to cleanText.take(500),
                    "unreadCount" to if (senderRole == ChatSenderRole.PARENT) FieldValue.increment(1L) else 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Initial Class Setup Helper (Populates realistic starter class into Firestore upon teacher action) ---

    suspend fun populateStarterClass(teacherName: String, className: String, todayDateKey: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students"
        return try {
            val uid = requireUserId()
            val studentsCol = userDoc(uid).collection("students")
            val existing = studentsCol.limit(1).get().await()
            if (!existing.isEmpty) return Result.success(Unit)

            data class Starter(
                val id: String,
                val name: String,
                val nis: String,
                val parent: String,
                val status: AttendanceStatus,
                val savings: Long,
                val subject: String,
                val assessment: String,
                val score: Long,
                val lastChat: String
            )

            val starters = listOf(
                Starter("st_alya", "Alya Putri Rahmawati", "2026001", "Ibu Dewi Rahma", AttendanceStatus.HADIR, 325000L, "Matematika", "UH 1 Pecahan", 92L, "Terima kasih informasinya Bu Guru."),
                Starter("st_budi", "Budi Santoso", "2026002", "Ibu Sari Wulandari", AttendanceStatus.HADIR, 185000L, "IPA", "Praktikum Fotosintesis", 88L, "Baik Bu, nanti sore saya cek PR Budi."),
                Starter("st_citra", "Citra Lestari", "2026003", "Bapak Hendra Wijaya", AttendanceStatus.IZIN, 410000L, "B. Indonesia", "Menulis Cerita Pendek", 95L, "Mohon izin Citra ada agenda keluarga hari ini."),
                Starter("st_dimas", "Dimas Pratama", "2026004", "Ibu Rina Kusuma", AttendanceStatus.HADIR, 140000L, "Matematika", "UH 1 Pecahan", 72L, "Apakah Dimas perlu latihan tambahan pecahan Bu?"),
                Starter("st_farah", "Farah Nabila Azzahra", "2026005", "Bapak Agus Salim", AttendanceStatus.SAKIT, 275000L, "Pancasila", "Proyek Gotong Royong", 90L, "Farah masih demam ringan, mohon doanya Bu.")
            )

            val batch = db.batch()
            val safeTeacher = teacherName.trim().ifBlank { "Guru Pengajar" }.take(80)
            val safeClass = className.trim().ifBlank { "Kelas 5A" }.take(40)

            for (s in starters) {
                val stRef = studentsCol.document(s.id)
                batch.set(
                    stRef,
                    mapOf(
                        "userId" to uid,
                        "name" to s.name,
                        "nis" to s.nis,
                        "className" to safeClass,
                        "parentName" to s.parent,
                        "attendanceToday" to s.status.name,
                        "savingsBalance" to s.savings,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val attRef = userDoc(uid).collection("attendance").document("${todayDateKey}_${s.id}")
                batch.set(
                    attRef,
                    mapOf(
                        "userId" to uid,
                        "studentId" to s.id,
                        "studentName" to s.name,
                        "dateKey" to todayDateKey,
                        "status" to s.status.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val gradeRef = userDoc(uid).collection("grades").document("gr_${s.id}")
                batch.set(
                    gradeRef,
                    mapOf(
                        "userId" to uid,
                        "studentId" to s.id,
                        "studentName" to s.name,
                        "subject" to s.subject,
                        "assessmentTitle" to s.assessment,
                        "score" to s.score,
                        "maxScore" to 100L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val txRef = userDoc(uid).collection("savings").document("tx_${s.id}")
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "studentId" to s.id,
                        "studentName" to s.name,
                        "txType" to SavingsTxType.DEPOSIT.name,
                        "amount" to 25000L,
                        "note" to "Setoran tabungan mingguan",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val threadId = "thread_${s.id}"
                val threadRef = userDoc(uid).collection("chatThreads").document(threadId)
                batch.set(
                    threadRef,
                    mapOf(
                        "userId" to uid,
                        "studentId" to s.id,
                        "studentName" to s.name,
                        "parentName" to s.parent,
                        "lastMessage" to s.lastChat,
                        "unreadCount" to if (s.id == "st_dimas" || s.id == "st_citra") 1L else 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val msg1Ref = threadRef.collection("messages").document("m1_${s.id}")
                batch.set(
                    msg1Ref,
                    mapOf(
                        "userId" to uid,
                        "threadId" to threadId,
                        "senderRole" to ChatSenderRole.TEACHER.name,
                        "senderName" to safeTeacher,
                        "text" to "Selamat pagi ${s.parent}, berikut pembaruan aktivitas belajar ${s.name} hari ini.",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val note1Ref = userDoc(uid).collection("liaisonNotes").document("ln_class_1")
            batch.set(
                note1Ref,
                mapOf(
                    "userId" to uid,
                    "studentId" to "all_class",
                    "studentName" to "Semua Siswa ($safeClass)",
                    "category" to LiaisonCategory.TUGAS.name,
                    "title" to "PR Matematika Halaman 42",
                    "content" to "Mohon pendampingan orang tua untuk latihan soal pecahan nomor 1-5, dikumpulkan besok pagi.",
                    "parentAck" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val note2Ref = userDoc(uid).collection("liaisonNotes").document("ln_dimas_1")
            batch.set(
                note2Ref,
                mapOf(
                    "userId" to uid,
                    "studentId" to "st_dimas",
                    "studentName" to "Dimas Pratama",
                    "category" to LiaisonCategory.PERHATIAN.name,
                    "title" to "Pendampingan Materi Pecahan",
                    "content" to "Dimas sangat aktif bertanya di kelas, namun perlu latihan tambahan pada penyederhanaan pecahan.",
                    "parentAck" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
