package dokument.domain.generer.bygger

import no.nav.brev.brevbaker.markup.dsl.cell
import no.nav.brev.brevbaker.markup.dsl.column
import no.nav.brev.brevbaker.markup.dsl.header
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.row
import no.nav.brev.brevbaker.markup.dsl.table
import no.nav.brev.brevbaker.markup.dsl.title2
import no.nav.brev.brevbaker.markup.outline.Block.Table.ColumnAlignment
import no.nav.brev.brevbaker.markup.outline.Text.FontType
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import satser.domain.Satsgrunn
import vilkår.inntekt.domain.grunnlag.Fradragstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt

/**
 * En beregningsperiode slik den vises i brev. De eksisterende beregningsklassene er domenetunge og lite praktiske
 * å bruke når PDF-en bygges.
 *
 * Lages av `Beregning.tilBeregningsperioderForBrev()` i `LagBrevinnholdForBeregning.kt`
 * (modulen `domain`, pakken `no.nav.su.se.bakover.domain.brev.beregning`).
 */
data class BeregningsperiodeBrev(
    val ytelsePerMåned: Int,
    val satsbeløpPerMåned: Int,
    val epsFribeløp: Int,
    val fradrag: FradragForBrev,
    val periode: Periode,
    val sats: String,
)

data class FradragForBrev(
    val bruker: List<MånedsfradragForBrev>,
    val eps: Eps,
) {
    data class Eps(
        val fradrag: List<MånedsfradragForBrev>,
        val harFradragMedSumSomErLavereEnnFribeløp: Boolean,
    )
}

data class MånedsfradragForBrev(
    val type: Fradragstype,
    val beløp: Int,
    val utenlandskInntekt: UtenlandskInntekt?,
)

data class SatsoversiktBrev(
    val perioder: List<Satsperiode>,
) {
    data class Satsperiode(
        val periode: Periode,
        val sats: String,
        val satsBeløp: Int,
        val satsGrunn: String,
    )
}

fun Innhold.beregning(
    sakstype: Sakstype,
    satsoversikt: SatsoversiktBrev?,
    forventetInntektStørreEnn0: Boolean,
    beregningsperioder: List<BeregningsperiodeBrev>,
    stønadErRedusert: Boolean = beregningsperioder.harFradrag(),
) {
    title2("Slik beregner vi din supplerende stønad:")
    satsoversikt?.let { satsoversikt(it) }
    if (stønadErRedusert) paragraph("Vi har redusert stønaden din med inntekt og andre fradrag.")
    if (sakstype == Sakstype.UFØRE && forventetInntektStørreEnn0) {
        paragraph(
            "Vi bruker alltid det høyeste beløpet av arbeidsinntekten din og din forventede inntekt etter uførhet når vi " +
                "beregner stønaden din. Du ser i beregningen hvilket beløp vi bruker.",
        )
    }
    beregningsperioder.forEach { periode ->
        beregningsperiode(periode)
        if (periode.fradrag.eps.harFradragMedSumSomErLavereEnnFribeløp) {
            paragraph(
                "Inntekten til ektefelle/samboer er under fribeløpet på ${periode.epsFribeløp.kroner(true)} kr per måned og er " +
                    "derfor ikke med i regnestykket for denne perioden.",
            )
        }
    }
    paragraph("Stønaden reguleres automatisk i samsvar med grunnbeløpet fra 1. mai hvert år. Økningen etterbetales vanligvis i juni.")
}

private fun List<BeregningsperiodeBrev>.harFradrag(): Boolean {
    return this.any {
        // TODO jah: Rest av Avkorting. Brukes kun fra brev.
        // Det skal egentlig ikke finnes nye avkortingsfradrag i nye behandlinger.
        // Undersøk om vi kan fjerne denne filtreringen.
        it.fradrag.bruker.filterNot { fradrag -> fradrag.type == Fradragstype.AvkortingUtenlandsopphold }
            .isNotEmpty() ||
            it.fradrag.eps.fradrag.isNotEmpty()
    }
}

private fun Innhold.beregningsperiode(beregningsperiode: BeregningsperiodeBrev) {
    val brukerFradrag = beregningsperiode.fradrag.bruker
    val epsFradrag = beregningsperiode.fradrag.eps.fradrag
    val visEpsFribeløp = epsFradrag.isNotEmpty() && beregningsperiode.epsFribeløp > 0
    table {
        header {
            column("Din suplerende stønad ${beregningsperiode.periode.fraOgMedTilOgMed()}", span = 3)
            column("", ColumnAlignment.RIGHT)
        }
        row {
            cell("Supplerende stønad, ${beregningsperiode.sats} sats")
            cell("${beregningsperiode.satsbeløpPerMåned.kroner()} kr")
        }
        brukerFradrag.forEach { fradrag ->
            row {
                cell(
                    if (fradrag.type == Fradragstype.Sosialstønad) {
                        "Fradrag for utbetalt sosialstønad"
                    } else {
                        fradrag.fradragstypeTekst()
                    },
                )
                cell("-${fradrag.beløp.kroner()} kr")
            }
            utenlandskInntekt(fradrag)
        }
        if (epsFradrag.isNotEmpty()) {
            epsFradrag.forEach { fradrag ->
                row {
                    cell("${fradrag.fradragstypeTekst()} (Ektefelle/samboer)")
                    cell("- ${fradrag.beløp.kroner()} kr")
                }
                utenlandskInntekt(fradrag)
            }
            if (visEpsFribeløp) {
                row {
                    cell("Fribeløp (Ektefelle/samboer)")
                    cell("${beregningsperiode.epsFribeløp.kroner()} kr")
                }
            }
        }
        row {
            cell("Sum per måned", FontType.BOLD)
            cell("${beregningsperiode.ytelsePerMåned.kroner()} kr", FontType.BOLD)
        }
    }
}

private fun Innhold.satsoversikt(satsoversikt: SatsoversiktBrev) {
    paragraph("Maksimal ytelse per måned (før eventuelle fratrekk) bestemmes av sivilstatus og bosituasjon. Følgende vurderinger er lagt til grunn:")
    val satsperioder = satsoversikt.perioder
    if (satsperioder.isEmpty()) {
        paragraph("Periode Vurdering Sats Beløp")
        return
    }
    table {
        header {
            column("Periode", span = 3)
            column("Vurdering", span = 4)
            column("Sats", span = 1)
            column("Beløp", span = 2)
        }
        satsperioder.forEach { satsperiode ->
            val satsgrunn = satsGrunner[satsperiode.satsGrunn]
            row {
                cell(satsperiode.periode.fraOgTilDato())
                cell(if (!satsgrunn.isNullOrEmpty()) satsgrunn else "")
                cell(satsperiode.sats.storForbokstav())
                cell("${satsperiode.satsBeløp.kroner()} kr")
            }
        }
    }
}

private fun Tabell.utenlandskInntekt(fradrag: MånedsfradragForBrev) {
    val utenlandsk = fradrag.utenlandskInntekt ?: return
    row {
        cell {
            text("Beløp i utenlandsk valuta: ${utenlandsk.valuta} ${utenlandsk.beløpIUtenlandskValuta.kroner()} kr")
            newLine()
            text("Kurs ved beregning: ${utenlandsk.kurs.kroner()} kr")
        }
        cell("")
    }
}

private val satsGrunner = mapOf(
    Satsgrunn.ENSLIG.name to "Deler ikke bolig med voksne barn eller andre voksne",
    Satsgrunn.DELER_BOLIG_MED_VOKSNE_BARN_ELLER_ANNEN_VOKSEN.name to "Deler bolig med voksne barn eller andre voksne",
    Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67.name to "Ektefelle eller samboer er under 67 år og ikke ufør flyktning",
    Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_67_ELLER_ELDRE.name to "Ektefelle eller samboer er 67 år eller eldre",
    Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67_UFØR_FLYKTNING.name to "Ektefelle eller samboer under 67 år og ufør flyktning",
)

fun MånedsfradragForBrev.fradragstypeTekst() =
    when (this.type) {
        Fradragstype.Alderspensjon -> "Alderspensjon"
        is Fradragstype.Annet -> "Annet"
        Fradragstype.Omstillingsstønad -> "Omstillingsstønad"
        Fradragstype.Overgangsstønad -> "Overgangsstønad"
        Fradragstype.Arbeidsavklaringspenger -> "Arbeidsavklaringspenger"
        Fradragstype.Arbeidsinntekt -> "Arbeidsinntekt"
        Fradragstype.AvtalefestetPensjon -> "Avtalefestet pensjon (AFP)"
        Fradragstype.AvtalefestetPensjonPrivat -> "Avtalefestet pensjon privat (AFP)"
        Fradragstype.BeregnetFradragEPS -> "Utregnet fradrag for ektefelle/samboers inntekter"
        Fradragstype.BidragEtterEkteskapsloven -> "Bidrag etter ekteskapsloven"
        Fradragstype.Dagpenger -> "Dagpenger"
        Fradragstype.ForventetInntekt -> "Forventet inntekt etter uførhet"
        Fradragstype.Fosterhjemsgodtgjørelse -> "Fosterhjemgodtgjørelse"
        Fradragstype.Gjenlevendepensjon -> "Gjenlevendepensjon"
        Fradragstype.Introduksjonsstønad -> "Introduksjonsstønad"
        Fradragstype.Kapitalinntekt -> "Kapitalinntekt"
        Fradragstype.Kontantstøtte -> "Kontantstøtte"
        Fradragstype.Kvalifiseringsstønad -> "Kvalifiseringsstønad"
        Fradragstype.NAVytelserTilLivsopphold -> "NAV-ytelser til livsopphold"
        Fradragstype.OffentligPensjon -> "Offentlig pensjon"
        Fradragstype.Omsorgsstønad -> "Omsorgsstønad"
        Fradragstype.PrivatPensjon -> "Privat pensjon"
        Fradragstype.Sosialstønad -> "Sosialstønad"
        Fradragstype.StatensLånekasse -> "Statens lånekasse"
        Fradragstype.SupplerendeStønad -> "Supplerende stønad"
        Fradragstype.Sykepenger -> "Sykepenger"
        Fradragstype.Uføretrygd -> "Uføretrygd"
        Fradragstype.UnderMinstenivå -> "Beløp under minstegrense for utbetaling"
        Fradragstype.Tiltakspenger -> "Tiltakspenger"
        Fradragstype.Ventestønad -> "Ventestønad"
        // jah: Selvom avkorting er historisk, har vi 4 innvilget søknadsbehandlinger med avkortingsfradrag vi må støtte.
        Fradragstype.AvkortingUtenlandsopphold -> "Avkorting på grunn av tidligere utenlandsopphold"
    }.let { fradragsnavn ->
        if (utenlandskInntekt != null) {
            "$fradragsnavn — fra utlandet"
        } else {
            fradragsnavn
        }
    }
