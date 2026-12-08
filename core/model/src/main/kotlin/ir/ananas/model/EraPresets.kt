package ir.ananas.model

/**
 * Era dials for the life simulation. Launch ships e5 only: the e1-e4 rows exist so the seam is
 * testable, but their numbers are ESTIMATE-labelled placeholders, not sourced R02 rows. Every
 * derived Persian-money figure must stay suppressed for e1-e4 (DEC-R02-02); [EraDials.verified]
 * flags exactly that.
 *
 * Dial semantics:
 * - inflation      : annual consumer price inflation, percent (e5 ≈ 51% face, PARAM-R02-005)
 * - unemployment   : youth unemployment, percent (e5 ≈ 20%, R02)
 * - rentPressure   : offset added to the 18% base rent share; the engine ratchets it +1 point per year
 * - schoolQuality / healthAccess / familyNorms / roadRisk / opportunity : 0..100 levers (ESTIMATE except e5 launch smoke-tuning)
 */
data class EraDials(
    val schoolQuality: Int,
    val healthAccess: Int,
    val familyNorms: Int,
    val roadRisk: Int,
    val opportunity: Int,
    val inflation: Int,
    val unemployment: Int,
    val rentPressure: Int,
    val verified: Boolean,
)

enum class Era(val id: String) { E1("e1"), E2("e2"), E3("e3"), E4("e4"), E5("e5") }

object EraPresets {
    fun dials(id: String): EraDials = when (id) {
        Era.E1.id -> EraDials(35, 32, 72, 19, 38, 8, 24, 0, verified = false)
        Era.E2.id -> EraDials(40, 38, 68, 17, 42, 12, 23, 0, verified = false)
        Era.E3.id -> EraDials(45, 44, 62, 15, 46, 16, 22, 0, verified = false)
        Era.E4.id -> EraDials(49, 47, 56, 13, 49, 25, 21, 0, verified = false)
        else -> EraDials(64, 56, 50, 10, 50, 51, 20, 0, verified = true) // e5 launch era
    }

    fun worldState(id: String, year: Int): WorldState {
        val dial = dials(id)
        return WorldState(
            year = year, eraId = id, inflation = dial.inflation, unemployment = dial.unemployment,
            rentPressure = dial.rentPressure, schoolQuality = dial.schoolQuality, healthAccess = dial.healthAccess,
            familyNorms = dial.familyNorms, roadRisk = dial.roadRisk, opportunity = dial.opportunity,
        )
    }

    /** True only for eras whose R02 rows may surface Persian-money copy at launch (e5). */
    fun isVerified(id: String): Boolean = dials(id).verified
}
