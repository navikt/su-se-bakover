package no.nav.su.se.bakover.service.brev.maltest

import dokument.domain.generer.PdfInnhold
import dokument.domain.generer.bygger.maler.ForhåndsvarselTilbakekrevingPdfInnhold
import dokument.domain.generer.bygger.maler.VedtaksbrevTilbakekrevingsbehandlingPdfInnhold
import dokument.domain.generer.bygger.maler.skattegrunnlag.SkattegrunnlagsPdfInnhold
import kotlin.reflect.KClass

/**
 * Kjente overskrifter uten innhold som venter på en faglig avklaring. Avviket gjelder malen, ikke et eksempel,
 * fordi generatoren varierer for eksempel dødsbo og tilbakekreving. E3 godtar dem, og `MalEgenskapTest`
 * viser hvert avvik som en hoppet test med begrunnelse. Et nytt avvik gjør E3 rød. Et avvik som er rettet,
 * men fortsatt står i listen, gjør også testen rød, slik at listen ikke blir stående utdatert.
 */
internal data class KjentAvvik(
    val mal: KClass<out PdfInnhold>,
    val overskrift: String,
    val begrunnelse: String,
)

private const val TOM_FRITEKST =
    "Overskriften står uten innhold når friteksten er tom. Må avklares faglig om overskriften skal utelates."

private const val BLANK_BEGRUNNELSE =
    "Overskriften vises når begrunnelsen bare består av mellomrom, fordi malen sjekker isNullOrEmpty."

internal val kjenteAvvik: List<KjentAvvik> = listOf(
    KjentAvvik(ForhåndsvarselTilbakekrevingPdfInnhold::class, "Hva har skjedd", TOM_FRITEKST),
    KjentAvvik(ForhåndsvarselTilbakekrevingPdfInnhold::class, "Hva som har skjedd", TOM_FRITEKST),
    KjentAvvik(
        VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::class,
        "Hvordan har vi kommet fram til at du ikke må betale tilbake?",
        TOM_FRITEKST,
    ),
    KjentAvvik(
        VedtaksbrevTilbakekrevingsbehandlingPdfInnhold::class,
        "Hvordan har vi kommet fram til at boet må betale tilbake?",
        TOM_FRITEKST,
    ),
    KjentAvvik(SkattegrunnlagsPdfInnhold::class, "Begrunnelse", BLANK_BEGRUNNELSE),
)

internal fun kjenteOverskrifterUtenInnhold(innhold: PdfInnhold): Set<String> =
    kjenteAvvik.filter { it.mal == innhold::class }.map { it.overskrift }.toSet()
