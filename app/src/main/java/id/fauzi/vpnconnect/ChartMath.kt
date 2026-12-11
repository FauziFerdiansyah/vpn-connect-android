package id.fauzi.vpnconnect

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Pure geometry for the sweeping traffic chart. Positions are fractions of the chart width, 0 = left, 1 = right. */
object ChartMath {
    const val SPAN_SECS = 60f

    /** The right edge shows this long ago, so a bar's height is known before it slides out from under the edge. */
    const val DELAY_NANOS = 1_300_000_000L

    private const val LENS = 0.18f
    const val MAX_GAIN = 1.16f

    fun smooth(v: Float): Float {
        val t = v.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Where the moment `t` sits across the chart when `edge` is the moment at the right edge. */
    fun position(t: Long, edge: Long): Float = 1f - (edge - t) / 1e9f / SPAN_SECS

    /** Mild fish-eye: both ends stay put, the middle is spread out by (1 + LENS) and the sides squeezed to match. */
    fun lens(f: Float): Float {
        val u = 2f * f - 1f
        return ((u + LENS * sin(PI * u) / PI + 1.0) / 2.0).toFloat()
    }

    /** Height gain that goes with [lens]: 1 at the sides, [MAX_GAIN] in the middle. */
    fun gain(f: Float): Float {
        val c = cos(PI * (f.coerceIn(0f, 1f) - 0.5)).toFloat()
        return 1f + (MAX_GAIN - 1f) * c * c
    }

    /** Bars grow in over the first seconds after the right edge and sink away over the last ones before the left edge. */
    fun envelope(f: Float): Float = smooth((1f - f) * SPAN_SECS / 2.5f) * smooth(f * SPAN_SECS / 9f)
}
