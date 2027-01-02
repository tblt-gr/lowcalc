package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A stored day. [date] is written as 2027-01-05, so that the order of the texts is that of the dates. */
@Entity(tableName = "day")
internal data class DayEntity(
    @PrimaryKey val date: String,
    @Embedded val targets: TargetColumns,
)
