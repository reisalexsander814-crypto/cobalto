package xos.nucleo

/** Protege um texto qualquer para virar um único argumento no shell. */
fun entreAspas(texto: String): String = "'" + texto.replace("'", "'\\''") + "'"
