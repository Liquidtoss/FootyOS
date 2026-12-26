package app.footyos.domain

/** Keeps what a decimal field may hold while typing. A comma counts as the decimal point. */
fun decimalText(typed: String): String {
    val clean = typed.replace(',', '.').filter { it.isDigit() || it == '.' }
    val point = clean.indexOf('.')
    return if (point < 0) clean else clean.take(point + 1) + clean.drop(point + 1).replace(".", "")
}

/** What the app accepts, so a slipped digit can't distort trends and targets. */
object Limits {
    val weightKg = 30.0..300.0
    val sprintSeconds = 0.5..30.0
    val jumpCm = 20.0..400.0
}
