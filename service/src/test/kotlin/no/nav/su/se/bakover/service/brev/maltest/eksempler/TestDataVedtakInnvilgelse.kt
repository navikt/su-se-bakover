package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.BrevPeriode
import dokument.domain.generer.bygger.FradragForBrev
import dokument.domain.generer.bygger.MånedsfradragForBrev
import dokument.domain.generer.bygger.SatsoversiktBrev
import dokument.domain.generer.bygger.harFradrag
import dokument.domain.generer.bygger.maler.InnvilgetSøknadsbehandlingPdfInnhold
import dokument.domain.generer.bygger.toBrevDato
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt
import java.time.LocalDate

val vedtakInnvilgelsePdf = InnvilgetSøknadsbehandlingPdfInnhold(
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Planet",
        etternavn = "Planetus",
        saksnummer = 2021,
    ),
    fradato = "januar 2021",
    tildato = "desember 2021",
    søkedato = "november 2021",
    forventetInntektStørreEnn0 = true,
    harEktefelle = true,
    beregningsperioder = listOf(
        BeregningsperiodeBrev(
            periode = BrevPeriode(
                fraOgMed = LocalDate.of(2021, 1, 1).toBrevDato(),
                tilOgMed = LocalDate.of(2021, 5, 31).toBrevDato(),
            ),
            ytelsePerMåned = 12000,
            satsbeløpPerMåned = 20637,
            epsFribeløp = 12000,
            fradrag = FradragForBrev(
                bruker = listOf(
                    MånedsfradragForBrev(
                        type = "Pensjon",
                        beløp = 3000,
                        utenlandskInntekt = null,
                    ),
                    MånedsfradragForBrev(
                        type = "Arbeidsinntekt",
                        beløp = 1500,
                        utenlandskInntekt = null,
                    ),
                    MånedsfradragForBrev(
                        type = "Bidrag etter ekteskapsloven — fra utlandet",
                        beløp = 50,
                        utenlandskInntekt = UtenlandskInntekt.create(
                            beløpIUtenlandskValuta = 100,
                            valuta = "SEK",
                            kurs = 0.5,
                        ),
                    ),
                    MånedsfradragForBrev(
                        type = "Arbeidsinntekt — fra utlandet",
                        beløp = 50,
                        utenlandskInntekt = UtenlandskInntekt.create(
                            beløpIUtenlandskValuta = 100,
                            valuta = "SEK",
                            kurs = 0.5,
                        ),
                    ),
                    MånedsfradragForBrev(
                        type = "UtenlandskInntekt",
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
            periode = BrevPeriode(
                fraOgMed = LocalDate.of(2021, 6, 1).toBrevDato(),
                tilOgMed = LocalDate.of(2021, 12, 31).toBrevDato(),
            ),
            ytelsePerMåned = 20500,
            satsbeløpPerMåned = 20637,
            epsFribeløp = 15000,
            fradrag = FradragForBrev(
                bruker = listOf(
                    MånedsfradragForBrev(
                        type = "Arbeidsinntekt",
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
                periode = BrevPeriode(
                    fraOgMed = LocalDate.of(2020, 1, 1).toBrevDato(),
                    tilOgMed = LocalDate.of(2020, 4, 30).toBrevDato(),
                ),
                sats = "høy",
                satsBeløp = 20637,
                satsGrunn = "ENSLIG",
            ),
            SatsoversiktBrev.Satsperiode(
                periode = BrevPeriode(
                    fraOgMed = LocalDate.of(2020, 5, 1).toBrevDato(),
                    tilOgMed = LocalDate.of(2020, 12, 31).toBrevDato(),
                ),
                sats = "ordinær",
                satsBeløp = 19250,
                satsGrunn = "DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67",
            ),
        ),
    ),
    sakstype = Sakstype.UFØRE,
    harFradrag = true,
)
