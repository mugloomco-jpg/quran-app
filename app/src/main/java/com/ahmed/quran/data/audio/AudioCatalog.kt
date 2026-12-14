package com.ahmed.quran.data.audio

import com.ahmed.quran.domain.model.AudioGranularity
import com.ahmed.quran.domain.model.Reciter
import com.ahmed.quran.domain.model.ReciterOrigin

/**
 * Reciters and where their files come from.
 *
 * PER_AYAH reciters are served by everyayah.com, which publishes one mp3 per
 * ayah (001001.mp3 = surah 1, ayah 1). That layout is what makes ayah-level
 * repeat and ayah highlighting possible.
 *
 * PER_SURAH reciters are served by mp3quran.net, which publishes one mp3 per
 * surah (001.mp3). It is used for the two reciters everyayah does not host.
 *
 * Every URL below was requested successfully while this project was built.
 */
object AudioCatalog {

    const val BUNDLED_RECITER_ID = "minshawi"

    /**
     * No recitation ships inside the APK. A surah is fetched from the reciter's
     * own source when the listener asks for it, then plays offline from app storage.
     */
    val BUNDLED_SURAHS: List<Int> = emptyList<Int>()

    private const val EVERYAYAH = "https://everyayah.com/data/"
    private const val MP3QURAN = "https://cdn.mp3quran.net/audio/"

    val reciters: List<Reciter> = listOf(
        Reciter(
            id = "abdulbasit",
            nameArabic = "عبد الباسط عبد الصمد",
            nameEnglish = "Abdul Basit Abdus-Samad",
            origin = ReciterOrigin.EGYPT,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "Abdul_Basit_Murattal_64kbps/",
            bitrateKbps = 64
        ),
        Reciter(
            id = "minshawi",
            nameArabic = "محمد صديق المنشاوي",
            nameEnglish = "Mohamed Siddiq El-Minshawi",
            origin = ReciterOrigin.EGYPT,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "Minshawy_Murattal_128kbps/",
            bitrateKbps = 128
        ),
        Reciter(
            id = "husary",
            nameArabic = "محمود خليل الحصري",
            nameEnglish = "Mahmoud Khalil Al-Husary",
            origin = ReciterOrigin.EGYPT,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "Husary_128kbps/",
            bitrateKbps = 128
        ),
        Reciter(
            id = "mustafa_ismail",
            nameArabic = "مصطفى إسماعيل",
            nameEnglish = "Mustafa Ismail",
            origin = ReciterOrigin.EGYPT,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "Mustafa_Ismail_48kbps/",
            bitrateKbps = 48
        ),
        Reciter(
            id = "rifaat",
            nameArabic = "محمد رفعت",
            nameEnglish = "Muhammad Rifaat",
            origin = ReciterOrigin.EGYPT,
            granularity = AudioGranularity.PER_SURAH,
            baseUrl = MP3QURAN + "muhammad-refaat/r1/",
            bitrateKbps = 128,
            // mp3quran publishes 31 surahs for Sheikh Rifaat; the rest do not exist.
            availableSurahs = listOf(
                1, 10, 11, 12, 17, 18, 19, 20, 48, 54, 55, 56, 69, 72, 73, 75, 76, 77, 78, 79,
                81, 82, 83, 85, 86, 87, 88, 89, 96, 98, 100
            )
        ),
        Reciter(
            id = "sudais",
            nameArabic = "عبد الرحمن السديس",
            nameEnglish = "Abdul Rahman Al-Sudais",
            origin = ReciterOrigin.SAUDI,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "Abdurrahmaan_As-Sudais_192kbps/",
            bitrateKbps = 192
        ),
        Reciter(
            id = "shuraim",
            nameArabic = "سعود الشريم",
            nameEnglish = "Saud Al-Shuraim",
            origin = ReciterOrigin.SAUDI,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "Saood_ash-Shuraym_128kbps/",
            bitrateKbps = 128
        ),
        Reciter(
            id = "muaiqly",
            nameArabic = "ماهر المعيقلي",
            nameEnglish = "Maher Al-Muaiqly",
            origin = ReciterOrigin.SAUDI,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "MaherAlMuaiqly128kbps/",
            bitrateKbps = 128
        ),
        Reciter(
            id = "yasser_dossari",
            nameArabic = "ياسر الدوسري",
            nameEnglish = "Yasser Al-Dossari",
            origin = ReciterOrigin.SAUDI,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "Yasser_Ad-Dussary_128kbps/",
            bitrateKbps = 128
        ),
        Reciter(
            id = "qatami",
            nameArabic = "ناصر القطامي",
            nameEnglish = "Nasser Al-Qatami",
            origin = ReciterOrigin.SAUDI,
            granularity = AudioGranularity.PER_AYAH,
            baseUrl = EVERYAYAH + "Nasser_Alqatami_128kbps/",
            bitrateKbps = 128
        ),
        Reciter(
            id = "ghamdi",
            nameArabic = "سعد الغامدي",
            nameEnglish = "Saad Al-Ghamdi",
            origin = ReciterOrigin.SAUDI,
            granularity = AudioGranularity.PER_SURAH,
            baseUrl = MP3QURAN + "saad-ghamdi/r1/",
            bitrateKbps = 128
        )
    )

    fun byId(id: String): Reciter? = reciters.firstOrNull { it.id == id }

    fun defaultReciter(): Reciter = byId(BUNDLED_RECITER_ID) ?: reciters.first()
}
