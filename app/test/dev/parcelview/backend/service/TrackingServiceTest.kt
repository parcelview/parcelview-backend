package dev.parcelview.backend.service

import com.google.common.truth.Truth.assertThat
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.CourierClient
import dev.parcelview.backend.courier.CourierClientRegistry
import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.entity.TrackingEvent
import dev.parcelview.backend.repository.TrackingRepository
import dev.parcelview.backend.service.exceptions.TrackingException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TrackingServiceTest {

    private val trackingRepository = mockk<TrackingRepository>()
    private val courierClientRegistry = mockk<CourierClientRegistry>()
    private val courierClient = mockk<CourierClient>()

    private val service = TrackingService(trackingRepository, courierClientRegistry)

    private val now = Instant.now()
    private val fakeTrackingNumber = "fake-tracking-number"
    private val fakeCourierName = "usps"

    private val supportedCarriers = setOf("usps", "fedex", "dhl")

    private fun createFakeEvent(
        id: UUID? = UUID.randomUUID(),
        timestamp: Instant = now,
        status: ParcelStatus = ParcelStatus.IN_TRANSIT,
        eventCode: String = "CODE1",
    ) = TrackingEvent(
        id = id,
        timestamp = timestamp,
        courier = Courier.USPS,
        status = status,
        eventCode = eventCode,
    )

    private fun createFakeTracking(
        id: UUID? = UUID.randomUUID(),
        status: ParcelStatus = ParcelStatus.IN_TRANSIT,
        lastUpdated: Instant = now,
        events: MutableSet<TrackingEvent> = mutableSetOf(),
    ) = Tracking(
        id = id,
        trackingNumber = fakeTrackingNumber,
        courier = fakeCourierName,
        status = status,
        lastUpdated = lastUpdated,
        events = events,
    )

    @BeforeEach
    fun setUp() {
        every { courierClientRegistry.getCourier(fakeCourierName) } returns courierClient
        every { courierClientRegistry.supportedCouriers() } returns supportedCarriers
    }

    @Nested
    inner class CourierNotFound {

        @Test
        fun `throws CourierNotFoundException when courier is not registered`() = runTest {
            every { courierClientRegistry.getCourier("unknown") } returns null
            every { trackingRepository.findByTrackingNumberAndCourierIgnoreCase(any(), any()) } returns null

            val ex = assertThrows<TrackingException.CourierNotFoundException> {
                service.getTracking(fakeTrackingNumber, "unknown")
            }

            assertThat(ex.courier).isEqualTo("unknown")
            assertThat(ex.supportedCouriers).containsExactlyElementsIn(supportedCarriers)
        }

        @Test
        fun `error message contains the unsupported courier name`() = runTest {
            every { courierClientRegistry.getCourier("unknown") } returns null
            every { trackingRepository.findByTrackingNumberAndCourierIgnoreCase(any(), any()) } returns null

            val ex = assertThrows<TrackingException.CourierNotFoundException> {
                service.getTracking(fakeTrackingNumber, "unknown")
            }

            assertThat(ex.message).contains("unknown")
        }
    }

    @Nested
    inner class CachingLogic {

        @Test
        fun `returns cached result without fetching when status is DELIVERED`() = runTest {
            val cached = createFakeTracking(status = ParcelStatus.DELIVERED)
            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached

            val result = service.getTracking(fakeTrackingNumber, fakeCourierName)

            assertThat(result.id).isEqualTo(cached.id)
            coVerify(exactly = 0) { courierClient.fetchTracking(any()) }
        }

        @Test
        fun `returns cached result without fetching when lastUpdated is within 1 hour`() = runTest {
            val cached = createFakeTracking(lastUpdated = now.minus(Duration.ofMinutes(30)))
            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached

            val result = service.getTracking(fakeTrackingNumber, fakeCourierName)

            assertThat(result.id).isEqualTo(cached.id)
            coVerify(exactly = 0) { courierClient.fetchTracking(any()) }
        }

        @Test
        fun `fetches fresh data when cache is stale (older than 1 hour)`() = runTest {
            val staleTime = now.minus(Duration.ofHours(2))
            val cached = createFakeTracking(lastUpdated = staleTime)
            val fresh = createFakeTracking(id = null)

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh
            every { trackingRepository.save(any()) } answers { firstArg() }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            coVerify(exactly = 1) { courierClient.fetchTracking(fakeTrackingNumber) }
        }

        @Test
        fun `fetches fresh data when no cache entry exists`() = runTest {
            val fresh = createFakeTracking(id = null)

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns null
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh
            every { trackingRepository.save(any()) } answers { firstArg() }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            coVerify(exactly = 1) { courierClient.fetchTracking(fakeTrackingNumber) }
        }

        @Test
        fun `preserves cached id when saving fresh data`() = runTest {
            val cachedId = UUID.randomUUID()
            val cached = createFakeTracking(id = cachedId, lastUpdated = now.minus(Duration.ofHours(2)))
            val fresh = createFakeTracking(id = null)
            val savedSlot = slot<Tracking>()

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh
            every { trackingRepository.save(capture(savedSlot)) } answers { firstArg() }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            assertThat(savedSlot.captured.id).isEqualTo(cachedId)
        }

        @Test
        fun `returned cached events are sorted descending by timestamp`() = runTest {
            val earlier = createFakeEvent(timestamp = now.minus(Duration.ofHours(2)))
            val later = createFakeEvent(timestamp = now.minus(Duration.ofHours(1)))
            val cached = createFakeTracking(
                status = ParcelStatus.DELIVERED,
                events = mutableSetOf(earlier, later),
            )

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached

            val result = service.getTracking(fakeTrackingNumber, fakeCourierName)

            assertThat(result.events.first().timestamp).isEqualTo(later.timestamp)
            assertThat(result.events.last().timestamp).isEqualTo(earlier.timestamp)
        }
    }

    @Nested
    inner class MergeLogic {

        @Test
        fun `incoming events with no cache produces events with null ids`() = runTest {
            val incomingEvent = createFakeEvent(id = null, timestamp = now)
            val fresh = createFakeTracking(id = null, events = mutableSetOf(incomingEvent))

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns null
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh
            val savedSlot = slot<Tracking>()
            every { trackingRepository.save(capture(savedSlot)) } answers { firstArg() }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            val firstSave = savedSlot.captured
            assertThat(firstSave.events).hasSize(1)
            assertThat(firstSave.events.first().id).isNull()
        }

        @Test
        fun `matching cached event id is preserved for same timestamp`() = runTest {
            val sharedTimestamp = now.minus(Duration.ofHours(1))
            val existingId = UUID.randomUUID()

            val cachedEvent = createFakeEvent(id = existingId, timestamp = sharedTimestamp)
            val cached = createFakeTracking(lastUpdated = now.minus(Duration.ofHours(2)), events = mutableSetOf(cachedEvent))

            val incomingEvent = createFakeEvent(id = null, timestamp = sharedTimestamp)
            val fresh = createFakeTracking(id = null, events = mutableSetOf(incomingEvent))

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh
            val savedSlot = slot<Tracking>()
            every { trackingRepository.save(capture(savedSlot)) } answers { firstArg() }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            val mergedEvent = savedSlot.captured.events.first()
            assertThat(mergedEvent.id).isEqualTo(existingId)
        }

        @Test
        fun `new incoming event with no matching timestamp gets null id`() = runTest {
            val oldTimestamp = now.minus(Duration.ofHours(3))
            val newTimestamp = now.minus(Duration.ofHours(1))

            val cachedEvent = createFakeEvent(id = UUID.randomUUID(), timestamp = oldTimestamp)
            val cached = createFakeTracking(lastUpdated = now.minus(Duration.ofHours(2)), events = mutableSetOf(cachedEvent))

            val incomingEvent = createFakeEvent(id = null, timestamp = newTimestamp)
            val fresh = createFakeTracking(id = null, events = mutableSetOf(incomingEvent))

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh
            val savedSlot = slot<Tracking>()
            every { trackingRepository.save(capture(savedSlot)) } answers { firstArg() }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            assertThat(savedSlot.captured.events).hasSize(1)
            assertThat(savedSlot.captured.events.first().id).isNull()
        }

        @Test
        fun `merge produces correct count when incoming has more events than cache`() = runTest {
            val t1 = now.minus(Duration.ofHours(3))
            val t2 = now.minus(Duration.ofHours(2))
            val t3 = now.minus(Duration.ofHours(1))

            val cachedEvent = createFakeEvent(id = UUID.randomUUID(), timestamp = t1)
            val cached = createFakeTracking(lastUpdated = now.minus(Duration.ofHours(2)), events = mutableSetOf(cachedEvent))

            val fresh = createFakeTracking(
                id = null,
                events = mutableSetOf(
                    createFakeEvent(id = null, timestamp = t1),
                    createFakeEvent(id = null, timestamp = t2),
                    createFakeEvent(id = null, timestamp = t3),
                ),
            )

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh
            val savedSlot = slot<Tracking>()
            every { trackingRepository.save(capture(savedSlot)) } answers { firstArg() }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            assertThat(savedSlot.captured.events).hasSize(3)
        }

        // In theory this case should never happen, but it's worth testing anyway because of my logic
        @Test
        fun `merge does not produce duplicate events for same timestamp`() = runTest {
            val sharedTimestamp = now.minus(Duration.ofHours(1))

            val cachedEvent = createFakeEvent(id = UUID.randomUUID(), timestamp = sharedTimestamp)
            val cached = createFakeTracking(lastUpdated = now.minus(Duration.ofHours(2)), events = mutableSetOf(cachedEvent))

            val fresh = createFakeTracking(
                id = UUID.randomUUID(),
                events = mutableSetOf(
                    createFakeEvent(id = UUID.randomUUID(), timestamp = sharedTimestamp, eventCode = "CODE1"),
                    createFakeEvent(id = UUID.randomUUID(), timestamp = sharedTimestamp, eventCode = "CODE2"),
                ),
            )

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns cached
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh
            val savedSlot = slot<Tracking>()
            every { trackingRepository.save(capture(savedSlot)) } answers { firstArg() }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            assertThat(savedSlot.captured.events).hasSize(1)
        }

        @Test
        fun `trackingId is backfilled on events after second save`() = runTest {
            val savedId = UUID.randomUUID()
            val incomingEvent = createFakeEvent(id = null, timestamp = now)
            val fresh = createFakeTracking(id = null, events = mutableSetOf(incomingEvent))
            val afterFirstSave = fresh.copy(id = savedId)

            every {
                trackingRepository.findByTrackingNumberAndCourierIgnoreCase(fakeTrackingNumber, fakeCourierName)
            } returns null
            coEvery { courierClient.fetchTracking(fakeTrackingNumber) } returns fresh

            val saveArgs = mutableListOf<Tracking>()
            every { trackingRepository.save(capture(saveArgs)) } answers {
                if (saveArgs.size == 1) afterFirstSave else firstArg()
            }

            service.getTracking(fakeTrackingNumber, fakeCourierName)

            assertThat(saveArgs).hasSize(2)
            val secondSaveArg = saveArgs[1]
            assertThat(secondSaveArg.events).isNotEmpty()
            secondSaveArg.events.forEach { event ->
                assertThat(event.trackingId).isEqualTo(savedId)
            }
        }
    }
}
