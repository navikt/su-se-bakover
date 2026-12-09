package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BrevPeriode
import dokument.domain.generer.bygger.maler.BeregningFeilutbetaltBeløp
import dokument.domain.generer.bygger.maler.ForhåndsvarselTilbakekrevingPdfInnhold
import dokument.domain.generer.bygger.maler.KravgrunnlagBrev
import dokument.domain.generer.bygger.toBrevDato
import dokument.domain.generer.bygger.toBrevperiode
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.DatoIntervall
import java.time.LocalDate

val forhåndsvarselTilbakekrevingDødsboPdf = ForhåndsvarselTilbakekrevingPdfInnhold(
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021,
    ),
    saksbehandlerNavn = "Malenia, blade of Miquella",
    fritekst = "Lorem Ipsum is simply dummy text of the printing and typesetting industry. Lorem Ipsum has been the industry's standard dummy text ever since the 1500s, when an unknown printer took a galley of type and scrambled it to make a type specimen book. It has survived not only five centuries, but also the leap into electronic typesetting, remaining essentially unchanged. It was popularised in the 1960s with the release of Letraset sheets containing Lorem Ipsum passages, and more recently with desktop publishing software like Aldus PageMaker including versions of Lorem Ipsum",
    kravgrunnlag = KravgrunnlagBrev(
        sumBruttoSkalTilbakekreve = 5000,
        beregningFeilutbetaltBeløp = listOf(
            BeregningFeilutbetaltBeløp(
                periode = BrevPeriode(
                    fraOgMed = LocalDate.of(2023, 1, 1).toBrevDato(),
                    tilOgMed = LocalDate.of(2023, 1, 31).toBrevDato(),
                ),
                bruttoSkalTilbakekreve = 3000,
            ),
            BeregningFeilutbetaltBeløp(
                periode = BrevPeriode(
                    fraOgMed = LocalDate.of(2023, 2, 1).toBrevDato(),
                    tilOgMed = LocalDate.of(2023, 2, 28).toBrevDato(),
                ),
                bruttoSkalTilbakekreve = 3000,
            ),
        ),
        periode = DatoIntervall(
            fraOgMed = LocalDate.of(2023, 2, 1),
            tilOgMed = LocalDate.of(2023, 12, 31),
        ).toBrevperiode(),
    ),
    sakstype = Sakstype.UFØRE,
    dødsbo = true,
)
