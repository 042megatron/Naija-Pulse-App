package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.local.ArticleEntity
import com.example.data.model.NewsCategory
import com.example.data.model.NewsRegion
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizeDocId(rawId: String): String {
        val cleaned = rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }

    fun observeSavedArticles(uid: String): Flow<List<CloudSavedArticle>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/savedArticles"
        emitAll(
            db.collection("users").document(uid).collection("savedArticles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSavedArticle::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(defaultKeywords: Set<String>): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Reader").take(100)
            val safeEmail = user.email?.takeIf { it.isNotBlank() }?.take(160)

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to safeEmail,
                    "watchKeywords" to defaultKeywords.take(20).map { it.take(40) },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to displayName,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncWatchKeywords(keywords: Set<String>): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val bounded = keywords.map { it.trim().take(40) }.filter { it.isNotBlank() }.take(20)
            docRef.update(
                mapOf(
                    "watchKeywords" to bounded,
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

    suspend fun saveArticle(article: ArticleEntity): Result<Unit> {
        var docPath = "users/unauthenticated/savedArticles"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(article.id)
            val docRef = db.collection("users").document(uid).collection("savedArticles").document(docId)
            docPath = docRef.path

            val safeUrl = article.url.take(1000)
            if (!safeUrl.startsWith("https://") && !safeUrl.startsWith("http://")) {
                return Result.failure(IllegalArgumentException("Invalid article URL"))
            }
            val safeRegion = if (article.region == NewsRegion.NIGERIA.name) "NIGERIA" else "GLOBAL"
            val safeCategory = NewsCategory.entries.firstOrNull { it.name == article.category }?.name ?: "TOP"
            val safePublished = if (article.publishedAt > 0L) article.publishedAt else System.currentTimeMillis()
            val existing = docRef.get().await()

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to article.title.take(320).ifBlank { "Untitled" },
                    "summary" to article.summary.take(1500),
                    "url" to safeUrl,
                    "imageUrl" to article.imageUrl?.takeIf { it.startsWith("http") }?.take(1000),
                    "sourceId" to article.sourceId.take(80).ifBlank { "unknown" },
                    "sourceName" to article.sourceName.take(120).ifBlank { "News Source" },
                    "author" to article.author?.takeIf { it.isNotBlank() }?.take(120),
                    "region" to safeRegion,
                    "category" to safeCategory,
                    "publishedAtMs" to safePublished,
                    "readingMinutes" to article.readingMinutes.coerceIn(1, 120),
                    "aiSummary" to article.aiSummary?.takeIf { it.isNotBlank() }?.take(2500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updateMap = mapOf(
                    "title" to article.title.take(320).ifBlank { "Untitled" },
                    "summary" to article.summary.take(1500),
                    "imageUrl" to article.imageUrl?.takeIf { it.startsWith("http") }?.take(1000),
                    "author" to article.author?.takeIf { it.isNotBlank() }?.take(120),
                    "aiSummary" to article.aiSummary?.takeIf { it.isNotBlank() }?.take(2500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeSavedArticle(articleId: String): Result<Unit> {
        var docPath = "users/unauthenticated/savedArticles"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(articleId)
            val docRef = db.collection("users").document(uid).collection("savedArticles").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/savedArticles"
            val savedSnap = db.collection("users").document(uid).collection("savedArticles").get().await()
            for (doc in savedSnap.documents) {
                doc.reference.delete().await()
            }
            docPath = "users/$uid"
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
