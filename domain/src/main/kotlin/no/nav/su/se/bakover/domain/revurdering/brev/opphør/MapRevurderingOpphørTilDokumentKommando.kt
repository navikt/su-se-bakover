package no.nav.su.se.bakover.domain.revurdering.brev.opphør

import beregning.domain.lagSatsoversikt
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.domain.brev.command.RevurderingIverksettBrevCommand
import no.nav.su.se.bakover.domain.revurdering.Revurdering
import no.nav.su.se.bakover.domain.vilkår.hentUføregrunnlag
import satser.domain.SatsFactory
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon.Companion.harEPS
import vilkår.vurderinger.domain.harForventetInntektStørreEnn0
import java.time.Clock

/**
 * Ment for internt bruk innenfor revurdering/brev pakken.
 * @throws IllegalArgumentException dersom revurderingen ikke er et opphør eller dersom man ikke skulle sende brev.
 */
internal fun lagRevurderingOpphørtDokumentKommando(
    revurdering: Revurdering,
    satsFactory: SatsFactory,
    clock: Clock,
    fritekst: String,
): RevurderingIverksettBrevCommand.Opphør {
    require(revurdering.erOpphørt) {
        "Kan ikke lage opphørsbrev for en revurdering som ikke er opphørt. RevurderingId: ${revurdering.id}"
    }
    // TODO jah: Dette kan løses med et ekstra interface på revurderingstypene. Da kan vi fjerne null sjekken.
    val beregning = revurdering.beregning!!
    return RevurderingIverksettBrevCommand.Opphør(
        fødselsnummer = revurdering.fnr,
        saksnummer = revurdering.saksnummer,
        sakstype = revurdering.sakstype,
        harEktefelle = revurdering.grunnlagsdata.bosituasjon.harEPS(),
        beregning = beregning,
        fritekst = fritekst,
        saksbehandler = revurdering.saksbehandler,
        attestant = revurdering.prøvHentSisteAttestant(),
        forventetInntektStørreEnn0 =
        when (revurdering.sakstype) {
            Sakstype.UFØRE -> revurdering.vilkårsvurderinger.hentUføregrunnlag().harForventetInntektStørreEnn0()
            Sakstype.ALDER -> false
        },
        opphørsgrunner = revurdering.utledOpphørsgrunner(clock),
        opphørsperiode = revurdering.periode,
        // satsoversikt = LagSatsoversikt.lagSatsoversikt(revurdering.grunnlagsdata.bosituasjon, satsFactory, revurdering.sakstype),
        satsoversikt = beregning.lagSatsoversikt(revurdering.grunnlagsdata.bosituasjon),
        halvtGrunnbeløp = satsFactory.grunnbeløp(revurdering.periode.fraOgMed)
            .halvtGrunnbeløpPerÅrAvrundet(),
    )
}
