package com.Badnng.moe.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [OrderEntity::class, OrderGroup::class], version = 12, exportSchema = false)
abstract class OrderDatabase : RoomDatabase() {
    abstract fun orderDao(): OrderDao
    abstract fun orderGroupDao(): OrderGroupDao

    companion object {
        @Volatile
        private var INSTANCE: OrderDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN fullText TEXT")
                db.execSQL("ALTER TABLE orders ADD COLUMN sourceApp TEXT")
                db.execSQL("ALTER TABLE orders ADD COLUMN sourcePackage TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN pickupLocation TEXT")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 第一步：先创建 order_groups 表（因为 orders 外键依赖它）
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS order_groups (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        brandName TEXT,
                        orderType TEXT NOT NULL,
                        screenshotPath TEXT NOT NULL,
                        recognizedText TEXT NOT NULL,
                        sourceApp TEXT,
                        sourcePackage TEXT,
                        orderCount INTEGER NOT NULL DEFAULT 0,
                        isCompleted INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL,
                        completedAt INTEGER
                    )
                """)

                // 第二步：创建新的 orders 表（带外键和索引）
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS orders_new (
                        id TEXT NOT NULL PRIMARY KEY,
                        takeoutCode TEXT NOT NULL,
                        qrCodeData TEXT,
                        screenshotPath TEXT NOT NULL,
                        recognizedText TEXT NOT NULL,
                        orderType TEXT NOT NULL,
                        brandName TEXT,
                        pickupLocation TEXT,
                        fullText TEXT,
                        sourceApp TEXT,
                        sourcePackage TEXT,
                        isCompleted INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        completedAt INTEGER,
                        groupId INTEGER,
                        FOREIGN KEY (groupId) REFERENCES order_groups(id) ON DELETE CASCADE
                    )
                """)

                // 第三步：从旧表复制数据到新表
                db.execSQL("""
                    INSERT INTO orders_new (id, takeoutCode, qrCodeData, screenshotPath, recognizedText, orderType, brandName, pickupLocation, fullText, sourceApp, sourcePackage, isCompleted, createdAt, completedAt, groupId)
                    SELECT id, takeoutCode, qrCodeData, screenshotPath, recognizedText, orderType, brandName, pickupLocation, fullText, sourceApp, sourcePackage, isCompleted, createdAt, completedAt, NULL
                    FROM orders
                """)

                // 第四步：删除旧表
                db.execSQL("DROP TABLE orders")

                // 第五步：重命名新表
                db.execSQL("ALTER TABLE orders_new RENAME TO orders")

                // 第六步：创建索引
                db.execSQL("CREATE INDEX IF NOT EXISTS index_orders_groupId ON orders(groupId)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE order_groups ADD COLUMN iconResName TEXT")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "orders", "recognitionMode", "TEXT")
                addColumnIfMissing(db, "orders", "recognitionInputType", "TEXT")
                addColumnIfMissing(db, "orders", "recognitionTrigger", "TEXT")
                addColumnIfMissing(db, "orders", "recognitionProvider", "TEXT")
                addColumnIfMissing(db, "orders", "recognitionModel", "TEXT")
                addColumnIfMissing(db, "orders", "recognitionUsedOfflineFallback", "INTEGER")
                addColumnIfMissing(db, "orders", "recognitionError", "TEXT")
                addColumnIfMissing(db, "orders", "recognitionErrorDetail", "TEXT")
                addColumnIfMissing(db, "orders", "recognitionDurationMs", "INTEGER")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "orders", "ocrDiagnosticData", "TEXT")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "orders", "needsRuleCorrection", "INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * 「纠正识别」已下线。草稿与正常订单同表，仅靠 needsRuleCorrection=1 区分，
         * 因此必须先删掉历史草稿行（takeoutCode 为空），再删列，否则升级后主页会出现空码订单。
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (hasColumn(db, "orders", "needsRuleCorrection")) {
                    db.execSQL("DELETE FROM orders WHERE needsRuleCorrection = 1")
                    db.execSQL("ALTER TABLE `orders` DROP COLUMN `needsRuleCorrection`")
                }
                db.execSQL("DELETE FROM orders WHERE takeoutCode = ''")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "order_groups", "screenshotPathsJson", "TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "orders", "rawPickupLocation", "TEXT")
                addColumnIfMissing(db, "order_groups", "pickupLocation", "TEXT")
                addColumnIfMissing(db, "order_groups", "isManualGroup", "INTEGER NOT NULL DEFAULT 0")
            }
        }
        private fun hasColumn(db: SupportSQLiteDatabase, table: String, column: String): Boolean =
            db.query("PRAGMA table_info(`$table`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                var found = false
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0 && cursor.getString(nameIndex) == column) {
                        found = true
                        break
                    }
                }
                found
            }

        private fun addColumnIfMissing(
            db: SupportSQLiteDatabase,
            table: String,
            column: String,
            sqlType: String,
        ) {
            val exists = db.query("PRAGMA table_info(`$table`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                var found = false
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0 && cursor.getString(nameIndex) == column) {
                        found = true
                        break
                    }
                }
                found
            }
            if (!exists) {
                db.execSQL("ALTER TABLE `$table` ADD COLUMN `$column` $sqlType")
            }
        }

        fun getDatabase(context: Context): OrderDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    OrderDatabase::class.java,
                    "order_database"
                )
                    .addMigrations(
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                    )
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
