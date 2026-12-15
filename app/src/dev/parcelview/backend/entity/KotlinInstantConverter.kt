package dev.parcelview.backend.entity

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

@Converter(autoApply = true)
class KotlinInstantConverter : AttributeConverter<Instant, java.time.Instant> {
    override fun convertToDatabaseColumn(attribute: Instant?): java.time.Instant? = attribute?.toJavaInstant()

    override fun convertToEntityAttribute(dbData: java.time.Instant?): Instant? = dbData?.toKotlinInstant()
}
