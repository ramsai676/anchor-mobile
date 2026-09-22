package com.ramsai.anchor

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.YearMonth

// Three documents a month. The count is stored with the month it belongs to so
// it resets on comparison, with no scheduled job to miss.
private val Context.dataStore by preferencesDataStore("anchor")

private val COUNT = intPreferencesKey("documents_this_month")
private val PERIOD = stringPreferencesKey("period")

const val FREE_DOCUMENTS_PER_MONTH = 3

class Quota(private val context: Context) {

    private fun thisPeriod(): String = YearMonth.now().toString()

    val used: Flow<Int> = context.dataStore.data.map { prefs ->
        if (prefs[PERIOD] != thisPeriod()) 0 else prefs[COUNT] ?: 0
    }

    val remaining: Flow<Int> = used.map { (FREE_DOCUMENTS_PER_MONTH - it).coerceAtLeast(0) }

    suspend fun record() {
        context.dataStore.edit { prefs ->
            val period = thisPeriod()
            val current = if (prefs[PERIOD] != period) 0 else prefs[COUNT] ?: 0
            prefs[PERIOD] = period
            prefs[COUNT] = current + 1
        }
    }
}
