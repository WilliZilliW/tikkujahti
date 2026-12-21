package fi.otsosoft.tikkujahti

import fi.otsosoft.tikkujahti.maailma.LattianHaku
import fi.otsosoft.tikkujahti.maailma.PinnanLaji
import fi.otsosoft.tikkujahti.maailma.Pinta
import fi.otsosoft.tikkujahti.matikka.Kehys
import fi.otsosoft.tikkujahti.matikka.V3
import fi.otsosoft.tikkujahti.matikka.kulmaValilla
import fi.otsosoft.tikkujahti.peli.Albumi
import fi.otsosoft.tikkujahti.peli.Kamera
import fi.otsosoft.tikkujahti.peli.Peli
import fi.otsosoft.tikkujahti.ukko.Tyyppi
import fi.otsosoft.tikkujahti.ukko.Ukko
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Where figures turn up and wander in the searching game, measured over many games in one furnished room:
 * 4.4 × 5 m, a sofa against the left wall and a table standing free, everything already recognised. The player
 * stands and turns slowly round; each figure is taken away after a while so that new ones keep coming.
 * The limits are what the owner asked for (levels decide how figures hide) plus what looked wrong on 21.12.2026.
 */
class AsetteluTest {
    private val w = 2.2f
    private val d = 2.5f
    private val paikka = V3(0.1f, 1.35f, 0.6f)
    private val poyta = Pinta.suorakaide("poyta", PinnanLaji.POYTA, V3(1.3f, 0.75f, -1.4f), V3.Y, V3.X, 1.2f, 0.8f)

    private fun seina(id: String, k: V3, n: V3, u: V3, leveys: Float, korkeus: Float) = Pinta.suorakaide(id, PinnanLaji.SEINA, k, n, u, leveys, korkeus)

    private val kiinteat = listOf(
        seina("taka", V3(0f, 1.25f, -d), V3.Z, V3.X, 2 * w, 2.5f), seina("etu", V3(0f, 1.25f, d), -V3.Z, V3.X, 2 * w, 2.5f),
        seina("vasen", V3(-w, 1.25f, 0f), V3.X, V3.Z, 2 * d, 2.5f), seina("oikea", V3(w, 1.25f, 0f), -V3.X, V3.Z, 2 * d, 2.5f),
        seina("sohva", V3(-w + 0.9f, 0.22f, 0f), V3.X, V3.Z, 2f, 0.44f),
        Pinta.suorakaide("istuin", PinnanLaji.POYTA, V3(-w + 0.45f, 0.44f, 0f), V3.Y, V3.X, 0.9f, 2f),
        poyta,
    )

    private fun sohvassa(p: V3) = p.x < -w + 0.9f && abs(p.z) < 1f

    /** One figure (a herd's first counts for it) as it turned up. */
    private class Tulo(val tyyppi: Tyyppi, val laji: PinnanLaji, val p: V3, val nakyy: Boolean, val piilossa: Boolean, val vierekkain: Boolean, val poydanLapi: Boolean)

    private class Mittaus(val tulot: List<Tulo>, val ruutuja: Int, val seinanTakana: Map<Tyyppi, Int>, val sohvassa: Int) {
        fun osuus(ehto: (Tulo) -> Boolean) = tulot.count(ehto).toFloat() / tulot.size
        /** The share of figures that came to the five most used spots (10 cm squares). */
        val samat: Float get() = tulot.groupingBy { "${(it.p.x * 10).roundToInt()}/${(it.p.z * 10).roundToInt()}" }.eachCount().values.sortedDescending().take(5).sum().toFloat() / tulot.size
    }

    /** The room as the recogniser would know it: surfaces, and the floor seen everywhere but under the sofa. */
    private fun kalusta(peli: Peli) {
        var x = -w + 0.05f
        while (x < w) {
            var z = -d + 0.05f
            while (z < d) {
                if (!sohvassa(V3(x, 0f, z))) peli.maailma.lattiakartta.merkitse(V3(x, 0f, z), 0f)
                z += 0.12f
            }
            x += 0.12f
        }
        val haku = LattianHaku()
        haku.ruutu(1f / 60, paikka, 0f)
        peli.maailma.asetaPinnat(kiinteat + haku.lattia(paikka)!!)
    }

    private fun mittaa(taso: Int, pelit: IntRange, vain: Tyyppi? = null): Mittaus {
        val tulot = ArrayList<Tulo>()
        val takana = HashMap<Tyyppi, Int>()
        var sohvassa = 0
        var ruutuja = 0
        for (siemen in pelit) {
            val peli = Peli(siemen, Albumi.lue("TASO=$taso"))
            peli.tasot = true
            peli.etsinta = true
            peli.aarteita = false
            if (vain != null) peli.tyypit = listOf(vain)
            kalusta(peli)
            val tullut = HashMap<Ukko, Float>()
            for (i in 0 until 60 * 60) {
                val t = i / 60f
                val k = Kamera(paikka, Kehys.luo(V3(sin(t * 0.25f), -0.45f, cos(t * 0.25f))), 0.6f, 0.5f)
                peli.paivita(1f / 60, k)
                for (u in peli.ukot) {
                    val p = u.juuri
                    if (u !in tullut) {
                        val eka = u.ryhma == 0 || tullut.keys.none { it.ryhma == u.ryhma }
                        tullut[u] = t
                        if (!eka) continue
                        fun suunta(q: V3) = (q - paikka).vaakaan().suunta()
                        val yla = p.y < 0.1f && poyta.sisalla(p)
                        tulot += Tulo(
                            u.ulkonako.tyyppi, u.lattia!!.laji, p, k.ruudulla(p + V3.Y * 0.1f).third,
                            peli.maailma.paikat.any { (it.piste - p).vaakaan().pituus < 0.65f || (it.taso?.sisalla(p) == true) },
                            peli.ukot.any { it !== u && (u.ryhma == 0 || it.ryhma != u.ryhma) && kulmaValilla(suunta(it.juuri), suunta(p)) < 0.35f },
                            yla && u.keskipiste.y > 0.7f,
                        )
                    } else if (u.lattia?.laji == PinnanLaji.LATTIA) {
                        ruutuja++
                        if (min(w - abs(p.x), d - abs(p.z)) < 0f) takana[u.ulkonako.tyyppi] = (takana[u.ulkonako.tyyppi] ?: 0) + 1
                        // (known floor comes in 25 cm cells, so its edge is not exact)
                        if (p.x < -w + 0.65f && abs(p.z) < 0.75f) sohvassa++
                    }
                }
                peli.ukot.filter { t - (tullut[it] ?: t) > 9f }.forEach { peli.ukot -= it }
            }
        }
        val m = Mittaus(tulot, ruutuja, takana, sohvassa)
        println(
            "ASETTELU taso $taso ${vain ?: ""}: ${tulot.size} ukkoa, näkyvissä ${m.osuus { it.nakyy }}, piilopaikassa ${m.osuus { it.piilossa }}, vierekkäin ${m.osuus { it.vierekkain }}, " +
                "viidessä yleisimmässä kohdassa ${m.samat}, tasolla ${m.osuus { it.laji == PinnanLaji.POYTA }}, pöydän läpi ${tulot.count { it.poydanLapi }}, seinän takana $takana/$ruutuja, sohvassa $sohvassa",
        )
        return m
    }

    private fun tarkista(m: Mittaus) {
        assertTrue(m.tulot.size > 60, "ukkoja tuli vain ${m.tulot.size}")
        assertTrue(m.samat < 0.2f, "ukot tulevat samoihin kohtiin: ${m.samat}")
        assertEquals(emptyMap(), m.seinanTakana, "ukkoja seinän takana")
        assertEquals(0, m.sohvassa, "ukkoja sohvan sisällä")
        assertEquals(0, m.tulot.count { it.poydanLapi }, "ukko putosi pöydän läpi")
        assertEquals(0, m.tulot.count { abs(it.p.x) > w || abs(it.p.z) > d }, "ukko ilmestyi seinän taakse")
        assertEquals(0, m.tulot.count { it.laji == PinnanLaji.LATTIA && min(w - abs(it.p.x), d - abs(it.p.z)) < 0.05f }, "ukko ilmestyi seinään kiinni")
        for (t in m.tulot) assertTrue((t.p - paikka).vaakaan().pituus > 1.1f, "${t.tyyppi} ilmestyi pelaajan jalkoihin")
    }

    @Test
    fun ensimmaisellaTasollaUkotOvatNakyvissa() {
        val m = mittaa(1, 1..14)
        tarkista(m)
        assertTrue(m.osuus { it.nakyy } > 0.78f, "näkyvissä vain ${m.osuus { it.nakyy }}")
    }

    @Test
    fun ylemmillaTasoillaUkotPiiloutuvatEriPaikkoihin() {
        val m = mittaa(9, 1..12)
        tarkista(m)
        assertTrue(m.osuus { it.nakyy } < 0.25f, "näkyvissä ${m.osuus { it.nakyy }}")
        assertTrue(m.osuus { it.piilossa } > 0.45f, "piilopaikoissa vain ${m.osuus { it.piilossa }}")
        assertTrue(m.osuus { it.vierekkain } < 0.2f, "vierekkäin ${m.osuus { it.vierekkain }}")
    }

    @Test
    fun laumaJaJuoksijaPysyvatSeinienSisalla() {
        for (tyyppi in listOf(Tyyppi.LAUMA, Tyyppi.JUOKSIJA)) {
            val m = mittaa(5, 1..6, tyyppi)
            assertEquals(emptyMap(), m.seinanTakana)
            assertEquals(0, m.sohvassa, "$tyyppi kulki sohvan läpi")
        }
    }

    @Test
    fun ylhaaltaTulevatEivatPutoaPoydanLapi() {
        for (tyyppi in listOf(Tyyppi.LASKUVARJO, Tyyppi.NINJA, Tyyppi.ISO)) {
            val m = mittaa(9, 1..5, tyyppi)
            assertEquals(0, m.tulot.count { it.poydanLapi }, "$tyyppi putosi pöydän läpi")
            assertEquals(0, m.sohvassa, "$tyyppi kulki sohvan läpi")
        }
    }

    @Test
    fun tonttuElaaPiilossa() {
        // Already on a level where others are mostly out in the open
        val tontut = mittaa(2, 1..6, Tyyppi.TONTTU).osuus { it.piilossa }
        val muut = mittaa(2, 1..6, Tyyppi.TAVALLINEN).osuus { it.piilossa }
        assertTrue(tontut > 0.6f && tontut > muut + 0.2f, "tonttuja piilossa $tontut, muita $muut")
    }

    @Test
    fun erikoispallotOvatEriPaikoissaJaSaatavilla() {
        val pallot = ArrayList<V3>()
        for (siemen in 1..30) {
            val peli = Peli(siemen, Albumi.lue("TASO=5"))
            peli.tasot = true
            peli.etsinta = true
            kalusta(peli)
            var ajastin = 0f
            for (i in 0 until 20 * 180) {
                val t = i / 20f
                peli.paivita(1f / 20, Kamera(paikka, Kehys.luo(V3(sin(t * 0.25f), -0.45f, cos(t * 0.25f))), 0.6f, 0.5f))
                // Each ball lies about for a while, then the player has taken it
                if (peli.aarteet.isNotEmpty()) ajastin += 1f / 20
                if (ajastin > 12f) {
                    ajastin = 0f
                    pallot += peli.aarteet.removeAt(0).paikka
                }
            }
        }
        val samat = pallot.groupingBy { "${(it.x * 10).roundToInt()}/${(it.z * 10).roundToInt()}" }.eachCount().values.sortedDescending().take(5).sum().toFloat() / pallot.size
        val takana = pallot.count { abs(it.x) > w - 0.03f || abs(it.z) > d - 0.03f }
        val sohvanSisalla = pallot.count { it.y < 0.4f && it.x < -w + 0.65f && abs(it.z) < 0.75f }
        val ylhaalla = pallot.count { it.y > 0.4f }
        println("ASETTELU pallot: ${pallot.size}, viidessä yleisimmässä kohdassa $samat, seinän takana $takana, sohvan sisällä $sohvanSisalla, tasoilla $ylhaalla")
        assertTrue(pallot.size > 100, "palloja tuli vain ${pallot.size}")
        assertEquals(0, takana, "pallo seinän takana tai seinässä")
        assertEquals(0, sohvanSisalla, "pallo sohvan sisällä")
        assertTrue(samat < 0.2f, "pallot tulevat samoihin kohtiin: $samat")
        assertTrue(ylhaalla > pallot.size / 20, "yhtään palloa ei ole pöydällä eikä sohvalla")
        assertTrue(pallot.all { (it - paikka).vaakaan().pituus in 0.6f..4.1f })
    }

    @Test
    fun vaistohyppyEiVieSeinanLapi() {
        // Right by the wall, dodging again and again, half of the time towards it
        val peli = Peli(3)
        peli.ukkojaKerralla = 0
        peli.aarteita = false
        val lattia = Pinta.suorakaide("lattia", PinnanLaji.LATTIA, V3.NOLLA, V3.Y, V3.X, 14f, 14f)
        peli.maailma.asetaPinnat(kiinteat + lattia)
        val k = Kamera(paikka, Kehys.luo(V3(1f, -0.45f, 0f)), 0.6f, 0.5f)
        peli.tyypit = listOf(Tyyppi.JUOKSIJA)
        peli.ukkojaKerralla = 1
        var hyppyja = 0
        repeat(60 * 60) { i ->
            peli.paivita(1f / 60, k)
            for (u in peli.ukot) {
                if (i % 50 == 0 && !u.ilmassa) {
                    u.komenna(fi.otsosoft.tikkujahti.ukko.Toiminto.VAISTAA_HYPPY)
                    hyppyja++
                }
                assertTrue(abs(u.juuri.x) < w && abs(u.juuri.z) < d, "hyppäsi seinän läpi: ${u.juuri}")
            }
        }
        assertTrue(hyppyja > 30)
    }
}
