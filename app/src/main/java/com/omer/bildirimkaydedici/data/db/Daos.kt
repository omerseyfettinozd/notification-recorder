package com.omer.bildirimkaydedici.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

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

    @Query("SELECT * FROM notification_records WHERE packageName = :pkg AND LOWER(conversationTitle) = LOWER(:convTitle) AND isGroup = 1 AND isRemoved = 0 ORDER BY postTime DESC, id DESC LIMIT 1")
    suspend fun getActiveGroupByConversation(pkg: String, convTitle: String): NotificationRecordEntity?

    @androidx.room.Update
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

    @Query("DELETE FROM notification_records WHERE id = :id")
    suspend fun deleteById(id: Long)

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
            m.conversationTitle AS conversationTitle,
            m.packageName AS packageName,
            m.appName AS appName,
            m.isGroup AS isGroup,
            (SELECT m2.senderName FROM chat_messages m2 WHERE m2.conversationKey = m.conversationKey ORDER BY m2.messageTimestamp DESC, m2.id DESC LIMIT 1) AS lastSender,
            (SELECT m2.body FROM chat_messages m2 WHERE m2.conversationKey = m.conversationKey ORDER BY m2.messageTimestamp DESC, m2.id DESC LIMIT 1) AS lastMessage,
            MAX(m.messageTimestamp) AS lastTimestamp,
            COUNT(*) AS messageCount,
            SUM(CASE WHEN m.isRecalled = 1 THEN 1 ELSE 0 END) AS recalledCount,
            SUM(CASE WHEN m.mediaPath IS NOT NULL AND m.mediaPath != '' THEN 1 ELSE 0 END) AS mediaCount
        FROM chat_messages m
        GROUP BY m.conversationKey
        ORDER BY lastTimestamp DESC
        """
    )
    fun observeConversations(): Flow<List<ConversationSummary>>

    @Query("SELECT * FROM chat_messages WHERE conversationKey = :conversationKey ORDER BY messageTimestamp ASC, id ASC")
    fun observeMessagesForConversation(conversationKey: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationKey = :conversationKey AND isRecalled = 0 ORDER BY messageTimestamp DESC, id DESC LIMIT 20")
    suspend fun getRecentNonRecalledForConversation(conversationKey: String): List<ChatMessageEntity>

    @Query("UPDATE chat_messages SET isRecalled = 1 WHERE uniqueFingerprint = :fingerprint AND isRecalled = 0")
    suspend fun markRecalledByFingerprint(fingerprint: String)

    @Query("UPDATE chat_messages SET isRecalled = 1 WHERE id = :id")
    suspend fun markRecalledById(id: Long)

    @Query("UPDATE chat_messages SET isRecalled = 1 WHERE notificationKey = :key AND isRecalled = 0")
    suspend fun markRecalledByKey(key: String)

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
