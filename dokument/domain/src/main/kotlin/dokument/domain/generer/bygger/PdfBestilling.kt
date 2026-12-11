package dokument.domain.generer.bygger

import dokument.domain.generer.PersonaliaPdfInnhold
import no.nav.brev.brevbaker.document.DocumentPDFRequest
import no.nav.brev.brevbaker.document.dsl.document
import no.nav.brev.brevbaker.document.dsl.documentPDFRequest
import no.nav.brev.brevbaker.markup.Attachment
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.markup.dsl.ContentBuilder
import no.nav.brev.brevbaker.markup.dsl.OutlineBuilder
import no.nav.brev.brevbaker.markup.dsl.TableBuilder
import no.nav.brev.brevbaker.markup.dsl.letterMarkup
import no.nav.brev.brevbaker.markup.dsl.saksinformasjon
import no.nav.brev.brevbaker.markup.dsl.signatur
import no.nav.brev.brevbaker.markup.dsl.title1
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.pdfbygger.api.letterPDFRequest
import no.nav.su.se.bakover.common.SU_SE_BAKOVER_CONSUMER_ID
import java.time.LocalDate

// Brukes til funksjoner hvor innholdet er overordnet som paragraph, table, etc
typealias Innhold = OutlineBuilder<TekstInnhold>

// Funksjoner hvor innhold kun er ren tekst (text) og linjeskift (newline)
typealias TekstInnhold = ContentBuilder

// Innhold til table. row, header, etc
typealias Tabell = TableBuilder<TekstInnhold>

sealed interface PdfBestilling {
    data class Brev(val request: LetterPDFRequest) : PdfBestilling
    data class Dokument(val request: DocumentPDFRequest) : PdfBestilling
}

object LagPdfBestilling {
    fun dokument(
        tittel: String,
        innhold: Innhold.() -> Unit,
    ): PdfBestilling.Dokument {
        val gyldigTittel = tittel.trim().takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Kan ikke lage pdfbestilling uten tittel.")
        return PdfBestilling.Dokument(
            documentPDFRequest(
                document = document(
                    tittel = gyldigTittel,
                    visTittel = true,
                    visLogo = false,
                    build = innhold,
                ),
                spraak = Markup.Spraak.BOKMAL,
            ),
        )
    }

    fun vedtaksbrev(
        tittel: String,
        personalia: PersonaliaPdfInnhold,
        saksbehandler: String,
        attestant: String,
        dødsbo: Boolean = false,
        vedlegg: List<Attachment> = emptyList(),
        innhold: Innhold.() -> Unit,
    ) = brev(
        tittel = tittel,
        personalia = personalia,
        saksbehandler = saksbehandler,
        attestant = attestant,
        dødsbo = dødsbo,
        brevtype = Markup.Brevtype.VEDTAKSBREV,
        vedlegg = vedlegg,
        innhold = innhold,
    )

    fun informasjonsbrev(
        tittel: String,
        personalia: PersonaliaPdfInnhold,
        saksbehandler: String?,
        dødsbo: Boolean = false,
        vedlegg: List<Attachment> = emptyList(),
        innhold: Innhold.() -> Unit,
    ) = brev(
        tittel = tittel,
        personalia = personalia,
        saksbehandler = saksbehandler,
        dødsbo = dødsbo,
        brevtype = Markup.Brevtype.INFORMASJONSBREV,
        vedlegg = vedlegg,
        innhold = innhold,
    )

    private fun brev(
        tittel: String,
        personalia: PersonaliaPdfInnhold,
        saksbehandler: String?,
        attestant: String? = null,
        dødsbo: Boolean = false,
        brevtype: Markup.Brevtype,
        vedlegg: List<Attachment>,
        innhold: Innhold.() -> Unit,
    ): PdfBestilling.Brev {
        val (saksbehandlerNavn, attestantNavn) = signerende(saksbehandler, attestant)
        val gjelderNavn = if (dødsbo) {
            "${personaliaNavn(personalia)} v/dødsbo"
        } else {
            personaliaNavn(personalia)
        }
        return PdfBestilling.Brev(
            letterPDFRequest(
                letterMarkup = letterMarkup(
                    saksinformasjon = saksinformasjon(
                        gjelderNavn = gjelderNavn,
                        gjelderPersonidentifikator = personalia.fødselsnummer,
                        saksnummer = personalia.saksnummer.toString(),
                        dokumentDato = LocalDate.now(),
                    ),
                    signatur = signatur(
                        navAvsenderEnhet = AVSENDERENHET,
                        saksbehandlerNavn = saksbehandlerNavn,
                        attesterendeSaksbehandlerNavn = attestantNavn,
                    ),
                ) {
                    title1(tittel)
                    outline(innhold)
                },
                spraak = Markup.Spraak.BOKMAL,
                brevtype = brevtype,
                attachments = vedlegg,
            ),
        )
    }

    private fun signerende(
        saksbehandler: String?,
        attestant: String?,
    ): Pair<String?, String?> = when {
        saksbehandler == null -> null to null
        saksbehandler == SU_SE_BAKOVER_CONSUMER_ID -> attestant to null
        attestant != null && saksbehandler != attestant -> saksbehandler to attestant
        else -> saksbehandler to null
    }
}
