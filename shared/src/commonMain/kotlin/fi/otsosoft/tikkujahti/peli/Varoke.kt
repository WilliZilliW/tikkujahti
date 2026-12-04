package fi.otsosoft.tikkujahti.peli

/**
 * A fuse round something the platform may not do properly on every phone (reading a depth image, anchors, the
 * browser's own planes). If it throws, the game carries on without its result; if it keeps throwing, it is
 * switched off for the rest of the session. The game must never stop because an extra failed.
 */
class Varoke(val nimi: String, private val raja: Int = 5) {
    /** Failures in a row. */
    var virheita = 0
        private set
    var virheitaYhteensa = 0
        private set
    var viimeisin: String? = null
        private set
    /** Switched off: it failed [raja] times in a row. */
    val pois: Boolean get() = virheita >= raja

    fun <T> aja(oletus: T, tehtava: () -> T): T {
        if (pois) return oletus
        return try {
            val tulos = tehtava()
            virheita = 0
            tulos
        } catch (e: Throwable) {
            virheita++
            virheitaYhteensa++
            viimeisin = e.toString().take(120)
            oletus
        }
    }

    override fun toString() = if (virheitaYhteensa == 0) "$nimi ok" else "$nimi ${if (pois) "POIS" else "virheitä"} $virheitaYhteensa ($viimeisin)"
}
