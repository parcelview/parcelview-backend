package dev.parcelview.backend.courier

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class CourierMappingTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
        Delivered                                    | DELIVERED
        'Delivered, Front Door'                      | DELIVERED
        Out for Delivery                             | OUT_FOR_DELIVERY
        Out For Delivery Today                       | OUT_FOR_DELIVERY
        In transit                                   | IN_TRANSIT
        Arrived at USPS Regional Facility            | IN_TRANSIT
        Picked up                                    | PICKED_UP
        USPS in possession of item                   | PICKED_UP
        Delivery exception                           | EXCEPTION
        Shipment exception                           | EXCEPTION
        Delayed                                      | EXCEPTION
        Clearance delay                              | EXCEPTION
        Delivery Attempted                           | EXCEPTION
        Delivery Attempt                             | EXCEPTION
        Alert                                        | EXCEPTION
        Notice Left (No Authorized Recipient Available) | EXCEPTION
        Return to Sender                             | EXCEPTION
        Returned to shipper                          | EXCEPTION
        Not delivered                                | EXCEPTION
        Undeliverable as Addressed                   | EXCEPTION
        Package could not be delivered               | EXCEPTION
        Held at facility                             | EXCEPTION
        Refused by recipient                         | EXCEPTION
        Package damaged                              | EXCEPTION
        Incorrect address                            | EXCEPTION
        Shipment cancelled                           | EXCEPTION
        Label Created                                | UNKNOWN
        Pre-Shipment                                 | UNKNOWN
        ''                                           | UNKNOWN""",
    )
    fun `normalises courier status text`(raw: String, expected: ParcelStatus) {
        assertThat(CourierMapping.normaliseStatus(raw)).isEqualTo(expected)
    }
}
