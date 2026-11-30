package mg.madagestion.ui.format

import java.awt.Desktop
import java.io.File

/**
 * Impression et export PDF : le document est écrit en HTML dans le dossier temporaire puis ouvert dans le navigateur
 * par défaut ; « Imprimer » (Ctrl+P) permet d'imprimer ou de choisir « Enregistrer au format PDF ».
 * Lecture seule : rien n'est modifié dans les données.
 */
object Printing {

    fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private val css = """
        body{font-family:Segoe UI,Arial,sans-serif;color:#1b2b3a;margin:32px;font-size:13px}
        h1{font-size:22px;margin:0 0 4px} h2{font-size:15px;margin:22px 0 8px}
        .muted{color:#667788} .row{display:flex;justify-content:space-between;gap:24px}
        table{border-collapse:collapse;width:100%;margin-top:10px}
        th{background:#eef3f7;text-align:left;padding:7px 9px;font-size:12px}
        td{padding:7px 9px;border-bottom:1px solid #e3e9ee} .r{text-align:right} .b{font-weight:700}
        .tot{margin-left:auto;width:320px;margin-top:14px} .tot div{display:flex;justify-content:space-between;padding:3px 0}
        @media print{.noprint{display:none} body{margin:12mm}}
    """.trimIndent()

    fun page(title: String, body: String): String =
        "<!doctype html><html lang=\"fr\"><head><meta charset=\"utf-8\"><title>${esc(title)}</title><style>$css</style></head><body>" +
            "<div class=\"noprint muted\" style=\"margin-bottom:14px\">Pour imprimer ou enregistrer en PDF : Ctrl+P.</div>$body</body></html>"

    /** Tableau simple : [aligned] indique les colonnes alignées à droite (montants). */
    fun table(headers: List<String>, rows: List<List<String>>, rightAligned: Set<Int> = emptySet()): String {
        val head = headers.mapIndexed { i, h -> "<th${if (i in rightAligned) " class=\"r\"" else ""}>${esc(h)}</th>" }.joinToString("")
        val body = rows.joinToString("") { r ->
            "<tr>" + r.mapIndexed { i, c -> "<td${if (i in rightAligned) " class=\"r\"" else ""}>${esc(c)}</td>" }.joinToString("") + "</tr>"
        }
        return "<table><tr>$head</tr>$body</table>"
    }

    /** Écrit le document et l'ouvre dans le navigateur. Renvoie un message d'erreur, ou null si tout va bien. */
    fun open(fileName: String, html: String): String? = try {
        val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(System.getProperty("java.io.tmpdir"), "MadaGestion").apply { mkdirs() }
        val f = File(dir, "$safe.html")
        f.writeText(html, Charsets.UTF_8)
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(f.toURI())
            null
        } else "Impossible d'ouvrir le navigateur. Le document est ici : ${f.absolutePath}"
    } catch (e: Exception) {
        "Impression impossible : ${e.message}"
    }
}
