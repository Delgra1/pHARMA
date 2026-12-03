package kz.pharmabeta.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "medicines")
data class Medicine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val activeIngredient: String,
    val category: String,
    val sideEffects: String,
    val cautions: String,
    val sourceName: String,
    val sourceUrl: String,
    val reviewed: Boolean = false
)
