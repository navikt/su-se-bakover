package dokument.domain.generer

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import dokument.domain.generer.bygger.PdfBestilling
import no.nav.su.se.bakover.common.serialize

// TODO PdfBygger ryddejobb - Fjerne Json props når vi slutter å arkivere denne som json
@JsonPropertyOrder(
    "sakstype",
)
interface PdfInnhold {
    fun toJson(): String = serialize(this)

    val tittel: String
    fun lagPdfBestilling(): PdfBestilling
}
