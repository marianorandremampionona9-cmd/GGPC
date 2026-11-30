package mg.madagestion.ui.invoice

import java.math.BigDecimal
import mg.madagestion.core.fmt
import mg.madagestion.core.fmtQty
import mg.madagestion.data.model.Company
import mg.madagestion.data.model.Invoice
import mg.madagestion.data.model.InvoiceLine
import mg.madagestion.data.model.ThirdParty
import mg.madagestion.domain.invoicing.amountDue
import mg.madagestion.domain.invoicing.label
import mg.madagestion.ui.format.Printing
import mg.madagestion.ui.format.Printing.esc

/** Mise en page imprimable d'une facture ou d'un avoir (lecture seule). */
fun invoiceHtml(company: Company?, party: ThirdParty?, inv: Invoice, lines: List<InvoiceLine>, productName: (String?) -> String?): String {
    val rows = lines.map { l ->
        listOf(
            l.description.ifBlank { productName(l.productId) ?: "Ligne" },
            l.qty.fmtQty(), l.unitPrice.fmt(), l.vatRate.stripTrailingZeros().toPlainString() + " %", l.totalHt.fmt()
        )
    }
    val seller = company?.let {
        "<div class=\"b\">${esc(it.name)}</div>" +
            listOf(it.address, it.phone, if (it.nif.isNotBlank()) "NIF ${it.nif}" else "", if (it.stat.isNotBlank()) "STAT ${it.stat}" else "")
                .filter { s -> s.isNotBlank() }.joinToString("") { s -> "<div class=\"muted\">${esc(s)}</div>" }
    } ?: ""
    val buyer = party?.let {
        "<div class=\"muted\">${esc(inv.kind.label())}</div><div class=\"b\">${esc(it.name)}</div>" +
            listOf(it.address, it.phone, if (it.nif.isNotBlank()) "NIF ${it.nif}" else "")
                .filter { s -> s.isNotBlank() }.joinToString("") { s -> "<div class=\"muted\">${esc(s)}</div>" }
    } ?: ""
    fun tot(label: String, v: BigDecimal, bold: Boolean = false) =
        "<div${if (bold) " class=\"b\"" else ""}><span>${esc(label)}</span><span>${v.fmt()} Ar</span></div>"
    val totals = "<div class=\"tot\">" + tot("Total HT", inv.totalHt) + tot("TVA", inv.totalVat) + tot("Total TTC", inv.totalTtc, true) +
        (if (inv.feeAmount.signum() > 0) tot(inv.feeLabel.ifBlank { "Frais annexes" }, inv.feeAmount) else "") +
        (if (inv.amountDue().compareTo(inv.totalTtc) != 0) tot("Total dû", inv.amountDue(), true) else "") + "</div>"
    val body = "<div class=\"row\"><div>$seller</div><div>$buyer</div></div>" +
        "<h1>${esc(inv.kind.label())} ${esc(inv.number ?: "(brouillon)")}</h1>" +
        "<div class=\"muted\">Date ${inv.date}" + (if (!inv.kind.name.endsWith("CREDIT")) " · Échéance ${inv.dueDate}" else "") +
        (if (inv.reference.isNotBlank()) " · Réf. ${esc(inv.reference)}" else "") + "</div>" +
        Printing.table(listOf("Désignation", "Qté", "Prix unitaire HT", "TVA", "Total HT"), rows, setOf(1, 2, 3, 4)) + totals +
        (if (inv.note.isNotBlank()) "<h2>Note</h2><div>${esc(inv.note)}</div>" else "")
    return Printing.page("${inv.kind.label()} ${inv.number ?: ""}", body)
}
