package eu.w0x7ce.bledebugger.core.protocol

/**
 * Pre-allocated fixed-capacity ring buffer backed by a primitive FloatArray.
 * Designed for 60fps Jetpack Compose Canvas oscilloscope rendering with zero GC allocations per frame.
 */
class LockFreeRingBuffer(val capacity: Int = 256) {

    private val data = FloatArray(capacity)
    @Volatile
    private var writeIndex = 0
    @Volatile
    private var count = 0

    @Synchronized
    fun push(value: Float) {
        data[writeIndex] = value
        writeIndex = (writeIndex + 1) % capacity
        if (count < capacity) count++
    }

    @Synchronized
    fun size(): Int = count

    @Synchronized
    fun copyInto(destination: FloatArray): Int {
        val n = minOf(count, destination.size)
        val start = (writeIndex - n + capacity) % capacity
        for (i in 0 until n) {
            destination[i] = data[(start + i) % capacity]
        }
        return n
    }

    @Synchronized
    fun latest(): Float {
        if (count == 0) return 0f
        return data[(writeIndex - 1 + capacity) % capacity]
    }

    @Synchronized
    fun stats(): Stats {
        if (count == 0) return Stats(0f, 0f, 0f, 0f)
        var minV = Float.MAX_VALUE
        var maxV = -Float.MAX_VALUE
        var sum = 0.0
        val start = (writeIndex - count + capacity) % capacity
        for (i in 0 until count) {
            val v = data[(start + i) % capacity]
            if (v < minV) minV = v
            if (v > maxV) maxV = v
            sum += v
        }
        return Stats(
            current = latest(),
            min = minV,
            max = maxV,
            avg = (sum / count).toFloat()
        )
    }

    @Synchronized
    fun clear() {
        writeIndex = 0
        count = 0
    }

    data class Stats(
        val current: Float,
        val min: Float,
        val max: Float,
        val avg: Float
    )
}
