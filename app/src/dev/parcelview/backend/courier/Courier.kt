package dev.parcelview.backend.courier

enum class Courier(val displayName: String) {
    AMAZON("Amazon"),
    DHL("DHL"),
    FEDEX("FedEx"),
    ONTRAC("OnTrac"),
    UPS("UPS"),
    USPS("USPS"),
    UNKNOWN("Unknown"),
    ;

    val id: String get() = name.lowercase()
}