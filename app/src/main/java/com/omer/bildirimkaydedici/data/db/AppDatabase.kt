package com.omer.bildirimkaydedici.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.omer.bildirimkaydedici.domain.ContactRecord
import com.omer.bildirimkaydedici.domain.ContactResolveRequest
import com.omer.bildirimkaydedici.domain.ContactResolver
import com.omer.bildirimkaydedici.domain.ContactStore
import com.omer.bildirimkaydedici.domain.ExtractedMessage

@Database(
    entities = [
        ContactEntity::class,
        ContactAliasEntity::class,
        NotificationRecordEntity::class,
        ChatMessageEntity::class,
        AppRuleEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun notificationRecordDao(): NotificationRecordDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun appRuleDao(): AppRuleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notification_records ADD COLUMN mediaPathsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE notification_records ADD COLUMN isViewOnce INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notification_records ADD COLUMN recalledSummary TEXT")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN mediaPath TEXT")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN isViewOnce INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS contacts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        packageName TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        normalizedName TEXT NOT NULL,
                        isGroup INTEGER NOT NULL,
                        stableKey TEXT,
                        createdAt INTEGER NOT NULL,
                        lastActivityAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_contacts_packageName_isGroup_normalizedName ON contacts(packageName, isGroup, normalizedName)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_contacts_packageName ON contacts(packageName)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_contacts_lastActivityAt ON contacts(lastActivityAt)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS contact_aliases (
                        aliasKey TEXT NOT NULL PRIMARY KEY,
                        contactId INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_contact_aliases_contactId ON contact_aliases(contactId)"
                )

                db.execSQL("ALTER TABLE notification_records ADD COLUMN contactId INTEGER")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_notification_records_contactId ON notification_records(contactId)"
                )

                migrateExistingDataToContacts(db)
            }
        }

        private fun migrateExistingDataToContacts(db: SupportSQLiteDatabase) {
            val store = SqliteContactStore(db)
            val resolver = ContactResolver(store)

            data class MigratedMessage(
                val id: Long,
                val newConvKey: String,
                val newConvTitle: String,
                val newSender: String,
                val newIsGroup: Boolean,
                val newFingerprint: String,
                val isRecalled: Boolean,
                val mediaPath: String?
            )

            val resolvedRows = mutableListOf<MigratedMessage>()
            val cursor = db.query(
                """
                SELECT id, conversationKey, conversationTitle, packageName, appName, senderName, body, messageTimestamp, isGroup, isRecalled, mediaPath
                FROM chat_messages
                ORDER BY messageTimestamp ASC, id ASC
                """.trimIndent()
            )
            cursor.use { c ->
                val idxId = c.getColumnIndexOrThrow("id")
                val idxConvTitle = c.getColumnIndexOrThrow("conversationTitle")
                val idxPkg = c.getColumnIndexOrThrow("packageName")
                val idxAppName = c.getColumnIndexOrThrow("appName")
                val idxSender = c.getColumnIndexOrThrow("senderName")
                val idxBody = c.getColumnIndexOrThrow("body")
                val idxTs = c.getColumnIndexOrThrow("messageTimestamp")
                val idxIsGroup = c.getColumnIndexOrThrow("isGroup")
                val idxRecalled = c.getColumnIndexOrThrow("isRecalled")
                val idxMedia = c.getColumnIndexOrThrow("mediaPath")

                while (c.moveToNext()) {
                    val id = c.getLong(idxId)
                    val convTitle = c.getString(idxConvTitle).orEmpty()
                    val pkg = c.getString(idxPkg).orEmpty()
                    val appName = c.getString(idxAppName).orEmpty()
                    val sender = c.getString(idxSender).orEmpty()
                    val body = c.getString(idxBody).orEmpty()
                    val ts = c.getLong(idxTs)
                    val isGroup = c.getInt(idxIsGroup) != 0
                    val isRecalled = c.getInt(idxRecalled) != 0
                    val mediaPath = c.getString(idxMedia)

                    val isSummaryContainer = ContactResolver.isAppSummaryTitle(convTitle, appName, pkg)
                    val resolved = if (isSummaryContainer) {
                        val parsedLine = ContactResolver.parseSummaryLine("$sender: $body")
                        if (parsedLine != null) {
                            resolver.resolveOrCreate(
                                ContactResolveRequest(
                                    packageName = pkg,
                                    rawTitle = parsedLine.conversationName,
                                    conversationTitle = parsedLine.conversationName,
                                    senderName = parsedLine.senderName,
                                    isGroupHint = parsedLine.isGroup,
                                    timestamp = ts
                                )
                            )
                        } else {
                            resolver.resolveOrCreate(
                                ContactResolveRequest(
                                    packageName = pkg,
                                    rawTitle = sender.ifBlank { convTitle },
                                    conversationTitle = sender.ifBlank { convTitle },
                                    senderName = sender,
                                    isGroupHint = isGroup,
                                    timestamp = ts
                                )
                            )
                        }
                    } else {
                        resolver.resolveOrCreate(
                            ContactResolveRequest(
                                packageName = pkg,
                                rawTitle = convTitle.ifBlank { sender },
                                conversationTitle = convTitle.ifBlank { null },
                                senderName = sender.ifBlank { null },
                                isGroupHint = isGroup,
                                timestamp = ts
                            )
                        )
                    }

                    val newFp = ExtractedMessage(
                        sender = resolved.resolvedSenderName,
                        body = body,
                        timestamp = ts,
                        mediaPath = mediaPath
                    ).fingerprintForContact(resolved.contact.id)

                    resolvedRows.add(
                        MigratedMessage(
                            id = id,
                            newConvKey = resolved.contact.conversationKey,
                            newConvTitle = resolved.contact.displayName,
                            newSender = resolved.resolvedSenderName,
                            newIsGroup = resolved.isGroup,
                            newFingerprint = newFp,
                            isRecalled = isRecalled,
                            mediaPath = mediaPath
                        )
                    )
                }
            }

            // Deduplicate colliding fingerprints while preserving recalled/media flags
            val keptByFp = LinkedHashMap<String, MigratedMessage>()
            val duplicateIds = mutableListOf<Long>()
            for (row in resolvedRows) {
                val existing = keptByFp[row.newFingerprint]
                if (existing == null) {
                    keptByFp[row.newFingerprint] = row
                } else {
                    keptByFp[row.newFingerprint] = existing.copy(
                        isRecalled = existing.isRecalled || row.isRecalled,
                        mediaPath = existing.mediaPath ?: row.mediaPath
                    )
                    duplicateIds.add(row.id)
                }
            }

            for (dupId in duplicateIds) {
                db.execSQL("DELETE FROM chat_messages WHERE id = ?", arrayOf(dupId))
            }

            // Two-pass fingerprint update avoids transient UNIQUE index collisions
            if (keptByFp.isNotEmpty()) {
                db.execSQL("UPDATE chat_messages SET uniqueFingerprint = '__mig_' || id")
                for (row in keptByFp.values) {
                    db.execSQL(
                        """
                        UPDATE chat_messages
                        SET conversationKey = ?,
                            conversationTitle = ?,
                            senderName = ?,
                            isGroup = ?,
                            isRecalled = ?,
                            mediaPath = ?,
                            uniqueFingerprint = ?
                        WHERE id = ?
                        """.trimIndent(),
                        arrayOf<Any?>(
                            row.newConvKey,
                            row.newConvTitle,
                            row.newSender,
                            if (row.newIsGroup) 1 else 0,
                            if (row.isRecalled) 1 else 0,
                            row.mediaPath,
                            row.newFingerprint,
                            row.id
                        )
                    )
                }
            }

            // Link existing notification_records to resolved contacts
            val recUpdates = mutableListOf<Triple<Long, Long, String>>()
            val recCursor = db.query(
                """
                SELECT id, packageName, appName, conversationTitle, title, senderName, isGroup, postTime
                FROM notification_records
                ORDER BY postTime ASC, id ASC
                """.trimIndent()
            )
            recCursor.use { c ->
                val idxId = c.getColumnIndexOrThrow("id")
                val idxPkg = c.getColumnIndexOrThrow("packageName")
                val idxApp = c.getColumnIndexOrThrow("appName")
                val idxConv = c.getColumnIndexOrThrow("conversationTitle")
                val idxTitle = c.getColumnIndexOrThrow("title")
                val idxSender = c.getColumnIndexOrThrow("senderName")
                val idxGroup = c.getColumnIndexOrThrow("isGroup")
                val idxTime = c.getColumnIndexOrThrow("postTime")

                while (c.moveToNext()) {
                    val id = c.getLong(idxId)
                    val pkg = c.getString(idxPkg).orEmpty()
                    val appName = c.getString(idxApp).orEmpty()
                    val convTitle = c.getString(idxConv).orEmpty()
                    val title = c.getString(idxTitle).orEmpty()
                    val sender = c.getString(idxSender).orEmpty()
                    val isGroup = c.getInt(idxGroup) != 0
                    val postTime = c.getLong(idxTime)

                    val effectiveTitle = convTitle.ifBlank { title }
                    if (ContactResolver.isAppSummaryTitle(effectiveTitle, appName, pkg) && sender.isNotBlank() && !ContactResolver.isAppSummaryTitle(sender, appName, pkg)) {
                        val resolved = resolver.resolveOrCreate(
                            ContactResolveRequest(
                                packageName = pkg,
                                rawTitle = sender,
                                conversationTitle = sender,
                                senderName = sender,
                                isGroupHint = isGroup,
                                timestamp = postTime
                            )
                        )
                        recUpdates.add(Triple(id, resolved.contact.id, resolved.contact.displayName))
                    } else {
                        val resolved = resolver.resolveOrCreate(
                            ContactResolveRequest(
                                packageName = pkg,
                                rawTitle = effectiveTitle.ifBlank { sender },
                                conversationTitle = convTitle.ifBlank { null },
                                senderName = sender.ifBlank { null },
                                isGroupHint = isGroup,
                                timestamp = postTime
                            )
                        )
                        recUpdates.add(Triple(id, resolved.contact.id, resolved.contact.displayName))
                    }
                }
            }

            for ((recId, contactId, displayName) in recUpdates) {
                db.execSQL(
                    "UPDATE notification_records SET contactId = ?, conversationTitle = ? WHERE id = ?",
                    arrayOf<Any?>(contactId, displayName, recId)
                )
            }
        }

        /**
         * Data-only repair: replies sent from a notification were stored under a bogus
         * "Siz"/"You" contact. Move them (and the partner messages bundled with them) back into
         * the real chat, found through the per-chat notification tag, and remember those tags
         * as aliases so new replies land in the right chat.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                repairSelfNamedContacts(db)
            }
        }

        private data class ContactRow(val pkg: String, val displayName: String, val isGroup: Boolean)

        private fun tagAliasKey(pkg: String, tag: String): String? = when {
            ContactResolver.isJidLikeTag(tag) -> "$pkg|tag:${tag.lowercase(ContactResolver.TR_LOCALE)}"
            ContactResolver.isOpaqueChatTag(tag) -> "$pkg|tag:$tag"
            else -> null
        }

        internal fun repairSelfNamedContacts(db: SupportSQLiteDatabase) {
            val contacts = mutableMapOf<Long, ContactRow>()
            val selfIds = mutableSetOf<Long>()
            db.query("SELECT id, packageName, displayName, normalizedName, isGroup FROM contacts").use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val isGroup = c.getInt(4) != 0
                    contacts[id] = ContactRow(c.getString(1), c.getString(2), isGroup)
                    if (!isGroup && ContactResolver.isSelfName(c.getString(3))) selfIds.add(id)
                }
            }

            // Per-chat tags seen on records of real contacts → that contact.
            val tagToContact = mutableMapOf<String, Long>()
            db.query("SELECT notificationKey, packageName, contactId FROM notification_records WHERE contactId IS NOT NULL ORDER BY id")
                .use { c ->
                    while (c.moveToNext()) {
                        val contactId = c.getLong(2)
                        if (contactId in selfIds || contacts[contactId] == null) continue
                        val tag = ContactResolver.tagFromNotificationKey(c.getString(0)) ?: continue
                        val alias = tagAliasKey(c.getString(1), tag) ?: continue
                        tagToContact.putIfAbsent(alias, contactId)
                    }
                }
            for ((alias, contactId) in tagToContact) {
                db.execSQL(
                    "INSERT OR IGNORE INTO contact_aliases (aliasKey, contactId) VALUES (?, ?)",
                    arrayOf<Any?>(alias, contactId)
                )
            }
            if (selfIds.isEmpty()) return

            fun contactByName(pkg: String, sender: String): Long? {
                if (ContactResolver.isSelfName(sender)) return null
                val norm = ContactResolver.normalizeName(sender)
                return contacts.entries.firstOrNull { (id, row) ->
                    id !in selfIds && !row.isGroup && row.pkg == pkg &&
                        ContactResolver.normalizeName(row.displayName) == norm
                }?.key
            }

            fun targetForKey(pkg: String, notificationKey: String): Long? {
                val tag = ContactResolver.tagFromNotificationKey(notificationKey) ?: return null
                val alias = tagAliasKey(pkg, tag) ?: return null
                return tagToContact[alias]
            }

            for (selfId in selfIds) {
                data class Msg(
                    val id: Long, val key: String, val pkg: String, val sender: String,
                    val body: String, val ts: Long, val mediaPath: String?
                )
                val msgs = mutableListOf<Msg>()
                db.query(
                    "SELECT id, notificationKey, packageName, senderName, body, messageTimestamp, mediaPath FROM chat_messages WHERE conversationKey = ? ORDER BY messageTimestamp, id",
                    arrayOf<Any?>(ContactRecord.conversationKeyFor(selfId))
                ).use { c ->
                    while (c.moveToNext()) {
                        msgs.add(
                            Msg(
                                c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
                                c.getString(4), c.getLong(5), if (c.isNull(6)) null else c.getString(6)
                            )
                        )
                    }
                }

                var lastTarget: Long? = null
                var lastTs = 0L
                for (m in msgs) {
                    val target = targetForKey(m.pkg, m.key)
                        ?: contactByName(m.pkg, m.sender)
                        ?: lastTarget?.takeIf { m.ts - lastTs <= 30 * 60_000L }
                        ?: continue
                    lastTarget = target
                    lastTs = m.ts
                    val mediaTag = m.mediaPath?.substringAfterLast('/').orEmpty()
                    val fp = "${ContactRecord.conversationKeyFor(target)}|${m.sender.trim()}|${m.body.trim()}|$mediaTag|${m.ts / 2_000L}"
                    val duplicate = db.query(
                        "SELECT 1 FROM chat_messages WHERE uniqueFingerprint = ? AND id != ? LIMIT 1",
                        arrayOf<Any?>(fp, m.id)
                    ).use { it.moveToFirst() }
                    if (duplicate) {
                        db.execSQL("DELETE FROM chat_messages WHERE id = ?", arrayOf<Any?>(m.id))
                    } else {
                        db.execSQL(
                            "UPDATE chat_messages SET conversationKey = ?, conversationTitle = ?, uniqueFingerprint = ?, isGroup = 0 WHERE id = ?",
                            arrayOf<Any?>(
                                ContactRecord.conversationKeyFor(target),
                                contacts.getValue(target).displayName, fp, m.id
                            )
                        )
                    }
                }

                val recs = mutableListOf<Triple<Long, String, String>>()
                db.query(
                    "SELECT id, notificationKey, packageName FROM notification_records WHERE contactId = ?",
                    arrayOf<Any?>(selfId)
                ).use { c ->
                    while (c.moveToNext()) recs.add(Triple(c.getLong(0), c.getString(1), c.getString(2)))
                }
                for ((recId, key, pkg) in recs) {
                    val target = targetForKey(pkg, key) ?: continue
                    val name = contacts.getValue(target).displayName
                    db.execSQL(
                        "UPDATE notification_records SET contactId = ?, conversationTitle = ?, title = ? WHERE id = ?",
                        arrayOf<Any?>(target, name, name, recId)
                    )
                }

                val leftMsgs = db.query(
                    "SELECT COUNT(*) FROM chat_messages WHERE conversationKey = ?",
                    arrayOf<Any?>(ContactRecord.conversationKeyFor(selfId))
                ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
                val leftRecs = db.query(
                    "SELECT COUNT(*) FROM notification_records WHERE contactId = ?",
                    arrayOf<Any?>(selfId)
                ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
                // The self name must never resolve to a chat again.
                db.execSQL(
                    "DELETE FROM contact_aliases WHERE contactId = ? AND aliasKey NOT LIKE '%|tag:%' AND aliasKey NOT LIKE '%|shortcut:%'",
                    arrayOf<Any?>(selfId)
                )
                if (leftMsgs == 0 && leftRecs == 0) {
                    db.execSQL("DELETE FROM contact_aliases WHERE contactId = ?", arrayOf<Any?>(selfId))
                    db.execSQL("DELETE FROM contacts WHERE id = ?", arrayOf<Any?>(selfId))
                }
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notification_recorder_v2_db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

internal class SqliteContactStore(private val db: SupportSQLiteDatabase) : ContactStore {
    override fun findContactIdByAlias(aliasKey: String): Long? {
        db.query("SELECT contactId FROM contact_aliases WHERE aliasKey = ? LIMIT 1", arrayOf(aliasKey)).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    override fun getContactById(id: Long): ContactRecord? {
        db.query(
            "SELECT id, packageName, displayName, normalizedName, isGroup, stableKey, createdAt, lastActivityAt FROM contacts WHERE id = ? LIMIT 1",
            arrayOf(id)
        ).use { c ->
            return if (c.moveToFirst()) readContact(c) else null
        }
    }

    override fun findByPackageAndNormalizedName(
        packageName: String,
        isGroup: Boolean,
        normalizedName: String
    ): ContactRecord? {
        db.query(
            "SELECT id, packageName, displayName, normalizedName, isGroup, stableKey, createdAt, lastActivityAt FROM contacts WHERE packageName = ? AND isGroup = ? AND normalizedName = ? LIMIT 1",
            arrayOf<Any>(packageName, if (isGroup) 1 else 0, normalizedName)
        ).use { c ->
            return if (c.moveToFirst()) readContact(c) else null
        }
    }

    override fun insertContact(contact: ContactRecord): Long {
        val values = ContentValues().apply {
            put("packageName", contact.packageName)
            put("displayName", contact.displayName)
            put("normalizedName", contact.normalizedName)
            put("isGroup", if (contact.isGroup) 1 else 0)
            put("stableKey", contact.stableKey)
            put("createdAt", contact.createdAt)
            put("lastActivityAt", contact.lastActivityAt)
        }
        return db.insert("contacts", SQLiteDatabase.CONFLICT_ABORT, values)
    }

    override fun updateContact(contact: ContactRecord) {
        db.execSQL(
            """
            UPDATE contacts
            SET displayName = ?, normalizedName = ?, isGroup = ?, stableKey = ?, lastActivityAt = ?
            WHERE id = ?
            """.trimIndent(),
            arrayOf<Any?>(
                contact.displayName,
                contact.normalizedName,
                if (contact.isGroup) 1 else 0,
                contact.stableKey,
                contact.lastActivityAt,
                contact.id
            )
        )
    }

    override fun upsertAlias(aliasKey: String, contactId: Long) {
        val values = ContentValues().apply {
            put("aliasKey", aliasKey)
            put("contactId", contactId)
        }
        db.insert("contact_aliases", SQLiteDatabase.CONFLICT_REPLACE, values)
    }

    private fun readContact(c: android.database.Cursor): ContactRecord {
        return ContactRecord(
            id = c.getLong(0),
            packageName = c.getString(1),
            displayName = c.getString(2),
            normalizedName = c.getString(3),
            isGroup = c.getInt(4) != 0,
            stableKey = c.getString(5),
            createdAt = c.getLong(6),
            lastActivityAt = c.getLong(7)
        )
    }
}
