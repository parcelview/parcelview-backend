package dev.parcelview.backend.courier

import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class CourierDetectorTest {

    private val registry = mockk<CourierClientRegistry> {
        every { supportedCouriers() } returns listOf(Courier.FEDEX, Courier.ONTRAC, Courier.UPS, Courier.USPS)
    }
    private val detector = CourierDetector(registry)

    @ParameterizedTest
    @CsvSource(
        "1Z999AA10123456784, ups",
        "9400111899223197428490, usps",
        "9205590164917312751089, usps",
        "EC123456789US, usps",
        "123456789012, fedex",
        "123456789012345, fedex",
        "9611020987654312345672, fedex",
        "C11031500001879, ontrac",
        "D10010976451279, ontrac",
        "1LS123456789012, ontrac",
    )
    fun `detects a single courier from a distinctive format`(trackingNumber: String, expected: String) {
        assertThat(detector.detect(trackingNumber).map { it.id }).containsExactly(expected)
    }

    @Test
    fun `ignores spaces, dashes and case`() {
        assertThat(detector.detect(" 1z 999-aa1 0123456784 ")).containsExactly(Courier.UPS)
    }

    @Test
    fun `a shared format returns every matching courier`() {
        assertThat(detector.detect("12345678901234567890"))
            .containsExactly(Courier.FEDEX, Courier.USPS).inOrder()
    }

    @Test
    fun `a distinctive prefix beats a bare length match`() {
        assertThat(detector.detect("9200190164917312751089")).containsExactly(Courier.USPS)
        assertThat(detector.detect("1234567890123456789012")).containsExactly(Courier.FEDEX)
    }

    @Test
    fun `an unrecognised or blank number returns nothing`() {
        assertThat(detector.detect("not-a-tracking-number")).isEmpty()
        assertThat(detector.detect("   ")).isEmpty()
    }

    @Test
    fun `couriers that are not configured are never returned`() {
        every { registry.supportedCouriers() } returns listOf(Courier.USPS)

        assertThat(detector.detect("1Z999AA10123456784")).isEmpty()
        assertThat(detector.detect("12345678901234567890")).containsExactly(Courier.USPS)
    }
}
