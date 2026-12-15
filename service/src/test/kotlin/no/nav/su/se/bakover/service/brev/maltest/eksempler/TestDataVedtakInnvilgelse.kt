package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.FradragForBrev
import dokument.domain.generer.bygger.MånedsfradragForBrev
import dokument.domain.generer.bygger.SatsoversiktBrev
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingInnvilgelsePdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import vilkår.inntekt.domain.grunnlag.Fradragstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt
import java.time.LocalDate

val vedtakInnvilgelsePdf = SøknadsbehandlingInnvilgelsePdfInnhold(
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Planet",
        etternavn = "Planetus",
        saksnummer = 2021,
    ),
    periode = Periode.create(
        fraOgMed = LocalDate.of(2021, 1, 1),
        tilOgMed = LocalDate.of(2021, 12, 31),
    ),
    forventetInntektStørreEnn0 = true,
    harEktefelle = true,
    beregningsperioder = listOf(
        BeregningsperiodeBrev(
            periode = Periode.create(
                fraOgMed = LocalDate.of(2021, 1, 1),
                tilOgMed = LocalDate.of(2021, 5, 31),
            ),
            ytelsePerMåned = 12000,
            satsbeløpPerMåned = 20637,
            epsFribeløp = 12000,
            fradrag = FradragForBrev(
                bruker = listOf(
                    MånedsfradragForBrev(
                        type = Fradragstype.OffentligPensjon,
                        beløp = 3000,
                        utenlandskInntekt = null,
                    ),
                    MånedsfradragForBrev(
                        type = Fradragstype.Arbeidsinntekt,
                        beløp = 1500,
                        utenlandskInntekt = null,
                    ),
                    MånedsfradragForBrev(
                        type = Fradragstype.BidragEtterEkteskapsloven,
                        beløp = 50,
                        utenlandskInntekt = UtenlandskInntekt.create(
                            beløpIUtenlandskValuta = 100,
                            valuta = "SEK",
                            kurs = 0.5,
                        ),
                    ),
                    MånedsfradragForBrev(
                        type = Fradragstype.Arbeidsinntekt,
                        beløp = 50,
                        utenlandskInntekt = UtenlandskInntekt.create(
                            beløpIUtenlandskValuta = 100,
                            valuta = "SEK",
                            kurs = 0.5,
                        ),
                    ),
                    MånedsfradragForBrev(
                        type = Fradragstype.SupplerendeStønad,
                        beløp = 1000,
                        utenlandskInntekt = null,
                    ),
                ),
                eps = FradragForBrev.Eps(
                    fradrag = emptyList(),
                    harFradragMedSumSomErLavereEnnFribeløp = true,
                ),
            ),
            sats = "høy",
        ),
        BeregningsperiodeBrev(
            periode = Periode.create(
                fraOgMed = LocalDate.of(2021, 6, 1),
                tilOgMed = LocalDate.of(2021, 12, 31),
            ),
            ytelsePerMåned = 20500,
            satsbeløpPerMåned = 20637,
            epsFribeløp = 15000,
            fradrag = FradragForBrev(
                bruker = listOf(
                    MånedsfradragForBrev(
                        type = Fradragstype.Arbeidsinntekt,
                        beløp = 1500,
                        utenlandskInntekt = null,
                    ),
                ),
                eps = FradragForBrev.Eps(
                    fradrag = emptyList(),
                    harFradragMedSumSomErLavereEnnFribeløp = false,
                ),
            ),
            sats = "høy",
        ),
    ),
    saksbehandlerNavn = "Sak Saksbehandlersen",
    attestantNavn = "Attestant Attestantsen",
    fritekst = "Dette er noe fritekst som saksbehandler har lagt inn.",
    satsoversikt = SatsoversiktBrev(
        perioder = listOf(
            SatsoversiktBrev.Satsperiode(
                periode = Periode.create(
                    fraOgMed = LocalDate.of(2020, 1, 1),
                    tilOgMed = LocalDate.of(2020, 4, 30),
                ),
                sats = "høy",
                satsBeløp = 20637,
                satsGrunn = "ENSLIG",
            ),
            SatsoversiktBrev.Satsperiode(
                periode = Periode.create(
                    fraOgMed = LocalDate.of(2020, 5, 1),
                    tilOgMed = LocalDate.of(2020, 12, 31),
                ),
                sats = "ordinær",
                satsBeløp = 19250,
                satsGrunn = "DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67",
            ),
        ),
    ),
    sakstype = Sakstype.UFØRE,
)
