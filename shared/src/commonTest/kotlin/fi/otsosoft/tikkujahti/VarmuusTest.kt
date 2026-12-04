package fi.otsosoft.tikkujahti

import fi.otsosoft.tikkujahti.maailma.LattianHaku
import fi.otsosoft.tikkujahti.maailma.Lattiakartta
import fi.otsosoft.tikkujahti.maailma.PinnanLaji
import fi.otsosoft.tikkujahti.maailma.Pinta
import fi.otsosoft.tikkujahti.maailma.Syvyyskartta
import fi.otsosoft.tikkujahti.matikka.Kehys
import fi.otsosoft.tikkujahti.matikka.V3
import fi.otsosoft.tikkujahti.peli.Aani
import fi.otsosoft.tikkujahti.peli.Heitto
import fi.otsosoft.tikkujahti.peli.Kamera
import fi.otsosoft.tikkujahti.peli.Peli
import fi.otsosoft.tikkujahti.peli.Varoke
import fi.otsosoft.tikkujahti.ukko.Tyyppi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The game has to stay playable when tracking slips, surfaces are mistaken or a platform feature fails. */
class VarmuusTest {
    private val dt = 1f / 60f
    private fun kam(p: V3) = Kamera(p, Kehys.luo(V3(0f, -0.4f, -1f)), 0.6f, 0.5f)
    private fun lattia(y: Float = 0f) = Pinta.suorakaide("iso", PinnanLaji.LATTIA, V3(0f, y, 0f), V3.Y, V3.X, 40f, 40f)

    private fun etsintapeli(siemen: Int = 3): Peli {
        val peli = Peli(siemen)
        peli.etsinta = true
        peli.ukkojaKerralla = 4
        peli.aarteita = false
        peli.maailma.asetaPinnat(listOf(lattia()))
        return peli
    }

    @Test
    fun lattiaSeuraaPelaajaaKerroksestaToiseen() {
        val h = LattianHaku()
        var p = V3(0f, 1.3f, 0f)
        h.ruutu(dt, p, 0f)
        assertEquals(0f, h.y!!, 1e-4f)
        // An arm raised for a moment, or a crouch, changes nothing
        repeat(60) { h.ruutu(dt, V3(0f, 2.2f, 0f), null) }
        repeat(60) { h.ruutu(dt, V3(0f, 0.3f, 0f), null) }
        assertEquals(0f, h.y!!, 1e-4f)
        assertEquals(0, h.vaihtoja)
        // Upstairs: the phone is now far too high above the old floor. First a guess, then the real upstairs floor
        p = V3(3f, 4.0f, 0f)
        repeat(60 * 4) { h.ruutu(dt, p, null) }
        assertTrue(h.arvattu && kotlin.math.abs(h.y!! - (4.0f - LattianHaku.OLETUSKORKEUS)) < 1e-3f, "lattia ${h.y}")
        h.ruutu(dt, p, 2.7f)
        assertTrue(!h.arvattu)
        assertEquals(2.7f, h.y!!, 1e-4f)
        // …and back down: the phone is below the upstairs floor
        p = V3(0f, 1.3f, 0f)
        repeat(60 * 4) { h.ruutu(dt, p, null) }
        h.ruutu(dt, p, 0.02f)
        assertEquals(0.02f, h.y!!, 1e-4f)
        assertEquals(2, h.vaihtoja)
    }

    @Test
    fun paikannuksenHyppyEiTyhjennaPelia() {
        val peli = etsintapeli()
        val koti = V3(0f, 1.3f, 0f)
        repeat(60 * 20) { peli.paivita(dt, kam(koti)) }
        val ukot = peli.ukot.toSet()
        assertTrue(ukot.size >= 3)
        // Tracking slips: for two seconds the phone believes it is 15 m away, then finds its place again
        repeat(60 * 2) { peli.paivita(dt, kam(koti + V3(15f, 0f, 0f))) }
        repeat(60 * 2) { peli.paivita(dt, kam(koti)) }
        assertTrue(peli.ukot.containsAll(ukot.filter { !it.valmis && it.ulkonako.tyyppi == Tyyppi.TAVALLINEN }), "ukot katosivat paikannuksen hypätessä")
        // Really walking away still lets them go
        var p = koti
        repeat(60 * 30) {
            p += V3(0.6f * dt, 0f, 0f)
            peli.paivita(dt, kam(p))
        }
        assertTrue(peli.ukot.none { it in ukot }, "taakse jääneet ukot eivät lähteneet")
        assertTrue(peli.ukot.isNotEmpty())
    }

    @Test
    fun ukotTulevatVainTunnetulleLattialle() {
        val peli = etsintapeli(5)
        // The floor is known in a strip to the player's right; elsewhere it might be anything
        val kartta = peli.maailma.lattiakartta
        var x = 0.5f
        while (x < 4f) {
            var z = -1f
            while (z < 1f) {
                kartta.merkitse(V3(x, 0f, z), 0f); z += 0.2f
            }
            x += 0.2f
        }
        val p = V3(0f, 1.3f, 0f)
        val nahdyt = HashSet<V3>()
        repeat(60 * 60) {
            peli.paivita(dt, kam(p))
            for (u in peli.ukot) u.koti?.let { nahdyt += it }
            // (catching them makes room for more)
            if (it % 240 == 0) peli.ukot.firstOrNull { u -> !u.kiinni }?.katoa()
        }
        assertTrue(nahdyt.size >= 6, "ukkoja tuli vain ${nahdyt.size}")
        for (k in nahdyt) assertTrue(k.x > 0.2f && k.x < 4.3f && kotlin.math.abs(k.z) < 1.3f, "ukko tuntemattomalla lattialla: $k")
        // With no floor known the game still goes on as before
        val tyhja = etsintapeli(5)
        repeat(60 * 10) { tyhja.paivita(dt, kam(p)) }
        assertTrue(tyhja.ukot.size >= 2)

        val k2 = Lattiakartta()
        k2.kuljettu(V3(1f, 0f, 1f), 0f)
        assertTrue(k2.tunnettu(V3(1.2f, 0f, 0.9f)) && !k2.tunnettu(V3(3f, 0f, 1f)))
        k2.siivoa(V3(1f, 0f, 1f), Lattiakartta.VANHENEE + 1f)
        assertEquals(0, k2.koko)
    }

    @Test
    fun piiloonJaanytUkkoVaihtuuUuteen() {
        val peli = etsintapeli(2)
        val p = V3(0f, 1.3f, 0f)
        repeat(60 * 15) { peli.paivita(dt, kam(p)) }
        val alussa = peli.ukot.toSet()
        assertTrue(alussa.isNotEmpty())
        // Everything is measured to be right in front of the phone: every figure is behind it
        peli.syvyyskartta = Syvyyskartta { 0.4f }
        var kaikkiPiilossa = false
        repeat(60 * 6) {
            peli.paivita(dt, kam(p))
            if (peli.ukot.isNotEmpty() && peli.ukot.all { it.peitossa }) kaikkiPiilossa = true
        }
        assertTrue(kaikkiPiilossa, "ukot eivät menneet piiloon")
        repeat(60 * 40) { peli.paivita(dt, kam(p)) }
        assertTrue(peli.ukot.none { it in alussa }, "piiloon jääneitä ukkoja ei vaihdettu")
        assertTrue(peli.ukot.isNotEmpty(), "peli tyhjeni")
    }

    @Test
    fun epavarmaSeinaEiPysaytaPalloaEikaPiilotaUkkoa() {
        for ((varmuus, kiintea) in listOf(0.3f to false, 0.9f to true)) {
            val peli = Peli(1)
            peli.ukkojaKerralla = 0
            peli.aarteita = false
            val seina = Pinta("s", PinnanLaji.SEINA, V3(0f, 1f, -1f), V3.Z, V3.X, listOf(-2f to -1f, 2f to -1f, 2f to 1.5f, -2f to 1.5f), varmuus)
            peli.maailma.asetaPinnat(listOf(lattia(), seina))
            assertEquals(if (kiintea) 2 else 1, peli.maailma.kovat.size)
            val k = Kamera(V3(0f, 1.3f, 1f), Kehys.luo(V3(0f, -0.1f, -1f)), 0.6f, 0.5f)
            val pallo = peli.heita(Heitto(0f, 0f, 1f, 0f), k)
            var taakse = false
            repeat(60 * 3) {
                peli.paivita(dt, k)
                if (pallo.p.z < -1.3f) taakse = true
            }
            assertEquals(!kiintea, taakse, "varmuus $varmuus: pallo ${if (taakse) "meni läpi" else "kimposi"}")
        }
    }

    @Test
    fun kattoukkoTuleeVainKunKattoTunnetaan() {
        fun nahdaanko(katto: Float?): Boolean {
            for (siemen in 1..6) {
                val peli = etsintapeli(siemen)
                peli.tyypit = listOf(Tyyppi.TAVALLINEN, Tyyppi.KATTO)
                peli.maailma.kattoY = katto
                repeat(60 * 40) {
                    peli.paivita(dt, kam(V3(0f, 1.3f, 0f)))
                    if (peli.ukot.any { it.ulkonako.tyyppi == Tyyppi.KATTO }) return true
                }
            }
            return false
        }
        assertTrue(!nahdaanko(null), "kattoukko ilmestyi roikkumaan tyhjästä")
        assertTrue(nahdaanko(2.5f), "kattoukkoa ei tullut, vaikka katto tunnettiin")
    }

    @Test
    fun varokeKatkaiseeToistuvanVian() {
        val v = Varoke("syvyys", 3)
        var kutsuja = 0
        assertEquals(7, v.aja(0) { 7 })
        repeat(2) { assertEquals(-1, v.aja(-1) { kutsuja++; error("rikki") }) }
        // A success in between forgives: only failures in a row switch it off
        assertEquals(1, v.aja(0) { 1 })
        assertTrue(!v.pois)
        repeat(5) { v.aja(-1) { kutsuja++; error("rikki") } }
        assertTrue(v.pois)
        assertEquals(5, kutsuja, "katkaistua ominaisuutta kutsuttiin yhä")
        assertEquals(-1, v.aja(-1) { 5 })
        assertTrue("POIS" in v.toString() && assertNotNull(v.viimeisin).contains("rikki"))
        assertTrue(Aani.entries.isNotEmpty())
    }
}
