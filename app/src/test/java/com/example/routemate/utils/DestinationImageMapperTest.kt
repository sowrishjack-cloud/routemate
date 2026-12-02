package com.example.routemate.utils

import com.example.routemate.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DestinationImageMapperTest {

    @Test
    fun `five required test teams resolve to distinct destination images`() {
        val rajasthan = DestinationImageMapper.getDestinationImageRes("Rajasthan")
        val ladakh = DestinationImageMapper.getDestinationImageRes("Ladakh")
        val goa = DestinationImageMapper.getDestinationImageRes("Goa")
        val ooty = DestinationImageMapper.getDestinationImageRes("Ooty")
        val munnar = DestinationImageMapper.getDestinationImageRes("Munnar")

        assertEquals(R.drawable.dest_rajasthan, rajasthan)
        assertEquals(R.drawable.dest_leh_ladakh, ladakh)
        assertEquals(R.drawable.dest_goa, goa)
        assertEquals(R.drawable.dest_ooty, ooty)
        assertEquals(R.drawable.dest_munnar, munnar)

        val uniqueImages = setOf(rajasthan, ladakh, goa, ooty, munnar)
        assertEquals(5, uniqueImages.size)
    }

    @Test
    fun `all major indian touring regions resolve to specific images`() {
        assertEquals(R.drawable.dest_manali, DestinationImageMapper.getDestinationImageRes("Manali"))
        assertEquals(R.drawable.dest_coorg, DestinationImageMapper.getDestinationImageRes("Coorg"))
        assertEquals(R.drawable.dest_kerala, DestinationImageMapper.getDestinationImageRes("Kerala"))
        assertEquals(R.drawable.dest_pondicherry, DestinationImageMapper.getDestinationImageRes("Pondicherry"))
        assertEquals(R.drawable.dest_yelagiri, DestinationImageMapper.getDestinationImageRes("Yelagiri"))
        assertEquals(R.drawable.dest_araku, DestinationImageMapper.getDestinationImageRes("Araku Valley"))
        assertEquals(R.drawable.dest_spiti_valley, DestinationImageMapper.getDestinationImageRes("Spiti Valley"))
        assertEquals(R.drawable.dest_meghalaya, DestinationImageMapper.getDestinationImageRes("Meghalaya"))
        assertEquals(R.drawable.dest_rann_of_kutch, DestinationImageMapper.getDestinationImageRes("Rann of Kutch"))
        assertEquals(R.drawable.dest_delhi, DestinationImageMapper.getDestinationImageRes("Delhi"))
    }

    @Test
    fun `normalization handles case spaces and spelling variations`() {
        assertEquals(R.drawable.dest_pondicherry, DestinationImageMapper.getDestinationImageRes("  PUDUCHERRY  "))
        assertEquals(R.drawable.dest_ooty, DestinationImageMapper.getDestinationImageRes("Udhagamandalam (Ooty)"))
        assertEquals(R.drawable.dest_coorg, DestinationImageMapper.getDestinationImageRes("kodagu-madikeri"))
        assertEquals(R.drawable.dest_rann_of_kutch, DestinationImageMapper.getDestinationImageRes("Kachchh, Gujarat"))
        assertEquals(R.drawable.dest_meghalaya, DestinationImageMapper.getDestinationImageRes("Cherrapunjee, Meghalaya"))
        assertEquals(R.drawable.dest_goa, DestinationImageMapper.getDestinationImageRes(null, "Coimbatore → Goa"))
    }

    @Test
    fun `unknown destination does not default to himalayan snow image`() {
        val unknown = DestinationImageMapper.getDestinationImageRes("Some Custom Town")
        assertNotEquals(R.drawable.dest_leh_ladakh, unknown)
    }
}
