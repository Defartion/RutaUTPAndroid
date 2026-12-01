package com.example.rutautpnative

import com.example.rutautpnative.data.tracking.RouteChangesService
import com.example.rutautpnative.data.tracking.RouteChangesService.AlertaCambio
import com.example.rutautpnative.data.tracking.RouteChangesService.SnapshotJSON
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class RouteChangesContractTest {
    private val now = 1_790_000_000.0
    private val json = Json { ignoreUnknownKeys = true }
    private val alert = AlertaCambio("a1", "line-1", "works", -8.1, -79.0, "Avenida", 2, now + 86_400)

    @Test fun oldFormatStillWorksAndNewReasonsAreAccepted() {
        val old = json.decodeFromString<SnapshotJSON>("""{
            "schemaVersion":1,"timestamp":$now,"alerts":[{"id":"old","routeId":"line-1",
            "reason":"closure","lat":-8.1,"lon":-79.0,"place":"Avenida",
            "confirmations":2,"expiresAt":${now + 900}}]}
        """.trimIndent())
        assertEquals(2, old.minimo)
        assertEquals(listOf("old"), old.alertasValidas(now).map { it.id })
        val new = SnapshotJSON(1, now, 3, listOf(
            alert.copy(confirmations = 3),
            alert.copy(id = "b", reason = "traffic", expiresAt = now + 1800, confirmations = 3),
            alert.copy(id = "c", reason = "crash", expiresAt = now + 3600, confirmations = 3),
            alert.copy(id = "d", reason = "closure", expiresAt = now + 43200, confirmations = 3),
            alert.copy(id = "e", reason = "detour", confirmations = 3),
            alert.copy(id = "f", confirmations = 2)
        ))
        assertEquals(listOf("a1", "b", "c", "d", "e"), new.alertasValidas(now).map { it.id })
    }

    @Test fun rejectsExpiredUnknownDuplicateAndIncompleteCoordinates() {
        val snapshot = SnapshotJSON(1, now, 1, listOf(
            alert, alert, alert.copy(id = "expired", expiresAt = now),
            alert.copy(id = "future", expiresAt = now + 90_000),
            alert.copy(id = "unknown", reason = "other"),
            alert.copy(id = "end", endLat = -8.0),
            alert.copy(id = "outside", endLat = -91.0, endLon = -79.0),
            alert.copy(id = "one", confirmations = 1)
        ))
        assertEquals(listOf(alert), snapshot.alertasValidas(now))
    }

    @Test fun preservesValidTracesAndSimulatedFlagWithoutAcceptingMalformedTrace() {
        val traced = alert.copy(via = "Otra avenida", endLat = 43.252, endLon = -126.453,
            path = "_p~iF~ps|U_ulLnnqC_mqNvxq`@", simulated = true)
        val bad = traced.copy(id = "bad", path = "_")
        val result = SnapshotJSON(1, now, null, listOf(traced, bad)).alertasValidas(now)
        assertEquals(2, result.size)
        assertEquals(true, result.first().simulated)
        assertEquals(3, result.first().calleNueva.size)
        assertNull(result.last().path)
        assertTrue(result.last().calleNueva.isEmpty())
    }
}
