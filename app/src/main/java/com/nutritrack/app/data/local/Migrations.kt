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
