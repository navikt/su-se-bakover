package no.nav.su.se.bakover.domain.statistikk

import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.domain.klage.AvsluttetKlage
import no.nav.su.se.bakover.domain.klage.FerdigstiltOmgjortKlage
import no.nav.su.se.bakover.domain.klage.IverksattAvvistKlage
import no.nav.su.se.bakover.domain.klage.OpprettetKlage
import no.nav.su.se.bakover.domain.klage.OversendtKlage
import no.nav.su.se.bakover.domain.regulering.AvsluttetRegulering
import no.nav.su.se.bakover.domain.regulering.IverksattRegulering
import no.nav.su.se.bakover.domain.regulering.ReguleringUnderBehandling
import no.nav.su.se.bakover.domain.revurdering.AbstraktRevurdering
import no.nav.su.se.bakover.domain.revurdering.AvsluttetRevurdering
import no.nav.su.se.bakover.domain.revurdering.GjenopptaYtelseRevurdering
import no.nav.su.se.bakover.domain.revurdering.IverksattRevurdering
import no.nav.su.se.bakover.domain.revurdering.OpprettetRevurdering
import no.nav.su.se.bakover.domain.revurdering.StansAvYtelseRevurdering
import no.nav.su.se.bakover.domain.revurdering.UnderkjentRevurdering
import no.nav.su.se.bakover.domain.søknadsbehandling.IverksattSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.LukketSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.Omgjøringssøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingTilAttestering
import no.nav.su.se.bakover.domain.søknadsbehandling.UnderkjentSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.VilkårsvurdertSøknadsbehandling
import no.nav.su.se.bakover.domain.vedtak.Avslagsvedtak
import no.nav.su.se.bakover.domain.vedtak.Klagevedtak
import no.nav.su.se.bakover.domain.vedtak.Opphørsvedtak
import no.nav.su.se.bakover.domain.vedtak.VedtakGjenopptakAvYtelse
import no.nav.su.se.bakover.domain.vedtak.VedtakInnvilgetRegulering
import no.nav.su.se.bakover.domain.vedtak.VedtakInnvilgetRevurdering
import no.nav.su.se.bakover.domain.vedtak.VedtakInnvilgetSøknadsbehandling
import no.nav.su.se.bakover.domain.vedtak.VedtakStansAvYtelse
import tilbakekreving.domain.AvbruttTilbakekrevingsbehandling
import tilbakekreving.domain.IverksattTilbakekrevingsbehandling
import tilbakekreving.domain.OpprettetTilbakekrevingsbehandling
import tilbakekreving.domain.Tilbakekrevingsbehandling
import tilbakekreving.domain.UnderBehandling
import vedtak.domain.VedtakSomKanRevurderes
import java.util.UUID
import no.nav.su.se.bakover.domain.søknadsbehandling.Søknadsbehandling as DomeneSøknadsbehandling

sealed interface StatistikkEvent {

    sealed interface Behandling : StatistikkEvent {

        sealed interface Søknad : Behandling {
            val søknadsbehandling: DomeneSøknadsbehandling

            data class Opprettet(
                override val søknadsbehandling: VilkårsvurdertSøknadsbehandling.Uavklart,
                // TODO jah: Erstatt med saksbehandler fra behandlinga hvis det blir implmentert.
                val saksbehandler: NavIdentBruker.Saksbehandler,
            ) : Søknad

            // Skjer kun hvis det finnes en avslått søknad
            data class OpprettetOmgjøring(
                override val søknadsbehandling: Omgjøringssøknadsbehandling,
                val saksbehandler: NavIdentBruker.Saksbehandler,
                val relatertId: UUID,
            ) : Søknad

            sealed interface TilAttestering : Søknad {
                data class Innvilget(
                    override val søknadsbehandling: SøknadsbehandlingTilAttestering.Innvilget,
                ) : TilAttestering

                data class Avslag(
                    override val søknadsbehandling: SøknadsbehandlingTilAttestering.Avslag,
                ) : TilAttestering
            }

            sealed interface Underkjent : Søknad {
                data class Innvilget(
                    override val søknadsbehandling: UnderkjentSøknadsbehandling.Innvilget,
                ) : Underkjent

                data class Avslag(
                    override val søknadsbehandling: UnderkjentSøknadsbehandling.Avslag,
                ) : Underkjent
            }

            sealed interface Iverksatt : Søknad {

                val vedtak: vedtak.domain.Stønadsvedtak

                data class Innvilget(
                    override val vedtak: VedtakInnvilgetSøknadsbehandling,
                ) : Iverksatt {
                    override val søknadsbehandling: IverksattSøknadsbehandling.Innvilget
                        get() = vedtak.behandling
                }

                data class Avslag(
                    override val vedtak: Avslagsvedtak,
                ) : Iverksatt {
                    override val søknadsbehandling: IverksattSøknadsbehandling.Avslag
                        get() = vedtak.behandling
                }
            }

            data class Lukket(
                override val søknadsbehandling: LukketSøknadsbehandling,
                // TODO jah: Erstatt med saksbehandler fra behandlinga hvis det blir implmentert.
                val lukketAv: NavIdentBruker.Saksbehandler,
                val avslagTidligSøknad: Boolean,
            ) : Søknad
        }

        sealed interface Revurdering : Behandling {
            val revurdering: AbstraktRevurdering

            data class Opprettet(
                override val revurdering: OpprettetRevurdering,
                val relatertId: UUID? = null,
            ) : Revurdering

            sealed interface TilAttestering : Revurdering {
                data class Innvilget(
                    override val revurdering: no.nav.su.se.bakover.domain.revurdering.RevurderingTilAttestering.Innvilget,
                ) : TilAttestering

                data class Opphør(
                    override val revurdering: no.nav.su.se.bakover.domain.revurdering.RevurderingTilAttestering.Opphørt,
                ) : TilAttestering
            }

            sealed interface Underkjent : Revurdering {
                data class Innvilget(override val revurdering: UnderkjentRevurdering.Innvilget) : Underkjent
                data class Opphør(override val revurdering: UnderkjentRevurdering.Opphørt) : Underkjent
            }

            sealed interface Iverksatt : Revurdering {
                val vedtak: VedtakSomKanRevurderes

                data class Innvilget(
                    override val vedtak: VedtakInnvilgetRevurdering,
                ) : Iverksatt {
                    override val revurdering: IverksattRevurdering.Innvilget
                        get() = vedtak.behandling
                }

                data class Opphørt(
                    override val vedtak: Opphørsvedtak,
                ) : Iverksatt {
                    override val revurdering: IverksattRevurdering.Opphørt
                        get() = vedtak.behandling
                }
            }

            data class Avsluttet(
                override val revurdering: AvsluttetRevurdering,
                // TODO jah: Erstatt med saksbehandler fra behandlinga hvis det blir implmentert.
                val saksbehandler: NavIdentBruker.Saksbehandler,
            ) : Revurdering
        }

        sealed interface Stans : Behandling {
            val revurdering: StansAvYtelseRevurdering

            data class Opprettet(
                override val revurdering: StansAvYtelseRevurdering.SimulertStansAvYtelse,
            ) : Stans

            data class Iverksatt(
                val vedtak: VedtakStansAvYtelse,
            ) : Stans {
                override val revurdering: StansAvYtelseRevurdering.IverksattStansAvYtelse
                    get() = vedtak.behandling
            }

            data class Avsluttet(
                override val revurdering: StansAvYtelseRevurdering.AvsluttetStansAvYtelse,
            ) : Stans
        }

        sealed interface Gjenoppta : Behandling {
            val revurdering: GjenopptaYtelseRevurdering

            data class Opprettet(
                override val revurdering: GjenopptaYtelseRevurdering.SimulertGjenopptakAvYtelse,
            ) : Gjenoppta

            data class Iverksatt(
                val vedtak: VedtakGjenopptakAvYtelse,
            ) : Gjenoppta {
                override val revurdering: GjenopptaYtelseRevurdering.IverksattGjenopptakAvYtelse
                    get() = vedtak.behandling
            }

            data class Avsluttet(
                override val revurdering: GjenopptaYtelseRevurdering.AvsluttetGjenoppta,
            ) : Gjenoppta
        }

        sealed interface Klage : Behandling {
            val klage: no.nav.su.se.bakover.domain.klage.Klage

            data class Opprettet(
                override val klage: OpprettetKlage,
                val relatertId: UUID?,
                val erInfotrygdSakId: String?,
            ) : Klage

            data class Oversendt(override val klage: OversendtKlage) : Klage
            data class FerdigstiltOmgjøring(override val klage: FerdigstiltOmgjortKlage) : Klage
            data class Avvist(
                val vedtak: Klagevedtak.Avvist,
            ) : Klage {
                override val klage: IverksattAvvistKlage
                    get() = vedtak.behandling
            }

            data class Avsluttet(override val klage: AvsluttetKlage) : Klage
        }
        sealed interface Tilbakekreving : Behandling {
            val tilbakekrevingsbehandling: Tilbakekrevingsbehandling

            data class Opprettet(
                override val tilbakekrevingsbehandling: OpprettetTilbakekrevingsbehandling,
                val relatertId: UUID?,
                val sakstype: Sakstype,
            ) : Tilbakekreving

            data class TilAttestering(
                override val tilbakekrevingsbehandling: UnderBehandling.MedKravgrunnlag.Utfylt,
                val sakstype: Sakstype,
            ) : Tilbakekreving

            data class Underkjent(
                override val tilbakekrevingsbehandling: UnderBehandling.MedKravgrunnlag.Utfylt,
                val sakstype: Sakstype,
            ) : Tilbakekreving

            data class Iverksatt(
                override val tilbakekrevingsbehandling: IverksattTilbakekrevingsbehandling,
                val sakstype: Sakstype,
                val ferdigBehandletTid: Tidspunkt,
            ) : Tilbakekreving

            data class Avbrutt(
                override val tilbakekrevingsbehandling: AvbruttTilbakekrevingsbehandling,
                val sakstype: Sakstype,
            ) : Tilbakekreving

            data class Annullert(
                override val tilbakekrevingsbehandling: AvbruttTilbakekrevingsbehandling,
                val sakstype: Sakstype,
            ) : Tilbakekreving
        }

        sealed interface ReguleringOmregning : Behandling {
            val regulering: no.nav.su.se.bakover.domain.regulering.Regulering

            data class Opprettet(
                override val regulering: ReguleringUnderBehandling,
                val relatertId: UUID? = null,
            ) : ReguleringOmregning

            data class TilAttestering(
                override val regulering: ReguleringUnderBehandling.TilAttestering,
            ) : ReguleringOmregning

            data class Underkjent(
                override val regulering: ReguleringUnderBehandling.BeregnetRegulering,
            ) : ReguleringOmregning

            data class Iverksatt(
                override val regulering: IverksattRegulering,
                val vedtak: VedtakInnvilgetRegulering,
            ) : ReguleringOmregning

            data class Avsluttet(
                override val regulering: AvsluttetRegulering,
                val saksbehandler: NavIdentBruker.Saksbehandler,
            ) : ReguleringOmregning
        }

        sealed interface Regulering : Behandling {
            val regulering: no.nav.su.se.bakover.domain.regulering.Regulering

            data class Opprettet(
                override val regulering: ReguleringUnderBehandling,
                val relatertId: UUID? = null,
            ) : Regulering

            data class TilAttestering(
                override val regulering: ReguleringUnderBehandling.TilAttestering,
            ) : Regulering

            data class Underkjent(
                override val regulering: ReguleringUnderBehandling.BeregnetRegulering,
            ) : Regulering

            data class Iverksatt(
                override val regulering: IverksattRegulering,
                val vedtak: VedtakInnvilgetRegulering,
            ) : Regulering

            data class Avsluttet(
                override val regulering: AvsluttetRegulering,
                val saksbehandler: NavIdentBruker.Saksbehandler,
            ) : Regulering
        }
    }
}
