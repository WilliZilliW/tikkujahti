package fi.otsosoft.tikkujahti.maailma

import fi.otsosoft.tikkujahti.matikka.V3
import kotlin.math.floor
import kotlin.random.Random

/**
 * Where the floor is known to be real, free floor: spots the player has walked over, and spots a depth image
 * has seen as floor. Figures are put only on such floor when there is enough of it, so they do not turn up
 * inside a sofa or behind the wall in the next room, where nobody could find them.
 */
class Lattiakartta {
    private val solut = HashMap<Long, Float>()

    val koko: Int get() = solut.size

    private fun avain(x: Float, z: Float): Long = (floor(x / SOLU).toLong() shl 32) or (floor(z / SOLU).toLong() and 0xffffffffL)

    /** Floor was seen at [p] at time [aika] (seconds). */
    fun merkitse(p: V3, aika: Float) {
        solut[avain(p.x, p.z)] = aika
    }

    /** The player stood at [p]: the floor within arm's reach of there is free. */
    fun kuljettu(p: V3, aika: Float) {
        for (i in -1..1) for (j in -1..1) solut[avain(p.x + i * SOLU, p.z + j * SOLU)] = aika
    }

    /** Whether [p] is on known floor, or right next to some. */
    fun tunnettu(p: V3): Boolean {
        for (i in -1..1) for (j in -1..1) if (solut.containsKey(avain(p.x + i * SOLU, p.z + j * SOLU))) return true
        return false
    }

    /** How many cells of known floor there are within [sade] of [keskus]. */
    fun tunnettuja(keskus: V3, sade: Float): Int = solut.keys.count { (keskusta(it) - keskus).vaakaan().pituus < sade }

    /** A random spot of known floor between [lahin] and [kauin] metres from [keskus] that passes [ehto], or null. */
    fun satunnainen(rnd: Random, keskus: V3, lahin: Float, kauin: Float, ehto: (V3) -> Boolean): V3? {
        val sopivat = solut.keys.map { keskusta(it) }.filter { (it - keskus).vaakaan().pituus in lahin..kauin }
        if (sopivat.isEmpty()) return null
        repeat(24) {
            val p = sopivat[rnd.nextInt(sopivat.size)]
            if (ehto(p)) return p
        }
        return null
    }

    /** Forgets floor far from the player or not seen for a long time (tracking drifts: old knowledge goes stale). */
    fun siivoa(keskus: V3, aika: Float) {
        solut.entries.removeAll { aika - it.value > VANHENEE || (keskusta(it.key) - keskus).vaakaan().pituus > 14f }
    }

    private fun keskusta(k: Long) = V3(((k shr 32).toInt() + 0.5f) * SOLU, 0f, (k.toInt() + 0.5f) * SOLU)

    companion object {
        const val SOLU = 0.25f
        const val VANHENEE = 600f
    }
}
