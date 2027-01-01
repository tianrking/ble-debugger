package eu.w0x7ce.bledebugger.core.protocol

import kotlin.math.pow

/**
 * Lightweight 1D Kalman filter for smoothing volatile BLE RSSI values
 * and estimating approximate distance via log-distance path loss.
 */
class KalmanRssiFilter(
    private val processNoise: Float = 0.065f,
    private val measurementNoise: Float = 2.8f
) {
    private var estimate: Float = Float.NaN
    private var errorCovariance: Float = 1.0f

    fun update(measurement: Float): Float {
        if (estimate.isNaN()) {
            estimate = measurement
            return estimate
        }
        val predictedError = errorCovariance + processNoise
        val gain = predictedError / (predictedError + measurementNoise)
        estimate += gain * (measurement - estimate)
        errorCovariance = (1f - gain) * predictedError
        return estimate
    }

    fun reset() {
        estimate = Float.NaN
        errorCovariance = 1.0f
    }

    companion object {
        fun estimateDistanceMeters(rssiDbm: Float, txPowerAt1m: Float = -59f, pathLossExp: Float = 2.2f): Float {
            val ratio = (txPowerAt1m - rssiDbm) / (10f * pathLossExp)
            return 10.0.pow(ratio.toDouble()).toFloat().coerceIn(0.1f, 99.9f)
        }
    }
}
