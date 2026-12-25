package com.nutritrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nutritrack.app.domain.model.Allergen

/** v1 → v2: condizioni particolari, zuccheri, sale e allergeni. Nessun dato esistente viene perso. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE user_profile ADD COLUMN pregnancy TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE user_profile ADD COLUMN diabetes TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE user_profile ADD COLUMN hypertension INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE user_profile ADD COLUMN kidneyDisease INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE user_profile ADD COLUMN allergens TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE user_profile ADD COLUMN targetWeightKg REAL")
        db.execSQL("ALTER TABLE user_profile ADD COLUMN disclaimerAccepted INTEGER NOT NULL DEFAULT 0")

        db.execSQL("ALTER TABLE foods ADD COLUMN sugars100 REAL")
        db.execSQL("ALTER TABLE foods ADD COLUMN salt100 REAL")
        db.execSQL("ALTER TABLE foods ADD COLUMN allergens TEXT")

        db.execSQL("ALTER TABLE meal_entries ADD COLUMN sugars REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE meal_entries ADD COLUMN salt REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE recipe_items ADD COLUMN sugars REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE recipe_items ADD COLUMN salt REAL NOT NULL DEFAULT 0")

        // Completa gli alimenti di base già presenti con zuccheri, sale e allergeni.
        SeedData.extras.forEach { (name, e) ->
            db.execSQL(
                "UPDATE foods SET sugars100 = ?, salt100 = ?, allergens = ? WHERE name = ? AND isCustom = 0",
                arrayOf<Any?>(e.sugars, e.salt, Allergen.encode(e.allergens), name),
            )
        }
    }
}

/** v2 → v3: piano giornaliero, pasti fuori prenotati e frequenza d'uso. Solo tabelle nuove: i dati restano. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `day_plans` (`epochDay` INTEGER NOT NULL, `type` TEXT NOT NULL, `sportType` TEXT, " +
                "`sportIntensity` TEXT, `sportMinutes` INTEGER, `sportKcal` REAL, PRIMARY KEY(`epochDay`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `planned_meals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`slot` TEXT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL, `kcal` REAL NOT NULL, `protein` REAL NOT NULL, " +
                "`carbs` REAL NOT NULL, `fat` REAL NOT NULL, `fiber` REAL NOT NULL, `sugars` REAL NOT NULL, `salt` REAL NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_meals_epochDay` ON `planned_meals` (`epochDay`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `choice_usage` (`category` TEXT NOT NULL, `choice` TEXT NOT NULL, `count` INTEGER NOT NULL, " +
                "`lastUsedAt` INTEGER NOT NULL, PRIMARY KEY(`category`, `choice`))",
        )
        // Le scelte già fatte contano da subito per l'ordine di frequenza.
        db.execSQL("INSERT INTO choice_usage SELECT 'SPORT', type, COUNT(*), MAX(createdAt) FROM activities GROUP BY type")
        db.execSQL("INSERT INTO choice_usage SELECT 'WATER', CAST(ml AS TEXT), COUNT(*), MAX(createdAt) FROM water GROUP BY ml")
    }
}

/** v3 → v4: settimana tipo, ricette fissate, lista della spesa, promemoria serale. I dati restano. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE day_plans ADD COLUMN auto INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN eveningEnabled INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN eveningHour INTEGER NOT NULL DEFAULT 21")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN eveningMinute INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN weeklyBudgetEnabled INTEGER NOT NULL DEFAULT 1")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `week_days` (`dayOfWeek` INTEGER NOT NULL, `type` TEXT NOT NULL, `sportType` TEXT, " +
                "`sportIntensity` TEXT, `sportMinutes` INTEGER, `sportKcal` REAL, PRIMARY KEY(`dayOfWeek`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `week_meals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dayOfWeek` INTEGER NOT NULL, " +
                "`slot` TEXT NOT NULL, `kind` TEXT NOT NULL, `kcal` REAL NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_week_meals_dayOfWeek` ON `week_meals` (`dayOfWeek`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `menu_picks` (`epochDay` INTEGER NOT NULL, `slot` TEXT NOT NULL, `recipe` TEXT NOT NULL, " +
                "PRIMARY KEY(`epochDay`, `slot`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `shopping_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`grams` REAL NOT NULL, `checked` INTEGER NOT NULL, `custom` INTEGER NOT NULL)",
        )
    }
}

/** v4 → v5: periodi di festa. I dati restano. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `holidays` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`startDay` INTEGER NOT NULL, `endDay` INTEGER NOT NULL, `dailyKcal` INTEGER NOT NULL)",
        )
    }
}
