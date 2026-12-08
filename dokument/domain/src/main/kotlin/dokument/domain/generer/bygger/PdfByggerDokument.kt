package dokument.domain.generer.bygger

import dokument.domain.generer.PersonaliaPdfInnhold
import no.nav.brev.brevbaker.document.dsl.document
import no.nav.brev.brevbaker.document.dsl.documentPDFRequest
import no.nav.brev.brevbaker.document.dsl.documentSaksnummer
import no.nav.brev.brevbaker.markup.Attachment
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.markup.dsl.letterMarkup
import no.nav.brev.brevbaker.markup.dsl.saksinformasjon
import no.nav.brev.brevbaker.markup.dsl.signatur
import no.nav.brev.brevbaker.markup.dsl.title1
import no.nav.brev.brevbaker.pdfbygger.api.letterPDFRequest
import no.nav.su.se.bakover.common.SU_SE_BAKOVER_CONSUMER_ID
import java.time.LocalDate

fun dokument(
    tittel: String?,
    personalia: PersonaliaPdfInnhold?,
    dødsbo: Boolean = false,
    innhold: Innhold.() -> Unit,
): PdfBestilling.Dokument {
    val gyldigTittel = tittel?.trim()?.takeIf { it.isNotBlank() }
    return PdfBestilling.Dokument(
        documentPDFRequest(
            document = document(
                tittel = gyldigTittel ?: STANDARDTITTEL,
                visTittel = gyldigTittel != null,
                visLogo = personalia != null,
                gjelderNavn = personalia?.let {
                    if (dødsbo) {
                        "${personaliaNavn(it)} v/dødsbo"
                    } else {
                        personaliaNavn(personalia)
                    }
                },
                saksnummer = personalia?.let { documentSaksnummer(it.saksnummer.toString()) },
                // Kun ønskelig hvis det er et brev, og det er implisitt et brev hvis det er personalia.
                // Selv om dette er PdfBestilling.Dokument så brukes det også til brev fordi PdfBestilling.Brev
                // har en signatur som ulik fra gammel løsning (su-pdfgen).
                // På sikt bør vi se om brev brev bør ha signaturen til PdfBestilling.Brev og
                // da aldri bruke PdfBestilling.Dokument.
                dokumentDato = personalia?.let { LocalDate.now() },
                build = innhold,
            ),
            spraak = Markup.Spraak.BOKMAL,
        ),
    )
}

fun brev(
    tittel: String,
    personalia: PersonaliaPdfInnhold,
    saksbehandler: String?,
    attestant: String?,
    vedlegg: List<Attachment>,
    innhold: Innhold.() -> Unit,
): PdfBestilling.Brev {
    val (saksbehandlerNavn, attestantNavn) = signerende(saksbehandler, attestant)
    return PdfBestilling.Brev(
        letterPDFRequest(
            letterMarkup = letterMarkup(
                saksinformasjon = saksinformasjon(
                    gjelderNavn = personaliaNavn(personalia),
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
            brevtype = Markup.Brevtype.VEDTAKSBREV,
            attachments = vedlegg,
        ),
    )
}

fun signerende(
    saksbehandler: String?,
    attestant: String?,
): Pair<String?, String?> = when {
    saksbehandler == null -> null to null
    saksbehandler == SU_SE_BAKOVER_CONSUMER_ID -> attestant to null
    attestant != null && saksbehandler != attestant -> saksbehandler to attestant
    else -> saksbehandler to null
}
