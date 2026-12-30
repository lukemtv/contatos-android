package com.orion.contacts.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.orion.contacts.data.local.dao.ContactDao
import com.orion.contacts.data.local.dao.GroupDao
import com.orion.contacts.data.local.entity.*

@Database(
    entities = [
        ContactEntity::class,
        PhoneEntity::class,
        EmailEntity::class,
        AddressEntity::class,
        SocialEntity::class,
        WebsiteEntity::class,
        ImportantDateEntity::class,
        CustomFieldEntity::class,
        GroupEntity::class,
        ContactGroupCrossRef::class,
        TagEntity::class,
        ContactChangeEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class OrionDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun groupDao(): GroupDao

    companion object {
        private const val DB_NAME = "orion_contacts.db"

        @Volatile private var INSTANCE: OrionDatabase? = null

        fun get(context: Context): OrionDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                OrionDatabase::class.java,
                DB_NAME,
            )
                .addCallback(SeedCallback())
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
                .also { INSTANCE = it }
        }

        /** For tests. */
        fun buildInMemory(context: Context): OrionDatabase =
            Room.inMemoryDatabaseBuilder(context, OrionDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    private class SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            val now = System.currentTimeMillis()
            // Built-in groups. These are conveniences, not constraints.
            val groups = listOf(
                Triple("grp_family", "Família", 0xFF4CAF50),
                Triple("grp_friends", "Amigos", 0xFF2196F3),
                Triple("grp_work", "Trabalho", 0xFFFF9800),
                Triple("grp_clients", "Clientes", 0xFF9C27B0),
            )
            for ((id, name, color) in groups) {
                db.execSQL(
                    "INSERT OR IGNORE INTO groups (id, name, color, created_at, is_system) VALUES (?, ?, ?, ?, 1)",
                    arrayOf<Any>(id, name, color, now),
                )
            }
        }
    }
}
