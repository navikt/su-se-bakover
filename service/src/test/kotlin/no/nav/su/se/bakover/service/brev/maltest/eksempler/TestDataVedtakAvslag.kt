package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.FradragForBrev
import dokument.domain.generer.bygger.MånedsfradragForBrev
import dokument.domain.generer.bygger.Satsoversikt
import dokument.domain.generer.bygger.SatsperiodeBrev
import dokument.domain.generer.bygger.maler.brev.FormueForBrev
import dokument.domain.generer.bygger.maler.brev.FormueVerdierForBrev
import dokument.domain.generer.bygger.maler.brev.SøknadsbehandlingAvslagPdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import satser.domain.Satsgrunn
import satser.domain.Satskategori
import vilkår.common.domain.Avslagsgrunn
import vilkår.inntekt.domain.grunnlag.Fradragstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt
import java.time.LocalDate

val vedtakAvslagPdf = SøknadsbehandlingAvslagPdfInnhold(
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021,
    ),
    avslagsgrunner = listOf(Avslagsgrunn.FORMUE),
    avslagsparagrafer = listOf(1, 2, 5, 6, 7, 18),
    harFlereAvslagsgrunner = false,
    harEktefelle = true,
    halvGrunnbeløp = 10,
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
                        type = Fradragstype.Arbeidsinntekt,
                        beløp = 1000,
                        utenlandskInntekt = UtenlandskInntekt.create(beløpIUtenlandskValuta = 100, valuta = "SEK", kurs = 10.0),
                    ),
                ),
                eps = FradragForBrev.Eps(
                    fradrag = listOf(
                        MånedsfradragForBrev(
                            type = Fradragstype.Arbeidsinntekt,
                            beløp = 1500,
                            utenlandskInntekt = null,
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
    fritekst = "Dette er noe fritekst som saksbehandler har lagt inn.",
    forventetInntektStørreEnn0 = null,
    formueVerdier = FormueForBrev(
        søkersFormue = FormueVerdierForBrev(
            verdiSekundærBoliger = 10,
            verdiSekundærKjøretøyer = 10,
            pengerIBanken = 10,
            depositumskonto = 10,
            pengerIKontanter = 10,
            aksjerOgVerdiPapir = 10,
            pengerSøkerSkyldes = 10,
        ),
        epsFormue = FormueVerdierForBrev(
            verdiSekundærBoliger = 10,
            verdiSekundærKjøretøyer = 10,
            pengerIBanken = 10,
            depositumskonto = 10,
            pengerIKontanter = 10,
            aksjerOgVerdiPapir = 10,
            pengerSøkerSkyldes = 10,
        ),
        totalt = 120,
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
    sakstype = Sakstype.UFØRE,
)
