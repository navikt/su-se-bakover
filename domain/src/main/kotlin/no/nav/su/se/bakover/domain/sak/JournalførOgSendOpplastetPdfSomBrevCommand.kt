package no.nav.su.se.bakover.domain.sak

import dokument.domain.Brevtype
import dokument.domain.Distribusjonstype
import dokument.domain.Dokument
import dokument.domain.distribuering.Distribueringsadresse
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.tid.Tidspunkt
import java.time.Clock
import java.util.UUID

data class JournalførOgSendOpplastetPdfSomBrevCommand(
    val sakId: UUID,
    val saksbehandler: NavIdentBruker.Saksbehandler,
    val journaltittel: String,
    val pdf: PdfA,
    val distribueringsadresse: Distribueringsadresse?,
    val distribusjonstype: Distribusjonstype,
    val leggVedForsideSomVedlegg: Boolean = false,
) {
    fun opprettDokumentMedMetadata(clock: Clock): Dokument.MedMetadata {
        val brevtype = when (this.distribusjonstype) {
            Distribusjonstype.VEDTAK -> Brevtype.OPPLASTET_PDF_VEDTAK
            Distribusjonstype.VIKTIG -> Brevtype.OPPLASTET_PDF_VIKTIG
            Distribusjonstype.ANNET -> Brevtype.OPPLASTET_PDF_ANNET
        }

        return when (this.distribusjonstype) {
            Distribusjonstype.VEDTAK -> Dokument.MedMetadata.Vedtak(
                utenMetadata = Dokument.UtenMetadata.Vedtak(
                    id = UUID.randomUUID(),
                    opprettet = Tidspunkt.now(clock),
                    tittel = journaltittel,
                    generertDokument = pdf,
                    brevtype = brevtype,
                ),
                metadata = Dokument.Metadata(sakId = this.sakId), // Dette er dust for da kan jeg ikke vite hvilket dokument
                distribueringsadresse = this.distribueringsadresse,
            )

            Distribusjonstype.VIKTIG -> Dokument.MedMetadata.Informasjon.Viktig(
                utenMetadata = Dokument.UtenMetadata.Informasjon.Viktig(
                    id = UUID.randomUUID(),
                    opprettet = Tidspunkt.now(clock),
                    tittel = journaltittel,
                    generertDokument = pdf,
                    brevtype = brevtype,
                ),
                metadata = Dokument.Metadata(sakId = this.sakId),
                distribueringsadresse = this.distribueringsadresse,
            )

            Distribusjonstype.ANNET -> Dokument.MedMetadata.Informasjon.Annet(
                utenMetadata = Dokument.UtenMetadata.Informasjon.Annet(
                    id = UUID.randomUUID(),
                    opprettet = Tidspunkt.now(clock),
                    tittel = journaltittel,
                    generertDokument = pdf,
                    brevtype = brevtype,
                ),
                metadata = Dokument.Metadata(sakId = this.sakId),
                distribueringsadresse = this.distribueringsadresse,
            )
        }
    }
}

private data class JournalførOgSendDokumentJson(
    val saksbehandler: NavIdentBruker.Saksbehandler,
    val journaltittel: String,
    val distribueringsadresse: Distribueringsadresse?,
    val distribusjonstype: Distribusjonstype,
    val kommentar: String = "Pdf er lastet opp manuelt. Innholdet i brevet er ukjent",
)
