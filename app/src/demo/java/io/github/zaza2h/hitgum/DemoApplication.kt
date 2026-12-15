package io.github.zaza2h.hitgum

import android.app.Application
import androidx.core.database.sqlite.transaction
import io.github.zaza2h.hitgum.data.RecordStore
import java.time.ZonedDateTime
import kotlin.random.Random

class DemoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Seed before the first RecordStore load so its in-memory snapshot is complete.
        val db = RecordStore.get(this).writableDatabase
        db.transaction {
            rawQuery("SELECT 1 FROM records LIMIT 1", null).use {
                if (it.moveToFirst()) return@transaction
            }
            val now = ZonedDateTime.now()
            val random = Random(2753)
            compileStatement("INSERT INTO records(time_ms) VALUES (?)").use { insert ->
                fun add(time: ZonedDateTime) {
                    insert.bindLong(1, time.toInstant().toEpochMilli())
                    insert.executeInsert()
                }
                // Vary weekly density, including the final partial week (days 98–99).
                for (week in 14 downTo 0) {
                    val days = (maxOf(3, week * 7)..minOf(99, week * 7 + 6)).shuffled(random)
                    for (age in days.take(random.nextInt(1, days.size + 1))) {
                        val date = now.toLocalDate().minusDays(age.toLong())
                        repeat(random.nextInt(1, 4)) { slot ->
                            add(date.atTime(6 + slot * 6 + random.nextInt(6), random.nextInt(60))
                                .atZone(now.zone))
                        }
                    }
                }
                add(now.minusHours(41))
            }
        }
    }
}
