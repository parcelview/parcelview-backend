package dev.parcelview.backend.entity

import com.google.common.truth.Truth.assertThat
import kotlin.time.Instant
import org.junit.jupiter.api.Test

class KotlinInstantConverterTest {

    private val converter = KotlinInstantConverter()

    @Test
    fun `round-trips an instant through java time without losing precision`() {
        val instant = Instant.parse("2026-12-14T21:22:55.123456Z")

        val column = converter.convertToDatabaseColumn(instant)

        assertThat(column).isEqualTo(java.time.Instant.parse("2026-12-14T21:22:55.123456Z"))
        assertThat(converter.convertToEntityAttribute(column)).isEqualTo(instant)
    }

    @Test
    fun `null stays null`() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull()
        assertThat(converter.convertToEntityAttribute(null)).isNull()
    }
}
