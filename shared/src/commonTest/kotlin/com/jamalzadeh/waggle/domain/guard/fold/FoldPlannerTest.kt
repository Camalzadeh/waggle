package com.jamalzadeh.waggle.domain.guard.fold

import com.jamalzadeh.waggle.domain.guard.fold.SurvivalCurve.Companion.MAX_TURNS
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pins the Kotlin port against the reference implementation of the paper: its ten reference
 * cases, the structural tests, the Pareto-front cases, and randomised cases whose expected values
 * were produced by the Python reference (`foldsim.py`, numpy seeds 0..39, 1000..1019 and 7).
 */
class FoldPlannerTest {

    private val costs = FoldCosts()

    private fun constRecord(value: Double = REC): RecordModel = { k, _ -> if (k == 0) 0.0 else value }

    private fun turns(n: Int, tokens: Int): List<Double> = List(n) { tokens.toDouble() }

    private fun assertClose(expected: Double, actual: Double, message: String = "") {
        val tolerance = 1e-9 * max(1.0, abs(expected))
        assertTrue(abs(expected - actual) <= tolerance, "$message expected $expected but was $actual")
    }

    @Test
    fun matchesReferenceImplementation() {
        for ((tokens, length, record, expected) in REFERENCE) {
            val tt = turns(length, tokens)
            val label = "tok=$tokens len=$length"
            assertEquals(expected, FoldPlanner.plan(tt, 0, costs, record = constRecord(record)).foldThrough, label)
            assertEquals(expected, FoldPlanner.planLabels(tt, 0, costs, record = constRecord(record)), label)
        }
    }

    /** The worked example of Section 4: a five-message conversation, checked against `foldsim.py`. */
    @Test
    fun workedExampleShortTurnsHold() {
        val d = FoldPlanner.plan(turns(4, 600), 0, costs, SurvivalCurve.step(5), record = constRecord(81.0))
        assertEquals(0, d.foldThrough)
        assertTrue(abs(d.chosen - 9442.0) < 1.0, "chosen ${d.chosen}")
        assertTrue(abs(d.byOpening.getValue(1) - 10284.0) < 1.0, "fold through 1 ${d.byOpening[1]}")
    }

    @Test
    fun workedExampleLongTurnsFold() {
        val d = FoldPlanner.plan(turns(4, 2000), 0, costs, SurvivalCurve.step(5), record = constRecord(81.0))
        assertEquals(1, d.foldThrough)
        assertTrue(abs(d.chosen - 21484.0) < 1.0, "chosen ${d.chosen}")
        assertTrue(abs(d.holding - 22042.0) < 1.0, "holding ${d.holding}")
    }

    @Test
    fun insideTheWindowNoDecisionExists() {
        for (n in 1..3) {
            assertEquals(0, FoldPlanner.plan(turns(n, 500), 0, costs, record = constRecord()).foldThrough)
        }
    }

    @Test
    fun neverFoldsIntoTheWindow() {
        val neverEnds = SurvivalCurve.of(DoubleArray(SurvivalCurve.SIZE) { 1.0 })
        val decision = FoldPlanner.plan(turns(12, 40_000), 0, costs, neverEnds, record = constRecord())
        assertTrue(decision.foldThrough <= 9)
    }

    @Test
    fun neverUnfolds() {
        assertTrue(FoldPlanner.plan(turns(10, 5), 4, costs, record = constRecord()).foldThrough >= 4)
    }

    @Test
    fun smallTurnsRefuseToFold() {
        assertEquals(0, FoldPlanner.plan(turns(6, 20), 0, costs, record = constRecord()).foldThrough)
    }

    @Test
    fun freeFoldFoldsEverythingAllowed() {
        val free = FoldCosts(foldCall = 0.0)
        assertEquals(6, FoldPlanner.plan(turns(9, 600), 0, free, record = constRecord(0.0)).foldThrough)
    }

    @Test
    fun onTheFinalTurnNothingIsWorthFolding() {
        for (tokens in listOf(150, 900, 4000)) {
            assertEquals(0, FoldPlanner.plan(turns(30, tokens), 0, costs, record = constRecord()).foldThrough)
        }
    }

    @Test
    fun outlivedHardHorizonNeverFoldsAgain() {
        val decision = FoldPlanner.plan(turns(20, 900), 0, costs, SurvivalCurve.step(7), record = constRecord())
        assertEquals(0, decision.foldThrough)
    }

    @Test
    fun blendedCurveStillFoldsAfterOutrunningHistory() {
        val curve = SurvivalCurve.blend(List(15) { 4 }, priorWeight = 10.0)
        assertTrue(FoldPlanner.plan(turns(20, 900), 0, costs, curve, record = constRecord()).foldThrough > 0)
    }

    @Test
    fun carriedForwardRecordIsNotWorthFolding() {
        val shareGpt = SurvivalCurve.shareGpt()
        assertEquals(4, FoldPlanner.planLabels(turns(7, 200), 0, costs, shareGpt, record = constRecord()))
        val carried: RecordAfterFold = { before, _, _, new -> 0.63 * before + 56 + 0.02 * new }
        assertEquals(
            0,
            FoldPlanner.planLabels(
                turns(7, 200),
                0,
                costs,
                shareGpt,
                record = constRecord(),
                recordAfterFold = carried,
            ),
        )
    }

    @Test
    fun cheaperArrivalIsNotAlwaysTheBetterOne() {
        val growing: RecordAfterFold = { before, _, _, new -> before + 40 + 0.20 * new }
        val decision = FoldPlanner.planLabels(
            turns(7, 150),
            0,
            FoldCosts(foldCall = 400.0),
            SurvivalCurve.shareGpt(),
            record = constRecord(),
            recordAfterFold = growing,
        )
        assertEquals(0, decision)
    }

    @Test
    fun twoImplementationsAndBruteForceAgree() {
        for (case in randomStepCases) {
            val tt = case.turns.map { it.toDouble() }
            val curve = SurvivalCurve.step(case.horizon)
            val label = "case $case"
            assertEquals(case.expected, FoldPlanner.plan(tt, case.folded, costs, curve).foldThrough, label)
            assertEquals(case.expected, FoldPlanner.planLabels(tt, case.folded, costs, curve), label)
            assertEquals(case.expected, bruteForce(tt, case.folded, curve), label)
        }
    }

    @Test
    fun scalarAndLabelVersionsAgreeOnTheShippedCurve() {
        for (case in shippedCurveCases) {
            val tt = case.turns.map { it.toDouble() }
            val decision = FoldPlanner.plan(tt, 0, costs)
            val label = "case ${case.turns}"
            assertEquals(case.expected, decision.foldThrough, label)
            assertEquals(case.expected, FoldPlanner.planLabels(tt, 0, costs), label)
            assertClose(case.chosen, decision.chosen, "$label chosen")
            assertClose(case.holding, decision.holding, "$label holding")
            assertClose(case.never, decision.never, "$label never")
        }
    }

    @Test
    fun adaptiveNeverCostsMoreThanFixedOnALongFlatConversation() {
        val tt = turns(20, 145)
        val history = FoldReplay.history(tt)
        val fixed = FoldReplay.fixed(tt)
        val adaptive = FoldReplay.adaptive(tt)
        assertTrue(adaptive.totalTokens <= fixed.totalTokens)
        assertRun(ReplayRun(70870.0, 0, 0), history)
        assertRun(ReplayRun(76978.44660194175, 17, 17), fixed)
        assertRun(ReplayRun(61951.407766990276, 3, 16), adaptive)
    }

    @Test
    fun oracleIsALowerBound() {
        for (case in replayCases) {
            val tt = case.turns.map { it.toDouble() }
            val oracle = FoldReplay.oracle(tt)
            val fixed = FoldReplay.fixed(tt)
            val adaptive = FoldReplay.adaptive(tt)
            val history = FoldReplay.history(tt)
            assertTrue(oracle.totalTokens <= fixed.totalTokens + 1e-6)
            assertTrue(oracle.totalTokens <= adaptive.totalTokens + 1e-6)
            assertTrue(oracle.totalTokens <= history.totalTokens + 1e-6)
            assertRun(case.oracle, oracle)
            assertRun(case.fixed, fixed)
            assertRun(case.adaptive, adaptive)
            assertRun(case.history, history)
        }
    }

    @Test
    fun survivalCurvesHaveTheExpectedShape() {
        val burst = SurvivalCurve.burstGpt()
        assertEquals(0.0, burst[0])
        assertEquals(1.0, burst[1])
        assertEquals(0.0100, burst[MAX_TURNS + 1])
        assertEquals(1.0, SurvivalCurve.logLogistic(2.0, 1.5)[1])
        assertClose(0.5, SurvivalCurve.logLogistic(2.0, 1.5)[3])
        assertEquals(1.0, SurvivalCurve.step(7)[7])
        assertEquals(0.0, SurvivalCurve.step(7)[8])
        assertEquals(burst, SurvivalCurve.blend(emptyList(), priorWeight = 10.0))
        assertClose(1.0 + 1.0 + 1.0 + 1.0, SurvivalCurve.step(5).expectedRemaining(1))
    }

    private fun assertRun(expected: ReplayRun, actual: ReplayRun) {
        assertClose(expected.totalTokens, actual.totalTokens, "tokens")
        assertEquals(expected.foldCalls, actual.foldCalls, "fold calls")
        assertEquals(expected.turnsFolded, actual.turnsFolded, "turns folded")
    }

    /** Enumerates every feasible plan to the horizon (small cases only). */
    private fun bruteForce(tt: List<Double>, folded: Int, curve: SurvivalCurve): Int {
        val completed = tt.size
        val prefix = prefixSums(projectTurns(tt))
        val w = reachWeights(completed, curve, 1.0)
        val horizon = (completed..MAX_TURNS).filter { w[it] > 0 }.max()
        var bestCost = Double.POSITIVE_INFINITY
        var bestFirst = folded

        fun walk(k: Int, s: Int, cost: Double, first: Int) {
            if (s > horizon) {
                if (cost < bestCost || (cost == bestCost && first < bestFirst)) {
                    bestCost = cost
                    bestFirst = first
                }
                return
            }
            for (c in k..max(k, s - costs.window)) {
                var x = costs.base + costs.record(c, prefix[c]) + prefix[s] - prefix[c]
                if (c > k) x += costs.foldCall + costs.record(k, prefix[k]) + prefix[c] - prefix[k]
                walk(c, s + 1, cost + w[s] * x, if (s == completed) c else first)
            }
        }

        walk(folded, completed, 0.0, folded)
        return bestFirst
    }

    private data class Reference(val tokens: Int, val length: Int, val record: Double, val expected: Int)

    private data class StepCase(val turns: List<Int>, val folded: Int, val horizon: Int, val expected: Int)

    private data class ShippedCase(
        val turns: List<Int>,
        val expected: Int,
        val chosen: Double,
        val holding: Double,
        val never: Double,
    )

    private data class ReplayCase(
        val turns: List<Int>,
        val oracle: ReplayRun,
        val fixed: ReplayRun,
        val adaptive: ReplayRun,
        val history: ReplayRun,
    )

    private companion object {
        const val REC = 81.0

        /** Tokens per turn, turns so far, record size, expected fold point. */
        val REFERENCE = listOf(
            Reference(20, 6, 81.0, 0), Reference(20, 12, 81.0, 0), Reference(60, 8, 81.0, 0),
            Reference(60, 20, 81.0, 17), Reference(150, 6, 81.0, 0), Reference(150, 12, 81.0, 9),
            Reference(400, 8, 81.0, 5), Reference(900, 6, 81.0, 3), Reference(2000, 5, 81.0, 2),
            Reference(2000, 8, 81.0, 5),
        )
    }

    private val randomStepCases = listOf(
        StepCase(listOf(1918, 1543, 823, 937, 142, 244, 69, 542, 2443), folded = 3, horizon = 13, expected = 6),
        StepCase(listOf(1545, 2270, 2852, 123, 449, 2472), folded = 2, horizon = 7, expected = 3),
        StepCase(listOf(799, 345, 909, 1253, 2446, 1364, 293, 1017, 1808), folded = 4, horizon = 12, expected = 6),
        StepCase(listOf(275, 554, 725, 560, 2407, 2610, 1754, 137), folded = 0, horizon = 9, expected = 5),
        StepCase(listOf(2830, 2646, 1543, 2822, 2929, 2911, 260, 1371), folded = 3, horizon = 9, expected = 5),
        StepCase(listOf(2418, 87, 2427, 1417, 1555, 1898, 871, 2938), folded = 0, horizon = 9, expected = 5),
        StepCase(listOf(1623, 1562, 1042, 2839, 1119, 1980), folded = 1, horizon = 8, expected = 3),
        StepCase(listOf(1882, 2058, 2693, 1743, 2331, 2504, 691, 185, 914), folded = 1, horizon = 13, expected = 6),
        StepCase(listOf(994, 718, 2962, 544, 969, 1935, 2369, 1926), folded = 4, horizon = 8, expected = 4),
        StepCase(listOf(2613, 2883, 874, 360, 1817, 2009), folded = 2, horizon = 9, expected = 2),
        StepCase(listOf(2868, 806, 638, 2381, 2488, 1553, 464, 2501), folded = 2, horizon = 8, expected = 2),
        StepCase(listOf(403, 2395, 1507, 1778), folded = 0, horizon = 7, expected = 0),
        StepCase(listOf(767, 2919, 2841, 211, 584, 614, 554), folded = 2, horizon = 8, expected = 4),
        StepCase(listOf(2597, 2462, 2568, 227, 2436, 2827, 799, 525, 250), folded = 4, horizon = 13, expected = 6),
        StepCase(listOf(2496, 1966, 1095, 284), folded = 0, horizon = 7, expected = 1),
        StepCase(listOf(2084, 2122, 2451, 740, 1046, 623, 153, 1340, 1723), folded = 5, horizon = 9, expected = 5),
        StepCase(listOf(1709, 2474, 1303, 2305, 300, 1596, 1057), folded = 0, horizon = 10, expected = 4),
        StepCase(listOf(2538, 339, 499, 1384, 1682, 2289, 1116, 126), folded = 1, horizon = 10, expected = 5),
        StepCase(listOf(1209, 655, 2157, 2608, 856, 1111, 266, 2885, 2909), folded = 4, horizon = 11, expected = 6),
        StepCase(listOf(1272, 1082, 2779, 1149, 836, 2632, 198), folded = 1, horizon = 8, expected = 4),
        StepCase(listOf(854, 799, 1394, 2687, 382, 762, 1577, 739, 1239), folded = 2, horizon = 9, expected = 2),
        StepCase(listOf(2347, 1170, 1825, 1408, 2135), folded = 0, horizon = 5, expected = 0),
        StepCase(listOf(1111, 1986, 613, 2833, 283, 809, 1966, 69), folded = 2, horizon = 8, expected = 2),
        StepCase(listOf(2087, 1278, 1931, 805), folded = 0, horizon = 4, expected = 0),
        StepCase(listOf(1004, 2258, 1227, 2358, 1732, 399), folded = 1, horizon = 8, expected = 3),
        StepCase(listOf(498, 2566, 20, 710, 665, 1637, 1116), folded = 0, horizon = 7, expected = 0),
        StepCase(listOf(1484, 1671, 718, 1187, 221, 1089, 2144, 2291, 2443), folded = 2, horizon = 11, expected = 6),
        StepCase(listOf(2099, 655, 955, 2942), folded = 0, horizon = 4, expected = 0),
        StepCase(listOf(2558, 678, 2656, 2502, 2301, 2314, 115), folded = 0, horizon = 7, expected = 0),
        StepCase(listOf(169, 1807, 1528, 705, 1567, 1970, 810, 1730, 405), folded = 5, horizon = 9, expected = 5),
        StepCase(listOf(722, 2268, 1298, 1210), folded = 0, horizon = 4, expected = 0),
        StepCase(listOf(2711, 1490, 221, 1726, 2024, 254, 1428), folded = 1, horizon = 10, expected = 4),
        StepCase(listOf(497, 2580, 1725, 1281, 1143, 863, 982, 1968, 2066), folded = 2, horizon = 13, expected = 6),
        StepCase(listOf(1342, 1152, 1714, 2495, 2726, 913, 777, 1600, 1774), folded = 1, horizon = 10, expected = 6),
        StepCase(listOf(32, 372, 2619, 359), folded = 0, horizon = 5, expected = 0),
        StepCase(listOf(1027, 2479, 1386, 2808), folded = 0, horizon = 8, expected = 0),
        StepCase(listOf(558, 1285, 1206, 1324, 2683, 2819), folded = 1, horizon = 10, expected = 3),
        StepCase(listOf(2118, 1905, 1991, 799), folded = 0, horizon = 4, expected = 0),
        StepCase(listOf(1467, 982, 764, 1182, 2166), folded = 0, horizon = 8, expected = 2),
        StepCase(listOf(1515, 710, 1627, 2308, 424, 927, 933, 2397, 1745), folded = 2, horizon = 12, expected = 6),
    )

    private val shippedCurveCases = listOf(
        ShippedCase(
            turns = listOf(101, 575, 725, 169, 54, 176, 155, 74),
            expected = 5,
            chosen = 26079.949178491406,
            holding = 26657.38408513816,
            never = 36177.92307692308,
        ),
        ShippedCase(
            turns = listOf(
                134, 62, 394, 44, 111, 160, 87, 116, 252, 162, 816, 130,
                143, 384, 343, 444, 121, 253, 64, 118, 92, 211,
            ),
            expected = 19,
            chosen = 26710.03511105199,
            holding = 29476.183091723182,
            never = 45481.06849315068,
        ),
        ShippedCase(
            turns = listOf(
                40, 431, 160, 58, 378, 328, 47, 364, 91, 68, 269, 83,
                46, 92, 105, 145,
            ),
            expected = 13,
            chosen = 28275.29853772573,
            holding = 29677.501467045164,
            never = 42708.37346437347,
        ),
        ShippedCase(
            turns = listOf(136, 47, 109, 143, 492, 492, 235, 233, 191, 211),
            expected = 7,
            chosen = 31296.93747855766,
            holding = 31878.1145065167,
            never = 44341.64480874316,
        ),
        ShippedCase(
            turns = listOf(
                142, 183, 156, 386, 461, 150, 120, 215, 64, 186, 67, 224,
                113, 223, 102, 140, 430, 198, 141,
            ),
            expected = 16,
            chosen = 33799.901249550516,
            holding = 34935.42711704422,
            never = 51920.888888888876,
        ),
        ShippedCase(
            turns = listOf(
                129, 94, 132, 340, 90, 98, 722, 30, 90, 291, 99, 101,
                36,
            ),
            expected = 10,
            chosen = 26376.790892513913,
            holding = 27414.01615932624,
            never = 38661.01297236321,
        ),
        ShippedCase(
            turns = listOf(
                30, 301, 632, 251, 482, 105, 35, 111, 468, 457, 115, 42,
                388, 84,
            ),
            expected = 11,
            chosen = 33072.760133731244,
            holding = 35190.736598541785,
            never = 53538.25940337222,
        ),
        ShippedCase(
            turns = listOf(54, 166, 286, 229, 183),
            expected = 0,
            chosen = 22884.01827373171,
            holding = 22884.01827373171,
            never = 27434.08276047985,
        ),
        ShippedCase(
            turns = listOf(68, 929, 557, 22, 324, 105, 117, 186, 43, 48, 79),
            expected = 8,
            chosen = 25281.767703502148,
            holding = 26719.431393647057,
            never = 38829.06963906581,
        ),
        ShippedCase(
            turns = listOf(
                390, 265, 141, 259, 378, 279, 1000, 110, 133, 319, 256, 138,
                108, 163, 140, 183, 39, 184, 51,
            ),
            expected = 16,
            chosen = 29029.275080906144,
            holding = 32200.820320927713,
            never = 52700.12499999998,
        ),
        ShippedCase(
            turns = listOf(
                230, 125, 62, 233, 45, 214, 439, 61, 177, 122, 41, 174,
                38, 176, 570, 277, 311, 581,
            ),
            expected = 15,
            chosen = 40343.05771135137,
            holding = 41972.3657366288,
            never = 61019.36382754996,
        ),
        ShippedCase(
            turns = listOf(209, 35, 191, 508, 216, 104, 916, 675, 181, 91),
            expected = 7,
            chosen = 36747.59405450333,
            holding = 37027.58595150936,
            never = 56048.208743169394,
        ),
        ShippedCase(
            turns = listOf(
                135, 538, 22, 19, 230, 42, 154, 728, 67, 1131, 50, 251,
                122, 166, 60, 367, 43, 134, 77,
            ),
            expected = 16,
            chosen = 28409.036407766995,
            holding = 31355.102245145637,
            never = 50962.347222222226,
        ),
        ShippedCase(
            turns = listOf(67, 101, 575, 226, 408, 193, 437),
            expected = 0,
            chosen = 32176.42906733559,
            holding = 32176.42906733559,
            never = 43770.20467466836,
        ),
        ShippedCase(
            turns = listOf(
                82, 190, 103, 178, 59, 502, 179, 329, 63, 160, 340, 385,
                124, 217, 98, 105,
            ),
            expected = 13,
            chosen = 30204.69795567854,
            holding = 31460.5585506071,
            never = 47086.49877149878,
        ),
        ShippedCase(
            turns = listOf(
                75, 190, 367, 123, 167, 238, 26, 52, 89, 136, 155, 90,
                90, 585, 82,
            ),
            expected = 12,
            chosen = 34011.89359422018,
            holding = 35150.38952762164,
            never = 47912.703216374255,
        ),
        ShippedCase(
            turns = listOf(
                316, 347, 347, 203, 75, 84, 612, 235, 79, 46, 131, 306,
                243, 161, 172, 235, 501,
            ),
            expected = 14,
            chosen = 38117.72369310653,
            holding = 40146.29239797713,
            never = 60736.902506963794,
        ),
        ShippedCase(
            turns = listOf(
                25, 63, 340, 259, 289, 62, 357, 66, 134, 100, 106, 60,
                276, 84, 227, 326, 46, 95, 31, 179, 223, 111, 342, 233,
            ),
            expected = 21,
            chosen = 24544.34770660448,
            holding = 26885.64070438069,
            never = 36466.58472998138,
        ),
        ShippedCase(
            turns = listOf(
                397, 359, 244, 97, 64, 91, 61, 733, 191, 170, 255, 78,
                201, 49, 71, 190, 20, 118, 257, 244, 201, 47,
            ),
            expected = 19,
            chosen = 26608.354790087335,
            holding = 28556.862127055898,
            never = 42790.56164383561,
        ),
        ShippedCase(
            turns = listOf(198, 59, 300, 83, 226, 183, 205, 144, 138, 94, 307),
            expected = 8,
            chosen = 29827.31493414136,
            holding = 30423.75399171355,
            never = 40567.27473460722,
        ),
    )

    private val replayCases = listOf(
        ReplayCase(
            turns = listOf(
                941, 1029, 1346, 871, 1165, 1252, 345, 92, 457, 434, 1311, 1369,
                17, 754, 1233,
            ),
            oracle = ReplayRun(94357.80582524273, 4, -1),
            fixed = ReplayRun(103796.359223301, 12, 12),
            adaptive = ReplayRun(97662.21359223299, 3, 12),
            history = ReplayRun(136588.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(1197, 187),
            oracle = ReplayRun(6623.0, 0, -1),
            fixed = ReplayRun(6623.0, 0, 0),
            adaptive = ReplayRun(6623.0, 0, 0),
            history = ReplayRun(6623.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(1226, 461, 518, 424, 1082, 389, 1485, 673),
            oracle = ReplayRun(40266.320388349515, 2, -1),
            fixed = ReplayRun(44086.563106796115, 5, 5),
            adaptive = ReplayRun(42083.43689320388, 2, 5),
            history = ReplayRun(43569.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(761, 877, 834, 769, 1493, 1213, 1191, 1053),
            oracle = ReplayRun(47292.11650485438, 1, -1),
            fixed = ReplayRun(50612.7572815534, 5, 5),
            adaptive = ReplayRun(49031.72815533981, 2, 5),
            history = ReplayRun(50290.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(518, 1483, 704, 330, 1269, 248, 1287, 922, 180, 75),
            oracle = ReplayRun(53861.679611650485, 2, -1),
            fixed = ReplayRun(59617.194174757286, 7, 7),
            adaptive = ReplayRun(53861.679611650485, 2, 5),
            history = ReplayRun(63882.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(63, 220, 777, 1455, 704, 1214, 1376),
            oracle = ReplayRun(31529.0, 0, -1),
            fixed = ReplayRun(35760.18446601942, 4, 4),
            adaptive = ReplayRun(33053.17475728155, 1, 4),
            history = ReplayRun(31529.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(
                947, 667, 776, 406, 750, 575, 378, 1489, 27, 154, 296, 1453,
                1041,
            ),
            oracle = ReplayRun(67625.1067961165, 4, -1),
            fixed = ReplayRun(75380.21359223299, 10, 10),
            adaptive = ReplayRun(68024.52427184467, 3, 8),
            history = ReplayRun(87700.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(
                308, 1084, 560, 738, 15, 930, 1246, 998, 240, 805, 408, 1447,
                1321, 287,
            ),
            oracle = ReplayRun(77805.97087378641, 4, -1),
            fixed = ReplayRun(86768.31067961165, 11, 11),
            adaptive = ReplayRun(78766.09708737864, 4, 10),
            history = ReplayRun(101377.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(1410, 1272, 1064, 963, 72, 1115, 715, 146),
            oracle = ReplayRun(46509.74757281555, 2, -1),
            fixed = ReplayRun(49513.48543689321, 5, 5),
            adaptive = ReplayRun(46942.53398058253, 2, 4),
            history = ReplayRun(52760.0, 0, 0),
        ),
        ReplayCase(
            turns = listOf(816, 1092, 766, 923),
            oracle = ReplayRun(17079.0, 0, -1),
            fixed = ReplayRun(18438.223300970873, 1, 1),
            adaptive = ReplayRun(17079.0, 0, 0),
            history = ReplayRun(17079.0, 0, 0),
        ),
    )
}
