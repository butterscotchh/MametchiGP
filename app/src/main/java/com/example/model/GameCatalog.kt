package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

data class CharacterDef(
    val id: Int,
    val name: String,
    val imageKey: String
)

data class CourseDef(
    val number: Int,
    val name: String,
    val imageKey: String,
    val parTimeMs: Long
)

data class CupDef(
    val id: Int,
    val name: String,
    val trophyKey: String,
    val courses: List<CourseDef>
)

data class ArcadeGameDef(
    val id: String,
    val title: String,
    val shortTitle: String,
    val dolSha1: String,
    val releaseTag: String,
    val supportedRelease: String,
    val builtDate: String,
    val executableName: String,
    val ghostEngine: String,
    val mem1SizeMb: Int,
    val characterCount: Int,
    val cupCount: Int,
    @DrawableRes val heroImageRes: Int
)

object GameCatalog {
    val characters: List<CharacterDef> = listOf(
        CharacterDef(0, "Mario", "mario"),
        CharacterDef(1, "Luigi", "luigi"),
        CharacterDef(2, "Wario", "wario"),
        CharacterDef(3, "Peach", "peach"),
        CharacterDef(4, "Bowser", "bowser"),
        CharacterDef(5, "Toad", "toad"),
        CharacterDef(6, "Donkey Kong", "dk"),
        CharacterDef(7, "Yoshi", "yoshi"),
        CharacterDef(8, "Pac-Man", "pacman"),
        CharacterDef(9, "Ms. Pac-Man", "mspacman"),
        CharacterDef(10, "Blinky", "blinky"),
        CharacterDef(11, "Waluigi", "waluigi"),
        CharacterDef(12, "Mametchi", "mametchi")
    )

    val cups: List<CupDef> = listOf(
        CupDef(
            id = 1,
            name = "Mario Cup",
            trophyKey = "trophy_mario",
            courses = listOf(
                CourseDef(0, "Mario Highway", "course_mario_highway", 64_200L),
                CourseDef(1, "Mario Beach", "course_mario_beach", 68_500L)
            )
        ),
        CupDef(
            id = 2,
            name = "DK Cup",
            trophyKey = "trophy_dk",
            courses = listOf(
                CourseDef(2, "DK Jungle", "course_dk_jungle", 71_400L),
                CourseDef(3, "Bananan Ruins", "course_bananan_ruins", 74_800L)
            )
        ),
        CupDef(
            id = 3,
            name = "Wario Cup",
            trophyKey = "trophy_wario",
            courses = listOf(
                CourseDef(4, "Diamond City", "course_diamond_city", 72_100L),
                CourseDef(5, "Snow Panic", "course_snow_panic", 75_300L)
            )
        ),
        CupDef(
            id = 4,
            name = "Pac-Man Cup",
            trophyKey = "trophy_pacman",
            courses = listOf(
                CourseDef(6, "Pac Mountain", "course_pac_mountain", 73_900L),
                CourseDef(7, "Pac Labyrinth", "course_pac_labyrinth", 76_400L)
            )
        ),
        CupDef(
            id = 5,
            name = "Bowser Cup",
            trophyKey = "trophy_bowser",
            courses = listOf(
                CourseDef(8, "Bowser's Castle", "course_bowsers_castle", 78_600L),
                CourseDef(9, "Castle Wall", "course_castle_wall", 81_200L)
            )
        ),
        CupDef(
            id = 6,
            name = "Rainbow Cup",
            trophyKey = "trophy_rainbow",
            courses = listOf(
                CourseDef(10, "Rainbow Coaster", "course_rainbow_coaster", 82_900L),
                CourseDef(11, "Rainbow Downhill", "course_rainbow_downhill", 84_500L)
            )
        ),
        CupDef(
            id = 7,
            name = "Yoshi Cup",
            trophyKey = "trophy_yoshi",
            courses = listOf(
                CourseDef(12, "Yoshi Park 1", "course_yoshi_park_1", 59_743L),
                CourseDef(13, "Yoshi Park 2", "course_yoshi_park_2", 62_810L)
            )
        ),
        CupDef(
            id = 8,
            name = "Waluigi Cup",
            trophyKey = "trophy_waluigi",
            courses = listOf(
                CourseDef(14, "Arena Stadium", "course_arena_stadium", 66_400L),
                CourseDef(15, "Waluigi Stadium", "course_waluigi_stadium", 69_900L)
            )
        )
    )

    val games: List<ArcadeGameDef> = listOf(
        ArcadeGameDef(
            id = "GGPE02",
            title = "Mario Kart Arcade GP 2",
            shortTitle = "Arcade GP 2",
            dolSha1 = "2969c177219dda71ad36b41575bede7ad4637f96",
            releaseTag = "MK2100-4-NA-",
            supportedRelease = "MK2100-4-NA-MPR0-A36",
            builtDate = "2007-02-06",
            executableName = "opengp-mkgp2",
            ghostEngine = "150cc",
            mem1SizeMb = 48,
            characterCount = 13,
            cupCount = 8,
            heroImageRes = R.drawable.img_hero_mkgp2
        ),
        ArcadeGameDef(
            id = "GGPE01",
            title = "Mario Kart Arcade GP",
            shortTitle = "Arcade GP",
            dolSha1 = "0e84df7cac27eab7d6dbb1892933ae3bf762f742",
            releaseTag = "MKA3",
            supportedRelease = "MKA3B8",
            builtDate = "2006-02-08",
            executableName = "opengp-mkgp1",
            ghostEngine = "50cc",
            mem1SizeMb = 24,
            characterCount = 11,
            cupCount = 6,
            heroImageRes = R.drawable.img_hero_mkgp1
        )
    )

    fun gameById(id: String): ArcadeGameDef =
        games.firstOrNull { it.id == id } ?: games.first()

    fun charactersForGame(gameId: String): List<CharacterDef> =
        characters.take(gameById(gameId).characterCount)

    fun cupsForGame(gameId: String): List<CupDef> =
        cups.take(gameById(gameId).cupCount)

    fun coursesForGame(gameId: String): List<CourseDef> =
        cupsForGame(gameId).flatMap { it.courses }

    fun courseName(gameId: String, courseNumber: Int): String =
        coursesForGame(gameId).firstOrNull { it.number == courseNumber }?.name
            ?: "Course ${courseNumber + 1}"
}
