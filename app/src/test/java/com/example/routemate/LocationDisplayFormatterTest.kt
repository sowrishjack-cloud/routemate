package com.example.routemate

import com.example.routemate.utils.LocationDisplayFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationDisplayFormatterTest {

    @Test
    fun parsesCoordinateStringsAndRejectsPlaceNames() {
        val parsed = LocationDisplayFormatter.parseCoordinates("13.0280, 80.0162")
        assertNotNull(parsed)
        assertEquals(13.0280, parsed!!.first, 0.0001)
        assertEquals(80.0162, parsed.second, 0.0001)

        assertNotNull(LocationDisplayFormatter.parseCoordinates("Lat: 13.0278, Lng: 80.0161"))
        assertNull(LocationDisplayFormatter.parseCoordinates("Mevalurkuppam"))
        assertNull(LocationDisplayFormatter.parseCoordinates("NH 48 Toll Plaza"))
    }

    @Test
    fun detectsNumericIdsAndRawCoordinates() {
        assertTrue(LocationDisplayFormatter.isCoordinateOrIdString("13.0280, 80.0162"))
        assertTrue(LocationDisplayFormatter.isCoordinateOrIdString("47"))
        assertFalse(LocationDisplayFormatter.isCoordinateOrIdString("Mevalurkuppam"))
        assertFalse(LocationDisplayFormatter.isCoordinateOrIdString("Leh Ladakh"))
    }

    @Test
    fun formatsCleanRouteWithoutCoordinatesOrIdentifiers() {
        assertEquals(
            "Starting location unavailable → Leh",
            LocationDisplayFormatter.formatRoute(
                start = "13.0280, 80.0162",
                dest = "leh",
                rawRoute = "13.0280, 80.0162 → leh"
            )
        )
        assertEquals(
            "Mevalurkuppam → Delhi",
            LocationDisplayFormatter.formatRoute(
                start = "Mevalurkuppam",
                dest = "delhi",
                rawRoute = "Mevalurkuppam - delhi"
            )
        )
        assertEquals(
            "Chennai → Pondicherry",
            LocationDisplayFormatter.formatRoute(
                start = null,
                dest = null,
                rawRoute = "Chennai → Pondicherry"
            )
        )
    }

    @Test
    fun filtersMunicipalWardLabelsButKeepsRealPlaces() {
        assertTrue(LocationDisplayFormatter.isGenericAdminDivision("Ward 51"))
        assertTrue(LocationDisplayFormatter.isGenericAdminDivision("Central Zone"))
        assertTrue(LocationDisplayFormatter.isGenericAdminDivision("Division 3"))
        assertFalse(LocationDisplayFormatter.isGenericAdminDivision("Coimbatore"))
        assertFalse(LocationDisplayFormatter.isGenericAdminDivision("Mevalurkuppam"))
    }
}
