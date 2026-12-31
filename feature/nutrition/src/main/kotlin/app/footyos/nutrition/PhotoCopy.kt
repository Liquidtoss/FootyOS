package app.footyos.nutrition

import java.io.InputStream
import java.io.OutputStream

/** The largest picture that is brought in from the phone: 25 MB. */
internal const val PHOTO_MOST_BYTES: Long = 25L * 1024 * 1024

/**
 * Copies [from] to [to] and gives the number of bytes copied. It stops with an
 * [IllegalArgumentException] as soon as more than [most] bytes have come, so a huge file is
 * never read to its end.
 */
internal fun copyPhoto(from: InputStream, to: OutputStream, most: Long = PHOTO_MOST_BYTES): Long {
    val buffer = ByteArray(8192)
    var total = 0L
    while (true) {
        val read = from.read(buffer)
        if (read < 0) return total
        total += read
        require(total <= most) { "Image too large" }
        to.write(buffer, 0, read)
    }
}
