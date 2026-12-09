package app.liftbook.data.db

import androidx.room3.ColumnTypeConverter
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import java.time.Instant
import java.time.LocalDate

// Compact text encodings: lists are short (a few muscles, up to ~8 sets) and never queried by element.
class Converters {
    @ColumnTypeConverter
    fun stringsToText(value: List<String>): String = value.joinToString("\u001F")

    @ColumnTypeConverter
    fun textToStrings(value: String): List<String> = if (value.isEmpty()) emptyList() else value.split('\u001F')

    @ColumnTypeConverter
    fun musclesToText(value: List<Muscle>): String = value.joinToString(",") { it.name }

    @ColumnTypeConverter
    fun textToMuscles(value: String): List<Muscle> =
        if (value.isEmpty()) emptyList() else value.split(',').map(Muscle::valueOf)

    @ColumnTypeConverter
    fun setTypesToText(value: List<SetType>): String = String(CharArray(value.size) { value[it].code })

    @ColumnTypeConverter
    fun textToSetTypes(value: String): List<SetType> = value.map(SetType::fromCode)

    @ColumnTypeConverter
    fun dateToEpochDay(value: LocalDate): Long = value.toEpochDay()

    @ColumnTypeConverter
    fun epochDayToDate(value: Long): LocalDate = LocalDate.ofEpochDay(value)

    @ColumnTypeConverter
    fun instantToMillis(value: Instant): Long = value.toEpochMilli()

    @ColumnTypeConverter
    fun millisToInstant(value: Long): Instant = Instant.ofEpochMilli(value)
}
