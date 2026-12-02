package com.androidharness.app.data

/** One history pool: every conversation may read saved conversations when personalization is on. */
object ChatHistoryPolicy {
    fun canRead(from: ConversationConfig, target: ConversationConfig, settings: AppSettings): Boolean =
        from.personalizationEnabled
}
