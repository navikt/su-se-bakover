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
import no.nav.su.se.bakover.common.tid.periode.Periode
import satser.domain.Satsgrunn
import satser.domain.Satskategori
import satser.domain.historisk.HistoriskInfotrygdSatskategori
import vilkår.inntekt.domain.grunnlag.Fradragstype
import vilkår.inntekt.domain.grunnlag.UtenlandskInntekt

data class BeregningBrev(
    val beregningsperioder: List<BeregningsperiodeBrev>,
    val satsperioder: List<SatsperiodeBrev>,
    val forventetInntektStørreEnn0: Boolean = false, // Kun Uføre
    val erAvslag: Boolean = false,
)

/**
 * En beregningsperiode slik den vises i brev. De eksisterende beregningsklassene er domenetunge og lite praktiske
 * å bruke når PDF-en bygges.
 *
 * Lages av `Beregning.tilBeregningsperioderForBrev()` i `BeregningForBrev.kt`
 * (modulen `domain`, pakken `no.nav.su.se.bakover.domain.brev.beregning`).
 */
data class BeregningsperiodeBrev(
    val ytelsePerMåned: Int,
    val satsbeløpPerMåned: Int,
    val epsFribeløp: Int,
    val fradrag: FradragForBrev,
    val periode: Periode,
    val satskategori: Satskategori,
    val historiskSatkategori: HistoriskInfotrygdSatskategori? = null,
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

data class SatsperiodeBrev(
    val periode: Periode,
    val kategori: Satskategori,
    val satsBeløp: Int,
    val satsGrunn: Satsgrunn,
    val historiskSatkategori: HistoriskInfotrygdSatskategori? = null,
)

fun Innhold.beregning(beregning: BeregningBrev) {
    title2("Slik beregner vi din supplerende stønad:")
    satsoversikt(beregning.satsperioder)
    if (!beregning.erAvslag && beregning.harFradrag()) paragraph("Vi har redusert stønaden din med inntekt og andre fradrag.")
    if (beregning.forventetInntektStørreEnn0) {
        paragraph(
            "Vi bruker alltid det høyeste beløpet av arbeidsinntekten din og din forventede inntekt etter uførhet når vi " +
                "beregner stønaden din. Du ser i beregningen hvilket beløp vi bruker.",
        )
    }
    beregning.beregningsperioder.forEach { periode ->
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

private fun BeregningBrev.harFradrag(): Boolean {
    return this.beregningsperioder.any {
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
            val kategori = if (beregningsperiode.historiskSatkategori != null) {
                beregningsperiode.historiskSatkategori.tekst()
            } else {
                beregningsperiode.satskategori.tekst()
            }
            cell("Supplerende stønad, $kategori sats")
            cell("${beregningsperiode.satsbeløpPerMåned.kroner()} kr")
        }
        fradrag(brukerFradrag)
        if (epsFradrag.isNotEmpty()) {
            fradrag(epsFradrag, true)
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

private fun Innhold.satsoversikt(satsperioder: List<SatsperiodeBrev>) {
    if (satsperioder.isEmpty()) {
        return
    }
    paragraph("Maksimal ytelse per måned (før eventuelle fratrekk) bestemmes av sivilstatus og bosituasjon. Følgende vurderinger er lagt til grunn:")
    table {
        header {
            column("Periode", span = 3)
            column("Vurdering", span = 4)
            column("Sats", span = 1)
            column("Beløp", span = 2)
        }
        satsperioder.forEach { satsperiode ->
            val kategori = if (satsperiode.historiskSatkategori != null) {
                satsperiode.historiskSatkategori.tekst(storBokstav = true)
            } else {
                satsperiode.kategori.tekst(storBokstav = true)
            }
            row {
                cell(satsperiode.periode.fraOgTilDato())
                cell(satsperiode.satsGrunn.tekst())
                cell(kategori)
                cell("${satsperiode.satsBeløp.kroner()} kr")
            }
        }
    }
}

private fun Tabell.fradrag(
    fradrag: List<MånedsfradragForBrev>,
    eps: Boolean = false,
) {
    fradrag.sortedBy { it.fradragstypeTekst() }.forEach {
        row {
            val tekst = if (eps) "${it.fradragstypeTekst()} Ektefelle/samboer" else it.fradragstypeTekst()
            cell(tekst)
            cell("- ${it.beløp.kroner()} kr")
        }
        utenlandskInntekt(it)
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

private fun Satsgrunn.tekst() = when (this) {
    Satsgrunn.ENSLIG -> "Deler ikke bolig med voksne barn eller andre voksne"
    Satsgrunn.DELER_BOLIG_MED_VOKSNE_BARN_ELLER_ANNEN_VOKSEN -> "Deler bolig med voksne barn eller andre voksne"
    Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67 -> "Ektefelle eller samboer er under 67 år og ikke ufør flyktning"
    Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_67_ELLER_ELDRE -> "Ektefelle eller samboer er 67 år eller eldre"
    Satsgrunn.DELER_BOLIG_MED_EKTEMAKE_SAMBOER_UNDER_67_UFØR_FLYKTNING -> "Ektefelle eller samboer under 67 år og ufør flyktning"
}

private fun MånedsfradragForBrev.fradragstypeTekst() =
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
        Fradragstype.Sosialstønad -> "Fradrag for utbetalt sosialstønad"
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

private fun Satskategori.tekst(storBokstav: Boolean = false): String {
    val tekst = when (this) {
        Satskategori.ORDINÆR -> "ordinær"
        Satskategori.HØY -> "høy"
    }
    return if (storBokstav) tekst.storForbokstav() else tekst
}

private fun HistoriskInfotrygdSatskategori.tekst(storBokstav: Boolean = false): String {
    val tekst = "historisk Infotrygd $name"
    return if (storBokstav) tekst.storForbokstav() else tekst
}
