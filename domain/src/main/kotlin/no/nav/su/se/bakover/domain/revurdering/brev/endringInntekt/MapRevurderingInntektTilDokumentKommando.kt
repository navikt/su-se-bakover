package no.nav.su.se.bakover.domain.revurdering.brev.endringInntekt

import no.nav.su.se.bakover.domain.brev.beregning.lagSatsoversikt
import no.nav.su.se.bakover.domain.brev.command.RevurderingIverksettBrevCommand
import no.nav.su.se.bakover.domain.revurdering.Revurdering
import vilkår.bosituasjon.domain.grunnlag.Bosituasjon.Companion.harEPS
import vilkår.vurderinger.domain.harForventetInntektStørreEnn0

/**
 * Ment for internt bruk innenfor revurdering/brev pakken.
 *
 * @throws IllegalArgumentException dersom man ikke skulle sende brev.
 */
internal fun lagRevurderingInntektDokumentKommando(
    revurdering: Revurdering,
    fritekst: String,
): RevurderingIverksettBrevCommand.Endring {
    // TODO jah: Dette kan løses med et ekstra interface på revurderingstypene. Da kan vi fjerne null sjekken.
    val beregning = revurdering.beregning!!
    return RevurderingIverksettBrevCommand.Endring(
        fødselsnummer = revurdering.fnr,
        saksnummer = revurdering.saksnummer,
        sakstype = revurdering.sakstype,
        saksbehandler = revurdering.saksbehandler,
        attestant = revurdering.hentAttestantSomIverksatte(),
        beregning = beregning,
        fritekst = fritekst,
        // TODO("flere_satser denne må endres til å støtte flere")
        harEktefelle = revurdering.grunnlagsdata.bosituasjon.harEPS(),
        forventetInntektStørreEnn0 = revurdering.vilkårsvurderinger.uføreVilkår()
            .fold(
                {
                    false
                },
                {
                    it.grunnlag.harForventetInntektStørreEnn0()
                },
            ),
        satsoversikt = beregning.lagSatsoversikt(revurdering.grunnlagsdata.bosituasjon),
    )
}
