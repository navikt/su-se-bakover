package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.FradragForBrev
import dokument.domain.generer.bygger.MånedsfradragForBrev
import dokument.domain.generer.bygger.Satsoversikt
import dokument.domain.generer.bygger.SatsperiodeBrev
import dokument.domain.generer.bygger.maler.brev.RevurderingOpphørPdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import satser.domain.Satsgrunn
import satser.domain.Satskategori
import vilkår.common.domain.Opphørsgrunn
import vilkår.inntekt.domain.grunnlag.Fradragstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt
import java.time.LocalDate

val opphørsvedtakPdf = RevurderingOpphørPdfInnhold(
    sakstype = Sakstype.UFØRE,
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    ),
    opphørsgrunner = listOf(Opphørsgrunn.FOR_HØY_INNTEKT),
    avslagsparagrafer = listOf(5, 6, 7),
    harEktefelle = true,
    beregningsperioder = listOf(
        BeregningsperiodeBrev(
            periode = Periode.create(
                fraOgMed = LocalDate.of(2021, 1, 1),
                tilOgMed = LocalDate.of(2021, 12, 31),
            ),
            ytelsePerMåned = 12000,
            satsbeløpPerMåned = 20637,
            epsFribeløp = 12000,
            fradrag = FradragForBrev(
                bruker = listOf(
                    MånedsfradragForBrev(
                        utenlandskInntekt = null,
                        type = Fradragstype.OffentligPensjon,
                        beløp = 3000,
                    ),
                    MånedsfradragForBrev(
                        utenlandskInntekt = null,
                        type = Fradragstype.Arbeidsinntekt,
                        beløp = 1500,
                    ),
                    MånedsfradragForBrev(
                        utenlandskInntekt = UtenlandskInntekt.create(beløpIUtenlandskValuta = 100, valuta = "SEK", kurs = 10.0),
                        type = Fradragstype.Arbeidsinntekt,
                        beløp = 1000,
                    ),
                ),
                eps = FradragForBrev.Eps(
                    fradrag = listOf(
                        MånedsfradragForBrev(
                            utenlandskInntekt = null,
                            type = Fradragstype.Arbeidsinntekt,
                            beløp = 1500,
                        ),
                    ),
                    harFradragMedSumSomErLavereEnnFribeløp = false,
                ),
            ),
            satskategori = Satskategori.HØY,
        ),
    ),

    saksbehandlerNavn = "Sak Saksbehandlersen",
    attestantNavn = "Attestant Attestantsen",
    fritekst = "Her er friteksten jeg la til.....",
    forventetInntektStørreEnn0 = false,
    halvGrunnbeløp = 50000,
    opphørsperiode = Periode.create(
        fraOgMed = LocalDate.of(2022, 12, 1),
        tilOgMed = LocalDate.of(2022, 12, 31),
    ),
    satsoversikt = Satsoversikt(
        perioder = listOf(
            SatsperiodeBrev(
                periode = Periode.create(
                    fraOgMed = LocalDate.of(2020, 1, 1),
                    tilOgMed = LocalDate.of(2020, 4, 30),
                ),
                kategori = Satskategori.HØY,
                satsBeløp = 20637,
                satsGrunn = Satsgrunn.ENSLIG,
            ),
            SatsperiodeBrev(
                periode = Periode.create(
                    fraOgMed = LocalDate.of(2020, 5, 1),
                    tilOgMed = LocalDate.of(2020, 12, 31),
                ),
                kategori = Satskategori.ORDINÆR,
                satsBeløp = 19250,
                satsGrunn = Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67,
            ),
        ),
    ),
)
