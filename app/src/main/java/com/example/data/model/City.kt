package com.example.data.model

data class City(
    val geonameid: Int,
    val nameEn: String,
    val nameHe: String,
    val defaultCandleOffset: Int // Jerusalem custom is 40, Haifa is 30, Tel Aviv is 20 etc.
) {
    companion object {
        val ISRAEL_CITIES = listOf(
            City(281184, "Jerusalem", "ירושלים", 40),
            City(293397, "Tel Aviv-Yafo", "תל אביב-יפו", 20),
            City(294801, "Haifa", "חיפה", 30),
            City(295721, "Beer Sheva", "באר שבע", 20),
            City(295629, "Ashdod", "אשדוד", 20),
            City(294071, "Netanya", "נתניה", 20),
            City(293703, "Rishon LeTsiyon", "ראשון לציון", 20),
            City(293918, "Petah Tiqwa", "פתח תקווה", 20),
            City(294643, "Holon", "חולון", 20),
            City(295232, "Bnei Brak", "בני ברק", 20),
            City(293721, "Rehovot", "רחובות", 20),
            City(295620, "Ashkelon", "אשקלון", 20),
            City(295655, "Bat Yam", "בת ים", 20),
            City(295530, "Beit Shemesh", "בית שמש", 20),
            City(294474, "Herzliya", "הרצליה", 20),
            City(293026, "Tiberias", "טבריה", 20),
            City(295277, "Eilat", "אילת", 20)
        )

        fun getByGeonameid(geonameid: Int): City {
            return ISRAEL_CITIES.find { it.geonameid == geonameid } ?: ISRAEL_CITIES[0] // Fallback to Jerusalem
        }
    }
}
