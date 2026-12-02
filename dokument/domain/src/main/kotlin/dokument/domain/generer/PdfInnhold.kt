package dokument.domain.generer

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonPropertyOrder
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.serialize

// TODO PdfBygger ryddejobb - Fjerne Json props når vi slutter å arkivere denne som json
@JsonPropertyOrder(
    "sakstype",
)
interface PdfInnhold {
    fun toJson(): String = serialize(this)

    @get:JsonIgnore
    val dokumentMal: DokumentMal

    @get:JsonProperty
    val sakstype: Sakstype
}
