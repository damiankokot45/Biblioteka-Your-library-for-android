package com.myownlauncher.szyna

/** One app on the bus. [packages] = release first, then the debug variants; the provider authority is "<package>.dayfeed". */
data class SzynaApp(
    val id: String,
    val label: String,
    /** Two letters for the small label of a card. */
    val short: String,
    val packages: List<String>,
    /** false = this app is signed with ANOTHER key than the rest, so its provider cannot be checked by signature (the package-name list is all it has). */
    val sharedKey: Boolean = true,
) {
    fun authority(pkg: String) = "$pkg.dayfeed"
}

/**
 * The ONE list of known apps and of who may read. A new app = one line here (copied to every repo, a hash test keeps the copies equal).
 * Reading is for the "centres" only (launcher, Minimalizm, Wyspa, Kalendarz and, since 30 Dec 2026, Plan dnia and Nawyki); apps do not read each other.
 */
object KnownApps {
    val ALL: List<SzynaApp> = listOf(
        SzynaApp("zadania", "Zadania", "Zd", listOf("com.myownlauncher.zadania", "com.myownlauncher.zadania.debug")),
        SzynaApp("zdrowie", "Codzienne Zdrowie", "Zr", listOf("pl.codziennezdrowie.app")),
        SzynaApp("finanse", "Finanse", "Fi", listOf("io.github.damiankokot45.finanse"), sharedKey = false),
        SzynaApp("pogoda", "Pogoda", "Po", listOf("io.github.damiankokot45.pogoda")),
        SzynaApp("podcasty", "Podcasty", "Pc", listOf("com.myownlauncher.podcasts", "com.myownlauncher.podcasts.debug")),
        SzynaApp("biblioteka", "Biblioteka", "Bi", listOf("com.biblioteka.app")),
        SzynaApp("pamietnik", "Pamiętnik", "Pa", listOf("pl.pamietnik52")),
        SzynaApp("niemiecki", "Niemiecki", "Ni", listOf("io.github.damiankokot45.niemiecki")),
        SzynaApp("toothcare", "ToothCare", "To", listOf("com.aistudio.toothcare.kdqpjs"), sharedKey = false),
        SzynaApp("notatki", "52 Notatki", "52", listOf("io.github.damiankokot45.notatki52"), sharedKey = false),
        SzynaApp("west", "The Man of the West", "We", listOf("com.myownlauncher.west", "com.myownlauncher.west.debug")),
        SzynaApp("nawyki", "Nawyki", "Na", listOf("com.myownlauncher.nawyki", "com.myownlauncher.nawyki.debug")),
        SzynaApp("plandnia", "Plan dnia", "Pl", listOf("com.myownlauncher.plandnia", "com.myownlauncher.plandnia.debug")),
        SzynaApp("podroze", "Podróże", "Pd", listOf("com.myownlauncher.podroze", "com.myownlauncher.podroze.debug")),
    )

    /** Plan dnia and Nawyki: they count the owner's goals, so only they may ask for the past days ([Gain]). */
    val PLANNERS: Set<String> = setOf(
        "com.myownlauncher.plandnia",
        "com.myownlauncher.plandnia.debug",
        "com.myownlauncher.nawyki",
        "com.myownlauncher.nawyki.debug",
    )

    /** The apps that may read every provider: the launcher, Minimalizm, Wyspa, (3 Dec 2026) Kalendarz and (30 Dec 2026) the [PLANNERS] (release + debug). */
    val READERS: Set<String> = PLANNERS + setOf(
        "com.myownlauncher",
        "com.myownlauncher.debug",
        "com.myownlauncher.minimalizm",
        "com.myownlauncher.minimalizm.debug",
        "com.myownlauncher.island",
        "com.myownlauncher.island.debug",
        "com.myownlauncher.kalendarz",
        "com.myownlauncher.kalendarz.debug",
    )

    fun byId(id: String) = ALL.firstOrNull { it.id == id }

    fun byPackage(pkg: String) = ALL.firstOrNull { pkg in it.packages }
}

/** Who may read a provider / press its buttons: pure, so it is tested; the Android part only supplies the two inputs. */
object Access {
    /**
     * [caller] = the calling package (null = the app itself), [own] = the provider's package, [sameKey] = do caller and provider have the same signing key.
     * A reader must be on the list ([readers]: the three centres, or fewer when an app wants to be stricter — Finanse lets only Minimalizm in); a provider whose app shares the key with the readers ([providerSharedKey]) additionally requires the same key.
     */
    fun allowed(caller: String?, own: String, providerSharedKey: Boolean, sameKey: Boolean, readers: Set<String> = KnownApps.READERS): Boolean {
        if (caller == null || caller == own) return true
        if (caller !in readers) return false
        return !providerSharedKey || sameKey
    }
}
