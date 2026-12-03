package kz.pharmabeta.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Medicine::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medicineDao(): MedicineDao

    companion object {
        private const val REGISTRY_URL = "https://register.ndda.kz/"
        @Volatile private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase {
            val database = INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext, AppDatabase::class.java, "pharma_beta.db"
                ).build().also { INSTANCE = it }
            }
            return database
        }

        /** Call from an IO coroutine before displaying the catalog. */
        suspend fun seedIfEmpty(database: AppDatabase) {
            if (database.medicineDao().count() == 0) {
                database.medicineDao().insertAll(starterMedicines)
            }
        }

        private fun template(
            name: String,
            ingredient: String,
            category: String,
            note: String = ""
        ) = Medicine(
            name = name,
            activeIngredient = ingredient,
            category = category,
            sideEffects = "НЕ ПРОВЕРЕНО. Внесите возможные нежелательные реакции из официальной инструкции именно этого препарата, дозировки и производителя. Не используйте эту карточку для принятия медицинских решений.",
            cautions = ("Карточка — стартовый шаблон. Проверьте регистрацию, форму выпуска, дозировку, противопоказания и предупреждения по официальной инструкции в Государственном реестре лекарственных средств РК. " + note).trim(),
            sourceName = "Госреестр лекарственных средств РК — требуется найти и проверить конкретную запись",
            sourceUrl = REGISTRY_URL,
            reviewed = false
        )

        // These are starter search terms, not confirmation that every named brand,
        // strength or dosage form is currently registered in Kazakhstan.
        // Medical text is intentionally not fabricated; all entries require review.
        private val starterMedicines = listOf(
            template("Ибупрофен-АКОС", "Ибупрофен", "НПВП / обезболивающее", "Сверьте точное торговое название и производителя."),
            template("Валериана (препараты валерианы)", "Экстракт/сырьё валерианы — уточнить по упаковке", "Растительное средство", "Состав и концентрация зависят от конкретной формы."),
            template("Амоксициллин", "Амоксициллин", "Антибиотик / пенициллины", "Применение антибиотиков — по назначению медицинского специалиста."),
            template("Амоксициллин + клавулановая кислота", "Амоксициллин, клавулановая кислота", "Антибиотик / комбинация", "Уточните конкретный зарегистрированный препарат и дозировку."),
            template("Азитромицин", "Азитромицин", "Антибиотик / макролиды", "Применение антибиотиков — по назначению медицинского специалиста."),
            template("Цефиксим", "Цефиксим", "Антибиотик / цефалоспорины", "Применение антибиотиков — по назначению медицинского специалиста."),
            template("Цефуроксим", "Цефуроксим", "Антибиотик / цефалоспорины", "Уточните форму выпуска и путь применения."),
            template("Доксициклин", "Доксициклин", "Антибиотик / тетрациклины", "Применение антибиотиков — по назначению медицинского специалиста."),
            template("Витамин D3", "Колекальциферол", "Витамины", "Уточните концентрацию и форму выпуска."),
            template("Витамин C", "Аскорбиновая кислота", "Витамины", "Уточните состав и дозировку конкретного продукта."),
            template("Комплекс витаминов", "Состав зависит от продукта", "Витамины / комплекс", "Запишите все активные компоненты с упаковки."),
            template("Магний + витамин B6", "Соли магния, пиридоксин — уточнить по упаковке", "Минеральные комплексы", "Состав и дозировка различаются между продуктами."),
            template("Кальций", "Соль кальция — уточнить по упаковке", "Минеральные препараты", "Уточните соль кальция, дозировку и лекарственную форму."),
            template("Кальций + витамин D3", "Соединение кальция, колекальциферол — уточнить", "Минерально-витаминный комплекс", "Сверьте количество элементарного кальция и дозировку витамина D."),
            template("Парацетамол", "Парацетамол", "Обезболивающее / жаропонижающее"),
            template("Лоратадин", "Лоратадин", "Антигистаминное средство"),
            template("Цетиризин", "Цетиризин", "Антигистаминное средство"),
            template("Омепразол", "Омепразол", "Средство для снижения кислотности"),
            template("Препарат железа", "Соль железа — уточнить по упаковке", "Препараты железа", "Не объединяйте разные соли и формы в одну проверенную карточку.")
        )
    }
}
