package com.example.routemate.utils

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.routemate.R

/**
 * Centralized mapper that resolves Indian riding destinations to visually relevant
 * scenic landscape drawables, gradients, and taglines.
 */
object DestinationImageMapper {

    private data class DestinationRule(
        val keywords: List<String>,
        @DrawableRes val imageRes: Int,
        val gradientColors: List<Color>,
        val tagline: String
    )

    private val rules = listOf(
        // 1. Rajasthan / Thar Desert
        DestinationRule(
            keywords = listOf(
                "rajasthan", "jaisalmer", "jaipur", "jodhpur", "udaipur",
                "bikaner", "pushkar", "ajmer", "chittorgarh", "mount abu",
                "thar", "sam sand dunes", "mandawa", "kumbhalgarh", "ranthambore"
            ),
            imageRes = R.drawable.dest_rajasthan,
            gradientColors = listOf(Color(0xFF4A2511), Color(0xFF8C4A1E), Color(0xFFC87D32)),
            tagline = "Golden Desert Dunes, Forts & Open Highways"
        ),
        // 2. Rann of Kutch / Gujarat
        DestinationRule(
            keywords = listOf(
                "rann of kutch", "rann", "kutch", "kachchh", "bhuj", "dholavira",
                "mandvi", "gujarat", "dwarka", "somnath", "gir", "saputara",
                "ahmedabad", "vadodara", "surat", "junagadh", "diu"
            ),
            imageRes = R.drawable.dest_rann_of_kutch,
            gradientColors = listOf(Color(0xFF1A3A5C), Color(0xFF3E7CB1), Color(0xFF81A4CD)),
            tagline = "White Salt Desert Horizons & Straight Touring Roads"
        ),
        // 3. Leh / Ladakh / High Himalayan Passes
        DestinationRule(
            keywords = listOf(
                "ladakh", "leh", "pangong", "khardung", "umling", "chang la",
                "hanle", "tso moriri", "zanskar", "kargil", "drass", "nubra",
                "diskit", "lamayuru", "sikkim", "gangtok", "gurudongmar",
                "nathula", "lachung", "lachen", "tawang", "bumla", "sela pass",
                "arunachal"
            ),
            imageRes = R.drawable.dest_leh_ladakh,
            gradientColors = listOf(Color(0xFF0F3057), Color(0xFF00587A), Color(0xFF008891)),
            tagline = "Himalayan High Passes & Snow-Capped Peaks"
        ),
        // 4. Spiti Valley / Rocky High-Altitude Himalayan Circuits
        DestinationRule(
            keywords = listOf(
                "spiti", "kaza", "tabo", "keylong", "jispa", "sissu", "kunzum",
                "chandratal", "sach pass", "kinnaur", "chitkul", "kalpa",
                "sangla", "chopta", "kedarnath", "badrinath", "auli", "harsil",
                "tungnath", "pithoragarh", "munsiyari"
            ),
            imageRes = R.drawable.dest_spiti_valley,
            gradientColors = listOf(Color(0xFF2C3E50), Color(0xFF4CA1AF), Color(0xFF2C3E50)),
            tagline = "Rugged Himalayan Canyons & High-Altitude Trails"
        ),
        // 5. Manali / Himachal / Uttarakhand / Kashmir Valleys
        DestinationRule(
            keywords = listOf(
                "manali", "rohtang", "atal tunnel", "solang", "kasol", "kullu",
                "shimla", "dharamshala", "mcleodganj", "dalhousie", "bir billing",
                "tirthan", "mussoorie", "nainital", "dehradun", "rishikesh",
                "haridwar", "almora", "kausani", "srinagar", "gulmarg",
                "sonamarg", "pahalgam", "gurez", "himachal", "uttarakhand",
                "kashmir", "jammu", "chandigarh", "amritsar"
            ),
            imageRes = R.drawable.dest_manali,
            gradientColors = listOf(Color(0xFF133B2E), Color(0xFF245E4F), Color(0xFF3A8672)),
            tagline = "Pine Valleys, Mountain Rivers & Snow Peaks"
        ),
        // 6. Meghalaya / Northeast India
        DestinationRule(
            keywords = listOf(
                "meghalaya", "shillong", "cherrapunji", "cherrapunjee", "sohra",
                "dawki", "mawsynram", "mawlynnong", "nongriat", "kaziranga",
                "assam", "guwahati", "ziro", "kohima", "nagaland", "mizoram",
                "tripura", "manipur", "darjeeling", "kalimpong", "northeast"
            ),
            imageRes = R.drawable.dest_meghalaya,
            gradientColors = listOf(Color(0xFF0A3A2A), Color(0xFF176B53), Color(0xFF26A684)),
            tagline = "Misty Green Hills, Waterfalls & Living Root Bridges"
        ),
        // 7. Ooty / Nilgiris
        DestinationRule(
            keywords = listOf(
                "ooty", "udhagamandalam", "nilgiri", "coonoor", "kotagiri",
                "kodaikanal", "kodai", "yercaud", "kolli", "valparai", "pollachi"
            ),
            imageRes = R.drawable.dest_ooty,
            gradientColors = listOf(Color(0xFF0A3A2A), Color(0xFF135E44), Color(0xFF1B8A6B)),
            tagline = "Nilgiri Hills, Tea Plantations & Hairpin Roads"
        ),
        // 8. Munnar / Tea Gardens & Misty Mountains
        DestinationRule(
            keywords = listOf(
                "munnar", "idukki", "wayanad", "vagamon", "ponmudi",
                "thekkady", "periyar", "nelliyampathy", "athirappilly"
            ),
            imageRes = R.drawable.dest_munnar,
            gradientColors = listOf(Color(0xFF0D3B26), Color(0xFF1C6E48), Color(0xFF2FA36B)),
            tagline = "Emerald Tea Gardens, Mist & Mountain Curves"
        ),
        // 9. Kerala / Backwaters & Tropical Coast
        DestinationRule(
            keywords = listOf(
                "kerala", "alleppey", "alappuzha", "kochi", "cochin", "kovalam",
                "varkala", "kumarakom", "munroe", "bekal", "kannur",
                "kozhikode", "trivandrum", "thiruvananthapuram", "thrissur"
            ),
            imageRes = R.drawable.dest_kerala,
            gradientColors = listOf(Color(0xFF0B3C36), Color(0xFF16695E), Color(0xFF239B8B)),
            tagline = "Palm-Lined Backwaters, Greenery & Coastal Vistas"
        ),
        // 10. Coorg / Western Ghats Coffee Hills
        DestinationRule(
            keywords = listOf(
                "coorg", "kodagu", "madikeri", "chikmagalur", "chikkamagaluru",
                "kudremukh", "sakleshpur", "agumbe", "jog falls", "kabini",
                "bandipur", "mysore", "mysuru", "hampi", "badami", "karnataka"
            ),
            imageRes = R.drawable.dest_coorg,
            gradientColors = listOf(Color(0xFF1B3B2B), Color(0xFF2E6347), Color(0xFF45926B)),
            tagline = "Coffee Plantations, Western Ghats & Misty Trails"
        ),
        // 11. Goa / Konkan / West Coast
        DestinationRule(
            keywords = listOf(
                "goa", "panaji", "panjim", "calangute", "baga", "anjuna",
                "palolem", "margao", "konkan", "tarkarli", "malvan", "ratnagiri",
                "alibaug", "lonavala", "mahabaleshwar", "lavasa", "panchgani",
                "gokarna", "karwar", "udupi", "mangalore", "mumbai", "pune"
            ),
            imageRes = R.drawable.dest_goa,
            gradientColors = listOf(Color(0xFF071A3C), Color(0xFF1B4F72), Color(0xFF117A65)),
            tagline = "Palm-Lined Beaches, Coastal Highways & Sunsets"
        ),
        // 12. Pondicherry / East Coast & Heritage Seaside
        DestinationRule(
            keywords = listOf(
                "pondicherry", "puducherry", "pondy", "auroville", "mahabalipuram",
                "mamallapuram", "chennai", "marina", "rameswaram", "dhanushkodi",
                "kanyakumari", "tranquebar", "tharangambadi", "puri", "konark",
                "gopalpur", "andaman", "havelock", "port blair"
            ),
            imageRes = R.drawable.dest_pondicherry,
            gradientColors = listOf(Color(0xFF102A43), Color(0xFF24527A), Color(0xFF398AB9)),
            tagline = "French Quarters, Seaside Roads & Coastal Breeze"
        ),
        // 13. Araku Valley / Eastern Ghats
        DestinationRule(
            keywords = listOf(
                "araku", "lambasingi", "visakhapatnam", "vizag", "anantagiri",
                "maredumilli", "papikondalu", "andhra", "tirupati", "tirumala",
                "srisailam", "gandikota", "lepakshi"
            ),
            imageRes = R.drawable.dest_araku,
            gradientColors = listOf(Color(0xFF1A3A28), Color(0xFF2D6A4F), Color(0xFF52B788)),
            tagline = "Eastern Ghats, Coffee Valleys & Winding Passes"
        ),
        // 14. Yelagiri / South & Deccan Hills & Highways
        DestinationRule(
            keywords = listOf(
                "yelagiri", "horsley", "nandi", "bengaluru", "bangalore",
                "vellore", "krishnagiri", "dharmapuri", "hogenakkal", "jawadhu",
                "javadi", "madurai", "trichy", "coimbatore", "hyderabad",
                "warangal", "bidar", "tamil nadu", "telangana"
            ),
            imageRes = R.drawable.dest_yelagiri,
            gradientColors = listOf(Color(0xFF163829), Color(0xFF276749), Color(0xFF38A169)),
            tagline = "Green Hills, Hairpin Bends & Scenic Highways"
        ),
        // 15. North & Central India Plains / Heritage Cities (Delhi, Agra, Varanasi, MP)
        DestinationRule(
            keywords = listOf(
                "delhi", "new delhi", "agra", "mathura", "vrindavan", "varanasi",
                "lucknow", "ayodhya", "prayagraj", "khajuraho", "bhopal",
                "indore", "ujjain", "gwalior", "orchha", "pachmarhi", "madhya pradesh"
            ),
            imageRes = R.drawable.dest_delhi,
            gradientColors = listOf(Color(0xFF3B2818), Color(0xFF7D532B), Color(0xFFB68145)),
            tagline = "Heritage Boulevards & North Indian Touring Routes"
        )
    )

    private val regionalFallbacks = listOf(
        R.drawable.dest_yelagiri,
        R.drawable.dest_coorg,
        R.drawable.dest_araku,
        R.drawable.dest_rajasthan,
        R.drawable.dest_goa
    )

    /**
     * Normalizes raw destination strings by trimming, lowercasing, and removing punctuation.
     */
    fun normalize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Extracts the target destination portion if only a combined route string is provided.
     */
    fun resolveDestinationQuery(destination: String?, route: String? = null): String {
        val cleanDest = normalize(destination)
        if (cleanDest.isNotBlank() && cleanDest != "scenic route" && cleanDest != "scenic ride") {
            return cleanDest
        }
        val rawRoute = route ?: return ""
        val afterArrow = when {
            rawRoute.contains("→") -> rawRoute.substringAfterLast("→")
            rawRoute.contains("->") -> rawRoute.substringAfterLast("->")
            rawRoute.contains(" to ", ignoreCase = true) -> rawRoute.substringAfterLast(" to ")
            else -> rawRoute
        }
        return normalize(afterArrow)
    }

    private fun findRule(destination: String?, route: String? = null): DestinationRule? {
        val query = resolveDestinationQuery(destination, route)
        if (query.isBlank()) return null

        // Prefer longest/most-specific keyword match first
        return rules
            .asSequence()
            .mapNotNull { rule ->
                val bestKeywordLen = rule.keywords
                    .filter { kw -> query.contains(kw) }
                    .maxOfOrNull { it.length }
                if (bestKeywordLen != null) rule to bestKeywordLen else null
            }
            .maxByOrNull { it.second }
            ?.first
    }

    /**
     * Returns a destination-relevant drawable resource ID.
     * Uses regional fallbacks when no specific keyword matches so unrelated destinations
     * do not all collapse to the same Himalayan image.
     */
    @DrawableRes
    fun getDestinationImageRes(destination: String?, route: String? = null): Int {
        findRule(destination, route)?.let { return it.imageRes }

        val normalized = resolveDestinationQuery(destination, route)
        if (normalized.isBlank()) return R.drawable.dest_yelagiri

        val index = (normalized.hashCode() and 0x7fffffff) % regionalFallbacks.size
        return regionalFallbacks[index]
    }

    fun getDestinationFallbackGradient(destination: String?, route: String? = null): Brush {
        val colors = findRule(destination, route)?.gradientColors
            ?: listOf(Color(0xFF071A3C), Color(0xFF124D91), Color(0xFF20A6C9))
        return Brush.verticalGradient(colors)
    }

    fun getDestinationTagline(destination: String?, route: String? = null): String {
        return findRule(destination, route)?.tagline ?: "Scenic Motorcycle Touring Route"
    }
}
