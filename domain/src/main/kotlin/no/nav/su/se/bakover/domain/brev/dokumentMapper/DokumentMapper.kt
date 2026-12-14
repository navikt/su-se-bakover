package no.nav.su.se.bakover.domain.brev.dokumentMapper

import dokument.domain.BrevCommand
import dokument.domain.Brevtype
import dokument.domain.Distribusjonstype
import dokument.domain.Dokument
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.domain.brev.command.FritekstDokumentCommand
import no.nav.su.se.bakover.domain.brev.command.InnkallingTilKontrollsamtaleDokumentCommand
import no.nav.su.se.bakover.domain.brev.command.KlageDokumentCommand
import no.nav.su.se.bakover.domain.brev.command.PåminnelseNyStønadsperiodeDokumentCommand
import no.nav.su.se.bakover.domain.brev.command.RevurderingAvsluttBrevCommand
import no.nav.su.se.bakover.domain.brev.command.RevurderingForhåndsvarselBrevCommand
import no.nav.su.se.bakover.domain.brev.command.RevurderingIverksettBrevCommand
import no.nav.su.se.bakover.domain.brev.command.SøknadsbehandlingAvvistBrevCommand
import no.nav.su.se.bakover.domain.brev.command.SøknadsbehandlingBrevCommand
import no.nav.su.se.bakover.domain.brev.command.SøknadsbehandlingTrukketBrevCommand
import no.nav.su.se.bakover.domain.brev.command.VedtaksbrevVedReguleringCommand
import no.nav.su.se.bakover.domain.historisk.revurdering.brev.HistoriskInfotrygdRevurderingDokumentCommand
import tilbakekreving.domain.forhåndsvarsel.TilbakekrevingForhåndsvarselBrevCommand
import tilbakekreving.domain.vedtaksbrev.TilbakekrevingVedtakBrevCommand
import java.util.UUID

fun PdfA.tilDokument(
    id: UUID = UUID.randomUUID(),
    command: BrevCommand,
    pdfTittel: String,
): Dokument.UtenMetadata {
    return when (command) {
        is RevurderingIverksettBrevCommand,
        is HistoriskInfotrygdRevurderingDokumentCommand,
        is SøknadsbehandlingBrevCommand,
        is TilbakekrevingVedtakBrevCommand,
        is KlageDokumentCommand.Avvist,
        is VedtaksbrevVedReguleringCommand,
        -> vedtak(
            id = id,
            pdfTittel = pdfTittel,
            brevtype = Brevtype.VEDTAK,
        )

        is RevurderingForhåndsvarselBrevCommand,
        is TilbakekrevingForhåndsvarselBrevCommand,
        is InnkallingTilKontrollsamtaleDokumentCommand,
        is PåminnelseNyStønadsperiodeDokumentCommand,
        -> informasjonViktig(
            id = id,
            pdfTittel = pdfTittel,
            brevtype = when (command) {
                is RevurderingForhåndsvarselBrevCommand,
                is TilbakekrevingForhåndsvarselBrevCommand,
                -> Brevtype.FORHANDSVARSEL

                is InnkallingTilKontrollsamtaleDokumentCommand -> Brevtype.INNKALLING_KONTROLLSAMTALE
                is PåminnelseNyStønadsperiodeDokumentCommand -> Brevtype.PÅMINNELSE_NY_STØNADSPERIODE

                else -> Brevtype.ANNET
            },
        )

        is KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring,
        is RevurderingAvsluttBrevCommand,
        is SøknadsbehandlingTrukketBrevCommand,
        -> informasjonAnnet(
            id = id,
            pdfTittel = pdfTittel,
            brevtype = when (command) {
                is KlageDokumentCommand.OpprettholdEllerDelvisOmgjøring -> Brevtype.OVERSENDELSE_KA
                is RevurderingAvsluttBrevCommand -> Brevtype.REVURDERING_AVSLUTTET
                is SøknadsbehandlingTrukketBrevCommand -> Brevtype.SØKNAD_TRUKKET
                else -> Brevtype.ANNET
            },
        )

        is FritekstDokumentCommand -> {
            when (command.distribusjonstype) {
                Distribusjonstype.VEDTAK -> vedtak(
                    id = id,
                    pdfTittel = pdfTittel,
                    brevtype = Brevtype.FRITEKST_VEDTAK,
                )

                Distribusjonstype.VIKTIG -> informasjonViktig(
                    id = id,
                    pdfTittel = pdfTittel,
                    brevtype = Brevtype.FRITEKST_VIKTIG,
                )

                Distribusjonstype.ANNET -> informasjonAnnet(
                    id = id,
                    pdfTittel = pdfTittel,
                    brevtype = Brevtype.FRITEKST_ANNET,
                )
            }
        }

        is SøknadsbehandlingAvvistBrevCommand -> vedtak(
            id = id,
            pdfTittel = pdfTittel,
            brevtype = Brevtype.FRITEKST_VEDTAK,
        )

        else -> throw IllegalStateException("Ukjent BrevCommand for sak ${command.saksnummer}. ")
    }
}

private fun PdfA.vedtak(
    id: UUID = UUID.randomUUID(),
    pdfTittel: String,
    brevtype: Brevtype?,
) = Dokument.UtenMetadata.Vedtak(
    id = id,
    opprettet = Tidspunkt.now(),
    tittel = pdfTittel,
    generertDokument = this,
    brevtype = brevtype,
)

private fun PdfA.informasjonViktig(
    id: UUID = UUID.randomUUID(),
    pdfTittel: String,
    brevtype: Brevtype?,
) = Dokument.UtenMetadata.Informasjon.Viktig(
    id = id,
    opprettet = Tidspunkt.now(),
    tittel = pdfTittel,
    generertDokument = this,
    brevtype = brevtype,
)

private fun PdfA.informasjonAnnet(
    id: UUID = UUID.randomUUID(),
    pdfTittel: String,
    brevtype: Brevtype?,
) = Dokument.UtenMetadata.Informasjon.Annet(
    id = id,
    opprettet = Tidspunkt.now(),
    tittel = pdfTittel,
    generertDokument = this,
    brevtype = brevtype,
)
