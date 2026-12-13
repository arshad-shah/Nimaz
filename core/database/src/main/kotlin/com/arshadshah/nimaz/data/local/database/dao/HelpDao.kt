package com.arshadshah.nimaz.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.arshadshah.nimaz.data.local.database.entity.HelpItemEntity
import com.arshadshah.nimaz.data.local.database.entity.HelpStepEntity
import com.arshadshah.nimaz.data.local.database.entity.HelpStringEntity
import com.arshadshah.nimaz.data.local.database.entity.HelpTopicEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HelpDao {

    // ---- reads (reactive) ----
    @Query("SELECT * FROM help_topic ORDER BY display_order ASC")
    fun getTopics(): Flow<List<HelpTopicEntity>>

    @Query("SELECT * FROM help_item WHERE topic_id = :topicId ORDER BY display_order ASC")
    fun getItemsForTopic(topicId: String): Flow<List<HelpItemEntity>>

    @Query("SELECT * FROM help_item ORDER BY display_order ASC")
    fun getAllItems(): Flow<List<HelpItemEntity>>

    @Query("SELECT * FROM help_item WHERE id = :itemId")
    fun getItem(itemId: String): Flow<HelpItemEntity?>

    @Query("SELECT * FROM help_step WHERE item_id = :itemId ORDER BY display_order ASC")
    fun getStepsForItem(itemId: String): Flow<List<HelpStepEntity>>

    @Query("SELECT * FROM help_string WHERE owner_type = :ownerType AND owner_id IN (:ownerIds)")
    fun getStringsFor(ownerType: String, ownerIds: List<String>): Flow<List<HelpStringEntity>>

    /**
     * Search: match localized text in the requested language; caller adds EN fallback rows.
     *
     * [query] is what the person typed, matched as a literal substring. It goes through
     * [escapeLike] first because `%` and `_` are `LIKE` wildcards: unescaped, `100%` matched every
     * string holding `100` (#734, `HelpDaoTest`).
     */
    fun searchStrings(lang: String, query: String): Flow<List<HelpStringEntity>> =
        searchStringsLike(lang, escapeLike(query))

    /** [pattern] must already be escaped with [escapeLike]; call [searchStrings] instead. */
    @Query(
        "SELECT * FROM help_string WHERE lang_code = :lang " +
            "AND value LIKE '%' || :pattern || '%' ESCAPE '\\'"
    )
    fun searchStringsLike(lang: String, pattern: String): Flow<List<HelpStringEntity>>

}

/**
 * Escapes [raw] for use inside a `LIKE` pattern declared with `ESCAPE '\'`, so `%`, `_` and the
 * backslash itself each match only themselves.
 */
fun escapeLike(raw: String): String = buildString(raw.length) {
    for (c in raw) {
        if (c == '\\' || c == '%' || c == '_') append('\\')
        append(c)
    }
}
