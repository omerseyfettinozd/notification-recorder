package com.omer.bildirimkaydedici.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertSync(contact: ContactEntity): Long

    @Update
    fun updateSync(contact: ContactEntity)

    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    fun getByIdSync(id: Long): ContactEntity?

    @Query("SELECT * FROM contacts WHERE packageName = :packageName AND isGroup = :isGroup AND normalizedName = :normalizedName LIMIT 1")
    fun findByPackageAndNormalizedNameSync(
        packageName: String,
        isGroup: Boolean,
        normalizedName: String
    ): ContactEntity?

    @Query("SELECT contactId FROM contact_aliases WHERE aliasKey = :aliasKey LIMIT 1")
    fun findContactIdByAliasSync(aliasKey: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAliasSync(alias: ContactAliasEntity)

    @Query("SELECT * FROM contacts ORDER BY lastActivityAt DESC")
    fun observeAllContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts ORDER BY lastActivityAt DESC")
    suspend fun getAllContactsOnce(): List<ContactEntity>

    @Query("UPDATE contact_aliases SET contactId = :targetContactId WHERE contactId = :sourceContactId")
    suspend fun reassignAliases(sourceContactId: Long, targetContactId: Long)

    @Query("DELETE FROM contact_aliases WHERE contactId = :contactId")
    suspend fun deleteAliasesForContact(contactId: Long)

    @Query("DELETE FROM contacts WHERE id = :contactId")
    suspend fun deleteContactById(contactId: Long)

    @Query("DELETE FROM contact_aliases")
    suspend fun deleteAllAliases()

    @Query("DELETE FROM contacts")
    suspend fun deleteAllContacts()
}

@Dao
interface NotificationRecordDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: NotificationRecordEntity): Long

    @Query("SELECT * FROM notification_records ORDER BY postTime DESC, id DESC")
    fun observeAll(): Flow<List<NotificationRecordEntity>>

    @Query("SELECT * FROM notification_records WHERE packageName = :pkg ORDER BY postTime DESC, id DESC LIMIT 1")
    suspend fun getLatestForPackage(pkg: String): NotificationRecordEntity?

    @Query("SELECT * FROM notification_records WHERE notificationKey = :key AND isRemoved = 0 ORDER BY postTime DESC, id DESC LIMIT 1")
    suspend fun getActiveByKey(key: String): NotificationRecordEntity?

    @Query("SELECT * FROM notification_records WHERE contactId = :contactId AND isRemoved = 0 ORDER BY postTime DESC, id DESC LIMIT 1")
    suspend fun getActiveByContactId(contactId: Long): NotificationRecordEntity?

    @Query("SELECT * FROM notification_records WHERE packageName = :pkg AND LOWER(conversationTitle) = LOWER(:convTitle) AND isGroup = 1 AND isRemoved = 0 ORDER BY postTime DESC, id DESC LIMIT 1")
    suspend fun getActiveGroupByConversation(pkg: String, convTitle: String): NotificationRecordEntity?

    @Update
    suspend fun update(record: NotificationRecordEntity)

    @Query(
        """
        UPDATE notification_records
        SET isRemoved = 1,
            isAppRecalled = :isAppRecalled,
            removedReason = :reason,
            removedTime = :removedTime
        WHERE notificationKey = :key AND isRemoved = 0
        """
    )
    suspend fun markRemovedByKey(
        key: String,
        isAppRecalled: Boolean,
        reason: String,
        removedTime: Long
    )

    @Query("UPDATE notification_records SET contactId = :targetContactId, conversationTitle = :targetDisplayName WHERE contactId = :sourceContactId")
    suspend fun reassignContact(sourceContactId: Long, targetContactId: Long, targetDisplayName: String)

    @Query("DELETE FROM notification_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notification_records WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM notification_records WHERE postTime < :beforeMillis")
    suspend fun deleteOlderThan(beforeMillis: Long): Int

    @Query("SELECT mediaPathsJson FROM notification_records")
    suspend fun getAllMediaPathsJson(): List<String>

    @Query("DELETE FROM notification_records")
    suspend fun deleteAll()
}

@Dao
interface ChatMessageDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(messages: List<ChatMessageEntity>): List<Long>

    @Query(
        """
        SELECT 
            m.conversationKey AS conversationKey,
            COALESCE(c.displayName, m.conversationTitle) AS conversationTitle,
            m.packageName AS packageName,
            m.appName AS appName,
            COALESCE(c.isGroup, m.isGroup) AS isGroup,
            (SELECT m2.senderName FROM chat_messages m2 WHERE m2.conversationKey = m.conversationKey ORDER BY m2.messageTimestamp DESC, m2.id DESC LIMIT 1) AS lastSender,
            (SELECT m2.body FROM chat_messages m2 WHERE m2.conversationKey = m.conversationKey ORDER BY m2.messageTimestamp DESC, m2.id DESC LIMIT 1) AS lastMessage,
            MAX(m.messageTimestamp) AS lastTimestamp,
            COUNT(*) AS messageCount,
            SUM(CASE WHEN m.isRecalled = 1 THEN 1 ELSE 0 END) AS recalledCount,
            SUM(CASE WHEN m.mediaPath IS NOT NULL AND m.mediaPath != '' THEN 1 ELSE 0 END) AS mediaCount,
            c.id AS contactId,
            c.stableKey AS stableKey
        FROM chat_messages m
        LEFT JOIN contacts c ON m.conversationKey = ('contact:' || c.id)
        GROUP BY m.conversationKey
        ORDER BY lastTimestamp DESC
        """
    )
    fun observeConversations(): Flow<List<ConversationSummary>>

    @Query("SELECT * FROM chat_messages WHERE conversationKey = :conversationKey ORDER BY messageTimestamp ASC, id ASC")
    fun observeMessagesForConversation(conversationKey: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationKey = :conversationKey ORDER BY messageTimestamp ASC, id ASC")
    suspend fun getMessagesForConversationOnce(conversationKey: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE conversationKey = :conversationKey AND isRecalled = 0 ORDER BY messageTimestamp DESC, id DESC LIMIT 20")
    suspend fun getRecentNonRecalledForConversation(conversationKey: String): List<ChatMessageEntity>

    @Query("SELECT uniqueFingerprint FROM chat_messages WHERE conversationKey = :conversationKey")
    suspend fun getFingerprintsForConversation(conversationKey: String): List<String>

    @Query("UPDATE chat_messages SET isRecalled = 1 WHERE uniqueFingerprint = :fingerprint AND isRecalled = 0")
    suspend fun markRecalledByFingerprint(fingerprint: String)

    @Query("UPDATE chat_messages SET isRecalled = 1 WHERE id = :id")
    suspend fun markRecalledById(id: Long)

    @Query("UPDATE chat_messages SET isRecalled = 1 WHERE notificationKey = :key AND isRecalled = 0")
    suspend fun markRecalledByKey(key: String)

    @Query("UPDATE chat_messages SET mediaPath = COALESCE(mediaPath, :mediaPath), isRecalled = CASE WHEN :isRecalled = 1 THEN 1 ELSE isRecalled END WHERE uniqueFingerprint = :fingerprint")
    suspend fun mergeDuplicateMetadata(fingerprint: String, mediaPath: String?, isRecalled: Boolean)

    @Query("UPDATE chat_messages SET conversationKey = :newKey, conversationTitle = :newTitle, isGroup = :isGroup, uniqueFingerprint = :newFingerprint WHERE id = :id")
    suspend fun moveMessageToContact(
        id: Long,
        newKey: String,
        newTitle: String,
        isGroup: Boolean,
        newFingerprint: String
    )

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT mediaPath FROM chat_messages WHERE mediaPath IS NOT NULL AND mediaPath != ''")
    suspend fun getAllMediaPaths(): List<String>

    @Query("DELETE FROM chat_messages WHERE conversationKey = :conversationKey")
    suspend fun deleteConversation(conversationKey: String)

    @Query("DELETE FROM chat_messages WHERE messageTimestamp < :beforeMillis")
    suspend fun deleteOlderThan(beforeMillis: Long): Int

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAll()
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY appName COLLATE NOCASE ASC")
    fun observeAllRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT packageName FROM app_rules WHERE isSelected = 1")
    fun observeSelectedPackages(): Flow<List<String>>

    @Query("SELECT packageName FROM app_rules WHERE isSelected = 1")
    suspend fun getSelectedPackagesOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<AppRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: AppRuleEntity)

    @Query("UPDATE app_rules SET isSelected = :selected WHERE packageName = :pkg")
    suspend fun setSelected(pkg: String, selected: Boolean)

    @Query("UPDATE app_rules SET isSelected = :selected")
    suspend fun setAllSelected(selected: Boolean)
}
