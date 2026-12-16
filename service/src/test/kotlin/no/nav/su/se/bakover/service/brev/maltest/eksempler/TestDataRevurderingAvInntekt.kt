package no.nav.su.se.bakover.service.brev.maltest.eksempler

import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.bygger.BeregningsperiodeBrev
import dokument.domain.generer.bygger.FradragForBrev
import dokument.domain.generer.bygger.MånedsfradragForBrev
import dokument.domain.generer.bygger.Satsoversikt
import dokument.domain.generer.bygger.SatsperiodeBrev
import dokument.domain.generer.bygger.maler.brev.RevurderingEndringPdfInnhold
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import satser.domain.Satsgrunn
import satser.domain.Satskategori
import vilkår.inntekt.domain.grunnlag.Fradragstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt
import java.time.LocalDate

private const val HOY_SATSBELOP = 20637
private const val ARBEIDSINNTEKT = 1500

val revurderingAvInntektPdf = RevurderingEndringPdfInnhold(
    sakstype = Sakstype.UFØRE,
    personalia = PersonaliaPdfInnhold(
        fødselsnummer = "12345678901",
        fornavn = "Leeroy",
        etternavn = "Jenkins",
        saksnummer = 2021L,
    ),
    fritekst = "Lorem Ipsum is simply dummy text of the printing and typesetting industry. " +
        "Lorem Ipsum has been the industry's standard dummy text ever since the 1500s, when an unknown printer took a " +
        "galley of type and scrambled it to make a type specimen book. It has survived not only five centuries, but also " +
        "the leap into electronic typesetting, remaining essentially unchanged. It was popularised in the 1960s with the " +
        "release of Letraset sheets containing Lorem Ipsum passages, and more recently with desktop publishing software " +
        "like Aldus PageMaker including versions of Lorem Ipsum",
    saksbehandlerNavn = "Malenia, blade of Miquella",
    attestantNavn = "James Eugene Raynor",
    beregningsperioder = listOf(
        BeregningsperiodeBrev(
            periode = Periode.create(
                fraOgMed = LocalDate.of(2020, 1, 1),
                tilOgMed = LocalDate.of(2020, 12, 31),
            ),
            ytelsePerMåned = 12000,
            satsbeløpPerMåned = HOY_SATSBELOP,
            epsFribeløp = 12000,
            fradrag = FradragForBrev(
                bruker = listOf(
                    MånedsfradragForBrev(type = Fradragstype.OffentligPensjon, beløp = 3000, utenlandskInntekt = null),
                    MånedsfradragForBrev(type = Fradragstype.Arbeidsinntekt, beløp = ARBEIDSINNTEKT, utenlandskInntekt = null),
                    MånedsfradragForBrev(
                        type = Fradragstype.Arbeidsinntekt,
                        beløp = 1000,
                        utenlandskInntekt = UtenlandskInntekt.create(beløpIUtenlandskValuta = 100, valuta = "SEK", kurs = 10.0),
                    ),
                ),
                eps = FradragForBrev.Eps(
                    fradrag = listOf(
                        MånedsfradragForBrev(type = Fradragstype.Arbeidsinntekt, beløp = ARBEIDSINNTEKT, utenlandskInntekt = null),
                    ),
                    harFradragMedSumSomErLavereEnnFribeløp = false,
                ),
            ),
            satskategori = Satskategori.HØY,
        ),
    ),
    harEktefelle = true,
    forventetInntektStørreEnn0 = false,
    satsoversikt = Satsoversikt(
        perioder = listOf(
            SatsperiodeBrev(
                periode = Periode.create(
                    fraOgMed = LocalDate.of(2020, 1, 1),
                    tilOgMed = LocalDate.of(2020, 4, 30),
                ),
                kategori = Satskategori.HØY,
                satsBeløp = HOY_SATSBELOP,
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
