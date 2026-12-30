package app.patinaandpolish.simplyorthodox.data.catalog

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Room handle over the catalog that ships in `assets/catalog.db`, which is copied
 * out on first launch.
 *
 * **Raise [CATALOG_VERSION] whenever the catalog's content changes**, even if its
 * columns don't: a phone that already has this version keeps its old copy. On a new
 * version Room replaces the whole file, which is safe because nothing here is the
 * user's own (favorites live in `FollowPreferences`).
 */
@Database(
    entities = [CatalogEntryEntity::class, IconSaintEntity::class],
    version = CATALOG_VERSION,
    exportSchema = true,
)
abstract class CatalogDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao

    companion object {
        private const val FILE_NAME = "catalog.db"

        @Volatile
        private var instance: CatalogDatabase? = null

        fun create(context: Context): CatalogDatabase =
            instance ?: synchronized(this) {
                instance ?: Room
                    .databaseBuilder(
                        context.applicationContext, CatalogDatabase::class.java, FILE_NAME,
                    )
                    .createFromAsset(FILE_NAME)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}

const val CATALOG_VERSION = 5
